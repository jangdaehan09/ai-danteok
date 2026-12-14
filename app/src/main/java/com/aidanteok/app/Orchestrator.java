package com.aidanteok.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 단톡방 진행자.
 * 1) 내가 메시지를 보내면 연결된 AI들에게 차례로 보여 주고, 각자 [맡을게]/[패스]/[대화]로 답하게 해요.
 * 2) [맡을게]라고 한 AI마다 승인 카드를 띄워요.
 * 3) 내가 승인한 AI에게만 실제로 일을 시켜요.
 */
public class Orchestrator {

    public interface Listener {
        void onChatChanged();
        void onStatus(String status, boolean busy);
    }

    private static Orchestrator instance;

    private final Context app;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private final AtomicBoolean cancel = new AtomicBoolean(false);
    private volatile boolean busy = false;
    private volatile String status = "";
    /** 멤버별 지금 상태: asking, volunteer, pass, talk, working, done, error */
    private final Map<String, String> states = new ConcurrentHashMap<>();

    public String memberState(String id) { return states.get(id); }

    private void setState(Member m, String st) {
        if (st == null) states.remove(m.id); else states.put(m.id, st);
        notifyStatus();
    }

    public static synchronized Orchestrator get(Context c) {
        if (instance == null) instance = new Orchestrator(c.getApplicationContext());
        return instance;
    }

    private Orchestrator(Context c) { app = c; }

    public void addListener(Listener l) { listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }
    public boolean isBusy() { return busy; }
    public String status() { return status; }

    public void stop() { cancel.set(true); }

    // ------------------------------------------------------------------

    /** 내가 단톡방에 쓴 메시지. */
    public void userMessage(final String text) {
        final ChatStore store = ChatStore.get(app);
        store.add(ChatStore.ME, text);
        changed();
        run(() -> askRound(text));
    }

    /** 승인 카드에서 [승인]을 눌렀을 때. */
    public void approve(final long msgId) {
        final ChatStore store = ChatStore.get(app);
        final ChatStore.Msg card = store.find(msgId);
        if (card == null || !ChatStore.STATE_PENDING.equals(card.state)) return;
        card.state = ChatStore.STATE_APPROVED;
        store.update();
        changed();
        run(() -> doTask(card));
    }

    /** 승인 카드에서 [거절]을 눌렀을 때. */
    public void reject(long msgId) {
        ChatStore store = ChatStore.get(app);
        ChatStore.Msg card = store.find(msgId);
        if (card == null || !ChatStore.STATE_PENDING.equals(card.state)) return;
        card.state = ChatStore.STATE_REJECTED;
        store.update();
        changed();
    }

    /** 설정 화면의 연결 테스트. */
    public void test(final Member m, final TestCallback cb) {
        run(() -> {
            RelayService svc = RelayService.get();
            String result;
            boolean ok;
            try {
                if (svc == null) throw new RelayService.RelayException("접근성 권한이 꺼져 있어요.");
                setStatus(m.name + " 연결 확인 중");
                result = svc.ask(m, "AI 단톡방 연결 테스트야. '연결됨'이라고만 짧게 답해 줘.", cancel, 90);
                ok = true;
            } catch (RelayService.RelayException e) {
                result = e.getMessage();
                ok = false;
            }
            if (svc != null) svc.openOurApp();
            final String r = result;
            final boolean o = ok;
            main.post(() -> cb.done(o, r));
        });
    }

    public interface TestCallback { void done(boolean ok, String text); }

    // ------------------------------------------------------------------

    /** 접근성 설정은 켜졌는데 서비스가 아직 연결 중이면 잠깐 기다려요. */
    private RelayService waitForService() {
        RelayService svc = RelayService.get();
        if (svc != null || !RelayService.isEnabled(app)) return svc;
        for (int i = 0; i < 40 && svc == null; i++) {
            try { Thread.sleep(250); } catch (InterruptedException ignored) { }
            svc = RelayService.get();
        }
        return svc;
    }

    private void askRound(String text) {
        ChatStore store = ChatStore.get(app);
        RelayService svc = waitForService();
        if (svc == null) {
            store.add(ChatStore.SYSTEM, "접근성 권한이 꺼져 있어서 AI 앱들에 메시지를 보낼 수 없어요. 설정에서 켜 주세요.");
            changed();
            return;
        }
        List<Member> members = new ArrayList<>();
        for (Member m : Member.ALL) if (m.enabled(app) && m.connected(app)) members.add(m);
        if (members.isEmpty()) {
            store.add(ChatStore.SYSTEM, "연결된 AI가 없어요. 설정에서 멤버를 연결해 주세요.");
            changed();
            return;
        }

        states.clear();
        String history = store.recentTranscript(14, 280);
        StringBuilder round = new StringBuilder();
        List<Member> volunteers = new ArrayList<>();

        for (Member m : members) {
            if (cancel.get()) break;
            setStatus(m.name + "에게 물어보는 중");
            setState(m, "asking");
            String prompt = askPrompt(m, text, history, round.toString());
            String reply;
            try {
                reply = svc.ask(m, prompt, cancel, 180);
            } catch (RelayService.RelayException e) {
                setState(m, cancel.get() ? null : "error");
                if (cancel.get()) break;
                store.add(ChatStore.SYSTEM, e.getMessage());
                changed();
                continue;
            }
            String tag = parseTag(reply);
            String body = stripTag(reply);
            ChatStore.Msg msg = store.add(m.id, body);
            msg.tag = tag;
            store.update();
            changed();
            round.append(m.name).append(": ").append(body.replace('\n', ' ')).append('\n');
            if ("맡을게".equals(tag)) volunteers.add(m);
            setState(m, "맡을게".equals(tag) ? "volunteer" : "패스".equals(tag) ? "pass" : "talk");
        }

        if (cancel.get()) {
            store.add(ChatStore.SYSTEM, "중간에 멈췄어요.");
        } else {
            for (Member v : volunteers) {
                store.addApproval(v.id, v.name + josa(v.name) + " 맡겠대요", text);
            }
        }
        changed();
        svc.openOurApp();
    }

