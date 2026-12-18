package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppCategory
import com.example.model.ApplicationListing
import com.example.model.PublicCreator
import com.example.model.SortOption
import com.example.model.UiState
import com.example.ui.components.ApkWorldLogo
import com.example.ui.components.AppListingCard
import com.example.ui.components.CompactAppTile
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.VerifiedPublisherBadge
import com.example.ui.components.categoryIconFor
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronRight
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberPending
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary

// 6. HOME SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    appsState: UiState<List<ApplicationListing>>,
    categoriesState: UiState<List<AppCategory>>,
    demoModeEnabled: Boolean,
    unreadNotificationsCount: Int,
    onToggleDemoMode: (Boolean) -> Unit,
    onSearchClick: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onSeeAllCategories: () -> Unit,
    onAppClick: (String) -> Unit,
    onNotificationsClick: () -> Unit,
    onUploadClick: () -> Unit
) {
    val categories = (categoriesState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { ApkWorldLogo(compact = true) },
                actions = {
                    if (demoModeEnabled) {
                        DemoBadge(modifier = Modifier.padding(end = 6.dp))
                    }
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier.testTag("home_search_icon")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search apps")
                    }
                    IconButton(
                        onClick = onNotificationsClick,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationsCount > 0) {
                                    Badge { Text(unreadNotificationsCount.coerceAtMost(99).toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Search Bar Trigger
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable(onClick = onSearchClick)
                        .testTag("home_search_bar"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = VioletGlow
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Search apps, @username, or categories...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Hero Featured Banner
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(184.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.55f))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_banner),
                            contentDescription = "divu स्टोर्स Featured Marketplace",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xE609090F),
                                            Color(0x9909090F),
                                            Color(0x3309090F)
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
                            Surface(
                                shape = CircleShape,
                                color = VioletPrimary.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, VioletGlow.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "SHA-256 VERIFIED RELEASES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VioletGlow,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Next-Gen Android APKs",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Discover curated builds or publish APKs under your unique @username.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onSearchClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text("Explore Apps", style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(
                                    onClick = onUploadClick,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text("Upload APK", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Category Shortcuts
            item {
                SectionHeader(
                    title = "Categories",
                    actionLabel = "All ${categories.size}",
                    onActionClick = onSeeAllCategories
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(categories.take(10), key = { it.id }) { cat ->
                        Surface(
                            modifier = Modifier
                                .clickable { onCategoryClick(cat.name) }
                                .testTag("home_cat_${cat.slug}"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = categoryIconFor(cat.iconKey),
                                    contentDescription = cat.name,
                                    tint = VioletGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Catalog Content
            when (appsState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = VioletPrimary)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Explore,
                            title = "Unable to load marketplace",
                            subtitle = appsState.message,
                            actionLabel = if (!demoModeEnabled) "Preview Demo Catalog" else null,
                            onActionClick = { onToggleDemoMode(true) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                is UiState.Success -> {
                    val apps = appsState.data
                    if (apps.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Explore,
                                title = "No Approved APKs Published Yet",
                                subtitle = "Real approved submissions from Firestore will appear here. You can upload an APK or preview the clearly-labeled Demo Mode catalog.",
                                actionLabel = "Enable Demo Preview Mode",
                                onActionClick = { onToggleDemoMode(true) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else {
                        if (demoModeEnabled) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = MaterialTheme.shapes.medium,
                                    color = AmberContainer,
                                    border = BorderStroke(1.dp, AmberPending.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Visibility,
                                                contentDescription = null,
                                                tint = AmberPending
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Demo Mode active: Sample listings are marked DEMO.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AmberPending
                                            )
                                        }
                                        IconButton(onClick = { onToggleDemoMode(false) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Turn off demo mode", tint = AmberPending)
                                        }
                                    }
                                }
                            }
                        }

                        val featuredApps = apps.filter { it.featured }.ifEmpty { apps.take(5) }
                        val trendingApps = apps.sortedByDescending { it.trendingScore }.take(8)
                        val recentApps = apps.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(8)
                        val popularApps = apps.sortedByDescending { it.downloadCount }.take(8)
                        val latestUpdates = apps.sortedByDescending { it.updatedAt?.seconds ?: 0L }.take(5)
                        val recommended = apps.sortedByDescending { it.averageRating }.take(8)

                        item {
                            SectionHeader("Featured Applications", "See All", onSearchClick)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(featuredApps, key = { "feat_${it.id}" }) { app ->
                                    CompactAppTile(app = app, onClick = { onAppClick(app.id) })
                                }
                            }
                        }

                        item {
                            SectionHeader("Trending Now", "Explore", onSearchClick)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(trendingApps, key = { "trend_${it.id}" }) { app ->
                                    CompactAppTile(app = app, onClick = { onAppClick(app.id) })
                                }
                            }
                        }

                        item {
                            SectionHeader("Popular Downloads", "Top Charts", onSearchClick)
                        }
                        items(popularApps.take(4), key = { "pop_${it.id}" }) { app ->
                            AppListingCard(
                                app = app,
                                onClick = { onAppClick(app.id) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        item {
                            SectionHeader("Recently Uploaded")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentApps, key = { "rec_${it.id}" }) { app ->
                                    CompactAppTile(app = app, onClick = { onAppClick(app.id) })
                                }
                            }
                        }

                        item {
                            SectionHeader("Recommended For You")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recommended, key = { "recm_${it.id}" }) { app ->
                                    CompactAppTile(app = app, onClick = { onAppClick(app.id) })
                                }
                            }
                        }

                        item {
                            SectionHeader("Latest Updates")
                        }
                        items(latestUpdates, key = { "upd_${it.id}" }) { app ->
                            AppListingCard(
                                app = app,
                                onClick = { onAppClick(app.id) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// 7. CATEGORIES SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    categoriesState: UiState<List<AppCategory>>,
    appsState: UiState<List<ApplicationListing>>,
    onCategorySelected: (String) -> Unit
) {
    val categories = (categoriesState as? UiState.Success)?.data ?: emptyList()
    val apps = (appsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App Categories") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        if (categoriesState is UiState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = VioletPrimary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 164.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(categories, key = { it.id }) { category ->
                    val liveCount = apps.count { it.category.equals(category.name, ignoreCase = true) }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCategorySelected(category.name) }
                            .testTag("category_card_${category.slug}"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryIconFor(category.iconKey),
                                    contentDescription = category.name,
                                    tint = VioletGlow
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$liveCount apps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// 8. SEARCH SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    initialCategory: String?,
    query: String,
    selectedCategory: String?,
    sortOption: SortOption,
    minRatingFilter: Float,
    categories: List<AppCategory>,
    creatorResults: List<PublicCreator>,
    results: List<ApplicationListing>,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onMinRatingChange: (Float) -> Unit,
    onCreatorClick: (PublicCreator) -> Unit,
    onAppClick: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(initialCategory) {
        if (initialCategory != null) {
            onCategoryChange(initialCategory)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search & Discovery") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search app name, @username, creator...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_input")
            )

            // Sort Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SortOption.entries) { option ->
                    FilterChip(
                        selected = sortOption == option,
                        onClick = { onSortChange(option) },
                        label = { Text(option.label) },
                        leadingIcon = if (option == SortOption.TRENDING) {
                            { Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                item {
                    FilterChip(
                        selected = minRatingFilter >= 4.0f,
                        onClick = { onMinRatingChange(if (minRatingFilter >= 4.0f) 0f else 4.0f) },
                        label = { Text("4.0+ Stars") },
                        leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            // Category Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategoryChange(null) },
                        label = { Text("All Categories") }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategory.equals(cat.name, ignoreCase = true),
                        onClick = {
                            onCategoryChange(
                                if (selectedCategory.equals(cat.name, ignoreCase = true)) null else cat.name
                            )
                        },
                        label = { Text(cat.name) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (creatorResults.isNotEmpty()) {
                    item {
                        Text(
                            text = "Creators / Uploaders",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(creatorResults, key = { "creator_${it.usernameLower}" }) { creator ->
                        CreatorSearchResultCard(
                            creator = creator,
                            onClick = { onCreatorClick(creator) }
                        )
                    }
                    if (results.isNotEmpty()) {
                        item {
                            Text(
                                text = "Matching Applications",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                if (results.isEmpty() && creatorResults.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Search,
                            title = "No Matching Results",
                            subtitle = "Try another app keyword, @username, or clear your category filter."
                        )
                    }
                } else {
                    items(results, key = { it.id }) { app ->
                        AppListingCard(app = app, onClick = { onAppClick(app.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorSearchResultCard(
    creator: PublicCreator,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("creator_result_${creator.usernameLower}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                if (creator.photoUrl.isNotBlank()) {
                    AsyncImage(
                        model = creator.photoUrl,
                        contentDescription = creator.effectiveName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = VioletGlow,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = creator.effectiveName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (creator.verifiedBadge) {
                        VerifiedPublisherBadge(verified = true, label = "Verified")
                    }
                }
                Text(
                    text = "@${creator.username}",
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletGlow
                )
                Text(
                    text = "Tap to view all uploaded APKs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open uploader profile",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// 8B. UPLOADER / CREATOR PUBLIC PROFILE & ALL UPLOADED APKs
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploaderProfileScreen(
    creator: PublicCreator?,
    fallbackName: String,
    fallbackUsername: String,
    apps: List<ApplicationListing>,
    onAppClick: (String) -> Unit,
    onBack: () -> Unit
) {
    val displayTitle = creator?.effectiveName
        ?: fallbackName.ifBlank { fallbackUsername.ifBlank { "Uploader Profile" } }
    val handle = creator?.username?.takeIf { it.isNotBlank() }
        ?: fallbackUsername.removePrefix("@")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (handle.isNotBlank()) "@$handle" else displayTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, VioletPrimary.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(64.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                val creatorPhotoUrl = creator?.photoUrl
                                if (!creatorPhotoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = creatorPhotoUrl,
                                        contentDescription = displayTitle,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AccountCircle,
                                            contentDescription = null,
                                            tint = VioletGlow,
                                            modifier = Modifier.size(38.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (handle.isNotBlank()) {
                                    Text(
                                        text = "@$handle",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VioletGlow
                                    )
                                }
                                if (creator?.verifiedBadge == true) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    VerifiedPublisherBadge(verified = true, label = "Verified Publisher")
                                }
                            }
                        }

                        val creatorBio = creator?.developerBio
                        if (!creatorBio.isNullOrBlank()) {
                            Text(
                                text = creatorBio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = "${apps.size} published APK${if (apps.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = VioletGlow
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Uploaded APKs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (apps.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Explore,
                        title = "No Approved APKs Yet",
                        subtitle = "Approved Android applications uploaded by this creator will appear here."
                    )
                }
            } else {
                items(apps, key = { it.id }) { app ->
                    AppListingCard(app = app, onClick = { onAppClick(app.id) })
                }
            }
        }
    }
}
