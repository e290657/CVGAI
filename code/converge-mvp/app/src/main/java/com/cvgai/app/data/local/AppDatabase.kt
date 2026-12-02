package com.cvgai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SessionEntity::class,
        MessageEntity::class,
        ProviderConfigEntity::class,
        DebateTurnEntity::class,
        ReportEntity::class,
        CompareItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao
    abstract fun messageDao(): MessageDao
    abstract fun providerDao(): ProviderConfigDao
    abstract fun debateTurnDao(): DebateTurnDao
    abstract fun reportDao(): ReportDao
    abstract fun compareItemDao(): CompareItemDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "cvgai.db"
            ).build().also { instance = it }
        }

        /** 仅测试用：关连接并清单例，便于 deleteDatabase 生效。 */
        fun resetForTest() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
