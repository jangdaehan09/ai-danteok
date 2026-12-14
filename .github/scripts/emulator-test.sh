#!/usr/bin/env bash
# 에뮬레이터에서 AI 단톡방(ciTest 빌드)과 가짜 AI 앱으로 한 바퀴 돌려 봐요.
set -u

APP=com.aidanteok.app.ci
FAKE=com.aidanteok.fakeai
OUT=screenshots
mkdir -p "$OUT"

save_logs() {
  adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true
  adb exec-out screencap -p > "$OUT/last-screen.png" 2>/dev/null || true
}
fail() {
  save_logs
  # 공개 로그에서도 원인을 볼 수 있게 화면 글자와 앱 오류를 주석으로 남겨요.
  if [ -s "$OUT/ui.xml" ]; then
    echo "::warning title=화면에 보인 글::$(grep -o 'text="[^"]*"' "$OUT/ui.xml" | sed 's/text=//; s/"//g' | grep -v '^$' | head -40 | tr '\n' '|' | cut -c1-900)"
  fi
  echo "::warning title=앱 로그::$(grep -E 'AndroidRuntime|aidanteok|RelayService' "$OUT/logcat.txt" | tail -15 | tr '\n' '|' | cut -c1-900)"
  echo "::error::$1"
  exit 1
}
dump_ui() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb exec-out cat /sdcard/ui.xml > "$OUT/ui.xml" 2>/dev/null
}
wait_for_text() {  # $1 = 찾을 글, $2 = 최대 초
  local tries=$(( $2 / 5 ))
  for _ in $(seq 1 "$tries"); do
    sleep 5
    dump_ui
    if grep -q "$1" "$OUT/ui.xml"; then return 0; fi
  done
  return 1
}

adb install -r app/build/outputs/apk/ciTest/app-ciTest.apk || fail "AI 단톡방 ciTest APK 설치 실패"
adb install -r fakeai/build/outputs/apk/debug/fakeai-debug.apk || fail "fakeai APK 설치 실패"
adb logcat -c

# 접근성 켜기
adb shell settings put secure enabled_accessibility_services "$APP/com.aidanteok.app.RelayService"
adb shell settings put secure accessibility_enabled 1
bound=0
for _ in $(seq 1 30); do
  if adb shell dumpsys accessibility | grep -q "$APP/com.aidanteok.app.RelayService"; then bound=1; break; fi
  sleep 1
done
[ "$bound" = 1 ] || fail "접근성 서비스가 켜지지 않았어요"
sleep 3

# fakeai를 한 번 열어 두기
adb shell am start -W -n "$FAKE/.MainActivity" || fail "fakeai를 열지 못했어요"
sleep 3

# 단톡방에서 말하기
adb shell "am start -W -n $APP/com.aidanteok.app.MainActivity --es testpkg $FAKE --es say '금요일 저녁 예약해 줘'" \
  || fail "AI 단톡방을 열지 못했어요"

if wait_for_text "맡겠대요" 300; then
  echo "승인 카드가 떴어요"
  adb exec-out screencap -p > "$OUT/approval-card.png"
else
  fail "'맡겠대요' 승인 카드가 뜨지 않았어요 (screenshots/ui.xml 확인)"
fi

# 덤: 승인까지 눌러 보기 (경고만 남겨요)
adb shell "am start -n $APP/com.aidanteok.app.MainActivity --es approveFirst 1"
if wait_for_text "작업 끝났어요" 120; then
  echo "승인 뒤 결과 보고까지 왔어요"
  adb exec-out screencap -p > "$OUT/after-approve.png"
else
  echo "::warning::승인 뒤 '작업 끝났어요'가 화면에 보이지 않았어요"
fi

# 스크린샷: 데모 화면, 설정 화면
adb shell "am start -n $APP/com.aidanteok.app.MainActivity --ez demo true"
sleep 4
adb exec-out screencap -p > "$OUT/demo.png"
adb shell "am start -n $APP/com.aidanteok.app.MainActivity --es open settings"
sleep 4
adb exec-out screencap -p > "$OUT/settings.png"

save_logs
if grep -q "FATAL EXCEPTION" "$OUT/logcat.txt"; then
  grep -A 30 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -60
  fail "logcat에 FATAL EXCEPTION이 있어요"
fi

for f in demo settings; do
  [ -s "$OUT/$f.png" ] || fail "$f 스크린샷이 비어 있어요"
done
echo "에뮬레이터 테스트 통과"
