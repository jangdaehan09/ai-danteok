package com.aidanteok.app;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.TextView;

/** 화면을 코드로 만들 때 쓰는 작은 도우미들. */
final class Ui {
    static final int BG = 0xFF101413;
    static final int SURFACE = 0xFF1A201E;
    static final int SURFACE_2 = 0xFF242C29;
    static final int LINE = 0xFF2E3833;
    static final int TEXT = 0xFFE9EEEB;
    static final int MUTED = 0xFF8D9A94;
    static final int ACCENT = 0xFF3DDC97;
    static final int ACCENT_DARK = 0xFF0E3B29;
    static final int DANGER = 0xFFFF6B6B;

    private Ui() { }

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

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    static Button button(Context c, String s, int fill, int textColor) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(c, fill, 12));
        b.setMinHeight(dp(c, 40));
        b.setMinimumHeight(dp(c, 40));
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        b.setGravity(Gravity.CENTER);
        b.setStateListAnimator(null);
        return b;
    }

    /** 이름 첫 글자를 넣은 동그란 아바타. */
    static TextView avatar(Context c, Member m, int sizeDp) {
        TextView a = text(c, m.name.substring(0, 1), 14, 0xFF101413, true);
        a.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(m.color);
        a.setBackground(d);
        a.setWidth(dp(c, sizeDp));
        a.setHeight(dp(c, sizeDp));
        return a;
    }
}
