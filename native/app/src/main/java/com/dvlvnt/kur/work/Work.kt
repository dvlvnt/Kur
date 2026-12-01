package com.dvlvnt.kur.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dvlvnt.kur.MainActivity
import com.dvlvnt.kur.R
import com.dvlvnt.kur.data.Fired
import com.dvlvnt.kur.data.Market
import com.dvlvnt.kur.data.Store
import com.dvlvnt.kur.data.alarmPairs
import com.dvlvnt.kur.data.checkAlarms
import java.util.concurrent.TimeUnit

object Notify {
    const val CH = "kur-alarm"
    private var nid = 4000

    fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH, "Kur alarmları", NotificationManager.IMPORTANCE_HIGH).apply { description = "Fiyat alarmları" })
        }
    }

    fun show(ctx: Context, f: Fired) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        channel(ctx)
        val open = Intent(ctx, MainActivity::class.java).putExtra("pair", f.pair).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, f.pair.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_stat_kur)
            .setContentTitle(f.title).setContentText(f.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(f.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi).setAutoCancel(true).build()
        runCatching { NotificationManagerCompat.from(ctx).notify(nid++, n) }
    }
}

/** ~15 dakikada bir arka planda alarm kontrolü */
class CheckWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val store = Store.get(applicationContext)
        val s = store.load()
        val pairs = alarmPairs(s)
        if (pairs.isEmpty()) return Result.success()
        val m = Market(store).apply { key = s.key }
        val q = runCatching { m.quotes(pairs).map }.getOrElse { return Result.retry() }
        // uygulama bu arada kaydetmiş olabilir: en güncel hali üzerinde çalış
        val (next, fired) = checkAlarms(store.load(), q)
        store.save(next)
        fired.forEach { Notify.show(applicationContext, it) }
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context, on: Boolean) {
            val wm = WorkManager.getInstance(ctx)
            if (!on) { wm.cancelUniqueWork("check"); return }
            val req = PeriodicWorkRequestBuilder<CheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork("check", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
