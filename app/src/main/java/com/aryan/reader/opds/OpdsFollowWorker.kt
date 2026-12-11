/*
 * JustReadMe - modifications to Episteme Reader.
 * Copyright (C) 2026 Mulka
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.aryan.reader.opds

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import com.aryan.reader.SafeWorkManager
import timber.log.Timber
import java.util.concurrent.TimeUnit

/** Periodically looks for new chapters in followed catalog series. */
class OpdsFollowWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val found = OpdsFollowChecker(applicationContext).checkAll()
        Timber.i("Followed series checked, %d new chapters", found)
        Result.success()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Followed series check failed")
        Result.retry()
    }

    companion object {
        private const val PERIODIC_NAME = "opds_follow_periodic"
        private const val NOW_NAME = "opds_follow_now"
        private const val INTERVAL_HOURS = 6L

        private val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        /** Keeps the six-hourly check scheduled. Safe to call often: it is unique work. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<OpdsFollowWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .build()
            SafeWorkManager.enqueueUniquePeriodicWork(
                context, PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, request,
            )
        }

        /** One check right away, e.g. after following a series (sets what already exists). */
        fun checkNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<OpdsFollowWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            SafeWorkManager.enqueueUniqueWork(context, NOW_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
