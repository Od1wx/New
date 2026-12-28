package com.hayat.subscribermanager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Subscriber::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun subscriberDao(): SubscriberDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE subscribers ADD COLUMN onlineKnown INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE subscribers ADD COLUMN lastSync TEXT")
                db.execSQL("ALTER TABLE subscribers ADD COLUMN syncError TEXT")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "subscriber_manager.db"
                ).addMigrations(MIGRATION_1_2).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
