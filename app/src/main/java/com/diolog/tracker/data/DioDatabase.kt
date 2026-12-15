package com.diolog.tracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FuelEntry::class,
        ServiceRecord::class,
        PucRecord::class,
        BikeDocument::class,
        CareTaskRecord::class
    ],
    version = 3,
    exportSchema = false
)
abstract class DioDatabase : RoomDatabase() {
    abstract fun fuelDao(): FuelDao
    abstract fun serviceDao(): ServiceDao
    abstract fun pucDao(): PucDao
    abstract fun documentDao(): BikeDocumentDao
    abstract fun careTaskDao(): CareTaskDao

    companion object {
        @Volatile
        private var INSTANCE: DioDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bike_documents` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `docType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `docNumber` TEXT NOT NULL,
                        `expiryDateMillis` INTEGER,
                        `photoPath` TEXT,
                        `notes` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `care_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `taskKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `odometerKm` REAL NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `bike_documents` ADD COLUMN `backPhotoPath` TEXT")
                db.execSQL("ALTER TABLE `bike_documents` ADD COLUMN `pdfPath` TEXT")
                db.execSQL("ALTER TABLE `bike_documents` ADD COLUMN `extractedDetailsJson` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): DioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DioDatabase::class.java,
                    "diolog.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
