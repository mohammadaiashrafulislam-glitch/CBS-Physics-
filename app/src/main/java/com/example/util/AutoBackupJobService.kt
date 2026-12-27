package com.example.util

import android.app.job.JobParameters
import android.app.job.JobService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Background JobService that runs automatic CBS Physics backups to the user's
 * connected folder and/or Google Apps Script Drive endpoint even after the app closes.
 */
class AutoBackupJobService : JobService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val jobParams = params ?: return false
        val state = AutoBackupManager.loadState(applicationContext)
        if (!state.enabled || !state.hasAnyAutoTarget) {
            return false
        }

        activeJob = serviceScope.launch {
            var shouldReschedule = false
            try {
                val json = AutoBackupManager.buildBackupJsonFromDatabase(applicationContext)
                val result = AutoBackupManager.runAutoBackup(
                    context = applicationContext,
                    jsonContent = json,
                    force = false
                )
                if (!result.success && !result.skippedUnchanged) {
                    shouldReschedule = true
                }
            } catch (_: Throwable) {
                shouldReschedule = true
            } finally {
                jobFinished(jobParams, shouldReschedule)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = null
        return true
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
