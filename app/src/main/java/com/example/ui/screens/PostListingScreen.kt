package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ALGERIAN_WILAYAS
import com.example.data.model.ImagePreset
import com.example.data.model.ItemCondition
import com.example.data.model.ListingCategory
import com.example.data.model.drawableForPreset
import com.example.data.repository.ListingFormData
import com.example.ui.components.WilayaPickerSheet
import com.example.ui.components.iconForCategory
import com.example.ui.viewmodel.SoukViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PostListingScreen(
    editingListingId: String?,
    viewModel: SoukViewModel,
    onDone: (String?) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCancel)

    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileUi as? UiState.Success)?.data
    val editingUi = if (editingListingId != null) {
        remember(editingListingId) { viewModel.observeListing(editingListingId) }
            .collectAsStateWithLifecycle().value
    } else null

    val defaultSellerName = profile?.displayName?.ifBlank {
        Firebase.auth.currentUser?.displayName.orEmpty()
    } ?: Firebase.auth.currentUser?.displayName.orEmpty().ifBlank { "مستخدم سوق الجزائر" }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var negotiable by remember { mutableStateOf(true) }
    var category by remember { mutableStateOf(ListingCategory.CARS) }
    var condition by remember { mutableStateOf(ItemCondition.LIKE_NEW) }
    var selectedWilaya by remember {
        mutableStateOf(
            ALGERIAN_WILAYAS.firstOrNull { it.code == (profile?.wilayaCode ?: 16) }
                ?: ALGERIAN_WILAYAS[15]
        )
    }
    var commune by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf(profile?.phone.orEmpty()) }
    var imagePreset by remember { mutableStateOf(ImagePreset.CAR) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showWilayaSheet by remember { mutableStateOf(false) }
    var hydrated by remember { mutableStateOf(false) }

    LaunchedEffect(editingUi) {
        if (!hydrated && editingListingId != null && editingUi is UiState.Success && editingUi.data != null) {
            val item = editingUi.data
            title = item.title
            description = item.description
            priceText = if (item.priceDzd > 0L) item.priceDzd.toString() else ""
            negotiable = item.negotiable
            category = ListingCategory.fromWire(item.category)
            condition = ItemCondition.fromWire(item.condition)
            selectedWilaya = ALGERIAN_WILAYAS.firstOrNull { it.code == item.wilayaCode }
                ?: ALGERIAN_WILAYAS[15]
            commune = item.commune
            contactPhone = item.contactPhone
            imagePreset = ImagePreset.fromWire(item.imagePreset)
            hydrated = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("post_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "إلغاء"
                )
            }
            Text(
                text = if (editingListingId != null) "تعديل الإعلان" else "نشر إعلان جديد",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Category Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الفئة", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ListingCategory.entries.forEach { cat ->
                            val selected = category == cat
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    category = cat
                                    if (editingListingId == null) {
                                        imagePreset = cat.defaultPreset
                                    }
                                },
                                label = { Text(cat.labelAr) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = iconForCategory(cat),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            // Cover Image Preset Picker
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("صورة الغلاف", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(ImagePreset.entries) { preset ->
                            val selected = imagePreset == preset
                            val res = drawableForPreset(preset.wireValue)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { imagePreset = preset }
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (res != null) {
                                        Image(
                                            painter = painterResource(id = res),
                                            contentDescription = preset.labelAr,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.HideImage,
                                            contentDescription = preset.labelAr,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "محدد",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = preset.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Title & Description
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 100) title = it },
                        label = { Text("عنوان الإعلان *") },
                        placeholder = { Text("مثلاً: سيارة رونو كليو 5 موديل 2022") },
                        singleLine = true,
                        supportingText = { Text("${title.length}/100") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_title_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 1000) description = it },
                        label = { Text("الوصف التفصيلي *") },
                        placeholder = { Text("اذكر المواصفات، الحالة، الملحقات أو أي تفاصيل مهمة للمشتري...") },
                        minLines = 3,
                        maxLines = 6,
                        supportingText = { Text("${description.length}/1000") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_description_input")
                    )
                }
            }

            // Price & Negotiable
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() }.take(10) },
                        label = { Text("السعر بالدينار الجزائري (د.ج)") },
                        placeholder = { Text("مثلاً: 2500000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_price_input")
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("قابل للتفاوض", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "يظهر وسم التفاوض بجانب السعر",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = negotiable,
                                onCheckedChange = { negotiable = it },
                                modifier = Modifier.testTag("post_negotiable_switch")
                            )
                        }
                    }
                }
            }

            // Condition Segmented Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("حالة السلعة", style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ItemCondition.entries.forEachIndexed { idx, cond ->
                            SegmentedButton(
                                selected = condition == cond,
                                onClick = { condition = cond },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = ItemCondition.entries.size
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(cond.labelAr)
                            }
                        }
                    }
                }
            }

            // Wilaya + Commune + Public Ad Phone
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showWilayaSheet = true }
                            .testTag("post_wilaya_picker")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        "الولاية *",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        selectedWilaya.displayLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                        }
                    }

                    OutlinedTextField(
                        value = commune,
                        onValueChange = { if (it.length <= 60) commune = it },
                        label = { Text("البلدية أو الحي (اختياري)") },
                        placeholder = { Text("مثلاً: باب الزوار، حيدرة...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it.take(20) },
                        label = { Text("رقم الهاتف للتواصل في الإعلان (اختياري)") },
                        placeholder = { Text("مثلاً: 0550123456") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_phone_input")
                    )
                }
            }

            // Validation Error Banner
            validationError?.let { msg ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Submit Button
            item {
                Button(
                    onClick = {
                        val trimmedTitle = title.trim()
                        val trimmedDesc = description.trim()
                        val parsedPrice = priceText.toLongOrNull() ?: 0L
                        validationError = when {
                            trimmedTitle.length < 3 -> "يرجى كتابة عنوان واضح (3 أحرف على الأقل)."
                            trimmedDesc.length < 5 -> "يرجى إضافة وصف مختصر (5 أحرف على الأقل)."
                            parsedPrice > 2_000_000_000L -> "السعر المدخل أكبر من الحد المسموح."
                            else -> null
                        }
                        if (validationError == null) {
                            val form = ListingFormData(
                                title = trimmedTitle,
                                description = trimmedDesc,
                                priceDzd = parsedPrice,
                                negotiable = negotiable,
                                category = category,
                                condition = condition,
                                wilayaCode = selectedWilaya.code,
                                wilayaName = selectedWilaya.nameAr,
                                commune = commune.trim(),
                                contactPhone = contactPhone.trim(),
                                imagePreset = imagePreset,
                                sellerName = defaultSellerName
                            )
                            if (editingListingId != null) {
                                viewModel.updateListing(editingListingId, form) {
                                    onDone(editingListingId)
                                }
                            } else {
                                viewModel.createListing(form) { newId ->
                                    onDone(newId)
                                }
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_listing_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("جاري الحفظ...")
                    } else {
                        Text(
                            text = if (editingListingId != null) "حفظ التعديلات" else "نشر الإعلان في السوق",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showWilayaSheet) {
        WilayaPickerSheet(
            selectedWilayaCode = selectedWilaya.code,
            includeAllOption = false,
            onSelect = { w -> if (w != null) selectedWilaya = w },
            onDismiss = { showWilayaSheet = false }
        )
    }
}
