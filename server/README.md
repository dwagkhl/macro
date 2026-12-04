# Gemini 퀴즈 중계 서버

이 설정은 **Android 에뮬레이터의 디버그 앱 전용**입니다. 일반 휴대전화나 릴리스 앱에서는 동작하지 않습니다. 퀴즈의 단어, 뜻, 선택지가 Google Gemini로 전송되며 요금 또는 사용 한도가 적용될 수 있습니다. 서버는 이 PC의 `127.0.0.1:8787`에서만 수신합니다. 같은 PC의 다른 프로그램은 서버를 사용할 수 있으므로 공유 PC에서는 사용하지 마세요.

1. PC에서 PowerShell을 열고 프로젝트 폴더로 이동합니다.
2. 해당 창에만 API 키를 설정합니다. 키를 채팅이나 프로젝트 파일에 넣지 마세요.

   ```powershell
   $key = Read-Host "Gemini API key" -AsSecureString
   $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($key)
   try { $env:GEMINI_API_KEY = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
   finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr); $key.Dispose() }
   ```

3. 같은 창에서 서버를 실행하고 창을 열어 둡니다.

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\server\gemini-proxy.ps1
   ```

4. 다른 PowerShell 창에서 에뮬레이터를 켠 뒤 포트를 연결합니다.

   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8787 tcp:8787
   ```

5. Android Studio에서 앱을 설치하고 플로팅 버튼을 켭니다. 저장된 단어장과 사진에서 정리한 내장 단어를 먼저 확인합니다. 이들로 답을 찾지 못한 뜻 문제는 오프라인 번역과 [MyMemory 번역 API](https://mymemory.translated.net/doc/spec.php)를 동시에 사용하고, 먼저 일치하는 답을 선택합니다. MyMemory에는 문제의 영단어 또는 영어 표현이 전송되며 인터넷이 필요합니다. 무료 익명 사용량은 하루 5,000자입니다. 번역 결과와 응답 속도는 보장되지 않습니다.

   번역으로 답을 찾지 못한 디버그 앱은 위키낱말사전과 추가 번역 비교를 시도하고, 그래도 찾지 못하면 Gemini에 문제와 선택지를 보냅니다. 빈칸 문제는 저장된 표현과 일부 기본 숙어를 확인한 후 Gemini를 사용합니다. 기본 숙어는 제한적이며 미등록 표현은 서버 없이 풀지 못할 수 있습니다. 중계 서버가 없어도 단어장, 오프라인 번역과 MyMemory는 사용할 수 있습니다. 번역 및 AI 답은 틀릴 수 있고, 불확실한 경우나 서버 오류 시 직접 선택해야 합니다.

사전 데이터 출처: [Wiktionary 기여자](https://en.wiktionary.org/wiki/Wiktionary:Main_Page), [CC BY-SA](https://creativecommons.org/licenses/by-sa/4.0/). 사전 조회에는 Gemini API 키가 필요하지 않지만 현재 중계 서버를 실행하려면 키가 필요합니다.

서버를 중지하려면 서버 창에서 `Ctrl+C`를 누릅니다. 에뮬레이터를 재시작하면 포트 연결 명령을 다시 실행하세요. Gemini API 키나 중계 서버의 주소를 외부에 공개하지 마세요. 기본 모델은 `gemini-2.5-flash`이며 필요하면 서버 실행 명령에 `-Model` 옵션으로 변경할 수 있습니다.
