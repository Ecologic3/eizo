package app.eizo.tv.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WatchHistoryEntity::class,
        SearchHistoryEntity::class,
        FollowedChannelEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class EizoDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun followedChannelDao(): FollowedChannelDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `followed_channels` (
                        `channelId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `avatarUrl` TEXT,
                        `followedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`channelId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): EizoDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                EizoDatabase::class.java,
                "eizo.db",
            )
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
