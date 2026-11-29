package com.dvlvnt.kur;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONObject;

// Küçük widget: tek kur. Veri "kur.widget" içindeki "mini" alanından okunur.
public class KurMiniWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) { for (int id : ids) draw(ctx, m, id); }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle o) { draw(ctx, m, id); }

    static int color(int d) { return d > 0 ? Color.parseColor("#34D399") : d < 0 ? Color.parseColor("#F87171") : Color.parseColor("#94A3B8"); }

    static void draw(Context ctx, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.kur_mini);
        Bundle o = m.getAppWidgetOptions(id);
        int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 50);
        if (w <= 0) w = 110;
        if (h <= 0) h = 50;
        boolean tiny = w < 100;
        float valSp = Math.max(16, Math.min(40, Math.min(h * 0.45f, w * (tiny ? 0.2f : 0.17f))));
        v.setTextViewTextSize(R.id.val, TypedValue.COMPLEX_UNIT_SP, valSp);
        SharedPreferences p = ctx.getSharedPreferences("com.dvlvnt.kur.check", Context.MODE_PRIVATE);
        try {
            JSONObject r = new JSONObject(p.getString("kur.widget", "{}")).getJSONObject("mini");
            v.setTextViewText(R.id.name, r.optString("n"));
            v.setTextViewText(R.id.val, r.optString("v"));
            v.setTextViewText(R.id.chg, r.optString("c"));
            v.setTextColor(R.id.chg, color(r.optInt("d", 0)));
            v.setViewVisibility(R.id.chg, tiny || r.optString("c").isEmpty() ? View.GONE : View.VISIBLE);
        } catch (Exception e) {
            v.setTextViewText(R.id.name, "Kur");
            v.setTextViewText(R.id.val, "Aç");
            v.setViewVisibility(R.id.chg, View.GONE);
        }
        v.setViewVisibility(R.id.mark, tiny ? View.GONE : View.VISIBLE);
        Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (open != null) v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(ctx, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
    }
}
