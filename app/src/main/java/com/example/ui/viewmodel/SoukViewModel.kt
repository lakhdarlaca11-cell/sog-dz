package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FavoriteItem
import com.example.data.model.Inquiry
import com.example.data.model.Listing
import com.example.data.model.ListingCategory
import com.example.data.model.ListingStatus
import com.example.data.model.UserProfile
import com.example.data.repository.ListingFormData
import com.example.data.repository.SoukRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed class SortOption(val labelAr: String) {
    data object NEWEST : SortOption("الأحدث")
    data object PRICE_ASC : SortOption("الأرخص")
    data object PRICE_DESC : SortOption("الأغلى")
}

data class ExploreFilterState(
    val searchQuery: String = "",
    val selectedCategory: ListingCategory? = null,
    val selectedWilayaCode: Int? = null,
    val sortOption: SortOption = SortOption.NEWEST
)

class SoukViewModel(
    private val repository: SoukRepository,
    val currentUserId: String
) : ViewModel() {

    private val _filterState = MutableStateFlow(ExploreFilterState())
    val filterState: StateFlow<ExploreFilterState> = _filterState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    init {
        val user = Firebase.auth.currentUser
        if (user != null && user.uid == currentUserId) {
            viewModelScope.launch {
                repository.ensureUserProfileExists(
                    displayName = user.displayName.orEmpty(),
                    email = user.email.orEmpty()
                )
            }
        }
    }

    val activeListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeActiveListings()
            .map<List<Listing>, UiState<List<Listing>>> { UiState.Success(it) }
            .catch { error -> emit(error.toUiError("تعذر تحميل الإعلانات.")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val filteredListingsState: StateFlow<UiState<List<Listing>>> =
        combine(activeListingsState, filterState) { listingsUi, filter ->
            when (listingsUi) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> listingsUi
                is UiState.Success -> {
                    val query = filter.searchQuery.trim().lowercase()
                    val filtered = listingsUi.data.filter { item ->
                        val matchesCategory = filter.selectedCategory == null ||
                            item.category == filter.selectedCategory.wireValue
                        val matchesWilaya = filter.selectedWilayaCode == null ||
                            item.wilayaCode == filter.selectedWilayaCode
                        val matchesQuery = query.isEmpty() ||
                            item.title.lowercase().contains(query) ||
                            item.description.lowercase().contains(query) ||
                            item.wilayaName.lowercase().contains(query) ||
                            item.commune.lowercase().contains(query)
                        matchesCategory && matchesWilaya && matchesQuery
                    }
                    val sorted = when (filter.sortOption) {
                        SortOption.NEWEST -> filtered.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                        SortOption.PRICE_ASC -> filtered.sortedBy { if (it.priceDzd <= 0L) Long.MAX_VALUE else it.priceDzd }
                        SortOption.PRICE_DESC -> filtered.sortedByDescending { it.priceDzd }
                    }
                    UiState.Success(sorted)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val myListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeMyListings()
            .map<List<Listing>, UiState<List<Listing>>> { UiState.Success(it) }
            .catch { error -> emit(error.toUiError("تعذر تحميل إعلاناتك.")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val favoritesState: StateFlow<UiState<List<FavoriteItem>>> =
        repository.observeFavorites()
            .map<List<FavoriteItem>, UiState<List<FavoriteItem>>> { UiState.Success(it) }
            .catch { error -> emit(error.toUiError("تعذر تحميل المفضلة.")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val favoriteIds: StateFlow<Set<String>> =
        favoritesState.map { state ->
            if (state is UiState.Success) state.data.map { it.listingId }.toSet() else emptySet()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptySet()
        )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile()
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> emit(error.toUiError("تعذر تحميل الملف الشخصي.")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun observeListing(listingId: String): StateFlow<UiState<Listing?>> =
        repository.observeListingById(listingId)
            .map<Listing?, UiState<Listing?>> { UiState.Success(it) }
            .catch { error -> emit(error.toUiError("تعذر تحميل تفاصيل الإعلان.")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun observeInquiries(listingId: String, sellerId: String): StateFlow<UiState<List<Inquiry>>> =
        repository.observeInquiriesForListing(listingId, sellerId)
            .map<List<Inquiry>, UiState<List<Inquiry>>> { UiState.Success(it) }
            .catch { error -> emit(error.toUiError("تعذر تحميل العروض.")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun selectCategory(category: ListingCategory?) {
        _filterState.value = _filterState.value.copy(selectedCategory = category)
    }

    fun selectWilaya(wilayaCode: Int?) {
        _filterState.value = _filterState.value.copy(selectedWilayaCode = wilayaCode)
    }

    fun selectSort(sortOption: SortOption) {
        _filterState.value = _filterState.value.copy(sortOption = sortOption)
    }

    fun clearFilters() {
        _filterState.value = ExploreFilterState()
    }

    fun toggleFavorite(listing: Listing) {
        val isFav = favoriteIds.value.contains(listing.id)
        viewModelScope.launch {
            repository.toggleFavorite(listing, isFav)
                .onSuccess { added ->
                    _snackbarEvents.tryEmit(
                        if (added) "تمت الإضافة إلى المفضلة" else "تمت الإزالة من المفضلة"
                    )
                }
                .onFailure {
                    _snackbarEvents.tryEmit("حدث خطأ أثناء تحديث المفضلة")
                }
        }
    }

    fun removeFavorite(listingId: String) {
        viewModelScope.launch {
            repository.removeFavorite(listingId)
                .onSuccess { _snackbarEvents.tryEmit("تمت الإزالة من المفضلة") }
                .onFailure { _snackbarEvents.tryEmit("تعذر إزالة الإعلان من المفضلة") }
        }
    }

    fun createListing(form: ListingFormData, onSuccess: (String) -> Unit) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.createListing(form)
                .onSuccess { newId ->
                    _snackbarEvents.tryEmit("تم نشر إعلانك بنجاح!")
                    onSuccess(newId)
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "تعذر نشر الإعلان، تحقق من الحقول.")
                }
            _isSubmitting.value = false
        }
    }

    fun updateListing(listingId: String, form: ListingFormData, onSuccess: () -> Unit) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updateListing(listingId, form)
                .onSuccess {
                    _snackbarEvents.tryEmit("تم تحديث الإعلان بنجاح")
                    onSuccess()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "تعذر تحديث الإعلان")
                }
            _isSubmitting.value = false
        }
    }

    fun updateListingStatus(listingId: String, status: ListingStatus) {
        viewModelScope.launch {
            repository.updateListingStatus(listingId, status)
                .onSuccess {
                    _snackbarEvents.tryEmit("تم تغيير حالة الإعلان إلى: ${status.labelAr}")
                }
                .onFailure {
                    _snackbarEvents.tryEmit("تعذر تحديث حالة الإعلان")
                }
        }
    }

    fun deleteListing(listingId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteListing(listingId)
                .onSuccess {
                    _snackbarEvents.tryEmit("تم حذف الإعلان نهائياً")
                    onSuccess()
                }
                .onFailure {
                    _snackbarEvents.tryEmit("تعذر حذف الإعلان")
                }
        }
    }

    fun saveProfile(displayName: String, phone: String, wilayaCode: Int, wilayaName: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.saveUserProfile(displayName, phone, wilayaCode, wilayaName)
                .onSuccess { _snackbarEvents.tryEmit("تم حفظ بيانات ملفك الشخصي") }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "تعذر حفظ الملف الشخصي")
                }
            _isSubmitting.value = false
        }
    }

    fun sendInquiry(listing: Listing, message: String, offerDzd: Long?, onSuccess: () -> Unit) {
        val currentProfile = (profileState.value as? UiState.Success)?.data
        val buyerName = currentProfile?.displayName?.ifBlank {
            Firebase.auth.currentUser?.displayName.orEmpty()
        } ?: Firebase.auth.currentUser?.displayName.orEmpty()
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.sendInquiry(listing, buyerName, message, offerDzd)
                .onSuccess {
                    _snackbarEvents.tryEmit("تم إرسال رسالتك إلى البائع بنجاح")
                    onSuccess()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "تعذر إرسال العرض")
                }
            _isSubmitting.value = false
        }
    }

    fun deleteInquiry(listingId: String, inquiryId: String) {
        viewModelScope.launch {
            repository.deleteInquiry(listingId, inquiryId)
                .onSuccess { _snackbarEvents.tryEmit("تم حذف العرض") }
                .onFailure { _snackbarEvents.tryEmit("تعذر حذف العرض") }
        }
    }

    private fun Throwable.toUiError(fallback: String): UiState.Error {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        val rootError = firestoreError ?: this
        return UiState.Error(rootError.message ?: fallback)
    }
}
