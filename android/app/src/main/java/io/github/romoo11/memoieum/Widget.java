package io.github.romoo11.memoieum;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** 홈 화면 위젯: 투명한 메모 틀과 할 일 목록. 줄을 누르면 완료, 몇 초 안에 다시 누르면 취소. */
public class Widget extends AppWidgetProvider {
    static final String TAP = "io.github.romoo11.memoieum.TAP", ID = "id";

    private static ComponentName me(Context c) { return new ComponentName(c, Widget.class); }
    static int[] ids(Context c) { return AppWidgetManager.getInstance(c).getAppWidgetIds(me(c)); }
    static boolean pin(Context c) { AppWidgetManager m = AppWidgetManager.getInstance(c); return m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(me(c), null, null); }
    static int ink(JSONObject s) { return s.optBoolean("light") ? 0xFF2B1A15 : 0xFFFFF3E6; }
    static int color(JSONObject s) { try { return Color.parseColor(s.optString("color", "#fff6ea")); } catch (Exception e) { return ink(s); } }

    static void refresh(Context c) {
        int[] ids = ids(c); if (ids.length == 0) return;
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        JSONObject s = Shared.state(c);
        int left = s.optJSONArray("todos") == null ? 0 : s.optJSONArray("todos").length();
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setInt(R.id.glass, "setColorFilter", s.optBoolean("light") ? 0xFFFFF7EE : 0xFF1C1311);
        v.setInt(R.id.glass, "setImageAlpha", Math.round(255 * (100 - s.optInt("clear", 45)) / 100f));
        v.setTextViewText(R.id.title, "할 일 " + left + "개"); v.setTextColor(R.id.title, ink(s)); v.setTextColor(R.id.empty, ink(s));
        v.setInt(R.id.plus, "setColorFilter", ink(s));
        int keep = PendingIntent.FLAG_UPDATE_CURRENT;
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent show = PendingIntent.getActivity(c, 0, open, keep | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.head, show); v.setOnClickPendingIntent(R.id.empty, show);
        v.setOnClickPendingIntent(R.id.plus, PendingIntent.getActivity(c, 1, new Intent(open).putExtra(MainActivity.ADD, true), keep | PendingIntent.FLAG_IMMUTABLE));
        // 내용마다 주소를 다르게 해, 갱신 신호를 놓쳐도 홈 화면이 목록을 반드시 새로 읽게 함
        v.setRemoteAdapter(R.id.list, new Intent(c, WidgetList.class).setData(Uri.parse("memo:" + Integer.toHexString(s.toString().hashCode())))); v.setEmptyView(R.id.list, R.id.empty);
        v.setPendingIntentTemplate(R.id.list, PendingIntent.getBroadcast(c, 2, new Intent(c, Widget.class).setAction(TAP), keep | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)));
        m.updateAppWidget(ids, v);
        m.notifyAppWidgetViewDataChanged(ids, R.id.list);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); WebJob.hourly(c); }
    @Override public void onDisabled(Context c) { WebJob.stop(c); }
    @Override public void onReceive(Context c, Intent i) {
        String id = TAP.equals(i.getAction()) ? i.getStringExtra(ID) : null;
        if (id == null) { super.onReceive(c, i); return; }
        Shared.toggle(c, id);
        AppWidgetManager.getInstance(c).notifyAppWidgetViewDataChanged(ids(c), R.id.list);
        WebJob.soon(c);
    }
}
