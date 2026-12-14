package com.aidanteok.app;

import android.content.Context;

/** CI 자동 테스트 전용. 사용자가 받는 APK에서는 BuildConfig.TEST_HOOKS가 false라 쓰이지 않아요. */
final class TestHooks {
    private TestHooks() { }

    static void seedDemo(Context c) {
        ChatStore s = ChatStore.get(c);
        s.clear();
        s.add(ChatStore.ME, "이번 주 금요일 저녁 7시에 강남에서 4명 저녁 예약 좀 해 줘");
        add(s, "pickle", "대화", "지난번에 다 같이 간 곳이 매운 걸 못 먹는 친구 때문에 고생했던 거 기억나요. 참고해 주세요!");
        add(s, "muse", "맡을게", "예약은 제가 할게요. 금요일 7시, 4명, 강남 쪽 후보 세 곳을 찾아서 바로 잡을 수 있어요.");
        add(s, "clicky", "패스", "예약은 뮤즈가 더 잘해요. 저는 패스!");
        add(s, "duet", "대화", "예약이 잡히면 캘린더에 넣고 당일 아침 브리핑에 넣어 둘게요.");
        add(s, "dot", "패스", "뮤즈가 맡으면 충분해 보여요.");
        s.addApproval("muse", "뮤즈가 맡겠대요", "이번 주 금요일 저녁 7시에 강남에서 4명 저녁 예약 좀 해 줘");
    }

    private static void add(ChatStore s, String who, String tag, String text) {
        ChatStore.Msg m = s.add(who, text);
        m.tag = tag;
        s.update();
    }

    static void connectAllTo(Context c, String pkg) {
        for (Member m : Member.ALL) {
            m.clearConnection(c);
            m.setEnabled(c, false);
        }
        Member dot = Member.byId("dot");
        Member muse = Member.byId("muse");
        dot.saveConnection(c, pkg, null, null, null, -1f, -1f);
        dot.setEnabled(c, true);
        muse.saveConnection(c, pkg, null, null, null, -1f, -1f);
        muse.setEnabled(c, true);
    }
}
