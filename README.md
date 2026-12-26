# ThermalPrint Studio

Android thermal-label printing app for PDF receipts and JPG/PNG images, designed for XPrinter XP-D4601B (203 DPI / 8 dots per mm).

## Stack
- Vite + React + TypeScript + Tailwind CSS
- Capacitor Android
- PDF.js for multi-page PDF rendering
- cordova-plugin-bluetooth-serial for Android Bluetooth Classic SPP
- TSPL monochrome raster output

## Build APK
Push to main or run the Build Android APK workflow manually. Download app-debug.apk from the workflow run's Artifacts section.

## Local development
```bash
npm install
npm run dev
```

Pair the printer in Android Bluetooth settings first. The app discovers paired Bluetooth Classic devices, connects using SPP, converts the label canvas to 1-bit raster at 8 dots/mm, and sends TSPL commands. Defaults: 70 × 50 mm label and 2 mm gap.
