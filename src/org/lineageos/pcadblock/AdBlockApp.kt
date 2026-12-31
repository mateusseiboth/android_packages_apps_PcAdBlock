package org.lineageos.pcadblock

import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemProperties
import java.io.File
import java.util.concurrent.TimeUnit

/** Persistent: owns the engine, schedules the daily update and watches the per-app rules file. */
class AdBlockApp : Application() {
    lateinit var store: AdBlockStore
    lateinit var engine: AdBlockEngine
    private var observer: FileObserver? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        // The engine runs once, in the system user: another user's process cannot write the system folder
        // and would schedule the update twice. Settings of every user reaches it through AdBlockProvider.
        if (!Process.myUserHandle().isSystem) return
        store = AdBlockStore(this)
        engine = AdBlockEngine(store)
        File(AdBlockStore.SHARED_DIR).mkdirs()
        scheduleDailyUpdate()
        watchRules()
        // Installs from before init did the bind have no switch property yet: one rebuild sets it, so the hosts
        // file is bound again after that update without waiting for the daily one.
        if (SystemProperties.get(AdBlockEngine.ENABLED_PROPERTY).isEmpty()) engine.requestRebuild()
    }

    private fun scheduleDailyUpdate() {
        val scheduler = getSystemService(JobScheduler::class.java)
        if (scheduler.getPendingJob(JOB_DAILY) != null) return
        val job = JobInfo.Builder(JOB_DAILY, ComponentName(this, UpdateJobService::class.java))
            .setPeriodic(TimeUnit.HOURS.toMillis(24))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        scheduler.schedule(job)
    }

    // The network manager writes app-rules.json (a temp file renamed over it, or written in place).
    private fun watchRules() {
        val mask = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO
        observer = object : FileObserver(File(AdBlockStore.SHARED_DIR), mask) {
            override fun onEvent(event: Int, path: String?) {
                if (path != RULES_FILE) return
                handler.removeCallbacks(rebuild)
                handler.postDelayed(rebuild, DEBOUNCE_MS)
            }
        }.also { it.startWatching() }
    }

    private val rebuild = Runnable { engine.requestRebuild() }

    companion object {
        const val JOB_DAILY = 1
        private const val RULES_FILE = "app-rules.json"
        private const val DEBOUNCE_MS = 2000L
    }
}
