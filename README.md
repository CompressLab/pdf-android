# Image to PDF for Android

This is a small Android WebView wrapper around the existing image-to-PDF page.

## Open and build

Open the `android` folder in Android Studio and run the `app` configuration on an emulator or device. The project uses Android Gradle Plugin 8.7.3, Gradle 8.9, Java 17, and Android SDK 35. Build a debug APK with `.\gradlew.bat :app:assembleDebug`.

The app opens the bundled `app/src/main/assets/index.html`, uses Android's document picker for image selection, and asks where to save generated PDFs.

The existing page loads Fabric.js, jsPDF, SortableJS, CropperJS, and PDF.js from public CDNs, so an internet connection is required to load those libraries.
