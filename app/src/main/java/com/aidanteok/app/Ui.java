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
 * 디자인 원칙: 사람 쪽(내 말풍선, 버튼, 글자)은 잉크 한 색, AI 쪽만 각자의 색을 가져요.
 * 그래서 화면에서 색이 보이면 그건 항상 "어느 AI인지"를 뜻해요.
 */
final class Ui {
    static final int FOG = 0xFFECEFF3;      // 바탕
    static final int PAPER = 0xFFFFFFFF;    // 말풍선, 카드
    static final int INK = 0xFF18202C;      // 글자, 내 말풍선, 주 버튼
    static final int SLATE = 0xFF677285;    // 보조 글자
    static final int RULE = 0xFFD9DEE6;     // 구분선
    static final int FIELD = 0xFFF3F5F8;    // 입력칸
    static final int DANGER = 0xFFC83C3C;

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
        float big = dp(c, 18), small = dp(c, 5);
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

    /** 멤버 표시: 둥근 사각형 안에 멤버마다 다른 한 글자. ("클릭"과 "클로드 듀엣"이 둘 다 "클"이 되지 않게) */
    static TextView avatar(Context c, Member m, int sizeDp) {
        TextView a = text(c, m.mark, sizeDp * 0.42f, PAPER, W_BOLD);
        a.setGravity(Gravity.CENTER);
        a.setBackground(round(c, m.color, sizeDp * 0.32f));
        return a;
    }
}
