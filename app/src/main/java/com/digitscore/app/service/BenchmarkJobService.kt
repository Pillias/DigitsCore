package com.digitscore.app.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.digitscore.app.data.benchmark.BenchmarkStore
import com.digitscore.app.data.benchmark.BenchmarkSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * '다른 사용자 평균' 참여자만 쓰는 작업. 네트워크가 있을 때 6시간마다 [BenchmarkSync.run]을 부릅니다.
 * 참여하지 않고 보낼 삭제 요청도 없으면 작업을 등록하지 않습니다.
 */
class BenchmarkJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = scope.launch {
            try {
                BenchmarkSync.run(applicationContext)
            } catch (error: Exception) {
                Log.w(TAG, "Benchmark sync failed", error)
            } finally {
                reconcile(applicationContext)
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.coroutineContext[Job]?.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BenchmarkJob"
        private const val PERIODIC_JOB_ID = 7320
        private const val ONE_SHOT_JOB_ID = 7321
        private const val PERIOD_MILLIS = 6 * 60 * 60 * 1_000L

        private fun needed(context: Context): Boolean =
            BenchmarkSync.isAvailable &&
                (BenchmarkStore.isEnabled(context) || BenchmarkStore.pendingDeleteIds(context).isNotEmpty())

        /** 참여 상태에 맞춰 주기 작업을 등록하거나 지웁니다. 이미 등록되어 있으면 그대로 둡니다. */
        fun reconcile(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (!needed(context)) {
                scheduler.cancel(PERIODIC_JOB_ID)
                return
            }
            if (scheduler.getPendingJob(PERIODIC_JOB_ID) != null) return
            val job = JobInfo.Builder(PERIODIC_JOB_ID, ComponentName(context, BenchmarkJobService::class.java))
                .setPeriodic(PERIOD_MILLIS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build()
            runCatching { scheduler.schedule(job) }.onFailure { Log.w(TAG, "Failed to schedule benchmark job", it) }
        }

        /** 참여를 켜거나 끈 직후 한 번: 네트워크가 연결되면 바로 돕니다(삭제 요청을 미루지 않기 위함). */
        fun runSoon(context: Context) {
            if (!needed(context)) return
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val job = JobInfo.Builder(ONE_SHOT_JOB_ID, ComponentName(context, BenchmarkJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build()
            runCatching { scheduler.schedule(job) }.onFailure { Log.w(TAG, "Failed to schedule benchmark run", it) }
            reconcile(context)
        }
    }
}
