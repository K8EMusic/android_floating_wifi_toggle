# Floating Wi-Fi Toggle

A small Android app that puts a draggable floating button on top of every app.
Tap it to turn Wi-Fi off or on without opening the quick settings.

- **Green** = Wi-Fi on, **red** = Wi-Fi off, **yellow** = switching
- Drag the button to move it. It remembers where you leave it.
- To hide it, tap **Hide button** in its notification, or **Stop** in the app.

## Build and install

1. Open this folder in Android Studio (File → Open). On first open, Studio asks
   to download the Android SDK. Accept that.
2. Turn on USB debugging on the phone (Settings → About phone → tap *Build
   number* 7 times, then Developer options → USB debugging). Plug the phone in.
3. Press **Run** (▶) in Android Studio.

To copy an APK to the phone yourself instead, use Build → Build Bundle(s) / APK(s)
→ Build APK(s), then open `app/build/outputs/apk/debug/app-debug.apk` on the phone.

## First run

1. Open **Floating Wi-Fi** and tap **Allow "Display over other apps"**. Turn
   the switch on, then go back.
2. Tap **Start floating button**. If Android asks to allow notifications, allow
   them, because the notification is how you hide the button.

## Notes

- **Why the app targets Android 9 (API 28):** since Android 10, Google only
  lets apps that target API 28 or lower turn Wi-Fi on and off directly. Newer
  apps can only open a Wi-Fi settings panel. Because of this, Android may say
  the app was "built for an older version of Android". That warning is
  expected, and the app can't be published on the Play Store. If a phone
  still blocks the direct toggle, the button opens the Wi-Fi panel instead.
- **Mobile data:** turning Wi-Fi off only cuts the connection if mobile data
  is also off. Otherwise the phone switches to mobile data and the ad still
  loads. Turn mobile data off for the game in Settings, or keep mobile data
  off while you play.
