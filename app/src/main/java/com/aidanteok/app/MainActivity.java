package com.aidanteok.app;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 단톡방 화면. 위에는 다섯 AI가 앉아 있고, 지금 누가 말하는지·누가 손을 들었는지 보여 줘요. */
public class MainActivity extends Activity implements Orchestrator.Listener {

    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;
    private TextView statusText;
    private Button stopBtn;
    private LinearLayout statusRow;
    private final Map<String, View> seatRing = new HashMap<>();
    private final Map<String, TextView> seatNote = new HashMap<>();
    private final Map<String, View> seatAvatar = new HashMap<>();
    private final Map<String, ObjectAnimator> pulses = new HashMap<>();
    private Orchestrator orch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.loadFonts(this);
        Window w = getWindow();
        w.setStatusBarColor(Ui.PAPER);
        w.setNavigationBarColor(Ui.PAPER);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        orch = Orchestrator.get(this);
        setContentView(build());
        handleTestIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleTestIntent(intent);
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.FOG);

        // ---- 머리글: 제목 + 설정 ----
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(Ui.PAPER);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 8), 0);
        TextView title = Ui.text(this, "AI 단톡방", 22, Ui.INK, Ui.W_BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button settings = Ui.quiet(this, "멤버 연결", Ui.INK);
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        titleRow.addView(settings);
        head.addView(titleRow);

        // ---- 자리 배치: 다섯 AI ----
        LinearLayout seats = new LinearLayout(this);
        seats.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 12));
        for (Member m : Member.ALL) {
            seats.addView(seat(m), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        head.addView(seats);

        // ---- 진행 상태 한 줄 ----
        statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 8), Ui.dp(this, 6));
        statusText = Ui.text(this, "", 13, Ui.SLATE, Ui.W_SEMI);
        statusRow.addView(statusText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        stopBtn = Ui.quiet(this, "멈추기", Ui.DANGER);
        stopBtn.setOnClickListener(v -> orch.stop());
        statusRow.addView(stopBtn);
        statusRow.setVisibility(View.GONE);
        head.addView(statusRow);

        View rule = new View(this);
        rule.setBackgroundColor(Ui.RULE);
        head.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        root.addView(head);

        // ---- 메시지 ----
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 16));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // ---- 입력줄 ----
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.BOTTOM);
        bar.setBackgroundColor(Ui.PAPER);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 12));
        input = new EditText(this);
        input.setHint("일을 맡기거나 말을 걸어 보세요");
        input.setHintTextColor(Ui.SLATE);
        input.setTextColor(Ui.INK);
        input.setTypeface(Ui.face(Ui.W_REGULAR));
        input.setTextSize(16);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMaxLines(5);
        input.setMinHeight(Ui.dp(this, 46));
        input.setBackground(Ui.round(this, Ui.FIELD, 23));
        input.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        bar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button send = Ui.primary(this, "보내기");
        send.setOnClickListener(v -> send());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 46));
        bp.leftMargin = Ui.dp(this, 8);
        send.setBackground(Ui.round(this, Ui.INK, 23));
        bar.addView(send, bp);
        View topRule = new View(this);
        topRule.setBackgroundColor(Ui.RULE);
        root.addView(topRule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        root.addView(bar);
        return root;
    }

    /** 한 AI의 자리: 아바타(상태 테두리) + 이름 + 상태 한 단어. */
    private View seat(Member m) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout frame = new FrameLayout(this);
        View ring = new View(this);
        GradientDrawable rd = Ui.round(this, 0x00000000, 18);
        rd.setStroke(Ui.dp(this, 2.5f), m.color);
        ring.setBackground(rd);
        ring.setVisibility(View.INVISIBLE);
        frame.addView(ring, new FrameLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 54)));
        TextView av = Ui.avatar(this, m, 44);
        FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44), Gravity.CENTER);
        frame.addView(av, ap);
        s.addView(frame, new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 54)));

        TextView name = Ui.text(this, m.name, 12, Ui.INK, Ui.W_SEMI);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = Ui.dp(this, 4);
        s.addView(name, np);

        TextView note = Ui.text(this, "", 11, Ui.SLATE, Ui.W_REGULAR);
        note.setGravity(Gravity.CENTER);
        note.setSingleLine(true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(this, 2);
        s.addView(note, tp);

        seatRing.put(m.id, ring);
        seatNote.put(m.id, note);
        seatAvatar.put(m.id, av);
        return s;
    }

    @Override
    protected void onResume() {
        super.onResume();
        orch.addListener(this);
        render();
        onStatus(orch.status(), orch.isBusy());
    }

    @Override
    protected void onPause() {
        orch.removeListener(this);
        super.onPause();
    }

    private void send() {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) return;
        input.setText("");
        orch.userMessage(t);
    }

    // ---- Orchestrator.Listener ----

    @Override
    public void onChatChanged() { render(); }

    @Override
    public void onStatus(String status, boolean busy) {
        statusRow.setVisibility(busy ? View.VISIBLE : View.GONE);
        statusText.setText(status == null || status.isEmpty() ? "준비하는 중" : status);
        renderSeats();
    }

    // ---- 그리기 ----

    private void renderSeats() {
        boolean access = RelayService.isEnabled(this);
        for (Member m : Member.ALL) {
            String st = orch.memberState(m.id);
            View ring = seatRing.get(m.id);
            TextView note = seatNote.get(m.id);
            View av = seatAvatar.get(m.id);
            boolean ready = access && m.connected(this) && m.enabled(this);
            av.setAlpha(ready ? 1f : 0.35f);

            String label;
            int color = Ui.SLATE;
            if (!m.connected(this)) label = "연결 전";
            else if (!m.enabled(this)) label = "쉬는 중";
            else if ("asking".equals(st)) { label = "읽는 중"; color = m.color; }
            else if ("volunteer".equals(st)) { label = "손 들었어요"; color = m.color; }
            else if ("working".equals(st)) { label = "일하는 중"; color = m.color; }
            else if ("done".equals(st)) label = "끝냈어요";
            else if ("pass".equals(st)) label = "패스";
            else if ("error".equals(st)) { label = "응답 없음"; color = Ui.DANGER; }
            else label = "";
            note.setText(label);
            note.setTextColor(color);

            boolean active = "asking".equals(st) || "working".equals(st);
            boolean raised = "volunteer".equals(st);
            ring.setVisibility(active || raised ? View.VISIBLE : View.INVISIBLE);
            ObjectAnimator p = pulses.get(m.id);
            if (active && p == null) {
                p = ObjectAnimator.ofFloat(ring, View.ALPHA, 1f, 0.25f);
                p.setDuration(700);
                p.setRepeatMode(ValueAnimator.REVERSE);
                p.setRepeatCount(ValueAnimator.INFINITE);
                if (ValueAnimator.areAnimatorsEnabled()) p.start();
                pulses.put(m.id, p);
            } else if (!active && p != null) {
                p.cancel();
                ring.setAlpha(1f);
                pulses.remove(m.id);
            }
        }
    }

    private void render() {
        renderSeats();
        list.removeAllViews();
        List<ChatStore.Msg> msgs = ChatStore.get(this).all();
        if (msgs.isEmpty()) {
            list.addView(emptyState());
            return;
        }
        for (ChatStore.Msg m : msgs) list.addView(row(m));
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private View emptyState() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 8), Ui.dp(this, 40), Ui.dp(this, 8), 0);
        int connected = 0;
        for (Member m : Member.ALL) if (m.connected(this)) connected++;
        boolean access = RelayService.isEnabled(this);

        if (!access || connected == 0) {
            box.addView(Ui.text(this, "먼저 다섯 AI 앱을 이 방에 연결해 주세요", 18, Ui.INK, Ui.W_BOLD));
            TextView d = Ui.text(this,
                    "앱마다 한 번씩 메시지를 보내면 연결돼요. 연결한 뒤에는 여기서 말하면 다섯 AI가 각자 앱에서 읽고 답해요.",
                    15, Ui.SLATE, Ui.W_REGULAR);
            box.addView(spaced(d, 8));
            Button go = Ui.primary(this, "AI 앱 연결하기");
            go.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 46));
            gp.topMargin = Ui.dp(this, 18);
            box.addView(go, gp);
        } else {
            box.addView(Ui.text(this, "무엇이든 말해 보세요", 18, Ui.INK, Ui.W_BOLD));
            TextView d = Ui.text(this,
                    "일을 맡기면 할 수 있는 AI가 손을 들어요. 내가 승인한 AI만 실제로 움직여요.",
                    15, Ui.SLATE, Ui.W_REGULAR);
            box.addView(spaced(d, 8));
        }
        return box;
    }

    private View row(ChatStore.Msg msg) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);

        if (ChatStore.SYSTEM.equals(msg.sender)) {
            TextView t = Ui.text(this, msg.text, 13, Ui.SLATE, Ui.W_REGULAR);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
            t.setLayoutParams(lp);
            return t;
        }

        if (ChatStore.ME.equals(msg.sender)) {
            FrameLayout f = new FrameLayout(this);
            TextView b = Ui.text(this, msg.text, 16, Ui.PAPER, Ui.W_REGULAR);
            b.setBackground(Ui.bubble(this, Ui.INK, 0, true));
            b.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
            b.setMaxWidth(Ui.dp(this, 280));
            b.setTextIsSelectable(true);
            f.addView(b, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END));
            f.setLayoutParams(lp);
            return f;
        }

        Member mem = Member.byId(msg.sender);
        int color = mem == null ? Ui.SLATE : mem.color;
        LinearLayout r = new LinearLayout(this);
        r.setLayoutParams(lp);
        if (mem != null) {
            TextView av = Ui.avatar(this, mem, 32);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32));
            ap.rightMargin = Ui.dp(this, 10);
            r.addView(av, ap);
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.addView(Ui.text(this, mem == null ? msg.sender : mem.name, 13, color, Ui.W_SEMI));
        String tagLabel = tagLabel(msg);
        if (tagLabel != null) {
            TextView chip = Ui.text(this, tagLabel, 12, Ui.SLATE, Ui.W_REGULAR);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.leftMargin = Ui.dp(this, 6);
            nameRow.addView(chip, cp);
        }
        col.addView(nameRow);

        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.topMargin = Ui.dp(this, 5);
        if (ChatStore.KIND_APPROVAL.equals(msg.kind)) {
            col.addView(approvalCard(msg, color), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            TextView b = Ui.text(this, msg.text, 16, Ui.INK, Ui.W_REGULAR);
            b.setBackground(Ui.bubble(this, Ui.PAPER, Ui.RULE, false));
            b.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
            b.setMaxWidth(Ui.dp(this, 280));
            b.setTextIsSelectable(true);
            col.addView(b, bl);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return r;
    }

    private static String tagLabel(ChatStore.Msg msg) {
        if (msg.tag == null || ChatStore.KIND_APPROVAL.equals(msg.kind)) return null;
        switch (msg.tag) {
            case "맡을게": return "손 들었어요";
            case "패스": return "패스";
            case "결과": return "결과 보고";
            default: return null;
        }
    }

    private View approvalCard(ChatStore.Msg msg, int color) {
        LinearLayout outer = new LinearLayout(this);
        outer.setBackground(Ui.outline(this, Ui.PAPER, Ui.RULE, 16));
        outer.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ol.topMargin = Ui.dp(this, 5);
        ol.rightMargin = Ui.dp(this, 12);
        outer.setLayoutParams(ol);

        View band = new View(this);
        band.setBackground(Ui.round(this, color, 2));
        LinearLayout.LayoutParams bandLp = new LinearLayout.LayoutParams(Ui.dp(this, 4), ViewGroup.LayoutParams.MATCH_PARENT);
        bandLp.setMargins(Ui.dp(this, 10), Ui.dp(this, 14), 0, Ui.dp(this, 14));
        outer.addView(band, bandLp);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        outer.addView(card, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        card.addView(Ui.text(this, msg.text, 17, Ui.INK, Ui.W_BOLD));
        TextView task = Ui.text(this, "“" + msg.task + "”", 15, Ui.SLATE, Ui.W_REGULAR);
        card.addView(spaced(task, 6));

        if (ChatStore.STATE_PENDING.equals(msg.state)) {
            LinearLayout btns = new LinearLayout(this);
            Button ok = Ui.primary(this, "승인");
            ok.setOnClickListener(v -> orch.approve(msg.id));
            Button no = Ui.secondary(this, "거절");
            no.setOnClickListener(v -> orch.reject(msg.id));
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
            p2.leftMargin = Ui.dp(this, 8);
            btns.addView(ok, p1);
            btns.addView(no, p2);
            card.addView(spaced(btns, 14));
        } else {
            boolean approved = ChatStore.STATE_APPROVED.equals(msg.state);
            TextView st = Ui.text(this, approved ? "승인했어요" : "거절했어요", 14,
                    approved ? Ui.INK : Ui.SLATE, Ui.W_SEMI);
            card.addView(spaced(st, 10));
        }
        return outer;
    }

    private View spaced(View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topDp);
        v.setLayoutParams(lp);
        return v;
    }

    // ---- 자동 테스트용 (CI 전용 빌드에서만 켜져요) ----

    private void handleTestIntent(Intent i) {
        if (!BuildConfig.TEST_HOOKS || i == null) return;
        if ("settings".equals(i.getStringExtra("open"))) {
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        if (i.getBooleanExtra("demo", false)) {
            TestHooks.seedDemo(this);
            render();
        }
        String pkg = i.getStringExtra("testpkg");
        String say = i.getStringExtra("say");
        if (pkg != null && say != null) {
            TestHooks.connectAllTo(this, pkg);
            orch.userMessage(say);
        }
        String approve = i.getStringExtra("approveFirst");
        if (approve != null) {
            for (ChatStore.Msg m : ChatStore.get(this).all()) {
                if (ChatStore.KIND_APPROVAL.equals(m.kind) && ChatStore.STATE_PENDING.equals(m.state)) {
                    orch.approve(m.id);
                    break;
                }
            }
        }
    }
}
