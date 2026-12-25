package app.eizo.tv.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "followed_channels")
data class FollowedChannelEntity(
    @PrimaryKey val channelId: String,
    val channelName: String,
    val avatarUrl: String? = null,
    val followedAtMs: Long,
)

@Dao
interface FollowedChannelDao {
    @Query("SELECT * FROM followed_channels ORDER BY followedAtMs DESC")
    fun observeAll(): Flow<List<FollowedChannelEntity>>

    @Query("SELECT * FROM followed_channels ORDER BY followedAtMs DESC")
    suspend fun getAllOnce(): List<FollowedChannelEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_channels WHERE channelId = :channelId)")
    fun observeIsFollowed(channelId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_channels WHERE channelId = :channelId)")
    suspend fun isFollowed(channelId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(channel: FollowedChannelEntity)

    @Query("DELETE FROM followed_channels WHERE channelId = :channelId")
    suspend fun deleteById(channelId: String)

    @Query("DELETE FROM followed_channels")
    suspend fun clearAll()
}
