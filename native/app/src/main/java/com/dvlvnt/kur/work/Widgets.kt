package com.dvlvnt.kur.work

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.dvlvnt.kur.MainActivity
import com.dvlvnt.kur.R
import com.dvlvnt.kur.data.AppState
import com.dvlvnt.kur.data.JSON
import com.dvlvnt.kur.data.Quote
import com.dvlvnt.kur.data.Store
import com.dvlvnt.kur.data.code
import com.dvlvnt.kur.data.fmt
import com.dvlvnt.kur.data.remaining
import com.dvlvnt.kur.data.valueTl
import kotlinx.serialization.Serializable
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@Serializable
data class WRow(val id: String, val sym: String, val price: String, val chg: Double? = null)

@Serializable
data class WSnap(val at: String = "", val rows: List<WRow> = emptyList(), val mini: WRow? = null, val debt: String? = null, val debtSub: String = "")

/** Widget'lar uygulamanın en son gördüğü fiyatları gösterir */
object Widgets {
    private const val KEY = "w.snap"

    fun push(ctx: Context, s: AppState, q: Map<String, Quote>) {
        val store = Store.get(ctx)
        val old = runCatching { JSON.decodeFromString(WSnap.serializer(), store.getStr(KEY) ?: "") }.getOrNull()
        fun row(id: String): WRow? {
            val p = s.pairs.find { it.id == id } ?: return null
            val x = q[id] ?: return old?.rows?.find { it.id == id } ?: old?.mini?.takeIf { it.id == id }
            return WRow(id, "${code(p.b)}/${code(p.q)}", fmt(x.v), x.change)
        }
        val rows = s.pairs.take(6).mapNotNull { row(it.id) }
        val miniId = s.mini.takeIf { m -> s.pairs.any { it.id == m } } ?: s.pairs.firstOrNull()?.id
        val open = s.debts.filter { it.remaining() >= 0.005 }
        val vals = open.map { it.valueTl(q) }
        val debt = if (s.wHide && open.isNotEmpty()) "••• TL" else if (open.isEmpty()) (if (s.debts.isEmpty()) null else "Ödendi") else if (vals.all { it != null }) fmt(vals.sumOf { it!! }, 0) + " TL" else old?.debt
        val snap = WSnap(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), rows, miniId?.let { row(it) }, debt, if (open.isEmpty()) "" else "${open.size} açık borç")
        store.putStr(KEY, JSON.encodeToString(WSnap.serializer(), snap))
        val m = AppWidgetManager.getInstance(ctx)
        listOf(ListWidget::class.java, MiniWidget::class.java, DebtWidget::class.java).forEach { c ->
            val ids = m.getAppWidgetIds(ComponentName(ctx, c))
            if (ids.isNotEmpty()) ctx.sendBroadcast(Intent(ctx, c).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }

    fun snap(ctx: Context): WSnap = runCatching { JSON.decodeFromString(WSnap.serializer(), Store.get(ctx).getStr(KEY) ?: "") }.getOrDefault(WSnap())

    fun open(ctx: Context, extra: String = ""): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).putExtra("pair", extra).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, 9000 + extra.hashCode(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun chgTxt(c: Double?) = c?.let { (if (it >= 0) "+" else "−") + fmt(abs(it), 2) + "%" } ?: "-"
}

class ListWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        val sn = Widgets.snap(ctx)
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.w_list)
            v.setTextViewText(R.id.time, sn.at)
            v.removeAllViews(R.id.rows)
            if (sn.rows.isEmpty()) {
                val r = RemoteViews(ctx.packageName, R.layout.w_row)
                r.setTextViewText(R.id.sym, "Uygulamayı bir kez aç"); r.setTextViewText(R.id.price, ""); r.setTextViewText(R.id.chg, "")
                v.addView(R.id.rows, r)
            }
            sn.rows.forEach { w ->
                val r = RemoteViews(ctx.packageName, R.layout.w_row)
                r.setTextViewText(R.id.sym, w.sym); r.setTextViewText(R.id.price, w.price); r.setTextViewText(R.id.chg, Widgets.chgTxt(w.chg))
                r.setInt(R.id.chg, "setBackgroundResource", when { w.chg == null -> R.drawable.w_nc; w.chg >= 0 -> R.drawable.w_up; else -> R.drawable.w_dn })
                v.addView(R.id.rows, r)
            }
            v.setOnClickPendingIntent(R.id.root, Widgets.open(ctx))
            m.updateAppWidget(id, v)
        }
    }
}

class MiniWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        val w = Widgets.snap(ctx).mini
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.w_mini)
            v.setTextViewText(R.id.sym, w?.sym ?: "Kur")
            v.setTextViewText(R.id.price, w?.price ?: "-")
            v.setTextViewText(R.id.chg, Widgets.chgTxt(w?.chg))
            v.setTextColor(R.id.chg, if ((w?.chg ?: 0.0) >= 0) Color.parseColor("#089981") else Color.parseColor("#F23645"))
            v.setOnClickPendingIntent(R.id.root, Widgets.open(ctx, w?.id ?: ""))
            m.updateAppWidget(id, v)
        }
    }
}

class DebtWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        val sn = Widgets.snap(ctx)
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.w_debt)
            v.setTextViewText(R.id.total, sn.debt ?: "Borç yok")
            v.setTextViewText(R.id.sub, if (sn.debt == null) "Uygulamadan borç ekle" else "${sn.debtSub} · ${sn.at}")
            v.setOnClickPendingIntent(R.id.root, Widgets.open(ctx, "tab:debts"))
            m.updateAppWidget(id, v)
        }
    }
}
