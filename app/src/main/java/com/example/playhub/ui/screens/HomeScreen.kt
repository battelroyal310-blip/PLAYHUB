package com.example.playhub.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.ui.components.AppListRowCard
import com.example.playhub.ui.components.BackendStatusStrip
import com.example.playhub.ui.components.CompactAppCarouselCard
import com.example.playhub.ui.components.EditorialBannerCard
import com.example.playhub.ui.components.SectionHeaderRow
import com.example.playhub.ui.state.PlayHubUiState

@Composable
fun HomeScreen(
    uiState: PlayHubUiState,
    onOpenSearch: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenApps: () -> Unit,
    onAppClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = uiState.strings

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenSearch,
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("home_search_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = strings.navSearch,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.searchHint,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                BackendStatusStrip(
                    message = if (uiState.isAuthenticated) {
                        strings.firestoreSyncActiveBanner
                    } else {
                        strings.backendNotConfiguredBanner
                    }
                )
            }
        }

        // Featured & Editor's Choice Hero Banners
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeaderRow(title = strings.sectionEditorsChoice)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        EditorialBannerCard(
                            drawableResId = R.drawable.img_banner_editors_choice_1796728007481,
                            tagLabel = strings.sectionEditorsChoice,
                            title = strings.bannerEditorsTitle,
                            subtitle = strings.bannerEditorsSubtitle,
                            onClick = {
                                uiState.editorsChoiceApps.firstOrNull()?.let { onAppClick(it.id) }
                            }
                        )
                    }
                    item {
                        EditorialBannerCard(
                            drawableResId = R.drawable.img_banner_indie_games_1796728007840,
                            tagLabel = strings.sectionFeatured,
                            title = strings.bannerGamesTitle,
                            subtitle = strings.bannerGamesSubtitle,
                            onClick = {
                                uiState.popularGames.firstOrNull()?.let { onAppClick(it.id) }
                            }
                        )
                    }
                }
            }
        }

        // For You
        item {
            HorizontalAppSection(
                title = strings.sectionForYou,
                apps = uiState.forYouApps,
                uiState = uiState,
                onAppClick = onAppClick
            )
        }

        // Recommended Apps
        item {
            HorizontalAppSection(
                title = strings.sectionRecommended,
                apps = uiState.recommendedApps,
                uiState = uiState,
                actionLabel = strings.navApps,
                onActionClick = onOpenApps,
                onAppClick = onAppClick
            )
        }

        // Popular Games
        item {
            HorizontalAppSection(
                title = strings.sectionPopularGames,
                apps = uiState.popularGames,
                uiState = uiState,
                actionLabel = strings.navGames,
                onActionClick = onOpenGames,
                onAppClick = onAppClick
            )
        }

        // Trending Apps
        item {
            HorizontalAppSection(
                title = strings.sectionTrending,
                apps = uiState.trendingApps,
                uiState = uiState,
                onAppClick = onAppClick
            )
        }

        // Top Charts
        item {
            SectionHeaderRow(title = strings.sectionTopCharts)
        }

        itemsIndexed(uiState.topChartApps.take(5), key = { _, app -> "chart_${app.id}" }) { index, app ->
            AppListRowCard(
                app = app,
                strings = strings,
                rank = index + 1,
                onClick = { onAppClick(app.id) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Recently Added
        item {
            HorizontalAppSection(
                title = strings.sectionRecentlyAdded,
                apps = uiState.recentlyAddedApps,
                uiState = uiState,
                onAppClick = onAppClick
            )
        }

        // Featured Apps
        item {
            HorizontalAppSection(
                title = strings.sectionFeatured,
                apps = uiState.featuredApps,
                uiState = uiState,
                onAppClick = onAppClick
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HorizontalAppSection(
    title: String,
    apps: List<MarketplaceApp>,
    uiState: PlayHubUiState,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onAppClick: (String) -> Unit
) {
    if (apps.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeaderRow(
            title = title,
            actionLabel = actionLabel,
            onActionClick = onActionClick
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(apps, key = { "${title}_${it.id}" }) { app ->
                CompactAppCarouselCard(
                    app = app,
                    strings = uiState.strings,
                    onClick = { onAppClick(app.id) }
                )
            }
        }
    }
}
