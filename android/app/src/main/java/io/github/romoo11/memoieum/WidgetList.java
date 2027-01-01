package io.github.romoo11.memoieum;

import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;

public class WidgetList extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) { return new Rows(getApplicationContext()); }

    static final class Rows implements RemoteViewsFactory {
        final Context c; JSONObject s = new JSONObject(); JSONArray a = new JSONArray(); List<String> gone = List.of();
        Rows(Context c) { this.c = c; }
        @Override public void onCreate() {}
        @Override public void onDestroy() {}
        @Override public void onDataSetChanged() { s = Shared.state(c); a = s.optJSONArray("todos") == null ? new JSONArray() : s.optJSONArray("todos"); gone = Shared.pending(c); }
        @Override public int getCount() { return a.length(); }
        @Override public RemoteViews getViewAt(int n) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.row);
            JSONObject t = a.optJSONObject(n); if (t == null) return v;
            boolean done = gone.contains(t.optString("id"));
            int text = Widget.color(s), mint = s.optBoolean("light") ? 0xFF0F6F5B : 0xFF86E0CB;
            v.setTextViewText(R.id.text, t.optString("text")); v.setTextColor(R.id.text, done ? text & 0x99FFFFFF : text);
            v.setTextViewTextSize(R.id.text, TypedValue.COMPLEX_UNIT_DIP, Math.min(s.optInt("size", 18), 28));
            v.setInt(R.id.text, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | (done ? Paint.STRIKE_THRU_TEXT_FLAG : 0));
            v.setTextViewText(R.id.tag, t.optString("tag")); v.setTextColor(R.id.tag, mint); v.setViewVisibility(R.id.tag, t.optString("tag").isEmpty() ? View.GONE : View.VISIBLE);
            v.setImageViewResource(R.id.check, done ? R.drawable.boxed : R.drawable.box); v.setInt(R.id.check, "setColorFilter", done ? mint : Widget.ink(s));
            v.setOnClickFillInIntent(R.id.row, s.optBoolean("locked") ? new Intent() : new Intent().putExtra(Widget.ID, t.optString("id")));
            return v;
        }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int n) { return n; }
        @Override public boolean hasStableIds() { return false; }
    }
}
