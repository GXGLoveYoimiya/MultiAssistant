<img src="icon.png" width="96" alt="">

# Multi Assistant

[简体中文](README.md) · [繁體中文（台灣）](README.zh-TW.md) · [繁體中文（香港）](README.zh-HK.md) · [日本語](README.ja.md) · [English](README.en.md) · **한국어** · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Русский](README.ru.md) · [Português](README.pt.md)

여러 음성 어시스턴트를 동시에 사용할 수 있는 LSPosed 모듈입니다. 기본 음성 어시스턴트를 다른 앱으로 바꿔도 Hey Google을 사용할 수 있으며, 화면이 꺼진 상태에서도 호출할 수 있습니다. 글로벌 HyperOS에서는 Super XiaoAi를 수정하고 Hey Google과 동시에 대기하도록 합니다.

Android는 한 번에 하나의 기본 음성 어시스턴트만 허용합니다. 다른 앱을 기본으로 설정하면 Google 앱이 Hey Google 대기를 중단하며, 일부 기기에서는 화면이 꺼질 때 Hey Google이 비활성화됩니다. 글로벌 HyperOS(xiaomi.eu 포함)는 Super XiaoAi를 지원하지 않아 설치, 음성 호출, 화면 인식, 동그라미 검색이 모두 작동하지 않습니다.

각 기능에는 개별 스위치가 있으며, 기본값은 모두 꺼짐입니다. 모듈에서 필요한 기능을 켜세요.

## 기능

### 일반

- **Hey Google 항상 활성화**: 기본 음성 어시스턴트를 다른 앱으로 바꿔도 Hey Google을 계속 사용할 수 있으며, 화면 하단 모서리에서 스와이프해도 Google이 열립니다. 재시작 후 적용됩니다.
- **화면 꺼짐 시 Hey Google**: 공식 Google 음성 호출 미지원 기기에서는 화면이 꺼지면 Hey Google이 중지됩니다. 켜면 화면이 꺼져도 호출할 수 있습니다. Google 앱 재시작 후 적용됩니다.

### HyperOS

- **Super XiaoAi 수정**: 글로벌 ROM에서는 서명 충돌로 설치가 안 되거나 호출, 화면 인식, 동그라미 검색이 작동하지 않습니다. 켜면 정상적으로 설치 및 사용할 수 있습니다. 재시작 후 적용됩니다.
- **Hey Google과 공존**: 일부 Xiaomi 기기에서는 Hey Google을 켜면 Super XiaoAi 음성 호출이 작동하지 않습니다. 켜면 둘 다 동시에 사용할 수 있습니다. Root 권한과 전용 KernelSU/Magisk 모듈이 필요하며 재시작 후 적용됩니다.
- **Super XiaoAi 데이터 전송 줄이기**: 사용 통계, 로그, 광고 요청을 차단하고 연락처별 통화 횟수를 업로드하지 않습니다. 음성 인식과 답변에는 계속 Xiaomi 서버를 사용합니다. Super XiaoAi를 다시 시작하면 완전히 적용됩니다.
- **연락처 업로드 안 함**: Super XiaoAi가 연락처를 Xiaomi 서버에 업로드하지 않도록 합니다. 전화나 메시지를 요청할 때 이름 인식 정확도가 낮아질 수 있습니다.
- **더 많은 Xiaomi Home 기기 제어**: Super XiaoAi는 일부 Xiaomi Home 기기를 제어할 수 없습니다. 켜면 기기 플러그인으로 이러한 기기를 음성으로 제어할 수 있습니다. 플러그인은 코드가 없는 JSON 파일이며, [플러그인 개발 안내](PLUGIN.md)(중국어)를 AI에 전달해 내 기기용으로 만들 수 있습니다. 블루투스 기기만 지원하며 휴대전화가 가까이 있어야 합니다.

### 기타

