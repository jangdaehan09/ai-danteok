package com.aidanteok.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** 멤버 연결 화면. 1) 접근성 권한 켜기 2) AI 앱 하나씩 연결하기 — 실제 순서라서 번호를 붙였어요. */
public class SettingsActivity extends Activity {

    private LinearLayout body;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.loadFonts(this);
        getWindow().setStatusBarColor(Ui.FOG);
        getWindow().setNavigationBarColor(Ui.FOG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.FOG);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 40));
        sv.addView(body);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.text(this, "멤버 연결", 24, Ui.INK, Ui.W_BOLD),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button back = Ui.quiet(this, "닫기", Ui.INK);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        body.addView(top);

        // ---- 1. 접근성 권한 ----
        boolean on = RelayService.isEnabled(this);
        body.addView(spaced(stepTitle("1", "접근성 권한 켜기", on), 20));
        if (!on) {
            LinearLayout acc = card();
            acc.addView(Ui.text(this,
                    "다른 AI 앱의 입력창에 글을 넣고 답을 읽으려면 이 권한이 필요해요.",
                    15, Ui.INK, Ui.W_REGULAR));
            acc.addView(spaced(Ui.text(this,
                    "설정 > 접근성 > 설치된 앱 > AI 단톡방 연결을 켜세요. 회색으로 막혀 있으면 "
                            + "'앱 정보'에서 오른쪽 위 ⋮ > 제한된 설정 허용을 누른 뒤 다시 켜면 돼요.",
                    14, Ui.SLATE, Ui.W_REGULAR), 8));
            LinearLayout btns = new LinearLayout(this);
            Button open = Ui.primary(this, "접근성 설정 열기");
            open.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
            Button info = Ui.secondary(this, "앱 정보");
            info.setOnClickListener(v -> {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.fromParts("package", getPackageName(), null));
                startActivity(i);
            });
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
            p2.leftMargin = Ui.dp(this, 8);
            btns.addView(open, p1);
            btns.addView(info, p2);
            acc.addView(spaced(btns, 14));
            body.addView(spaced(acc, 12));
        }

        // ---- 2. AI 앱 연결 ----
        int connected = 0;
        for (Member m : Member.ALL) if (m.connected(this)) connected++;
        body.addView(spaced(stepTitle("2", "AI 앱 연결하기 (" + connected + "/" + Member.ALL.length + ")",
                connected == Member.ALL.length), 28));
        body.addView(spaced(Ui.text(this,
                "연결하기를 누른 뒤 그 AI 앱에서 대화 화면을 열고 아무 말이나 한 번 보내면 돼요. "
                        + "그 뒤로는 그 앱을 같은 대화 화면에 그대로 두세요.",
                14, Ui.SLATE, Ui.W_REGULAR), 8));

        RelayService svc = RelayService.get();
        String learning = svc == null ? null : svc.learningMemberId();
        LinearLayout list = card();
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        for (int i = 0; i < Member.ALL.length; i++) {
            Member m = Member.ALL[i];
            if (i > 0) {
                View r = new View(this);
                r.setBackgroundColor(Ui.RULE);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
                rl.leftMargin = Ui.dp(this, 68);
                list.addView(r, rl);
            }
            list.addView(memberRow(m, on, m.id.equals(learning)));
        }
        body.addView(spaced(list, 12));

        body.addView(spaced(Ui.text(this,
                "AI 앱이 업데이트되어 화면이 바뀌면 다시 연결해야 할 수 있어요. AI들이 일하는 동안에는 폰 화면이 "
                        + "그 앱들 사이를 오가요. 결제나 메일 보내기 같은 일은 각 AI 앱이 자기 화면에서 한 번 더 확인을 받아요.",
                13, Ui.SLATE, Ui.W_REGULAR), 24));
    }

    private View stepTitle(String num, String title, boolean done) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView n = Ui.text(this, done ? "✓" : num, 13, done ? Ui.PAPER : Ui.INK, Ui.W_BOLD);
        n.setGravity(Gravity.CENTER);
        n.setBackground(done ? Ui.round(this, Ui.INK, 12) : Ui.outline(this, Ui.FOG, Ui.INK, 12));
        r.addView(n, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        TextView t = Ui.text(this, title, 17, Ui.INK, Ui.W_BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.leftMargin = Ui.dp(this, 12);
        r.addView(t, tp);
        return r;
    }

    private View memberRow(Member m, boolean accessOn, boolean learning) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        ap.rightMargin = Ui.dp(this, 12);
        top.addView(Ui.avatar(this, m, 40), ap);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this, m.name, 16, Ui.INK, Ui.W_SEMI));
        String st;
        int stColor = Ui.SLATE;
        if (learning) {
            st = m.name + " 앱에서 메시지를 한 번 보내 주세요";
            stColor = m.color;
        } else if (m.connected(this)) {
            st = appLabel(m.pkg(this)) + " 앱과 연결됨";
        } else {
            st = "아직 연결 안 됨";
        }
        TextView stv = Ui.text(this, st, 13, stColor, Ui.W_REGULAR);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dp(this, 4);
        col.addView(stv, sp);
        top.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        if (m.connected(this)) {
            Switch sw = new Switch(this);
            android.content.res.ColorStateList thumb = new android.content.res.ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Ui.INK, 0xFFD4D4D4});
            android.content.res.ColorStateList track = new android.content.res.ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0x66171717, 0x33171717});
            sw.setThumbTintList(thumb);
            sw.setTrackTintList(track);
            sw.setChecked(m.enabled(this));
            sw.setContentDescription(m.name + " 단톡방 참여");
            sw.setOnCheckedChangeListener((b, checked) -> m.setEnabled(this, checked));
            top.addView(sw);
        }
        row.addView(top);

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(Ui.dp(this, 52), 0, 0, 0);
        String connectLabel = learning ? "연결 취소" : (m.connected(this) ? "다시 연결" : "연결하기");
        // 주 버튼은 화면에 하나만: 아직 연결 안 된 첫 멤버에게만 줘요.
        Member next = null;
        for (Member x : Member.ALL) if (!x.connected(this)) { next = x; break; }
        Button connect = (!learning && next == m) ? Ui.primary(this, connectLabel) : Ui.secondary(this, connectLabel);
        connect.setEnabled(accessOn);
        if (!accessOn) connect.setAlpha(0.4f);
        connect.setOnClickListener(v -> onConnect(m, learning));
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
        btns.addView(connect, p1);
        if (m.connected(this) && !learning) {
            Button test = Ui.quiet(this, "테스트", Ui.INK);
            test.setEnabled(accessOn);
            test.setOnClickListener(v -> onTest(m));
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
            p2.leftMargin = Ui.dp(this, 8);
            btns.addView(test, p2);
        }
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.topMargin = Ui.dp(this, 12);
        row.addView(btns, bl);
        return row;
    }

    private void onConnect(Member m, boolean learning) {
        RelayService svc = RelayService.get();
        if (svc == null) return;
        if (learning) {
            svc.cancelLearning();
            render();
            return;
        }
        svc.startLearning(m.id);
        new AlertDialog.Builder(this)
                .setTitle(m.name + " 연결하기")
                .setMessage("홈으로 나가서 " + m.name + " 앱을 열고, 단톡방에 쓸 대화 화면에서 \"연결 테스트\"라고 보내 주세요.\n\n"
                        + "'연결됐어요' 알림이 뜨면 이 앱으로 돌아오면 돼요.")
                .setPositiveButton("홈으로 가기", (d, i) -> {
                    Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
                    home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(home);
                })
                .setNegativeButton("취소", (d, i) -> {
                    svc.cancelLearning();
                    render();
                })
                .show();
        render();
    }

    private void onTest(Member m) {
        Orchestrator.get(this).test(m, (ok, text) -> new AlertDialog.Builder(this)
                .setTitle(ok ? m.name + " 연결이 잘 돼요" : m.name + " 연결을 확인해 주세요")
                .setMessage(ok ? "받은 답\n\n" + text : text)
                .setPositiveButton("확인", null).show());
    }

    private String appLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return pm.getApplicationLabel(ai).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.outline(this, Ui.PAPER, Ui.RULE, 16));
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        return c;
    }

    private View spaced(View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, topDp);
        v.setLayoutParams(lp);
        return v;
    }
}
