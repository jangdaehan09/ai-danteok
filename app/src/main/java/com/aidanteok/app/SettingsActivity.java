package com.aidanteok.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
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

/** 멤버 연결 화면: 접근성 권한 켜기, 각 AI 앱 연결하기·테스트하기. */
public class SettingsActivity extends Activity {

    private LinearLayout body;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 32));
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
        top.addView(Ui.text(this, "멤버 연결", 22, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button back = Ui.button(this, "단톡방으로", Ui.SURFACE_2, Ui.TEXT);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        body.addView(top);

        // ---- 1단계: 접근성 권한 ----
        boolean on = RelayService.isEnabled(this);
        LinearLayout acc = card();
        acc.addView(Ui.text(this, "1단계 · 접근성 권한", 12, Ui.MUTED, true));
        acc.addView(spaced(Ui.text(this, on ? "켜져 있어요 ✓" : "아직 꺼져 있어요", 17,
                on ? Ui.ACCENT : Ui.DANGER, true), 4));
        if (!on) {
            acc.addView(spaced(Ui.text(this,
                    "이 권한이 있어야 AI 앱들을 대신 눌러서 메시지를 보내고 답을 읽을 수 있어요.\n\n"
                            + "설정 > 접근성 > 설치된 앱 > 'AI 단톡방 연결'을 켜 주세요.\n\n"
                            + "회색으로 막혀 있으면: 설정 > 애플리케이션 > AI 단톡방 > 오른쪽 위 ⋮ > "
                            + "'제한된 설정 허용'을 누른 뒤 다시 켜면 돼요.",
                    14, Ui.TEXT, false), 8));
            Button open = Ui.button(this, "접근성 설정 열기", Ui.ACCENT, 0xFF06231A);
            open.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
            acc.addView(spaced(open, 12));
            Button appInfo = Ui.button(this, "앱 정보 열기 (제한된 설정 허용)", Ui.SURFACE_2, Ui.TEXT);
            appInfo.setOnClickListener(v -> {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(android.net.Uri.fromParts("package", getPackageName(), null));
                startActivity(i);
            });
            acc.addView(spaced(appInfo, 8));
        }
        body.addView(acc);

        // ---- 2단계: 멤버 ----
        TextView h = Ui.text(this, "2단계 · AI 앱 연결", 12, Ui.MUTED, true);
        body.addView(spaced(h, 22));
        body.addView(spaced(Ui.text(this,
                "'연결하기'를 누르고, 그 AI 앱을 직접 열어 대화 화면에서 아무 말이나 한 번 보내면 연결돼요. "
                        + "그 뒤로는 앱을 그 대화 화면에 둔 채로 두세요.",
                13, Ui.MUTED, false), 6));

        RelayService svc = RelayService.get();
        String learning = svc == null ? null : svc.learningMemberId();
        for (Member m : Member.ALL) body.addView(memberCard(m, on, m.id.equals(learning)));

        TextView warn = Ui.text(this,
                "알아 두기: 이 앱은 각 AI 앱 화면을 대신 누르는 방식이라, AI 앱이 업데이트되어 화면이 바뀌면 "
                        + "다시 연결해야 할 수 있어요. 일하는 동안에는 폰 화면이 AI 앱들 사이를 오가요. "
                        + "결제나 메일 보내기 같은 일은 각 AI 앱이 자기 화면에서 한 번 더 확인을 받아요.",
                12, Ui.MUTED, false);
        body.addView(spaced(warn, 22));
    }

    private View memberCard(Member m, boolean accessOn, boolean learning) {
        LinearLayout c = card();
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38));
        ap.rightMargin = Ui.dp(this, 10);
        row.addView(Ui.avatar(this, m, 38), ap);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this, m.name, 16, Ui.TEXT, true));
        String st;
        int stColor;
        if (learning) {
            st = "연결 기다리는 중 · " + m.name + " 앱에서 메시지를 한 번 보내 주세요";
            stColor = 0xFFFFD54F;
        } else if (m.connected(this)) {
            st = "연결됨 · " + appLabel(m.pkg(this));
            stColor = Ui.ACCENT;
        } else {
            st = "아직 연결 안 됨";
            stColor = Ui.MUTED;
        }
        col.addView(Ui.text(this, st, 12, stColor, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Switch sw = new Switch(this);
        sw.setChecked(m.enabled(this));
        sw.setOnCheckedChangeListener((b, checked) -> m.setEnabled(this, checked));
        row.addView(sw);
        c.addView(row);

        LinearLayout btns = new LinearLayout(this);
        Button connect = Ui.button(this, learning ? "연결 취소" : (m.connected(this) ? "다시 연결" : "연결하기"),
                Ui.SURFACE_2, Ui.TEXT);
        connect.setEnabled(accessOn);
        connect.setOnClickListener(v -> {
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
                    .setMessage("1. 홈으로 나가서 " + m.name + " 앱을 여세요.\n"
                            + "2. 단톡방에 쓸 대화 화면으로 가세요.\n"
                            + "3. \"연결 테스트\"라고 쓰고 보내기를 누르세요.\n"
                            + "4. '연결 완료' 알림이 뜨면 이 앱으로 돌아오세요.")
                    .setPositiveButton("알겠어요", (d, i) -> {
                        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
                        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(home);
                    })
                    .show();
            render();
        });
        Button test = Ui.button(this, "테스트", Ui.SURFACE_2, Ui.TEXT);
        test.setEnabled(accessOn && m.connected(this));
        test.setOnClickListener(v -> {
            Orchestrator.get(this).test(m, (ok, text) -> new AlertDialog.Builder(this)
                    .setTitle(ok ? m.name + " 연결 잘 돼요" : m.name + " 연결에 문제가 있어요")
                    .setMessage(ok ? "받은 답:\n\n" + text : text)
                    .setPositiveButton("확인", null).show());
        });
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1);
        p2.leftMargin = Ui.dp(this, 8);
        btns.addView(connect, p1);
        btns.addView(test, p2);
        c.addView(spaced(btns, 12));
        return c;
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
        c.setBackground(Ui.round(this, Ui.SURFACE, 18));
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 12);
        c.setLayoutParams(lp);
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