- 홈 화면에는 모듈 상태, 켜진 기능 수, 기본 음성 어시스턴트, Google 앱·Super XiaoAi·Super XiaoAi 음성 호출의 버전이 표시되며, 오른쪽 상단 버튼으로 Google 앱과 Super XiaoAi를 재시작할 수 있습니다.
- 인터페이스는 11개 언어를 지원하며 기본값은 시스템 설정을 따르고, “설정” 페이지에서 직접 선택할 수도 있습니다.
- Super XiaoAi 또는 Google 앱을 열 때 자동으로 업데이트를 확인하고 새 버전이 있으면 대화상자로 알립니다. 설정 페이지에서 끄거나 직접 확인할 수 있습니다.

## 요구 사항

- Android 12 이상, Root 권한 적용, LSPosed(또는 호환되는 Xposed 프레임워크) 설치
- Google 앱(17.82에서 테스트됨)
- HyperOS 기능: Super XiaoAi 및 Super XiaoAi 음성 호출은 직접 설치해야 합니다(Super XiaoAi 7.13.40에서 테스트됨). “Hey Google과 공존”에는 KernelSU 또는 Magisk도 필요합니다.
- 현재까지는 Xiaomi 15 Pro(HyperOS 3, xiaomi.eu)에서만 테스트되었습니다. 이론상 다른 기기에서도 작동하며, 문제가 발생하면 [Issues](https://github.com/GXGLoveYoimiya/MultiAssistant/issues)에 제보해 주세요.

## 설치

1. [Releases](https://github.com/GXGLoveYoimiya/MultiAssistant/releases)에서 APK를 다운로드하여 설치합니다.
2. LSPosed에서 모듈을 활성화합니다. 다음 범위 항목이 자동으로 선택됩니다.
   - 시스템 프레임워크(`android`)
   - Google 앱(`com.google.android.googlequicksearchbox`), “화면 꺼짐 시 Hey Google”에 필요
   - 시스템 런처(`com.miui.home`): HyperOS에서 하단 모서리 스와이프로 Google을 여는 데 필요
   - Super XiaoAi(`com.miui.voiceassist`) 및 Super XiaoAi 음성 호출(`com.miui.voicetrigger`), “Super XiaoAi 수정”에 필요
   - Xiaomi Home(`com.xiaomi.smarthome`), “더 많은 Xiaomi Home 기기 제어”에 필요
3. “Hey Google과 공존”을 사용하려면 Releases에서 전용 모듈(`MultiAssistant_module_v1.2.zip`)도 다운로드하여 KernelSU 또는 Magisk에 설치합니다.
4. Multi Assistant를 열어 필요한 기능을 켠 다음, 각 스위치 설명에 따라 휴대전화 또는 Google 앱을 재시작합니다.

## 제한 사항

- 모듈은 시스템 프레임워크, Google 앱, Super XiaoAi의 내부 코드에 의존하므로 시스템이나 앱 업데이트 후 일부 기능이 작동하지 않을 수 있습니다.
- 부팅 후 Google 앱이 자동으로 Hey Google 대기를 시작하지 않는 경우가 있습니다. 모듈이 음성 프로세스를 자동으로 재시작하므로 부팅 후 호출이 가능해질 때까지 1~2분 정도 걸릴 수 있습니다.
- “Hey Google과 공존”은 Qualcomm 플랫폼의 오디오 구성을 변경하므로 Qualcomm 칩셋이 탑재된 기기에서만 작동합니다. 시스템 파티션 자체는 수정되지 않으며, 전용 모듈을 제거하면 원래 상태로 복구됩니다.
- 어떠한 데이터도 수집하지 않습니다. 업데이트를 확인할 때만 GitHub에 접속하며, “자동으로 업데이트 확인”을 끄면 직접 확인할 때만 접속합니다.

## 빌드

JDK 17+ 및 Android SDK가 필요합니다. `gradle assembleRelease`를 실행하면 됩니다. 서명 구성이 없으면 debug 키로 서명됩니다. 전용 모듈은 `build_module.sh`로 패키징합니다.

## 라이선스

이 프로젝트는 [GPL-3.0](https://github.com/GXGLoveYoimiya/MultiAssistant/blob/main/LICENSE)으로 배포되며 Google 및 Xiaomi와는 무관합니다.
