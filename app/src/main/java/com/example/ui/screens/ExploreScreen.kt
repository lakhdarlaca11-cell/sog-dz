package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ALGERIAN_WILAYAS
import com.example.data.model.Listing
import com.example.data.model.ListingCategory
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ListingCard
import com.example.ui.components.WilayaPickerSheet
import com.example.ui.theme.SoukGoldLight
import com.example.ui.viewmodel.ExploreFilterState
import com.example.ui.viewmodel.SortOption
import com.example.ui.viewmodel.UiState

private data class SpotlightCategory(
    val category: ListingCategory,
    val title: String,
    val subtitle: String,
    @DrawableRes val imageRes: Int
)

private val spotlightCategories = listOf(
    SpotlightCategory(ListingCategory.CARS, "سيارات", "بيع وشراء مباشر", R.drawable.img_listing_car),
    SpotlightCategory(ListingCategory.REALESTATE, "عقارات", "شقق وأراضٍ", R.drawable.img_listing_apartment),
    SpotlightCategory(ListingCategory.ELECTRONICS, "إلكترونيات", "هواتف وحواسيب", R.drawable.img_listing_electronics)
)

@Composable
fun ExploreScreen(
    listingsState: UiState<List<Listing>>,
    filterState: ExploreFilterState,
    favoriteIds: Set<String>,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (ListingCategory?) -> Unit,
    onSelectWilaya: (Int?) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onClearFilters: () -> Unit,
    onListingClick: (String) -> Unit,
    onToggleFavorite: (Listing) -> Unit,
    onOpenPostListing: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showWilayaSheet by remember { mutableStateOf(false) }
    val selectedWilayaName = remember(filterState.selectedWilayaCode) {
        ALGERIAN_WILAYAS.firstOrNull { it.code == filterState.selectedWilayaCode }?.displayLabel
            ?: "كل الولايات"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header + Wilaya Picker Pill
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_souk_dz_fg),
                        contentDescription = "شعار سوق الجزائر",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = "سوق الجزائر",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "بيع وشراء عبر 58 ولاية",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .clickable { showWilayaSheet = true }
                        .testTag("wilaya_filter_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "الولاية",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = selectedWilayaName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = filterState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("ابحث عن سيارة، شقة، هاتف...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (filterState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("explore_search_input")
            )
        }

        // Atmospheric Hero Banner (shown when search query is empty)
        if (filterState.searchQuery.isBlank() && filterState.selectedCategory == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(168.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_souk_dz),
                        contentDescription = "إعلان سوق الجزائر",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE8043822),
                                        Color(0xB8075F39),
                                        Color(0x33075F39)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "عندك منتج للبيع؟",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "انشر إعلانك مجاناً واوصل إلى المشترين في كل الجزائر.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE7F2EC),
                                modifier = Modifier.widthIn(max = 260.dp)
                            )
                        }
                        Button(
                            onClick = onOpenPostListing,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SoukGoldLight,
                                contentColor = Color(0xFF2B1C00)
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hero_post_listing_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "انشر إعلانك الآن",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Editorial Category Spotlights
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "الأقسام الأكثر طلباً",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(spotlightCategories) { spot ->
                            Box(
                                modifier = Modifier
                                    .width(156.dp)
                                    .height(114.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectCategory(spot.category) }
                                    .testTag("spotlight_${spot.category.wireValue}")
                            ) {
                                Image(
                                    painter = painterResource(id = spot.imageRes),
                                    contentDescription = spot.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color(0xCC042819))
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = spot.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = spot.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD9EAE0)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category filter chips
        item {
            CategoryFilterRow(
                selectedCategory = filterState.selectedCategory,
                onSelectCategory = onSelectCategory
            )
        }

        // Sort Row + Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "أحدث الإعلانات",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(SortOption.NEWEST, SortOption.PRICE_ASC, SortOption.PRICE_DESC).forEach { opt ->
                        val selected = filterState.sortOption == opt
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSort(opt) },
                            label = {
                                Text(
                                    text = opt.labelAr,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        // Live Listings Feed
        when (listingsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Storefront,
                        title = "تعذر تحميل الإعلانات",
                        subtitle = listingsState.message
                    )
                }
            }

            is UiState.Success -> {
                val hasActiveFilters = filterState.searchQuery.isNotBlank() ||
                    filterState.selectedCategory != null ||
                    filterState.selectedWilayaCode != null

                if (listingsState.data.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Storefront,
                            title = if (hasActiveFilters) "لا توجد نتائج مطابقة" else "السوق جاهز لأول إعلان!",
                            subtitle = if (hasActiveFilters) {
                                "جرّب تغيير الفئة أو الولاية أو كلمات البحث."
                            } else {
                                "كن أول من ينشر إعلاناً على سوق الجزائر ليظهر لجميع المشترين."
                            },
                            actionLabel = if (hasActiveFilters) "مسح الفلاتر" else "أضف أول إعلان",
                            onAction = if (hasActiveFilters) onClearFilters else onOpenPostListing
                        )
                    }
                } else {
                    if (hasActiveFilters) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${listingsState.data.size} إعلان مطابق",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = onClearFilters) {
                                    Text("إعادة ضبط الفلاتر")
                                }
                            }
                        }
                    }

                    items(listingsState.data, key = { it.id }) { listing ->
                        ListingCard(
                            listing = listing,
                            isFavorite = favoriteIds.contains(listing.id),
                            onClick = { onListingClick(listing.id) },
                            onToggleFavorite = { onToggleFavorite(listing) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showWilayaSheet) {
        WilayaPickerSheet(
            selectedWilayaCode = filterState.selectedWilayaCode,
            includeAllOption = true,
            onSelect = { onSelectWilaya(it?.code) },
            onDismiss = { showWilayaSheet = false }
        )
    }
}
