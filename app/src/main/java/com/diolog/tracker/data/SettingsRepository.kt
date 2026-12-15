package com.diolog.tracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diolog.tracker.domain.MileageFormula
import com.diolog.tracker.domain.RidingCondition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "diolog_settings")

data class AppSettings(
    val bikeName: String = "Honda Dio 110",
    val regNumber: String = "",
    val vehicleYear: Int = 2024,
    val engineCc: Int = 110,
    val tankCapacityL: Double = 5.3,
    val ridingCondition: RidingCondition = RidingCondition.MIXED,
    val expectedMileageKmPerL: Double = 48.0,
    val profileConfigured: Boolean = false,
    val serviceIntervalKm: Int = 4000,
    val serviceIntervalDays: Int = 120,
    val pucValidityDays: Int = 180,
    val serviceAlertBeforeKm: Int = 300,
    val serviceAlertBeforeDays: Int = 7,
    val pucAlertBeforeDays: Int = 15,
    val insuranceAlertBeforeDays: Int = 15,
    val fuelInactivityReminderDays: Int = 14,
    val notificationsEnabled: Boolean = true,
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-3.8-flash",
    val lastNotificationSignature: String = "",
    val vehicleImagePath: String = "",
    val vehicleImageModel: String = "",
    val useCustomVehicleImage: Boolean = false,
    val ownerName: String = "",
    val mileageFormula: MileageFormula = MileageFormula.LAST_FILL_UNUSED
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val BIKE_NAME = stringPreferencesKey("bike_name")
        val REG_NUMBER = stringPreferencesKey("reg_number")
        val VEHICLE_YEAR = intPreferencesKey("vehicle_year")
        val ENGINE_CC = intPreferencesKey("engine_cc")
        val TANK_CAPACITY_L = doublePreferencesKey("tank_capacity_l")
        val RIDING_CONDITION = stringPreferencesKey("riding_condition")
        val EXPECTED_MILEAGE = doublePreferencesKey("expected_mileage")
        val PROFILE_CONFIGURED = booleanPreferencesKey("profile_configured")
        val SERVICE_INTERVAL_KM = intPreferencesKey("service_interval_km")
        val SERVICE_INTERVAL_DAYS = intPreferencesKey("service_interval_days")
        val PUC_VALIDITY_DAYS = intPreferencesKey("puc_validity_days")
        val SERVICE_ALERT_BEFORE_KM = intPreferencesKey("service_alert_before_km")
        val SERVICE_ALERT_BEFORE_DAYS = intPreferencesKey("service_alert_before_days")
        val PUC_ALERT_BEFORE_DAYS = intPreferencesKey("puc_alert_before_days")
        val INSURANCE_ALERT_BEFORE_DAYS = intPreferencesKey("insurance_alert_before_days")
        val FUEL_INACTIVITY_DAYS = intPreferencesKey("fuel_inactivity_days")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val LAST_NOTIFICATION_SIG = stringPreferencesKey("last_notification_sig")
        val VEHICLE_IMAGE_PATH = stringPreferencesKey("vehicle_image_path")
        val VEHICLE_IMAGE_MODEL = stringPreferencesKey("vehicle_image_model")
        val USE_CUSTOM_VEHICLE_IMAGE = booleanPreferencesKey("use_custom_vehicle_image")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val MILEAGE_FORMULA = stringPreferencesKey("mileage_formula")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        fromPrefs(prefs)
    }

    suspend fun getCurrent(): AppSettings = settingsFlow.first()

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val updated = transform(fromPrefs(prefs))
            prefs[Keys.BIKE_NAME] = updated.bikeName.ifBlank { "Honda Dio 110" }
            prefs[Keys.REG_NUMBER] = updated.regNumber.trim().uppercase()
            prefs[Keys.VEHICLE_YEAR] = updated.vehicleYear.coerceIn(1990, 2035)
            prefs[Keys.ENGINE_CC] = updated.engineCc.coerceIn(50, 2000)
            prefs[Keys.TANK_CAPACITY_L] = updated.tankCapacityL.coerceIn(1.5, 40.0)
            prefs[Keys.RIDING_CONDITION] = updated.ridingCondition.name
            prefs[Keys.EXPECTED_MILEAGE] = updated.expectedMileageKmPerL.coerceIn(10.0, 100.0)
            prefs[Keys.PROFILE_CONFIGURED] = updated.profileConfigured
            prefs[Keys.SERVICE_INTERVAL_KM] = updated.serviceIntervalKm.coerceIn(500, 50000)
            prefs[Keys.SERVICE_INTERVAL_DAYS] = updated.serviceIntervalDays.coerceIn(15, 730)
            prefs[Keys.PUC_VALIDITY_DAYS] = updated.pucValidityDays.coerceIn(30, 730)
            prefs[Keys.SERVICE_ALERT_BEFORE_KM] = updated.serviceAlertBeforeKm.coerceIn(50, 5000)
            prefs[Keys.SERVICE_ALERT_BEFORE_DAYS] = updated.serviceAlertBeforeDays.coerceIn(1, 90)
            prefs[Keys.PUC_ALERT_BEFORE_DAYS] = updated.pucAlertBeforeDays.coerceIn(1, 90)
            prefs[Keys.INSURANCE_ALERT_BEFORE_DAYS] = updated.insuranceAlertBeforeDays.coerceIn(1, 90)
            prefs[Keys.FUEL_INACTIVITY_DAYS] = updated.fuelInactivityReminderDays.coerceIn(0, 90)
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
            prefs[Keys.GEMINI_API_KEY] = updated.geminiApiKey.trim()
            prefs[Keys.GEMINI_MODEL] = updated.geminiModel.ifBlank { "gemini-3.8-flash" }
            prefs[Keys.LAST_NOTIFICATION_SIG] = updated.lastNotificationSignature
            prefs[Keys.VEHICLE_IMAGE_PATH] = updated.vehicleImagePath
            prefs[Keys.VEHICLE_IMAGE_MODEL] = updated.vehicleImageModel
            prefs[Keys.USE_CUSTOM_VEHICLE_IMAGE] = updated.useCustomVehicleImage
            prefs[Keys.OWNER_NAME] = updated.ownerName.trim()
            prefs[Keys.MILEAGE_FORMULA] = updated.mileageFormula.name
        }
    }

    private fun fromPrefs(prefs: Preferences): AppSettings {
        val condName = prefs[Keys.RIDING_CONDITION]
        val condition = RidingCondition.entries.firstOrNull { it.name == condName } ?: RidingCondition.MIXED
        val formulaName = prefs[Keys.MILEAGE_FORMULA]
        val formula = MileageFormula.entries.firstOrNull { it.name == formulaName } ?: MileageFormula.LAST_FILL_UNUSED
        return AppSettings(
            bikeName = prefs[Keys.BIKE_NAME] ?: "Honda Dio 110",
            regNumber = prefs[Keys.REG_NUMBER] ?: "",
            vehicleYear = prefs[Keys.VEHICLE_YEAR] ?: 2024,
            engineCc = prefs[Keys.ENGINE_CC] ?: 110,
            tankCapacityL = prefs[Keys.TANK_CAPACITY_L] ?: 5.3,
            ridingCondition = condition,
            expectedMileageKmPerL = prefs[Keys.EXPECTED_MILEAGE] ?: 48.0,
            profileConfigured = prefs[Keys.PROFILE_CONFIGURED] ?: false,
            serviceIntervalKm = prefs[Keys.SERVICE_INTERVAL_KM] ?: 4000,
            serviceIntervalDays = prefs[Keys.SERVICE_INTERVAL_DAYS] ?: 120,
            pucValidityDays = prefs[Keys.PUC_VALIDITY_DAYS] ?: 180,
            serviceAlertBeforeKm = prefs[Keys.SERVICE_ALERT_BEFORE_KM] ?: 300,
            serviceAlertBeforeDays = prefs[Keys.SERVICE_ALERT_BEFORE_DAYS] ?: 7,
            pucAlertBeforeDays = prefs[Keys.PUC_ALERT_BEFORE_DAYS] ?: 15,
            insuranceAlertBeforeDays = prefs[Keys.INSURANCE_ALERT_BEFORE_DAYS] ?: 15,
            fuelInactivityReminderDays = prefs[Keys.FUEL_INACTIVITY_DAYS] ?: 14,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: "gemini-3.8-flash",
            lastNotificationSignature = prefs[Keys.LAST_NOTIFICATION_SIG] ?: "",
            vehicleImagePath = prefs[Keys.VEHICLE_IMAGE_PATH] ?: "",
            vehicleImageModel = prefs[Keys.VEHICLE_IMAGE_MODEL] ?: "",
            useCustomVehicleImage = prefs[Keys.USE_CUSTOM_VEHICLE_IMAGE] ?: false,
            ownerName = prefs[Keys.OWNER_NAME] ?: "",
            mileageFormula = formula
        )
    }
}
