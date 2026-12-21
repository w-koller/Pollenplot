package io.github.wkoller.pollenplot.seed

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.wkoller.pollenplot.PollenplotApp
import io.github.wkoller.pollenplot.ai.SecondOpinionWorker

/**
 * Looks at the photos of an "Add from photos" session with the models while the user is away in Claude or Gemini, one
 * at a time in the order they were numbered, and keeps each as a photo shared with an assistant. Its finds wait for the
 * assistant's answer rather than in the Review queue. A round added while it runs is looked at in the same run.
 */
class SeedPhotosWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as PollenplotApp).container
        if (container.seed.lookAtWaiting()) SecondOpinionWorker.enqueue(applicationContext)
        return Result.success()
    }

    companion object {
        const val NAME = "seed-photos"

        /** Looks at the session's photos waiting for the models, after any run already going. */
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<SeedPhotosWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
