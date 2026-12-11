package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.IpLocationInfo
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "exit_logs")
data class ExitLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val ip: String,
  val ipVersion: String,
  val city: String,
  val region: String,
  val country: String,
  val countryCode: String,
  val latitude: Double,
  val longitude: Double,
  val asn: String,
  val isp: String,
  val organization: String,
  val timezone: String,
  val utcOffset: String,
  val isVpnDetected: Boolean,
  val transportType: String,
  val localInterfaceIp: String,
  val isMetered: Boolean,
  val latencyMs: Long,
  val providerName: String,
  val checkedAtMillis: Long,
) {
  fun toDomain(): IpLocationInfo =
    IpLocationInfo(
      ip = ip,
      ipVersion = ipVersion,
      city = city,
      region = region,
      country = country,
      countryCode = countryCode,
      latitude = latitude,
      longitude = longitude,
      asn = asn,
      isp = isp,
      organization = organization,
      timezone = timezone,
      utcOffset = utcOffset,
      isVpnDetected = isVpnDetected,
      transportType = transportType,
      localInterfaceIp = localInterfaceIp,
      isMetered = isMetered,
      latencyMs = latencyMs,
      providerName = providerName,
      checkedAtMillis = checkedAtMillis,
    )

  companion object {
    fun fromDomain(info: IpLocationInfo): ExitLogEntity =
      ExitLogEntity(
        ip = info.ip,
        ipVersion = info.ipVersion,
        city = info.city,
        region = info.region,
        country = info.country,
        countryCode = info.countryCode,
        latitude = info.latitude,
        longitude = info.longitude,
        asn = info.asn,
        isp = info.isp,
        organization = info.organization,
        timezone = info.timezone,
        utcOffset = info.utcOffset,
        isVpnDetected = info.isVpnDetected,
        transportType = info.transportType,
        localInterfaceIp = info.localInterfaceIp,
        isMetered = info.isMetered,
        latencyMs = info.latencyMs,
        providerName = info.providerName,
        checkedAtMillis = info.checkedAtMillis,
      )
  }
}

@Dao
interface ExitLogDao {
  @Query("SELECT * FROM exit_logs ORDER BY checkedAtMillis DESC LIMIT 100")
  fun observeAllLogs(): Flow<List<ExitLogEntity>>

  @Query("SELECT * FROM exit_logs ORDER BY checkedAtMillis DESC LIMIT 1")
  suspend fun getLatestLog(): ExitLogEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLog(entity: ExitLogEntity)

  @Query("DELETE FROM exit_logs WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM exit_logs WHERE checkedAtMillis = :checkedAtMillis")
  suspend fun deleteByTimestamp(checkedAtMillis: Long)

  @Query("DELETE FROM exit_logs")
  suspend fun clearAll()
}

@Database(entities = [ExitLogEntity::class], version = 35, exportSchema = false)
abstract class ExitPulseDatabase : RoomDatabase() {
  abstract fun exitLogDao(): ExitLogDao

  companion object {
    @Volatile private var instance: ExitPulseDatabase? = null

    fun getInstance(context: Context): ExitPulseDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          ExitPulseDatabase::class.java,
          "exit_pulse_db",
        )
          // Ensures clean upgrades from any legacy version (v1.0 through v3.4) without crashes.
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { instance = it }
      }
    }
  }
}
