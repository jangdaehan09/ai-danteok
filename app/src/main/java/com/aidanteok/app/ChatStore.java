package com.aidanteok.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 단톡방 메시지 목록. 앱을 껐다 켜도 남도록 저장해요. */
public class ChatStore {

    public static final String ME = "me";
    public static final String SYSTEM = "system";

    public static final String KIND_MSG = "msg";
    public static final String KIND_APPROVAL = "approval";

    public static final String STATE_PENDING = "pending";
    public static final String STATE_APPROVED = "approved";
    public static final String STATE_REJECTED = "rejected";

    public static class Msg {
        public long id;
        public String sender;   // ME, SYSTEM, 또는 멤버 id
        public String text;
        public String kind = KIND_MSG;
        public String tag;      // 맡을게 / 패스 / 대화 / 결과
        public String task;     // 승인 카드: 맡길 일
        public String state;    // 승인 카드 상태
    }

    private static ChatStore instance;
    private final SharedPreferences prefs;
    private final List<Msg> msgs = new ArrayList<>();
    private long nextId = 1;

    public static synchronized ChatStore get(Context c) {
        if (instance == null) instance = new ChatStore(c.getApplicationContext());
        return instance;
    }

    private ChatStore(Context c) {
        prefs = c.getSharedPreferences("chat", Context.MODE_PRIVATE);
        load();
    }

    public synchronized List<Msg> all() {
        return new ArrayList<>(msgs);
    }

    public synchronized Msg add(String sender, String text) {
        Msg m = new Msg();
        m.id = nextId++;
        m.sender = sender;
        m.text = text;
        msgs.add(m);
        trimAndSave();
        return m;
    }

    public synchronized Msg addApproval(String memberId, String text, String task) {
        Msg m = add(memberId, text);
        m.kind = KIND_APPROVAL;
        m.task = task;
        m.state = STATE_PENDING;
        save();
        return m;
    }

    public synchronized Msg find(long id) {
        for (Msg m : msgs) if (m.id == id) return m;
        return null;
    }

    public synchronized void update() { save(); }

    public synchronized void clear() {
        msgs.clear();
        save();
    }

    /** 최근 대화를 "이름: 내용" 줄로 만들어요. AI들에게 보낼 맥락이에요. */
    public synchronized String recentTranscript(int count, int maxCharsEach) {
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, msgs.size() - count);
        for (int i = start; i < msgs.size(); i++) {
            Msg m = msgs.get(i);
            if (SYSTEM.equals(m.sender)) continue;
            String t = m.text == null ? "" : m.text.replace('\n', ' ');
            if (t.length() > maxCharsEach) t = t.substring(0, maxCharsEach) + "…";
            sb.append(displayName(m.sender)).append(": ").append(t).append('\n');
        }
        return sb.toString().trim();
    }

    public static String displayName(String sender) {
        if (ME.equals(sender)) return "사람";
        if (SYSTEM.equals(sender)) return "알림";
        Member mem = Member.byId(sender);
        return mem == null ? sender : mem.name;
    }

    private void trimAndSave() {
        while (msgs.size() > 400) msgs.remove(0);
        save();
    }

    private void save() {
        try {
            JSONArray arr = new JSONArray();
            for (Msg m : msgs) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("sender", m.sender);
                o.put("text", m.text);
                o.put("kind", m.kind);
                if (m.tag != null) o.put("tag", m.tag);
                if (m.task != null) o.put("task", m.task);
                if (m.state != null) o.put("state", m.state);
                arr.put(o);
            }
            prefs.edit().putString("msgs", arr.toString()).putLong("nextId", nextId).apply();
        } catch (Exception ignored) {
        }
    }

    private void load() {
        try {
            nextId = prefs.getLong("nextId", 1);
            JSONArray arr = new JSONArray(prefs.getString("msgs", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Msg m = new Msg();
                m.id = o.getLong("id");
                m.sender = o.getString("sender");
                m.text = o.optString("text", "");
                m.kind = o.optString("kind", KIND_MSG);
                m.tag = o.has("tag") ? o.getString("tag") : null;
                m.task = o.has("task") ? o.getString("task") : null;
                m.state = o.has("state") ? o.getString("state") : null;
                msgs.add(m);
            }
        } catch (Exception ignored) {
        }
    }
}
