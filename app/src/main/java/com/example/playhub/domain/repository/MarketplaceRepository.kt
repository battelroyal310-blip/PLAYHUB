package com.example.playhub.domain.repository

import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.DownloadRecord
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.NotificationItem
import com.example.playhub.domain.model.ServiceStatus
import kotlinx.coroutines.flow.Flow

interface MarketplaceRepository {
    fun observePublishedApps(): Flow<List<MarketplaceApp>>
    fun observeCategories(): Flow<List<AppCategory>>
    fun observeDownloadHistory(): Flow<List<DownloadRecord>>
    fun observeNotifications(): Flow<List<NotificationItem>>
    fun observeServiceStatuses(): Flow<List<ServiceStatus>>
}
