package com.aidanteok.app;

import android.content.Context;
import android.content.SharedPreferences;

/** 단톡방 멤버 한 명과, 그 멤버의 실제 앱을 어떻게 조작하는지에 대한 저장값. */
public class Member {
    public final String id;
    public final String name;
    public final int color;

    Member(String id, String name, int color) {
        this.id = id;
        this.name = name;
        this.color = color;
    }

    public static final Member[] ALL = {
            new Member("pickle", "피클", 0xFF8BC34A),
            new Member("muse", "뮤즈", 0xFF9575CD),
            new Member("clicky", "클릭", 0xFF4FC3F7),
            new Member("duet", "클로드 듀엣", 0xFFFF8A65),
            new Member("dot", "지피티 닷", 0xFF4DB6AC),
    };

    public static Member byId(String id) {
        for (Member m : ALL) if (m.id.equals(id)) return m;
        return null;
    }

    public static String allNames() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ALL.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(ALL[i].name);
        }
        return sb.toString();
    }

    // ---- 저장값 ----

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("members", Context.MODE_PRIVATE);
    }

    public String pkg(Context c) { return prefs(c).getString(id + ".pkg", null); }
    public String inputId(Context c) { return prefs(c).getString(id + ".inputId", null); }
    public String sendId(Context c) { return prefs(c).getString(id + ".sendId", null); }
    public String sendDesc(Context c) { return prefs(c).getString(id + ".sendDesc", null); }
    /** 보내기 버튼 위치(화면 비율 0~1). 버튼을 못 찾을 때 그 자리를 누르려고 저장해요. */
    public float sendX(Context c) { return prefs(c).getFloat(id + ".sendX", -1f); }
    public float sendY(Context c) { return prefs(c).getFloat(id + ".sendY", -1f); }

    public boolean enabled(Context c) { return prefs(c).getBoolean(id + ".on", true); }
    public void setEnabled(Context c, boolean on) { prefs(c).edit().putBoolean(id + ".on", on).apply(); }

    public boolean connected(Context c) { return pkg(c) != null; }

    public void saveConnection(Context c, String pkg, String inputId, String sendId,
                               String sendDesc, float sendX, float sendY) {
        prefs(c).edit()
                .putString(id + ".pkg", pkg)
                .putString(id + ".inputId", inputId)
                .putString(id + ".sendId", sendId)
                .putString(id + ".sendDesc", sendDesc)
                .putFloat(id + ".sendX", sendX)
                .putFloat(id + ".sendY", sendY)
                .apply();
    }

    public void clearConnection(Context c) {
        prefs(c).edit()
                .remove(id + ".pkg").remove(id + ".inputId").remove(id + ".sendId")
                .remove(id + ".sendDesc").remove(id + ".sendX").remove(id + ".sendY")
                .apply();
    }
}
