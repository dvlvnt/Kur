package com.dvlvnt.kur;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

// Ana ekran widget'ı: tabeladaki kurlar. Büyüdükçe daha çok kur ve daha büyük yazı gösterir.
// Veriyi uygulama ve arka plan çalıştırıcısı "com.dvlvnt.kur.check" deposuna yazar.
public class KurWidget extends AppWidgetProvider {
    static final String REFRESH = "com.dvlvnt.kur.WIDGET_REFRESH";
    static final int[] ROW = { R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5, R.id.row6 };
    static final int[] NAME = { R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5, R.id.n6 };
    static final int[] VAL = { R.id.v1, R.id.v2, R.id.v3, R.id.v4, R.id.v5, R.id.v6 };
    static final int[] CHG = { R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6 };

    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(ctx, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle opts) {
        draw(ctx, m, id);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (REFRESH.equals(intent.getAction())) {
            AppWidgetManager m = AppWidgetManager.getInstance(ctx);
            int[] ids = m.getAppWidgetIds(new ComponentName(ctx, KurWidget.class));
            for (int id : ids) draw(ctx, m, id);
            for (int id : m.getAppWidgetIds(new ComponentName(ctx, KurMiniWidget.class))) KurMiniWidget.draw(ctx, m, id);
            for (int id : m.getAppWidgetIds(new ComponentName(ctx, KurDebtWidget.class))) KurDebtWidget.draw(ctx, m, id);
        }
    }

    static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    static void draw(Context ctx, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.kur_widget);

        // widget'ın gerçek boyu (dp): dikey ekranda genişlik en küçük, yükseklik en büyük değerdir
        Bundle o = m.getAppWidgetOptions(id);
        boolean land = ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int w = land ? o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250) : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        int h = land ? o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110) : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
        if (w <= 0) w = 250;
        if (h <= 0) h = 110;

        SharedPreferences p = ctx.getSharedPreferences("com.dvlvnt.kur.check", Context.MODE_PRIVATE);
        String s = p.getString("kur.widget", null);
        boolean ok = false;
        try {
            if (s != null) {
                JSONObject j = new JSONObject(s);
                JSONArray rows = j.getJSONArray("rows");
                float body = h - 36;                                   // başlık şeridi hariç
                int fit = (int) Math.max(1, Math.min(6, Math.floor(body / 40f)));
                int shown = Math.min(fit, rows.length());
                float rowH = body / Math.max(1, shown);
                float valSp = clamp(rowH * 0.42f, 16, 34);
                float nameSp = clamp(rowH * 0.30f, 13, 22);
                float chgSp = clamp(rowH * 0.24f, 11, 17);
                boolean narrow = w < 200;
                for (int i = 0; i < 6; i++) {
                    if (i < shown) {
                        JSONObject r = rows.getJSONObject(i);
                        v.setViewVisibility(ROW[i], View.VISIBLE);
                        v.setTextViewText(NAME[i], r.optString("n"));
                        v.setTextViewText(VAL[i], r.optString("v"));
                        v.setTextViewText(CHG[i], r.optString("c"));
                        v.setTextViewTextSize(VAL[i], TypedValue.COMPLEX_UNIT_SP, valSp);
                        v.setTextViewTextSize(NAME[i], TypedValue.COMPLEX_UNIT_SP, nameSp);
                        v.setTextViewTextSize(CHG[i], TypedValue.COMPLEX_UNIT_SP, chgSp);
                        v.setViewVisibility(CHG[i], narrow || r.optString("c").isEmpty() ? View.GONE : View.VISIBLE);
                        int d = r.optInt("d", 0);
                        v.setTextColor(CHG[i], d > 0 ? Color.parseColor("#34D399") : d < 0 ? Color.parseColor("#F87171") : Color.parseColor("#94A3B8"));
                    } else {
                        v.setViewVisibility(ROW[i], View.GONE);
                    }
                }
                v.setTextViewText(R.id.time, j.optString("at", ""));
                ok = shown > 0;
            }
        } catch (Exception e) {
            ok = false;
        }
        v.setViewVisibility(R.id.empty, ok ? View.GONE : View.VISIBLE);
        if (!ok) for (int r : ROW) v.setViewVisibility(r, View.GONE);

        Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (open != null) {
            PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.root, pi);
        }
        Intent r = new Intent(ctx, KurWidget.class).setAction(REFRESH);
        PendingIntent rp = PendingIntent.getBroadcast(ctx, 1, r, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.refresh, rp);
        m.updateAppWidget(id, v);
    }
}