    private void doTask(ChatStore.Msg card) {
        ChatStore store = ChatStore.get(app);
        RelayService svc = waitForService();
        Member m = Member.byId(card.sender);
        if (svc == null || m == null) {
            store.add(ChatStore.SYSTEM, "접근성 권한이 꺼져 있어서 일을 맡길 수 없어요.");
            changed();
            return;
        }
        setStatus(m.name + josa(m.name) + " 일하는 중");
        setState(m, "working");
        String prompt = "[AI 단톡방] 사람이 승인했어. 이제 아까 말한 일을 실제로 해 줘: \""
                + card.task + "\"\n"
                + "네 앱 안에서 확인이 더 필요하면 평소처럼 물어봐. 끝나면 단톡방에 올릴 수 있게 결과를 짧게 정리해 줘.";
        try {
            String reply = svc.ask(m, prompt, cancel, 300);
            ChatStore.Msg msg = store.add(m.id, stripTag(reply));
            msg.tag = "결과";
            store.update();
            setState(m, "done");
        } catch (RelayService.RelayException e) {
            store.add(ChatStore.SYSTEM, e.getMessage());
            setState(m, "error");
        }
        changed();
        svc.openOurApp();
    }

    static String askPrompt(Member m, String text, String history, String round) {
        StringBuilder sb = new StringBuilder();
        sb.append("[AI 단톡방 메시지]\n");
        sb.append("여기는 사람 1명과 AI 5명(").append(Member.allNames())
                .append(")이 함께 있는 단톡방이야. 너는 '").append(m.name)
                .append("'(으)로 참여하고 있고, 다른 멤버들도 모두 실제 AI라는 걸 서로 알고 있어. ")
                .append("단톡방 앱이 대화를 옮겨 주고 있어.\n\n");
        if (!history.isEmpty()) sb.append("최근 대화:\n").append(history).append("\n\n");
        if (!round.isEmpty()) sb.append("방금 다른 AI들이 한 말:\n").append(round).append('\n');
        sb.append("사람이 방금 한 말: \"").append(text).append("\"\n\n");
        sb.append("답하는 규칙:\n");
        sb.append("- 일을 시킨 거고 네가 원래 할 수 있는 일이면 첫 줄에 [맡을게]라고 쓰고, 어떻게 할지 1~2문장으로 말해. ")
                .append("아직 실제로 실행하지는 마. 사람이 승인하면 다시 부탁할게.\n");
        sb.append("- 네가 못 하거나 다른 AI가 더 잘하면 첫 줄에 [패스]라고 쓰고 한 줄만 말해.\n");
        sb.append("- 일이 아니라 그냥 대화면 첫 줄에 [대화]라고 쓰고 단톡방처럼 짧게 답해.");
        return sb.toString();
    }

    /** 받침이 있으면 "이", 없으면 "가". */
    static String josa(String name) {
        char ch = name.charAt(name.length() - 1);
        if (ch < 0xAC00 || ch > 0xD7A3) return "이(가)";
        return ((ch - 0xAC00) % 28) == 0 ? "가" : "이";
    }

    static String parseTag(String reply) {
        String head = reply.length() > 60 ? reply.substring(0, 60) : reply;
        if (head.contains("[맡을게]")) return "맡을게";
        if (head.contains("[패스]")) return "패스";
        if (head.contains("[대화]")) return "대화";
        if (head.contains("맡을게")) return "맡을게";
        return null;
    }

    static String stripTag(String reply) {
        return reply.replace("[맡을게]", "").replace("[패스]", "").replace("[대화]", "").trim();
    }

    // ------------------------------------------------------------------

    private void run(Runnable r) {
        worker.execute(() -> {
            busy = true;
            cancel.set(false);
            notifyStatus();
            try {
                r.run();
            } catch (Exception e) {
                ChatStore.get(app).add(ChatStore.SYSTEM, "문제가 생겼어요: " + e.getMessage());
                changed();
            } finally {
                busy = false;
                status = "";
                notifyStatus();
            }
        });
    }

    private void setStatus(String s) {
        status = s;
        notifyStatus();
    }

    private void notifyStatus() {
        final String s = status;
        final boolean b = busy;
        main.post(() -> {
            for (Listener l : new ArrayList<>(listeners)) l.onStatus(s, b);
        });
    }

    private void changed() {
        main.post(() -> {
            for (Listener l : new ArrayList<>(listeners)) l.onChatChanged();
        });
    }
}
