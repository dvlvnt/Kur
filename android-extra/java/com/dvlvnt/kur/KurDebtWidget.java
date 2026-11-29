package com.dvlvnt.kur;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONObject;

// Altın borcu widget'ı: kalan borcun bugünkü TL karşılığı. Veri "kur.widget" içindeki "debt" alanında.
public class KurDebtWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) { for (int id : ids) draw(ctx, m, id); }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle o) { draw(ctx, m, id); }

    static void draw(Context ctx, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.kur_debt);
        Bundle o = m.getAppWidgetOptions(id);
        int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 60);
        if (w <= 0) w = 180;
        if (h <= 0) h = 60;
        float valSp = Math.max(18, Math.min(40, Math.min(h * 0.4f, w * 0.13f)));
        v.setTextViewTextSize(R.id.val, TypedValue.COMPLEX_UNIT_SP, valSp);
        v.setViewVisibility(R.id.sub, h < 70 ? View.GONE : View.VISIBLE);
        SharedPreferences p = ctx.getSharedPreferences("com.dvlvnt.kur.check", Context.MODE_PRIVATE);
        try {
            JSONObject r = new JSONObject(p.getString("kur.widget", "{}")).getJSONObject("debt");
            v.setTextViewText(R.id.val, r.optString("v"));
            v.setTextViewText(R.id.sub, r.optString("s"));
            v.setTextViewText(R.id.chg, r.optString("c"));
            v.setTextColor(R.id.chg, KurMiniWidget.color(r.optInt("d", 0)));
            v.setViewVisibility(R.id.chg, w < 150 || r.optString("c").isEmpty() ? View.GONE : View.VISIBLE);
        } catch (Exception e) {
            v.setTextViewText(R.id.val, "Borç yok");
            v.setTextViewText(R.id.sub, "Uygulamadan altın borcu ekle");
            v.setViewVisibility(R.id.chg, View.GONE);
        }
        Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (open != null) v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(ctx, 3, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
    }
}
