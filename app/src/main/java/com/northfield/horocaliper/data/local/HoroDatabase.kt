package com.northfield.horocaliper.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "timepieces")
data class TimepieceEntity(
    @PrimaryKey val id: String,
    val brand: String,
    val model: String,
    val referenceNumber: String,
    val serialNumber: String,
    val estimatedYear: String,
    val caliber: String,
    val caseDiameterMm: Double,
    val lugToLugMm: Double,
    val lugWidthMm: Double,
    val thicknessMm: Double,
    val wristWidthMm: Double,
    val hallmarkNote: String,
    val beatRateVph: Int,
    val lastServiceEpochMs: Long?,
    val serviceIntervalMonths: Int,
    val aiProvenanceSummary: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val isInRotation: Boolean = true,
)

@Entity(
    tableName = "drift_logs",
    foreignKeys = [
        ForeignKey(
            entity = TimepieceEntity::class,
            parentColumns = ["id"],
            childColumns = ["timepieceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("timepieceId")],
)
data class DriftLogEntity(
    @PrimaryKey val id: String,
    val timepieceId: String,
    val driftSecondsPerDay: Double,
    val positionNote: String,
    val recordedAtEpochMs: Long,
)

@Entity(tableName = "caliper_measurements")
data class CaliperMeasurementEntity(
    @PrimaryKey val id: String,
    val label: String,
    val referenceObjectName: String,
    val caseDiameterMm: Double,
    val lugToLugMm: Double,
    val lugWidthMm: Double,
    val thicknessMm: Double,
    val wristWidthMm: Double,
    val fitVerdict: String,
    val createdAtEpochMs: Long,
)

data class TimepieceWithDrifts(
    @androidx.room.Embedded val timepiece: TimepieceEntity,
    @androidx.room.Relation(
        parentColumn = "id",
        entityColumn = "timepieceId",
    )
    val drifts: List<DriftLogEntity>,
)

@Dao
interface TimepieceDao {
    @Transaction
    @Query("SELECT * FROM timepieces ORDER BY updatedAtEpochMs DESC")
    fun observeAllWithDrifts(): Flow<List<TimepieceWithDrifts>>

    @Transaction
    @Query("SELECT * FROM timepieces ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllWithDriftsOnce(): List<TimepieceWithDrifts>

    @Query("SELECT * FROM timepieces WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TimepieceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimepiece(item: TimepieceEntity)

    @Update
    suspend fun updateTimepiece(item: TimepieceEntity)

    @Query("DELETE FROM timepieces WHERE id = :id")
    suspend fun deleteTimepieceById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDriftLog(log: DriftLogEntity)

    @Query("DELETE FROM drift_logs WHERE id = :id")
    suspend fun deleteDriftLogById(id: String)

    @Query("SELECT * FROM drift_logs ORDER BY recordedAtEpochMs DESC")
    suspend fun getAllDriftsOnce(): List<DriftLogEntity>

    @Query("SELECT COUNT(*) FROM timepieces")
    suspend fun countTimepieces(): Int
}

@Dao
interface CaliperMeasurementDao {
    @Query("SELECT * FROM caliper_measurements ORDER BY createdAtEpochMs DESC LIMIT 50")
    fun observeRecentMeasurements(): Flow<List<CaliperMeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(measurement: CaliperMeasurementEntity)

    @Query("DELETE FROM caliper_measurements WHERE id = :id")
    suspend fun deleteMeasurement(id: String)
}

@Database(
    entities = [
        TimepieceEntity::class,
        DriftLogEntity::class,
        CaliperMeasurementEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class HoroDatabase : RoomDatabase() {
    abstract fun timepieceDao(): TimepieceDao

    abstract fun caliperMeasurementDao(): CaliperMeasurementDao

    companion object {
        @Volatile
        private var instance: HoroDatabase? = null

        fun getInstance(context: Context): HoroDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HoroDatabase::class.java,
                    "horocaliper.db",
                ).build().also { instance = it }
            }
    }
}
