package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FavoriteItem
import com.example.data.model.ImagePreset
import com.example.data.model.Inquiry
import com.example.data.model.ItemCondition
import com.example.data.model.Listing
import com.example.data.model.ListingCategory
import com.example.data.model.ListingStatus
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class ListingFormData(
    val title: String,
    val description: String,
    val priceDzd: Long,
    val negotiable: Boolean,
    val category: ListingCategory,
    val condition: ItemCondition,
    val wilayaCode: Int,
    val wilayaName: String,
    val commune: String,
    val contactPhone: String,
    val imagePreset: ImagePreset,
    val sellerName: String
)

class SoukRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")

    private fun handleStreamError(error: Throwable, operation: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }

    fun observeActiveListings(): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", ListingStatus.ACTIVE.wireValue)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyListings(): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeListingById(listingId: String): Flow<Listing?> = flow {
        val uid = requireUserId()
        val path = "listings/$listingId"
        emitAll(
            db.collection("listings").document(listingId)
                .snapshots()
                .map { doc ->
                    if (doc.exists()) {
                        doc.toObject(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeFavorites(): Flow<List<FavoriteItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FavoriteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { doc ->
                    if (doc.exists()) {
                        doc.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeInquiriesForListing(listingId: String, sellerId: String): Flow<List<Inquiry>> = flow {
        val uid = requireUserId()
        val path = "listings/$listingId/inquiries"
        val query = if (uid == sellerId) {
            db.collection("listings").document(listingId).collection("inquiries")
                .whereEqualTo("sellerId", uid)
        } else {
            db.collection("listings").document(listingId).collection("inquiries")
                .whereEqualTo("buyerId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Inquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileExists(
        displayName: String,
        email: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "مستخدم سوق الجزائر" }.take(60)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (email.isNotBlank()) put("email", email.trim().take(120))
                    put("wilayaCode", 16)
                    put("wilayaName", "الجزائر")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(
        displayName: String,
        phone: String,
        wilayaCode: Int,
        wilayaName: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            require(cleanName.length in 1..60) { "يرجى إدخال اسم صحيح (1 إلى 60 حرفاً)." }
            val cleanPhone = phone.trim().take(20)
            require(wilayaCode in 1..58) { "يرجى اختيار ولاية صالحة." }

            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                val updatePayload = mapOf(
                    "displayName" to cleanName,
                    "phone" to cleanPhone,
                    "wilayaCode" to wilayaCode,
                    "wilayaName" to wilayaName.trim().take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updatePayload).await()
            } else {
                val email = auth.currentUser?.email.orEmpty().trim().take(120)
                val createPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", cleanName)
                    if (email.isNotBlank()) put("email", email)
                    if (cleanPhone.isNotBlank()) put("phone", cleanPhone)
                    put("wilayaCode", wilayaCode)
                    put("wilayaName", wilayaName.trim().take(40))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createListing(form: ListingFormData): Result<String> {
        var docPath = "listings"
        return try {
            val uid = requireUserId()
            validateListingForm(form)
            val docRef = db.collection("listings").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("sellerName", form.sellerName.trim().ifBlank { "بائع" }.take(60))
                put("title", form.title.trim())
                put("description", form.description.trim())
                put("priceDzd", form.priceDzd)
                put("negotiable", form.negotiable)
                put("category", form.category.wireValue)
                put("condition", form.condition.wireValue)
                put("wilayaCode", form.wilayaCode)
                put("wilayaName", form.wilayaName.trim())
                val cleanCommune = form.commune.trim()
                if (cleanCommune.isNotEmpty()) put("commune", cleanCommune.take(60))
                val cleanPhone = form.contactPhone.trim()
                if (cleanPhone.isNotEmpty()) put("contactPhone", cleanPhone.take(20))
                put("imagePreset", form.imagePreset.wireValue)
                put("status", ListingStatus.ACTIVE.wireValue)
                put("viewsCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateListing(listingId: String, form: ListingFormData): Result<Unit> {
        var docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank())
            validateListingForm(form)
            val docRef = db.collection("listings").document(listingId)
            docPath = docRef.path
            val payload = mapOf(
                "sellerName" to form.sellerName.trim().ifBlank { "بائع" }.take(60),
                "title" to form.title.trim(),
                "description" to form.description.trim(),
                "priceDzd" to form.priceDzd,
                "negotiable" to form.negotiable,
                "category" to form.category.wireValue,
                "condition" to form.condition.wireValue,
                "wilayaCode" to form.wilayaCode,
                "wilayaName" to form.wilayaName.trim(),
                "commune" to form.commune.trim().take(60),
                "contactPhone" to form.contactPhone.trim().take(20),
                "imagePreset" to form.imagePreset.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateListingStatus(listingId: String, status: ListingStatus): Result<Unit> {
        var docPath = "listings/$listingId"
        return try {
            requireUserId()
            val docRef = db.collection("listings").document(listingId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteListing(listingId: String): Result<Unit> {
        var docPath = "listings/$listingId"
        return try {
            requireUserId()
            val docRef = db.collection("listings").document(listingId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(listing: Listing, currentlyFavorite: Boolean): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorites/${listing.id}"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("favorites").document(listing.id)
            docPath = docRef.path
            if (currentlyFavorite) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val payload = mapOf(
                    "listingId" to listing.id,
                    "title" to listing.title.trim().take(100),
                    "priceDzd" to listing.priceDzd.coerceIn(0L, 2_000_000_000L),
                    "category" to ListingCategory.fromWire(listing.category).wireValue,
                    "wilayaCode" to listing.wilayaCode.coerceIn(1, 58),
                    "wilayaName" to listing.wilayaName.trim().ifBlank { "الجزائر" }.take(40),
                    "imagePreset" to ImagePreset.fromWire(listing.imagePreset).wireValue,
                    "sellerName" to listing.sellerName.trim().ifBlank { "بائع" }.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeFavorite(listingId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorites/$listingId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("favorites").document(listingId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendInquiry(
        listing: Listing,
        buyerName: String,
        message: String,
        offerDzd: Long?
    ): Result<Unit> {
        var docPath = "listings/${listing.id}/inquiries"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank())
            require(listing.userId != uid) { "لا يمكنك إرسال عرض لإعلانك الخاص." }
            val cleanMessage = message.trim()
            require(cleanMessage.length in 1..500) { "يرجى كتابة رسالة (1 إلى 500 حرف)." }
            if (offerDzd != null) {
                require(offerDzd in 0L..2_000_000_000L) { "السعر المقترح غير صالح." }
            }
            val docRef = db.collection("listings").document(listing.id).collection("inquiries").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("listingId", listing.id)
                put("listingTitle", listing.title.trim().take(100))
                put("buyerId", uid)
                put("buyerName", buyerName.trim().ifBlank { "مشتري" }.take(60))
                put("sellerId", listing.userId)
                put("message", cleanMessage)
                if (offerDzd != null && offerDzd > 0L) put("offerDzd", offerDzd)
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInquiry(listingId: String, inquiryId: String): Result<Unit> {
        var docPath = "listings/$listingId/inquiries/$inquiryId"
        return try {
            requireUserId()
            val docRef = db.collection("listings").document(listingId).collection("inquiries").document(inquiryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun validateListingForm(form: ListingFormData) {
        val title = form.title.trim()
        val description = form.description.trim()
        require(title.length in 3..100) { "عنوان الإعلان يجب أن يكون بين 3 و 100 حرف." }
        require(description.length in 5..1000) { "وصف الإعلان يجب أن يكون بين 5 و 1000 حرف." }
        require(form.priceDzd in 0L..2_000_000_000L) { "يرجى إدخال سعر صالح بالدينار الجزائري." }
        require(form.wilayaCode in 1..58) { "يرجى اختيار ولاية صالحة." }
        require(form.wilayaName.trim().length in 2..40) { "اسم الولاية غير صالح." }
        require(form.contactPhone.trim().length <= 20) { "رقم الهاتف طويل جداً." }
    }
}
