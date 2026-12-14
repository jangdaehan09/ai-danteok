package com.aidanteok.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.CornerPathEffect;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

import java.util.HashMap;
import java.util.Map;

/**
 * 자리표: 긴 책상 앞에 의자 다섯 개를 선 하나로 그린 그림 (Hairline 규칙을 따라요).
 * - 선만 써요. 채우기는 바탕색뿐이라 앞의 의자가 뒤의 선을 가려요(규칙 06).
 * - 강조는 선 색 하나뿐이에요. 지금 읽거나 일하는 AI의 의자 선만 그 멤버 색이 돼요(규칙 04).
 * - 손을 들면 의자 위로 손이 올라와요. 이게 이 앱의 서명이에요.
 * - 연결 전인 자리는 점선으로 비어 있어요.
 * - 쉬는 자세도 그림이 되게, 손 하나는 늘 반쯤 올라가 있지 않고 책상은 살짝 비스듬해요(규칙 05).
 */
public class TableView extends View {

    public interface OnSeatTap { void onSeat(Member m); }

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint name = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint note = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF oval = new RectF();
    private final float d;

    private final Map<String, String> state = new HashMap<>();
    private final Map<String, Boolean> ready = new HashMap<>();
    private final Map<String, Float> hand = new HashMap<>();       // 0 = 내림, 1 = 듦
    private final Map<String, ValueAnimator> anims = new HashMap<>();
    private OnSeatTap tap;

