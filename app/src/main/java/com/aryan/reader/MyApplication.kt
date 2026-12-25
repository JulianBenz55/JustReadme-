/*
 * Episteme Reader - A native Android document reader.
 * Copyright (C) 2026 Episteme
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
 *
 * mail: epistemereader@gmail.com
 */
package com.aryan.reader

import android.app.Application
import android.util.Log
import android.webkit.WebView
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import com.aryan.reader.paginatedreader.SvgStringFetcher
import com.aryan.reader.shared.ui.SharedAndroidMobileEpubTtsFactory
import com.aryan.reader.shared.ui.installSharedAndroidMobileEpubTtsFactory
import com.aryan.reader.shared.ui.installSharedAndroidPdfOcrAdapter
import com.aryan.reader.shared.ui.registerSharedAndroidMobileApplicationContext
import com.aryan.reader.tts.SharedMobileEpubTtsAdapter
import com.aryan.reader.pdf.SharedMobilePdfOcrAdapter
import com.aryan.reader.data.AndroidBackupRestoreCoordinator
import timber.log.Timber // Add this

class MyApplication : Application(), ImageLoaderFactory, Configuration.Provider {
    // WorkManager auto-init is disabled in the manifest so initialization
    // happens on first use through SafeWorkManager. This only supplies the
    // configuration; it never touches JobScheduler itself.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.DEBUG else Log.INFO)
            .build()

    override fun onCreate() {
        // A backup that was unpacked before the restart is swapped in before anything opens a database.
        BackupManager.applyPendingRestore(this)
        super.onCreate()
        registerSharedAndroidMobileApplicationContext(this)
        // Lesestatistik sofort aus dem Speicher laden, nicht erst beim Öffnen eines Buchs.
        com.aryan.reader.stats.ReadingStatsStore.init(this)
        // Pro installs Play Integrity (debug: debug provider); OSS is a no-op.
        installAppCheck()
        installSharedAndroidMobileEpubTtsFactory(
            SharedAndroidMobileEpubTtsFactory(::SharedMobileEpubTtsAdapter)
        )
        installSharedAndroidPdfOcrAdapter(SharedMobilePdfOcrAdapter)
        AndroidBackupRestoreCoordinator.start(this)
        AutoBackup.install(this)
        // The coordinator uses application lifecycle callbacks only; it never
        // retains an Activity.  MainViewModel supplies the signed-in Pro and
        // sync-enabled eligibility once Firebase entitlement is known.
        CloudFolderHeadListenerCoordinator.install(this)
        // Followed catalog series: keep the background check scheduled (unique work, cheap to repeat).
        if (com.aryan.reader.opds.OpdsFollowStore.get(this).follows.value.isNotEmpty()) {
            com.aryan.reader.opds.OpdsFollowWorker.schedule(this)
        }
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
            WebView.setWebContentsDebuggingEnabled(true)
        }
    }

    override fun newImageLoader(): ImageLoader {
        Timber.d("MyApplication: Creating custom ImageLoader with SvgStringFetcher.")
        return ImageLoader.Builder(this)
            .components {
                add(SvgStringFetcher.Factory())
                add(SvgDecoder.Factory())
            }
            .build()
    }
}
