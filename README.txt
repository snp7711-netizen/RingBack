RingBack - switches Silent/Vibrate to Ring after 2 incoming calls within 10 minutes (same caller: when 2nd call starts ringing; different caller: after 2nd call finishes ringing).

BUILD THE APK (pick one)

A) No PC, from the phone/browser (GitHub):
   1. Create a free GitHub account, make a new repository.
   2. Upload ALL files of this folder (keep the .github folder).
   3. Open the repo > Actions tab > "Build APK" > wait ~5 min until green.
   4. Open the finished run > Artifacts > RingBack-apk > download, unzip -> app-debug.apk.

B) Android Studio (Meerkat 2024.3.1 or newer):
   File > Open this folder > let it sync > Build > Build APK(s).
   APK: app/build/outputs/apk/debug/app-debug.apk

INSTALL: copy app-debug.apk to the phone, open it, allow "install unknown apps" for your file manager/browser.
(Play Protect may warn because the app is not from the Play Store; choose Install anyway.)

FIRST RUN: open RingBack and do steps 1, 2, 3 on screen, then set Autostart / background activity for RingBack in OriginOS settings.
