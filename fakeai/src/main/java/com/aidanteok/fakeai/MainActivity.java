package com.aidanteok.fakeai;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 가짜 AI 앱: 입력창 + "보내기" 버튼.
 * 보내면 2초 뒤 "[맡을게] 가짜 AI가 맡을게요"라고 답하고,
 * 메시지에 "승인했어"가 들어 있으면 "작업 끝났어요"라고 답해요.
 */
public class MainActivity extends Activity {

    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout log;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);

        scroll = new ScrollView(this);
        log = new LinearLayout(this);
        log.setOrientation(LinearLayout.VERTICAL);
        log.setPadding(pad, pad, pad, pad);
        scroll.addView(log);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(pad / 2, pad / 2, pad / 2, pad / 2);
        EditText input = new EditText(this);
        input.setHint("메시지");
        input.setMaxLines(3);
        bar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button send = new Button(this);
        send.setText("보내기");
        send.setAllCaps(false);
        send.setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) return;
            input.setText("");
            add(text, 0xFF666666);
            String reply = text.contains("승인했어") ? "작업 끝났어요" : "[맡을게] 가짜 AI가 맡을게요";
            main.postDelayed(() -> add(reply, 0xFF000000), 2000);
        });
        bar.addView(send);
        root.addView(bar);
        setContentView(root);
    }

    private void add(String s, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(15);
        t.setPadding(0, 8, 0, 8);
        log.addView(t);
        scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }
}
