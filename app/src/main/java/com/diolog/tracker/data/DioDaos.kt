package com.diolog.tracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FuelDao {
    @Query("SELECT * FROM fuel_entries ORDER BY timestampMillis DESC, odometerKm DESC")
    fun observeAllDesc(): Flow<List<FuelEntry>>

    @Query("SELECT * FROM fuel_entries ORDER BY timestampMillis ASC, odometerKm ASC")
    suspend fun getAllAsc(): List<FuelEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FuelEntry): Long

    @Update
    suspend fun update(entry: FuelEntry)

    @Delete
    suspend fun delete(entry: FuelEntry)
}

@Dao
interface ServiceDao {
    @Query("SELECT * FROM service_records ORDER BY timestampMillis DESC, odometerKm DESC")
    fun observeAllDesc(): Flow<List<ServiceRecord>>

    @Query("SELECT * FROM service_records ORDER BY timestampMillis DESC, odometerKm DESC LIMIT 1")
    suspend fun getLatest(): ServiceRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ServiceRecord): Long

    @Delete
    suspend fun delete(record: ServiceRecord)
}

@Dao
interface PucDao {
    @Query("SELECT * FROM puc_records ORDER BY expiryMillis DESC, timestampMillis DESC")
    fun observeAllDesc(): Flow<List<PucRecord>>

    @Query("SELECT * FROM puc_records ORDER BY expiryMillis DESC, timestampMillis DESC LIMIT 1")
    suspend fun getLatest(): PucRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: PucRecord): Long

    @Delete
    suspend fun delete(record: PucRecord)
}

@Dao
interface BikeDocumentDao {
    @Query("SELECT * FROM bike_documents ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<BikeDocument>>

    @Query("SELECT * FROM bike_documents")
    suspend fun getAll(): List<BikeDocument>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: BikeDocument): Long

    @Update
    suspend fun update(doc: BikeDocument)

    @Delete
    suspend fun delete(doc: BikeDocument)
}

@Dao
interface CareTaskDao {
    @Query("SELECT * FROM care_tasks ORDER BY timestampMillis DESC")
    fun observeAllDesc(): Flow<List<CareTaskRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: CareTaskRecord): Long

    @Delete
    suspend fun delete(task: CareTaskRecord)
}
