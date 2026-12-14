package com.aidanteok.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * 접근성 서비스. 다른 AI 앱을 열고, 입력창에 글을 넣고, 보내기를 누르고, 답을 읽어 와요.
 * 단톡방에서 내가 보낸 메시지와 내가 승인한 일, 그리고 설정 화면의 "연결하기/테스트"에만 움직여요.
 */
public class RelayService extends AccessibilityService {

    private static volatile RelayService instance;
    private final Handler main = new Handler(Looper.getMainLooper());

    // ---- 연결 학습 상태 ----
    private volatile String learnMemberId;
    private String learnPkg;
    private boolean learnTyped;

    private static final Pattern SEND_WORDS =
            Pattern.compile("(?i).*(send|submit|보내기|보내|전송|제출).*");
    private static final Pattern PROGRESS_WORDS =
            Pattern.compile("(?is).*(thinking|working|searching|생각 ?중|작업 ?중|검색 ?중|찾는 ?중|입력 ?중|…|\\.\\.\\.)\\s*$");

    public static RelayService get() { return instance; }

    public static boolean isEnabled(Context c) {
        String list = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (list == null) return false;
        String me = new ComponentName(c, RelayService.class).flattenToString();
        String shortMe = new ComponentName(c, RelayService.class).flattenToShortString();
        for (String s : list.split(":")) {
            if (s.equalsIgnoreCase(me) || s.equalsIgnoreCase(shortMe)) return true;
        }
        return false;
    }

    @Override
    protected void onServiceConnected() {
        instance = this;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onInterrupt() { }

    // =====================================================================
    // 연결 학습: 사용자가 직접 그 AI 앱에서 메시지를 한 번 보내면,
    // 어떤 앱인지와 입력창·보내기 버튼 위치를 기억해요.
    // =====================================================================

    public void startLearning(String memberId) {
        learnMemberId = memberId;
        learnPkg = null;
        learnTyped = false;
    }

    public void cancelLearning() { learnMemberId = null; }

    public String learningMemberId() { return learnMemberId; }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        String memberId = learnMemberId;
        if (memberId == null || e == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui") || isLauncher(pkg)) return;

        int type = e.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (!pkg.equals(learnPkg) && getPackageManager().getLaunchIntentForPackage(pkg) != null) {
                learnPkg = pkg;
                learnTyped = false;
                Member m = Member.byId(memberId);
                AccessibilityNodeInfo root = rootFor(pkg);
                AccessibilityNodeInfo input = root == null ? null : findInputGeneric(root);
                if (m != null) {
                    m.saveConnection(this, pkg, input == null ? null : input.getViewIdResourceName(),
                            null, null, -1f, -1f);
                }
            }
        } else if (type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED && pkg.equals(learnPkg)) {
            learnTyped = true;
        } else if (type == AccessibilityEvent.TYPE_VIEW_CLICKED && pkg.equals(learnPkg) && learnTyped) {
            AccessibilityNodeInfo src = e.getSource();
            if (src == null || src.isEditable()) return;
            Member m = Member.byId(memberId);
            if (m == null) return;
            Rect r = new Rect();
            src.getBoundsInScreen(r);
            int[] wh = screenSize();
            float x = wh[0] > 0 ? r.centerX() / (float) wh[0] : -1f;
            float y = wh[1] > 0 ? r.centerY() / (float) wh[1] : -1f;
            String desc = src.getContentDescription() != null ? src.getContentDescription().toString()
                    : (src.getText() != null ? src.getText().toString() : null);
            AccessibilityNodeInfo root = rootFor(pkg);
            AccessibilityNodeInfo input = root == null ? null : findInputGeneric(root);
            m.saveConnection(this, pkg, input == null ? m.inputId(this) : input.getViewIdResourceName(),
                    src.getViewIdResourceName(), desc, x, y);
            learnMemberId = null;
            toast(m.name + " 연결 완료! 이제 AI 단톡방으로 돌아가세요.");
        }
    }

    // =====================================================================
    // 질문 보내고 답 받기
    // =====================================================================

    public static class RelayException extends Exception {
        public RelayException(String msg) { super(msg); }
    }

    /** 멤버의 앱을 열고 prompt를 보낸 뒤, 화면에 새로 생긴 글을 답으로 돌려줘요. 작업 스레드에서 불러야 해요. */
    public String ask(Member m, String prompt, AtomicBoolean cancel, int timeoutSec) throws RelayException {
        String pkg = m.pkg(this);
        if (pkg == null) throw new RelayException(m.name + " 앱이 아직 연결되지 않았어요.");
        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch == null) throw new RelayException(m.name + " 앱을 찾을 수 없어요. 지워졌는지 확인해 주세요.");
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(launch);

