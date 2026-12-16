package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MgDao {

    // Cached Contents
    @Query("SELECT * FROM cached_contents WHERE sectionTag = :sectionTag ORDER BY cachedAt DESC")
    fun observeCachedBySection(sectionTag: String): Flow<List<CachedContentEntity>>

    @Query("SELECT * FROM cached_contents WHERE id = :id LIMIT 1")
    suspend fun getCachedContent(id: String): CachedContentEntity?

    @Query("SELECT * FROM cached_contents ORDER BY cachedAt DESC LIMIT :limit")
    suspend fun getRecentCachedContents(limit: Int): List<CachedContentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedContents(items: List<CachedContentEntity>)

    // Watch History / Continue Watching
    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE contentId = :contentId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestProgressForContent(contentId: String): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history WHERE `key` = :key LIMIT 1")
    suspend fun getProgressByKey(key: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchHistory(entity: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE `key` = :key")
    suspend fun deleteWatchHistoryItem(key: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()

    // My List
    @Query("SELECT * FROM my_list ORDER BY addedAt DESC")
    fun observeMyList(): Flow<List<MyListEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM my_list WHERE contentId = :contentId)")
    fun observeIsInMyList(contentId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToMyList(entity: MyListEntity)

    @Query("DELETE FROM my_list WHERE contentId = :contentId")
    suspend fun removeFromMyList(contentId: String)

    // Recent Searches
    @Query("SELECT * FROM recent_searches ORDER BY searchedAt DESC LIMIT 12")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentSearch(entity: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE `query` = :query")
    suspend fun deleteRecentSearch(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()

    // Notifications
    @Query("SELECT * FROM local_notifications ORDER BY createdAt DESC")
    fun observeNotifications(): Flow<List<LocalNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotifications(items: List<LocalNotificationEntity>)

    @Query("UPDATE local_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: String)

    @Query("UPDATE local_notifications SET isRead = 1")
    suspend fun markAllNotificationsRead()
}
