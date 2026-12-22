package io.rudione.chatone.presentation.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.rudione.chatone.data.local.DatabaseStartup
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class LiveAlertWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params), KoinComponent {

    private val notifier: LiveAlertNotifier by inject()
    private val startup: DatabaseStartup by inject()

    override suspend fun doWork(): Result {
        val state = startup.state.first {
            it == DatabaseStartup.State.Ready || it == DatabaseStartup.State.Failed
        }
        return if (state == DatabaseStartup.State.Ready && notifier.checkNow()) Result.success() else Result.retry()
    }
}