        // 앱이 앞에 뜰 때까지 기다려요.
        AccessibilityNodeInfo root = null;
        long until = System.currentTimeMillis() + 12000;
        while (System.currentTimeMillis() < until) {
            checkCancel(cancel);
            root = rootFor(pkg);
            if (root != null && findInput(m, root) != null) break;
            sleep(400);
        }
        if (root == null) throw new RelayException(m.name + " 앱이 열리지 않았어요.");
        sleep(800);
        root = rootFor(pkg);
        AccessibilityNodeInfo input = root == null ? null : findInput(m, root);
        if (input == null) {
            throw new RelayException(m.name + " 앱에서 입력창을 못 찾았어요. 앱을 대화 화면에 둔 채로 다시 해 보세요.");
        }

        Set<String> before = new HashSet<>(collectTexts(root));

        input.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, prompt);
        if (!input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            throw new RelayException(m.name + " 앱 입력창에 글을 넣지 못했어요.");
        }
        sleep(700);
        checkCancel(cancel);

        if (!send(m, pkg, prompt)) {
            throw new RelayException(m.name + " 앱에서 보내기 버튼을 못 찾았어요. 설정에서 다시 연결해 주세요.");
        }

        // 답이 다 올라올 때까지 기다려요: 새 글이 몇 초 동안 그대로면 끝난 걸로 봐요.
        sleep(2500);
        String last = "";
        int stable = 0;
        long deadline = System.currentTimeMillis() + timeoutSec * 1000L;
        long minUntil = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            checkCancel(cancel);
            AccessibilityNodeInfo r = rootFor(pkg);
            String cur = r == null ? last : newText(r, before, prompt);
            if (!cur.isEmpty() && cur.equals(last)) stable++;
            else stable = 0;
            last = cur;
            boolean looksBusy = PROGRESS_WORDS.matcher(cur).matches();
            if (stable >= 3 && !looksBusy && System.currentTimeMillis() > minUntil) break;
            sleep(1500);
        }
        if (last.isEmpty()) {
            throw new RelayException(m.name + "의 답을 읽지 못했어요. " + m.name + " 앱에서 직접 확인해 주세요.");
        }
        return last;
    }

    private boolean send(Member m, String pkg, String prompt) {
        // 여러 방법을 차례로 시도하고, 입력창이 비워지면 보낸 걸로 봐요.
        for (int method = 0; method < 5; method++) {
            AccessibilityNodeInfo root = rootFor(pkg);
            if (root == null) return false;
            AccessibilityNodeInfo input = findInput(m, root);
            boolean acted = false;
            switch (method) {
                case 0: {
                    String sid = m.sendId(this);
                    if (sid != null) acted = clickFirst(root.findAccessibilityNodeInfosByViewId(sid));
                    break;
                }
                case 1: {
                    String sd = m.sendDesc(this);
                    if (sd != null) acted = clickFirst(findByLabel(root, sd));
                    break;
                }
                case 2:
                    acted = clickNode(findSendNear(root, input));
                    break;
                case 3: {
                    float x = m.sendX(this), y = m.sendY(this);
                    if (x >= 0 && y >= 0) {
                        int[] wh = screenSize();
                        acted = tap(x * wh[0], y * wh[1]);
                    }
                    break;
                }
                case 4:
                    if (input != null && Build.VERSION.SDK_INT >= 30) {
                        acted = input.performAction(
                                AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
                    }
                    break;
            }
            if (!acted) continue;
            sleep(900);
            AccessibilityNodeInfo r2 = rootFor(pkg);
            AccessibilityNodeInfo in2 = r2 == null ? null : findInput(m, r2);
            if (in2 == null || !stillHasPrompt(in2, prompt)) return true;
        }
        return false;
    }

    private static boolean stillHasPrompt(AccessibilityNodeInfo input, String prompt) {
        CharSequence t = input.getText();
        if (t == null) return false;
        String s = t.toString();
        String head = prompt.substring(0, Math.min(20, prompt.length()));
        return s.startsWith(head);
    }

    /** 답장 화면으로 돌아와요. */
    public void openOurApp() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
    }

    // =====================================================================
    // 화면 읽기 도우미
    // =====================================================================

    private AccessibilityNodeInfo rootFor(String pkg) {
        try {
            List<AccessibilityWindowInfo> ws = getWindows();
            if (ws != null) {
                for (AccessibilityWindowInfo w : ws) {
                    if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                    AccessibilityNodeInfo r = w.getRoot();
                    if (r != null && r.getPackageName() != null && pkg.equals(r.getPackageName().toString())) {
                        return r;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        AccessibilityNodeInfo r = getRootInActiveWindow();
        if (r != null && r.getPackageName() != null && pkg.equals(r.getPackageName().toString())) return r;
        return null;
    }

    private AccessibilityNodeInfo findInput(Member m, AccessibilityNodeInfo root) {
        String iid = m.inputId(this);
        if (iid != null) {
            List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByViewId(iid);
            if (l != null) for (AccessibilityNodeInfo n : l) if (n.isEditable() && n.isVisibleToUser()) return n;
        }
        return findInputGeneric(root);
    }

    /** 화면에서 가장 아래쪽에 있는 입력창(채팅 입력창)을 찾아요. */
    private static AccessibilityNodeInfo findInputGeneric(AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> all = new ArrayList<>();
        walk(root, all, 0);
        AccessibilityNodeInfo best = null;
        int bestTop = -1;
        Rect r = new Rect();
        for (AccessibilityNodeInfo n : all) {
            if (!n.isEditable() || !n.isVisibleToUser()) continue;
            n.getBoundsInScreen(r);
            if (r.top > bestTop) {
                bestTop = r.top;
                best = n;
            }
        }
        return best;
    }

    private static void walk(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 60) return;
        out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, depth + 1);
    }

    private static List<String> collectTexts(AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> all = new ArrayList<>();
        walk(root, all, 0);
        List<String> out = new ArrayList<>();
        for (AccessibilityNodeInfo n : all) {
            if (n.isEditable()) continue;
            CharSequence t = n.getText();
            if (t != null) {
                String s = t.toString().trim();
                if (!s.isEmpty()) out.add(s);
            }
        }
        return out;
    }

    /** 보내기 전 화면에 없던 글만 모아요. 내가 보낸 글(질문)은 빼요. */
    private static String newText(AccessibilityNodeInfo root, Set<String> before, String prompt) {
        StringBuilder sb = new StringBuilder();
        Set<String> seen = new HashSet<>();
        String promptHead = prompt.substring(0, Math.min(30, prompt.length()));
        for (String s : collectTexts(root)) {
            if (s.length() < 2 || before.contains(s) || !seen.add(s)) continue;
            if (prompt.contains(s) || s.startsWith(promptHead)) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        return sb.toString().trim();
    }

    private static List<AccessibilityNodeInfo> findByLabel(AccessibilityNodeInfo root, String label) {
        List<AccessibilityNodeInfo> all = new ArrayList<>();
        walk(root, all, 0);
        List<AccessibilityNodeInfo> out = new ArrayList<>();
        for (AccessibilityNodeInfo n : all) {
            if (label.equals(str(n.getContentDescription())) || label.equals(str(n.getText()))) out.add(n);
        }
        return out;
    }

    /** 입력창 가까이에 있는 "보내기" 같은 버튼을 찾아요. */
    private static AccessibilityNodeInfo findSendNear(AccessibilityNodeInfo root, AccessibilityNodeInfo input) {
        List<AccessibilityNodeInfo> all = new ArrayList<>();
        walk(root, all, 0);
        Rect ir = new Rect();
        if (input != null) input.getBoundsInScreen(ir);
        AccessibilityNodeInfo best = null;
        double bestDist = Double.MAX_VALUE;
        Rect r = new Rect();
        for (AccessibilityNodeInfo n : all) {
            if (n.isEditable() || !n.isVisibleToUser()) continue;
            String label = str(n.getContentDescription()) + " " + str(n.getText()) + " "
                    + str(n.getViewIdResourceName());
            if (!SEND_WORDS.matcher(label).matches()) continue;
            n.getBoundsInScreen(r);
            double d = input == null ? 0 : Math.hypot(r.centerX() - ir.centerX(), r.centerY() - ir.centerY());
            if (d < bestDist) {
                bestDist = d;
                best = n;
            }
        }
        return best;
    }

    private static boolean clickFirst(List<AccessibilityNodeInfo> nodes) {
        if (nodes == null) return false;
        for (AccessibilityNodeInfo n : nodes) if (clickNode(n)) return true;
        return false;
    }

    private static boolean clickNode(AccessibilityNodeInfo n) {
        int guard = 0;
        while (n != null && guard++ < 6) {
            if (n.isClickable() && n.isEnabled()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            n = n.getParent();
        }
        return false;
    }

    private boolean tap(float x, float y) {
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 60))
                .build();
        return dispatchGesture(g, null, null);
    }

    private int[] screenSize() {
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        return new int[]{dm.widthPixels, dm.heightPixels};
    }

    private boolean isLauncher(String pkg) {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null && pkg.equals(ri.activityInfo.packageName);
    }

    private static String str(CharSequence c) { return c == null ? "" : c.toString(); }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private static void checkCancel(AtomicBoolean cancel) throws RelayException {
        if (cancel != null && cancel.get()) throw new RelayException("멈췄어요.");
    }

    private void toast(String s) {
        main.post(() -> Toast.makeText(getApplicationContext(), s, Toast.LENGTH_LONG).show());
    }
}
