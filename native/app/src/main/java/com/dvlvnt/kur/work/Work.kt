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
import com.dvlvnt.kur.data.neededPairs
import java.util.concurrent.TimeUnit

object Notify {
    const val CH = "kur-alarm"
    const val CH2 = "kur-ozet"
    const val CH3 = "kur-tam"
    private var nid = 4000

    fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH, "Kur alarmları", NotificationManager.IMPORTANCE_HIGH).apply { description = "Fiyat alarmları" })
            nm.createNotificationChannel(NotificationChannel(CH3, "Tam ekran alarmlar", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Çalar saat gibi çalan önemli alarmlar"
                setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM),
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                enableVibration(true); vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
                setBypassDnd(true)
            })
            nm.createNotificationChannel(NotificationChannel(CH2, "Özet ve hatırlatmalar", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Sabah özeti, haftalık rapor, zirve uyarısı, ödeme hatırlatması" })
        }
    }

    fun show(ctx: Context, f: Fired, id: Int? = null, quiet: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        channel(ctx)
        if (f.loud) { loud(ctx, f); return }
        val open = Intent(ctx, MainActivity::class.java).putExtra("pair", f.pair).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, f.pair.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(R.drawable.ic_stat_kur)
            .setContentTitle(f.title).setContentText(f.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(f.body))
            .setPriority(if (quiet) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setChannelId(if (quiet) CH2 else CH)
            .setContentIntent(pi).setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(ctx, if (quiet) CH2 else CH).setSmallIcon(R.drawable.ic_stat_kur).setContentTitle(f.title).setContentText("Ayrıntı için kilidi aç").build())
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id ?: ((System.currentTimeMillis() / 1000 % 100000).toInt() + nid++), n) }
    }
}

private fun loud(ctx: Context, f: Fired) {
    val i = Intent(ctx, AlarmActivity::class.java).putExtra("title", f.title).putExtra("body", f.body).putExtra("pair", f.pair)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    val full = PendingIntent.getActivity(ctx, 7000 + (f.pair.hashCode() and 0xFFF), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val n = NotificationCompat.Builder(ctx, Notify.CH3)
        .setSmallIcon(R.drawable.ic_stat_kur)
        .setContentTitle(f.title).setContentText(f.body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(f.body))
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setFullScreenIntent(full, true)
        .setContentIntent(full).setAutoCancel(true)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(NotificationCompat.Builder(ctx, Notify.CH3).setSmallIcon(R.drawable.ic_stat_kur).setContentTitle(f.title).setContentText("Ayrıntı için kilidi aç").build())
        .build()
    runCatching { NotificationManagerCompat.from(ctx).notify(AlarmActivity.NID, n) }
}

/** ~15 dakikada bir: alarmlar, özetler, zirve uyarısı, ödeme hatırlatması, widget */
class CheckWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = Store.get(ctx)
        val s = store.load()
        val keyed = Market(store).apply { key = s.key }
        val free = Market(store)
        val ap = alarmPairs(s)
        val q = HashMap<String, com.dvlvnt.kur.data.Quote>()
        runCatching { if (ap.isNotEmpty()) q += keyed.quotes(ap).map }
        val rest = s.neededPairs().filter { it.id !in q }
        runCatching { if (rest.isNotEmpty()) q += free.quotes(rest).map }
        if (q.isEmpty()) return Result.retry()
        // uygulama bu arada kaydetmiş olabilir: en güncel hali üzerinde çalış
        val (next, fired) = checkAlarms(store.load(), q)
        store.save(next)
        fired.forEach { Notify.show(ctx, it) }
        runCatching { Daily.run(ctx, store, next, q, free) }
        runCatching { Widgets.push(ctx, next, q) }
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
