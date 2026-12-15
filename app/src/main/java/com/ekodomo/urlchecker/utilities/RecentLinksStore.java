package com.ekodomo.urlchecker.utilities;

import android.content.Context;

import com.ekodomo.urlchecker.utilities.generics.GenericPref.BoolPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.StringPref;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Persists recently checked links and starred bookmarks locally in SharedPreferences.
 */
public final class RecentLinksStore {

    private static final int MAX_ENTRIES = 100;

    public record Entry(String url, long timestamp, boolean starred) {
    }

    private RecentLinksStore() {
    }

    public static BoolPref ENABLED_PREF(Context cntx) {
        return new BoolPref("recent_links_enabled", true, cntx);
    }

    private static StringPref DATA_PREF(Context cntx) {
        return new StringPref("recent_links_json", "[]", cntx);
    }

    public static List<Entry> getAll(Context cntx) {
        List<Entry> list = new ArrayList<>();
        String raw = DATA_PREF(cntx).get();
        if (raw == null || raw.isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String url = obj.optString("url", "").trim();
                if (url.isEmpty()) continue;
                long ts = obj.optLong("ts", 0L);
                boolean starred = obj.optBoolean("starred", false);
                list.add(new Entry(url, ts, starred));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static void record(Context cntx, String url) {
        if (!ENABLED_PREF(cntx).get()) return;
        if (url == null) return;
        String clean = url.trim();
        if (clean.isEmpty()) return;

        List<Entry> list = getAll(cntx);
        boolean wasStarred = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).url().equals(clean)) {
                wasStarred = list.get(i).starred();
                list.remove(i);
            }
        }
        list.add(0, new Entry(clean, System.currentTimeMillis(), wasStarred));
        trimAndSave(cntx, list);
    }

    public static boolean isStarred(Context cntx, String url) {
        if (url == null || url.trim().isEmpty()) return false;
        String clean = url.trim();
        for (Entry e : getAll(cntx)) {
            if (e.url().equals(clean)) return e.starred();
        }
        return false;
    }

    /** Toggles starred state for url and returns the new starred value. */
    public static boolean toggleStar(Context cntx, String url) {
        if (url == null || url.trim().isEmpty()) return false;
        String clean = url.trim();
        List<Entry> list = getAll(cntx);
        boolean found = false;
        boolean newState = true;
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            if (e.url().equals(clean)) {
                newState = !e.starred();
                list.set(i, new Entry(e.url(), e.timestamp(), newState));
                found = true;
                break;
            }
        }
        if (!found) {
            list.add(0, new Entry(clean, System.currentTimeMillis(), true));
        }
        trimAndSave(cntx, list);
        return newState;
    }

    public static void remove(Context cntx, String url) {
        if (url == null) return;
        List<Entry> list = getAll(cntx);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).url().equals(url)) list.remove(i);
        }
        trimAndSave(cntx, list);
    }

    public static void clearUnstarred(Context cntx) {
        List<Entry> list = getAll(cntx);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (!list.get(i).starred()) list.remove(i);
        }
        trimAndSave(cntx, list);
    }

    public static void clearAll(Context cntx) {
        DATA_PREF(cntx).set("[]");
    }

    private static void trimAndSave(Context cntx, List<Entry> list) {
        // Trim oldest unstarred entries first so bookmarks are never lost
        for (int i = list.size() - 1; i >= 0 && list.size() > MAX_ENTRIES; i--) {
            if (!list.get(i).starred()) {
                list.remove(i);
            }
        }
        while (list.size() > MAX_ENTRIES * 2) {
            list.remove(list.size() - 1);
        }

        JSONArray arr = new JSONArray();
        try {
            for (Entry e : list) {
                JSONObject obj = new JSONObject();
                obj.put("url", e.url());
                obj.put("ts", e.timestamp());
                obj.put("starred", e.starred());
                arr.put(obj);
            }
        } catch (Exception ignored) {
        }
        DATA_PREF(cntx).set(arr.toString());
    }
}
