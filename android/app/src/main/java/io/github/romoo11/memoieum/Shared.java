package io.github.romoo11.memoieum;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** 위젯과 메모판이 함께 쓰는 작은 저장소: 보여 줄 목록(state)과 위젯에서 완료를 누른 항목(pending). */
final class Shared {
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("widget", Context.MODE_PRIVATE); }

    static synchronized JSONObject state(Context c) {
        try { return new JSONObject(p(c).getString("state", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    /** 내용이 바뀌었을 때만 true */
    static synchronized boolean setState(Context c, String json) {
        if (json.equals(p(c).getString("state", ""))) return false;
        p(c).edit().putString("state", json).commit(); return true;
    }
    static synchronized List<String> pending(Context c) {
        List<String> out = new ArrayList<>();
        try { JSONArray a = new JSONArray(p(c).getString("pending", "[]")); for (int i = 0; i < a.length(); i++) out.add(a.getString(i)); } catch (Exception ignored) {}
        return out;
    }
    private static void put(Context c, List<String> ids) { p(c).edit().putString("pending", new JSONArray(ids).toString()).commit(); }
    static synchronized void toggle(Context c, String id) { List<String> l = pending(c); if (!l.remove(id)) l.add(id); put(c, l); }
    static synchronized void settled(Context c, String json) {
        List<String> l = pending(c);
        try { JSONArray a = new JSONArray(json); for (int i = 0; i < a.length(); i++) l.remove(a.getString(i)); } catch (Exception ignored) {}
        put(c, l);
    }
}
