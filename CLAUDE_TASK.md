# Claude Code에게 맡기는 일

이 저장소는 "AI 단톡방" 안드로이드 앱이야 (Java, 순수 View, androidx 없음).
피클·뮤즈·클릭·클로드 듀엣·지피티 닷의 **실제 앱**을 접근성 서비스(`RelayService`)로 대신 조작해서
한 단톡방처럼 대화하게 해. AI가 [맡을게]라고 하면 승인 카드가 뜨고, 사용자가 승인한 AI만 실제로 일을 해.

지금 `redesign` 브랜치에서 새 디자인을 넣는 중이야:
밝은 바탕(#ECEFF3), Pretendard 글꼴, 사람 쪽은 잉크색(#18202C) 한 가지·AI만 각자의 색,
위쪽에 다섯 AI 자리와 상태(읽는 중/손 들었어요/일하는 중) 표시.
코드는 아직 한 번도 빌드해 보지 않았어.

## 할 일

1. **디자인 다듬기**: 설치된 디자인 플러그인·스킬(Hallmark, Unslop 등)로 `MainActivity`와
   `SettingsActivity` 화면을 검토하고 고쳐 줘. AI가 만든 티가 나지 않게.
2. **에뮬레이터 테스트 추가** (`.github/workflows/build.yml`):
   - `assembleDebug`와 `assembleCiTest` 둘 다 빌드 (`ciTest` 빌드 타입은 이미 있음, TEST_HOOKS=true)
   - 가짜 AI 앱 모듈 `fakeai`를 새로 만들기: 입력창 + "보내기" 버튼. 보내면 2초 뒤 화면에
     `[맡을게] 가짜 AI가 맡을게요` 라고 답을 띄우고, 메시지에 "승인했어"가 들어 있으면 `작업 끝났어요`라고 답해.
   - `reactivecircus/android-emulator-runner`로 에뮬레이터를 띄워서:
     - 두 APK 설치, `adb shell settings put secure enabled_accessibility_services com.aidanteok.app.ci/com.aidanteok.app.RelayService` 와 `accessibility_enabled 1`로 접근성 켜기
     - fakeai를 한 번 열어 두기
     - `am start -n com.aidanteok.app.ci/com.aidanteok.app.MainActivity --es testpkg <fakeai 패키지> --es say "금요일 저녁 예약해 줘"`
     - 기다린 뒤 `uiautomator dump`로 "맡겠대요" 승인 카드가 떴는지 확인. 안 뜨면 실패.
     - `--ez demo true`로 연 화면과 `--es open settings` 화면을 스크린샷으로 저장
     - logcat에 `FATAL EXCEPTION`이 있으면 실패
   - 테스트를 통과했을 때만 Release에 `ai-danteok.apk`(일반 debug 빌드)와 스크린샷을 올리기
3. 빌드·테스트가 실패하면 원인을 고쳐서 초록색이 될 때까지 반복.
4. 끝나면 `main`에 합치고 push. 사용자에게 주는 debug APK에서는 TEST_HOOKS가 false여야 해.

## 참고
- 사용자 폰에서 설치할 때 Play 프로텍트가 "기기 보호를 위해 앱 차단됨"으로 막아. 접근성 권한 때문이야.
  `isAccessibilityTool`은 쓰지 말 것(오히려 차단됨).
