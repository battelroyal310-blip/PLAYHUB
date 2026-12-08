package com.example.playhub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.SortOrder
import com.example.playhub.ui.components.AppListRowCard
import com.example.playhub.ui.components.CategoryAndSortRow
import com.example.playhub.ui.state.PlayHubUiState

@Composable
fun CatalogTabScreen(
    appType: AppType,
    uiState: PlayHubUiState,
    onSelectCategory: (String?) -> Unit,
    onSelectSort: (SortOrder) -> Unit,
    onAppClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = uiState.strings
    val filteredCategories = uiState.categories.filter { it.appType == appType }
    val selectedCategoryId = if (appType == AppType.GAME) {
        uiState.selectedGamesCategoryId
    } else {
        uiState.selectedAppsCategoryId
    }
    val sortOrder = if (appType == AppType.GAME) {
        uiState.gamesSortOrder
    } else {
        uiState.appsSortOrder
    }
    val apps = if (appType == AppType.GAME) {
        uiState.filteredGames
    } else {
        uiState.filteredApps
    }
    val title = if (appType == AppType.GAME) strings.navGames else strings.navApps

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (appType == AppType.GAME) "games_screen" else "apps_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                CategoryAndSortRow(
                    categories = filteredCategories,
                    selectedCategoryId = selectedCategoryId,
                    sortOrder = sortOrder,
                    language = uiState.language,
                    strings = strings,
                    onSelectCategory = onSelectCategory,
                    onSelectSort = onSelectSort
                )
            }
        }

        items(apps, key = { it.id }) { app ->
            AppListRowCard(
                app = app,
                strings = strings,
                onClick = { onAppClick(app.id) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
