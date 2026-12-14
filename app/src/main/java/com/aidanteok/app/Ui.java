package com.aidanteok.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.text.LineBreakConfig;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/**
 * 방향 (Unslop 다섯 줄)
 * - 제품: 내 폰의 AI 앱 다섯 개를 한 방에 모아 말을 걸고, 손 든 AI에게만 일을 맡기는 단톡방.
 * - 성격: 차분함, 정확함, 살짝 장난기.
 * - 세계: 교실 조회 시간. 긴 책상, 의자 다섯, 손 들기. 연필 같은 회색.
 * - 순간: 위쪽 자리표 그림(Hairline식 선 그림)과 승인 카드. 색은 여기에만 들어가요.
 * - 서명: 손 든 표시. 자리표와 메시지 이름 옆에만 써요.
 *
 * 크롬은 graphite 회색 단계 하나와 잉크 한 색만 써요. 멤버 색은 "누구인지"를 말할 때만 나와요.
 */
final class Ui {
    static final int FOG = 0xFFFAFAFA;      // 바탕
    static final int PAPER = 0xFFFFFFFF;    // 말풍선, 카드
    static final int INK = 0xFF171717;      // 본문 글자, 내 말풍선, 주 버튼
    static final int SLATE = 0xFF525252;    // 보조 글자
    static final int MUTED = 0xFF737373;    // 흐린 글자, 선 그림
    static final int RULE = 0x14171717;     // 머리카락 선 (본문 색 8%)
    static final int FIELD = 0xFFF4F4F5;    // 입력칸, 올라온 면
    static final int DANGER = 0xFFDC2626;

    private static Typeface regular, semibold, bold;

    private Ui() { }

    static void loadFonts(Context c) {
        if (regular != null) return;
        try {
            regular = c.getResources().getFont(R.font.pretendard_regular);
            semibold = c.getResources().getFont(R.font.pretendard_semibold);
            bold = c.getResources().getFont(R.font.pretendard_bold);
        } catch (Exception e) {
            regular = Typeface.DEFAULT;
            semibold = Typeface.DEFAULT_BOLD;
            bold = Typeface.DEFAULT_BOLD;
        }
    }

    static final int W_REGULAR = 0, W_SEMI = 1, W_BOLD = 2;

    static Typeface face(int weight) {
        if (weight == W_BOLD) return bold;
        if (weight == W_SEMI) return semibold;
        return regular;
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static GradientDrawable outline(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable d = round(c, fill, radiusDp);
        d.setStroke(dp(c, 1), stroke);
        return d;
    }

    /** 말풍선: 말한 쪽 위 모서리만 작게 깎아요. */
    static GradientDrawable bubble(Context c, int fill, int stroke, boolean mine) {
        float big = dp(c, 16), small = dp(c, 4);
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (stroke != 0) d.setStroke(dp(c, 1), stroke);
        // 순서: 왼위, 오위, 오아래, 왼아래 (각각 x, y)
        d.setCornerRadii(mine
                ? new float[]{big, big, small, small, big, big, big, big}
                : new float[]{small, small, big, big, big, big, big, big});
        return d;
    }

    static TextView text(Context c, String s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face(weight));
        // 한글은 글자가 네모를 꽉 채워서 줄 간격을 조금 넉넉하게 둬요.
        t.setLineSpacing(0, sp >= 18 ? 1.25f : 1.4f);
        t.setIncludeFontPadding(false);
        // 단어 중간에서 줄이 바뀌지 않게 (CSS의 keep-all과 같아요).
        if (Build.VERSION.SDK_INT >= 33) {
            t.setLineBreakWordStyle(LineBreakConfig.LINE_BREAK_WORD_STYLE_PHRASE);
        }
        return t;
    }

    static void pressable(View v, int fill, int stroke, float radiusDp) {
        GradientDrawable base = stroke == 0 ? round(v.getContext(), fill, radiusDp)
                : outline(v.getContext(), fill, stroke, radiusDp);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), base, null));
    }

    /** 주 버튼: 잉크로 채움. */
    static Button primary(Context c, String s) {
        Button b = baseButton(c, s, PAPER);
        pressable(b, INK, 0, 10);
        return b;
    }

    /** 보조 버튼: 테두리만. */
    static Button secondary(Context c, String s) {
        Button b = baseButton(c, s, INK);
        pressable(b, PAPER, RULE, 10);
        return b;
    }

    /** 글자만 있는 버튼. */
    static Button quiet(Context c, String s, int color) {
        Button b = baseButton(c, s, color);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), null,
                round(c, 0xFF000000, 10)));
        b.setPadding(dp(c, 10), 0, dp(c, 10), 0);
        return b;
    }

    private static Button baseButton(Context c, String s, int textColor) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(face(W_SEMI));
        b.setLetterSpacing(0f);
        b.setMinHeight(dp(c, 44));
        b.setMinimumHeight(dp(c, 44));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setGravity(Gravity.CENTER);
        b.setStateListAnimator(null);
        b.setIncludeFontPadding(false);
        return b;
    }

    /** 멤버 표시: 조용한 회색 원 안에 멤버 색 글자 하나. 색은 "누구인지"만 말해요. */
    static TextView avatar(Context c, Member m, int sizeDp) {
        TextView a = text(c, m.mark, sizeDp * 0.44f, m.color, W_BOLD);
        a.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(FIELD);
        a.setBackground(d);
        a.setContentDescription(m.name);
        return a;
    }
}
