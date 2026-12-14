package com.aidanteok.app;

import android.app.Activity;
import android.app.AlertDialog;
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

/** 단톡방 화면. */
public class MainActivity extends Activity implements Orchestrator.Listener {

    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;
    private Button sendBtn;
    private LinearLayout statusBar;
    private TextView statusText;
    private TextView subtitle;
    private Orchestrator orch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.setStatusBarColor(Ui.BG);
        w.setNavigationBarColor(Ui.BG);
        orch = Orchestrator.get(this);
        setContentView(build());
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        // ---- 머리글 ----
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 12));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, "AI 단톡방", 20, Ui.TEXT, true);
        subtitle = Ui.text(this, "", 12, Ui.MUTED, false);
        titles.addView(title);
        titles.addView(subtitle);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Button clear = Ui.button(this, "비우기", Ui.SURFACE_2, Ui.MUTED);
        clear.setOnClickListener(v -> confirmClear());
        header.addView(clear);
        Button settings = Ui.button(this, "멤버 연결", Ui.SURFACE_2, Ui.TEXT);
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.leftMargin = Ui.dp(this, 8);
        header.addView(settings, sp);
        root.addView(header);

        View line = new View(this);
        line.setBackgroundColor(Ui.LINE);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // ---- 진행 상태 ----
        statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.HORIZONTAL);
        statusBar.setGravity(Gravity.CENTER_VERTICAL);
        statusBar.setBackgroundColor(Ui.ACCENT_DARK);
        statusBar.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        statusText = Ui.text(this, "", 13, Ui.ACCENT, true);
        statusBar.addView(statusText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button stop = Ui.button(this, "멈추기", Ui.SURFACE_2, Ui.DANGER);
        stop.setOnClickListener(v -> orch.stop());
        statusBar.addView(stop);
        statusBar.setVisibility(View.GONE);
        root.addView(statusBar);

        // ---- 메시지 목록 ----
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // ---- 입력줄 ----
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.BOTTOM);
        bar.setBackgroundColor(Ui.SURFACE);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 10));
        input = new EditText(this);
        input.setHint("단톡방에 메시지 보내기");
        input.setHintTextColor(Ui.MUTED);
        input.setTextColor(Ui.TEXT);
        input.setTextSize(15);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMaxLines(5);
        input.setBackground(Ui.round(this, Ui.SURFACE_2, 20));
        input.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        bar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        sendBtn = Ui.button(this, "보내기", Ui.ACCENT, 0xFF06231A);
        sendBtn.setOnClickListener(v -> send());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
        bp.leftMargin = Ui.dp(this, 8);
        bar.addView(sendBtn, bp);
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
        if (orch.isBusy()) {
            new AlertDialog.Builder(this)
                    .setMessage("AI들이 아직 답하는 중이에요. 끝나면 이어서 보낼게요.")
                    .setPositiveButton("좋아요", null).show();
        }
        input.setText("");
        orch.userMessage(t);
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("대화를 비울까요?")
                .setMessage("이 앱의 단톡방 기록만 지워져요. 각 AI 앱 안의 대화는 그대로 남아요.")
                .setPositiveButton("비우기", (d, i) -> {
                    ChatStore.get(this).clear();
                    render();
                })
                .setNegativeButton("취소", null).show();
    }

    // ---- Orchestrator.Listener ----

    @Override
    public void onChatChanged() { render(); }

    @Override
    public void onStatus(String status, boolean busy) {
        statusBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        statusText.setText(status == null || status.isEmpty() ? "준비 중…" : status);
    }

    // ---- 그리기 ----

    private void render() {
        int connected = 0;
        for (Member m : Member.ALL) if (m.connected(this) && m.enabled(this)) connected++;
        String access = RelayService.isEnabled(this) ? "" : " · 접근성 권한 꺼짐";
        subtitle.setText("AI " + Member.ALL.length + "명 · 연결 " + connected + "명" + access);

        list.removeAllViews();
        List<ChatStore.Msg> msgs = ChatStore.get(this).all();
        if (msgs.isEmpty()) {
            TextView empty = Ui.text(this,
                    "피클, 뮤즈, 클릭, 클로드 듀엣, 지피티 닷이 있는 단톡방이에요.\n\n"
                            + "먼저 오른쪽 위 '멤버 연결'에서 각 AI 앱을 연결하세요.\n"
                            + "그다음 일을 시키면, 할 수 있는 AI가 \"맡을게\"라고 하고 내가 승인하면 그때 해요.",
                    14, Ui.MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 20), Ui.dp(this, 60), Ui.dp(this, 20), 0);
            list.addView(empty);
            return;
        }
        for (ChatStore.Msg m : msgs) list.addView(row(m));
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private View row(ChatStore.Msg msg) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);

        if (ChatStore.SYSTEM.equals(msg.sender)) {
            TextView t = Ui.text(this, msg.text, 12, Ui.MUTED, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(this, 24), Ui.dp(this, 2), Ui.dp(this, 24), Ui.dp(this, 2));
            t.setLayoutParams(lp);
            return t;
        }

        if (ChatStore.ME.equals(msg.sender)) {
            FrameLayout f = new FrameLayout(this);
            TextView b = Ui.text(this, msg.text, 15, 0xFF06231A, false);
            b.setBackground(Ui.round(this, Ui.ACCENT, 18));
            b.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            b.setMaxWidth(Ui.dp(this, 290));
            b.setTextIsSelectable(true);
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END);
            f.addView(b, fp);
            f.setLayoutParams(lp);
            return f;
        }

        Member mem = Member.byId(msg.sender);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setLayoutParams(lp);
        if (mem != null) {
            TextView av = Ui.avatar(this, mem, 34);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34));
            ap.rightMargin = Ui.dp(this, 8);
            r.addView(av, ap);
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = Ui.text(this, mem == null ? msg.sender : mem.name, 12,
                mem == null ? Ui.MUTED : mem.color, true);
        nameRow.addView(name);
        if (msg.tag != null && !ChatStore.KIND_APPROVAL.equals(msg.kind)) {
            TextView chip = Ui.text(this, msg.tag, 11, tagColor(msg.tag), true);
            chip.setBackground(Ui.outline(this, Ui.BG, tagColor(msg.tag), 8));
            chip.setPadding(Ui.dp(this, 6), Ui.dp(this, 1), Ui.dp(this, 6), Ui.dp(this, 1));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.leftMargin = Ui.dp(this, 6);
            nameRow.addView(chip, cp);
        }
        col.addView(nameRow);

        if (ChatStore.KIND_APPROVAL.equals(msg.kind)) {
            col.addView(approvalCard(msg, mem));
        } else {
            TextView b = Ui.text(this, msg.text, 15, Ui.TEXT, false);
            b.setBackground(Ui.round(this, Ui.SURFACE, 18));
            b.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            b.setMaxWidth(Ui.dp(this, 290));
            b.setTextIsSelectable(true);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bl.topMargin = Ui.dp(this, 4);
            col.addView(b, bl);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return r;
    }

    private View approvalCard(ChatStore.Msg msg, Member mem) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int edge = mem == null ? Ui.ACCENT : mem.color;
        card.setBackground(Ui.outline(this, Ui.SURFACE, edge, 16));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));

        card.addView(Ui.text(this, "승인 요청", 12, edge, true));
        TextView body = Ui.text(this, msg.text, 15, Ui.TEXT, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(this, 4);
        card.addView(body, tp);
        TextView task = Ui.text(this, "맡길 일: " + msg.task, 13, Ui.MUTED, false);
        card.addView(task, tp);

        if (ChatStore.STATE_PENDING.equals(msg.state)) {
            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            Button ok = Ui.button(this, "승인", Ui.ACCENT, 0xFF06231A);
            ok.setOnClickListener(v -> orch.approve(msg.id));
            Button no = Ui.button(this, "거절", Ui.SURFACE_2, Ui.TEXT);
            no.setOnClickListener(v -> orch.reject(msg.id));
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1);
            p2.leftMargin = Ui.dp(this, 8);
            btns.addView(ok, p1);
            btns.addView(no, p2);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.topMargin = Ui.dp(this, 10);
            card.addView(btns, bp);
        } else {
            boolean approved = ChatStore.STATE_APPROVED.equals(msg.state);
            TextView st = Ui.text(this, approved ? "✓ 승인함" : "거절함", 13,
                    approved ? Ui.ACCENT : Ui.MUTED, true);
            card.addView(st, tp);
        }

        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.topMargin = Ui.dp(this, 4);
        cl.rightMargin = Ui.dp(this, 24);
        card.setLayoutParams(cl);
        return card;
    }

    private static int tagColor(String tag) {
        switch (tag) {
            case "맡을게": return Ui.ACCENT;
            case "결과": return 0xFF64B5F6;
            case "패스": return Ui.MUTED;
            default: return 0xFFB0BEC5;
        }
    }
}
