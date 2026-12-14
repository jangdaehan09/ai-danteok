package com.aidanteok.app;

import android.app.Activity;
import android.content.Intent;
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

import java.util.List;

/** 단톡방 화면. 위에는 다섯 AI가 앉아 있고, 지금 누가 말하는지·누가 손을 들었는지 보여 줘요. */
public class MainActivity extends Activity implements Orchestrator.Listener {

    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;
    private TextView statusText;
    private Button stopBtn;
    private LinearLayout statusRow;
    private TableView table;
    private Orchestrator orch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.loadFonts(this);
        Window w = getWindow();
        w.setStatusBarColor(Ui.FOG);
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

        // ---- 머리글: 제목 + 멤버 ----
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(Ui.FOG);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setMinimumHeight(Ui.dp(this, 56));
        titleRow.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 8), 0);
        TextView title = Ui.text(this, "AI 단톡방", 20, Ui.INK, Ui.W_BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button settings = Ui.quiet(this, "멤버", Ui.SLATE);
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        titleRow.addView(settings);
        head.addView(titleRow);

        // ---- 자리표: 이 화면의 한 가지 그림 ----
        table = new TableView(this);
        table.setOnSeatTap(m -> {
            if (!m.connected(this) || !RelayService.isEnabled(this)) {
                startActivity(new Intent(this, SettingsActivity.class));
            }
        });
        head.addView(table, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- 진행 상태 한 줄 (일할 때만) ----
        statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 8), Ui.dp(this, 4));
        statusText = Ui.text(this, "", 13, Ui.SLATE, Ui.W_REGULAR);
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
        input.setHint("메시지");
        input.setHintTextColor(Ui.SLATE);
        input.setTextColor(Ui.INK);
        input.setTypeface(Ui.face(Ui.W_REGULAR));
        input.setTextSize(16);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMaxLines(5);
        input.setMinHeight(Ui.dp(this, 48));
        input.setBackground(Ui.round(this, Ui.FIELD, 12));
        input.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        bar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button send = Ui.primary(this, "보내기");
        send.setOnClickListener(v -> send());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48));
        bp.leftMargin = Ui.dp(this, 8);
        Ui.pressable(send, Ui.INK, 0, 12);
        bar.addView(send, bp);
        View topRule = new View(this);
        topRule.setBackgroundColor(Ui.RULE);
        root.addView(topRule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        root.addView(bar);
        return root;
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
            boolean ready = access && m.connected(this) && m.enabled(this);
            table.setSeat(m, ready, orch.memberState(m.id));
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
        box.setPadding(Ui.dp(this, 4), Ui.dp(this, 24), Ui.dp(this, 4), 0);
        int connected = 0;
        for (Member m : Member.ALL) if (m.connected(this)) connected++;
        boolean access = RelayService.isEnabled(this);

        if (!access || connected == 0) {
            box.addView(Ui.text(this, "아직 빈자리예요", 18, Ui.INK, Ui.W_BOLD));
            TextView d = Ui.text(this,
                    "AI 앱마다 메시지를 한 번 보내면 그 자리에 앉아요. 그다음 여기서 말하면 각자 앱에서 읽고 답해요.",
                    15, Ui.SLATE, Ui.W_REGULAR);
            box.addView(spaced(d, 8));
            Button go = Ui.primary(this, "AI 앱 연결하기");
            go.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48));
            gp.topMargin = Ui.dp(this, 20);
            box.addView(go, gp);
        } else {
            box.addView(Ui.text(this, "모두 앉았어요", 18, Ui.INK, Ui.W_BOLD));
            TextView d = Ui.text(this,
                    "일을 맡기면 할 수 있는 AI가 손을 들어요. 승인한 AI만 실제로 움직여요.",
                    15, Ui.SLATE, Ui.W_REGULAR);
            box.addView(spaced(d, 8));
        }
        return box;
    }

    private View row(ChatStore.Msg msg) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 16);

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
            b.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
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
            ap.rightMargin = Ui.dp(this, 12);
            r.addView(av, ap);
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.addView(Ui.text(this, mem == null ? msg.sender : mem.name, 13, Ui.SLATE, Ui.W_SEMI));
        String tagLabel = tagLabel(msg);
        if (tagLabel != null) {
            TextView chip = Ui.text(this, tagLabel, 12, "맡을게".equals(msg.tag) ? color : Ui.MUTED, Ui.W_REGULAR);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.leftMargin = Ui.dp(this, 8);
            nameRow.addView(chip, cp);
        }
        col.addView(nameRow);

        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.topMargin = Ui.dp(this, 4);
        if (ChatStore.KIND_APPROVAL.equals(msg.kind)) {
            col.addView(approvalCard(msg, color), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            TextView b = Ui.text(this, msg.text, 16, Ui.INK, Ui.W_REGULAR);
            b.setBackground(Ui.bubble(this, Ui.PAPER, 0x1F171717, false));
            b.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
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
            case "결과": return "결과";
            default: return null;
        }
    }

    /** 승인 카드. 색은 이미 위의 이름과 아바타가 말해 주니까 카드 자체는 조용하게 둬요. */
    private View approvalCard(ChatStore.Msg msg, int color) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.outline(this, Ui.PAPER, 0x1F171717, 16));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ol.topMargin = Ui.dp(this, 4);
        ol.rightMargin = Ui.dp(this, 12);
        card.setLayoutParams(ol);

        card.addView(Ui.text(this, msg.text, 16, Ui.INK, Ui.W_BOLD));
        // 맡길 일: 사람이 한 말 그대로를 옅은 칸 안에 보여 줘요.
        TextView task = Ui.text(this, msg.task, 15, Ui.INK, Ui.W_REGULAR);
        task.setBackground(Ui.round(this, Ui.FIELD, 8));
        task.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        card.addView(spaced(task, 8));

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
            card.addView(spaced(btns, 16));
        } else {
            boolean approved = ChatStore.STATE_APPROVED.equals(msg.state);
            TextView st = Ui.text(this, approved ? "승인했어요" : "거절했어요", 14,
                    approved ? Ui.INK : Ui.MUTED, Ui.W_SEMI);
            card.addView(spaced(st, 12));
        }
        return card;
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
