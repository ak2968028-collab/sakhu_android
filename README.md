# Sakhu Wood — Android app (Flutter)

Flutter port of the `sakhu` Next.js web app: frame drawer, single-wood
calculator, quotation with A4 PDF / WhatsApp share, photo catalogue, and shop map.

## Build the APK

Toolchain lives in `~/development` (Flutter, JDK 21, Android SDK):

```bash
export PATH=~/development/flutter/bin:~/development/jdk21/bin:$PATH
export JAVA_HOME=~/development/jdk21 ANDROID_HOME=~/development/android-sdk

flutter pub get
flutter build apk --release --target-platform android-arm64   # -> build/app/outputs/flutter-apk/app-release.apk
```

Install on a phone connected over USB (USB debugging on): `flutter install` or
`adb install -r build/app/outputs/flutter-apk/app-release.apk`.

## Where things are

| Web (sakhu)                         | Flutter (here)                          |
|-------------------------------------|-----------------------------------------|
| `src/data/shop.ts`                  | `lib/data/shop.dart`                    |
| `src/lib/timber.ts`                 | `lib/services/timber.dart`              |
| `src/context/QuotationContext.tsx`  | `lib/state/app_state.dart`              |
| `AppShell.tsx`                      | `lib/screens/shell.dart`                |
| `HomeDashboard.tsx`                 | `lib/screens/home_screen.dart`          |
| `app/draw/page.tsx`                 | `lib/screens/draw_screen.dart`          |
| `ManualFrameDrawer.tsx`             | `lib/widgets/frame_drawer.dart`         |
| `QuotationBuilder.tsx`              | `lib/screens/quotation_screen.dart`     |
| Print view + `FrameElevationSvg`    | `lib/services/quotation_pdf.dart`       |
| `ShopGallery.tsx` / photos page     | `lib/screens/photos_screen.dart`        |
| location page                       | `lib/screens/location_screen.dart`      |

Catalogue photos: drop JPGs into `assets/catalogue/` and rebuild — they are
picked up automatically. (Resize large photos first to keep the APK small.)

## Before publishing on Play Store

The release build is currently signed with the debug key. Create an upload
keystore and configure `signingConfigs` in `android/app/build.gradle.kts`.