    public TableView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Ui.FOG);
        name.setTypeface(Ui.face(Ui.W_SEMI));
        name.setTextSize(12 * c.getResources().getDisplayMetrics().scaledDensity);
        name.setTextAlign(Paint.Align.CENTER);
        name.setColor(Ui.INK);
        note.setTypeface(Ui.face(Ui.W_REGULAR));
        note.setTextSize(11 * c.getResources().getDisplayMetrics().scaledDensity);
        note.setTextAlign(Paint.Align.CENTER);
        setFocusable(false);
        setContentDescription("AI 다섯 자리");
    }

    public void setOnSeatTap(OnSeatTap t) { tap = t; }

    /** 상태: asking, volunteer, working, done, pass, error, 또는 null. */
    public void setSeat(Member m, boolean isReady, String st) {
        ready.put(m.id, isReady);
        String old = state.get(m.id);
        state.put(m.id, st);
        boolean up = "volunteer".equals(st) || "working".equals(st);
        boolean wasUp = "volunteer".equals(old) || "working".equals(old);
        if (up != wasUp || !hand.containsKey(m.id)) animateHand(m.id, up ? 1f : 0f);
        invalidate();
    }

    private void animateHand(String id, float to) {
        float from = hand.containsKey(id) ? hand.get(id) : to;
        ValueAnimator old = anims.remove(id);
        if (old != null) old.cancel();
        if (!ValueAnimator.areAnimatorsEnabled() || from == to) {
            hand.put(id, to);
            invalidate();
            return;
        }
        // 무엇이 바뀌었는지 보여 주는 한 번의 움직임: 길고 부드럽게 멈춰요(규칙 08).
        ValueAnimator a = ValueAnimator.ofFloat(from, to);
        a.setDuration(600);
        a.setInterpolator(new PathInterpolator(0.32f, 0.72f, 0f, 1f));
        a.addUpdateListener(v -> {
            hand.put(id, (Float) v.getAnimatedValue());
            invalidate();
        });
        anims.put(id, a);
        a.start();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(128 * d));
    }

    // ---- 자리 위치: 쉬는 자세 기준이라 손이 올라가도 누르는 범위는 그대로예요(규칙 01) ----
    private float seatX(int i) {
        float w = getWidth();
        float col = (w - 16 * d) / Member.ALL.length;
        return 8 * d + col * (i + 0.5f);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float s = d;
        float sw = 1.25f * s;

        // 1) 책상: 비스듬한 긴 판 + 두께. 뒤에서 앞으로 그려요.
        float left = 16 * s, right = w - 16 * s;
        float topBack = 12 * s, topFront = 32 * s, skew = 18 * s, thick = 6 * s;
        line.setPathEffect(new CornerPathEffect(8 * s));
        line.setStrokeWidth(sw);
        line.setColor(Ui.MUTED);
        path.reset();
        path.moveTo(left, topFront);
        path.lineTo(left + skew, topBack);
        path.lineTo(right, topBack);
        path.lineTo(right - skew, topFront);
        path.close();
        c.drawPath(path, fill);
        c.drawPath(path, line);
        // 앞면 두께
        path.reset();
        path.moveTo(left, topFront);
        path.lineTo(left, topFront + thick);
        path.lineTo(right - skew, topFront + thick);
        path.lineTo(right - skew, topFront);
        c.drawPath(path, line);
        path.reset();
        path.moveTo(right - skew, topFront + thick);
        path.lineTo(right, topBack + thick);
        path.lineTo(right, topBack);
        c.drawPath(path, line);
        line.setPathEffect(null);

        // 2) 의자 다섯 개: 책상 앞에 바짝 붙은 둥근 의자. 등받이는 뒤쪽 반원 하나.
        float seatTop = 64 * s, rx = 15 * s, ry = 5.5f * s, legH = 14 * s;
        for (int i = 0; i < Member.ALL.length; i++) {
            Member m = Member.ALL[i];
            float cx = seatX(i);
            String st = state.get(m.id);
            boolean isReady = Boolean.TRUE.equals(ready.get(m.id));
            boolean hi = "asking".equals(st) || "volunteer".equals(st) || "working".equals(st);
            int stroke = hi ? m.color : ("error".equals(st) ? Ui.DANGER : (isReady ? Ui.MUTED : 0x66737373));

            line.setColor(stroke);
            line.setStrokeWidth(hi ? 1.75f * s : sw);
            line.setPathEffect(isReady ? null : new DashPathEffect(new float[]{2.5f * s, 3.5f * s}, 0));

            // 등받이: 의자 뒤쪽 반원 (책상 앞면을 가려요)
            oval.set(cx - rx, seatTop - 18 * s, cx + rx, seatTop + 6 * s);
            c.drawArc(oval, 180, 180, true, fill);
            c.drawArc(oval, 180, 180, false, line);

            // 손: 등받이 뒤에서 올라와요. 이게 이 앱의 서명이에요.
            float k = hand.containsKey(m.id) ? hand.get(m.id) : 0f;
            if (k > 0.01f) {
                float hx = cx + rx * 0.55f;
                float base = seatTop - 10 * s;
                float tip = base - 38 * s * k;
                c.drawLine(hx, base, hx, tip + 5 * s, line);
                c.drawCircle(hx, tip, 5 * s, fill);
                c.drawCircle(hx, tip, 5 * s, line);
            }

            // 다리 기둥과 바닥 반원
            c.drawLine(cx - rx, seatTop, cx - rx, seatTop + legH, line);
            c.drawLine(cx + rx, seatTop, cx + rx, seatTop + legH, line);
            oval.set(cx - rx, seatTop + legH - ry, cx + rx, seatTop + legH + ry);
            c.drawArc(oval, 0, 180, false, line);
            // 앉는 면
            oval.set(cx - rx, seatTop - ry, cx + rx, seatTop + ry);
            c.drawOval(oval, fill);
            c.drawOval(oval, line);

            // 이름과 상태 한 마디
            name.setColor(isReady ? Ui.INK : Ui.MUTED);
            c.drawText(m.name, cx, seatTop + legH + 24 * s, name);
            String word = word(st, isReady);
            if (word != null) {
                note.setColor(hi ? m.color : ("error".equals(st) ? Ui.DANGER : Ui.MUTED));
                c.drawText(word, cx, seatTop + legH + 40 * s, note);
            }
        }
        line.setPathEffect(null);
    }

    private static String word(String st, boolean isReady) {
        if (!isReady) return "빈자리";
        if (st == null) return null;
        switch (st) {
            case "asking": return "읽는 중";
            case "volunteer": return "손 들었어요";
            case "working": return "일하는 중";
            case "done": return "끝냈어요";
            case "pass": return "패스";
            case "error": return "응답 없음";
            default: return null;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP && tap != null) {
            int best = 0;
            float bd = Float.MAX_VALUE;
            for (int i = 0; i < Member.ALL.length; i++) {
                float dx = Math.abs(e.getX() - seatX(i));
                if (dx < bd) { bd = dx; best = i; }
            }
            performClick();
            tap.onSeat(Member.ALL[best]);
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() { return super.performClick(); }
}
