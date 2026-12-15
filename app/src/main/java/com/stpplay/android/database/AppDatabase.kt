package com.stpplay.android.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [ChannelEntity::class, ChannelFtsEntity::class, FavoriteEntity::class, PlaybackPositionEntity::class, EpgProgramEntity::class, ProfileEntity::class, ReminderEntity::class, SearchHistoryEntity::class], version = 13, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playbackPositionDao(): PlaybackPositionDao
    abstract fun epgDao(): EpgDao
    abstract fun profileDao(): ProfileDao
    abstract fun reminderDao(): ReminderDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        /**
         * Versões anteriores à baseline (12), cujo esquema não foi registrado.
         * Só elas podem ser recriadas do zero; qualquer outra mudança precisa de Migration.
         */
        private val LEGACY_VERSIONS = (1..11).toList().toIntArray()

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "iptv_database"
                )
                .addMigrations(*ALL_MIGRATIONS)
                .fallbackToDestructiveMigrationFrom(true, *LEGACY_VERSIONS)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
