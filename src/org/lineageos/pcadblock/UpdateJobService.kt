package org.lineageos.pcadblock

import android.app.job.JobParameters
import android.app.job.JobService

/** The daily update. The work runs on the engine's thread; the job ends right away. */
class UpdateJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as AdBlockApp
        if (app.store.readConfig().isEnabled) app.engine.requestUpdate()
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
