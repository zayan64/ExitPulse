package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.ExitPulseRepository
import com.example.widget.ExitPulseWidgetProvider
import java.util.concurrent.TimeUnit

class ExitPulseSyncWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val repository = ExitPulseRepository.getInstance(applicationContext)
    val outcome = repository.fetchLiveExitPulse(recordInHistory = true)
    ExitPulseWidgetProvider.syncWidgetsFromApp(applicationContext)

    return if (outcome.isSuccess) {
      Result.success()
    } else if (runAttemptCount < 3) {
      Result.retry()
    } else {
      Result.failure()
    }
  }
}

object ExitPulseWorkScheduler {
  private const val UNIQUE_PERIODIC_SYNC = "exitpulse_periodic_ip_sync"
  private const val UNIQUE_FALLBACK_SYNC = "exitpulse_fallback_ip_sync"

  private fun connectedConstraints(): Constraints =
    Constraints.Builder()
      // Works across Wi-Fi, Cellular, Ethernet, and active VPN tunnels without VPN drop alerts.
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

  fun schedulePeriodicSync(context: Context, intervalMinutes: Int) {
    val workManager = WorkManager.getInstance(context.applicationContext)
    if (intervalMinutes <= 0) {
      workManager.cancelUniqueWork(UNIQUE_PERIODIC_SYNC)
      return
    }
    val clampedMinutes = intervalMinutes.coerceAtLeast(15).toLong()
    val request = PeriodicWorkRequestBuilder<ExitPulseSyncWorker>(clampedMinutes, TimeUnit.MINUTES)
      .setConstraints(connectedConstraints())
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
      .build()

    workManager.enqueueUniquePeriodicWork(
      UNIQUE_PERIODIC_SYNC,
      ExistingPeriodicWorkPolicy.UPDATE,
      request,
    )
  }

  fun enqueueImmediateFallbackSync(context: Context) {
    val workManager = WorkManager.getInstance(context.applicationContext)
    val request = OneTimeWorkRequestBuilder<ExitPulseSyncWorker>()
      .setConstraints(connectedConstraints())
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
      .build()

    workManager.enqueueUniqueWork(
      UNIQUE_FALLBACK_SYNC,
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }
}
