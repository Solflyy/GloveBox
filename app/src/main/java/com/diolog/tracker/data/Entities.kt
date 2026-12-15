package com.diolog.tracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fuel_entries")
data class FuelEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val odometerKm: Double,
    val liters: Double,
    val priceInr: Double,
    val pricePerLiter: Double,
    val isFullTank: Boolean = true,
    val notes: String = "",
    val photoPath: String? = null,
    val extractionSource: String = SOURCE_MANUAL
) {
    companion object {
        const val SOURCE_MANUAL = "MANUAL"
        const val SOURCE_ML_KIT = "ML_KIT"
        const val SOURCE_GEMINI_AI = "GEMINI_AI"
    }
}

@Entity(tableName = "service_records")
data class ServiceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val odometerKm: Double,
    val costInr: Double = 0.0,
    val serviceType: String = "Periodic Service",
    val notes: String = ""
)

@Entity(tableName = "puc_records")
data class PucRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val validityDays: Int = 180,
    val expiryMillis: Long,
    val costInr: Double = 0.0,
    val notes: String = ""
)

@Entity(tableName = "bike_documents")
data class BikeDocument(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val docType: String,
    val title: String,
    val docNumber: String = "",
    val expiryDateMillis: Long? = null,
    val photoPath: String? = null,
    val backPhotoPath: String? = null,
    val pdfPath: String? = null,
    val extractedDetailsJson: String = "",
    val notes: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_RC = "RC"
        const val TYPE_INSURANCE = "INSURANCE"
        const val TYPE_PUC = "PUC"
        const val TYPE_LICENCE = "LICENCE"
        const val TYPE_BILL = "BILL"
        const val TYPE_OTHER = "OTHER"
    }
}

@Entity(tableName = "care_tasks")
data class CareTaskRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskKey: String,
    val title: String,
    val odometerKm: Double,
    val timestampMillis: Long,
    val notes: String = ""
)
