import fs from 'node:fs';
import path from 'node:path';

const manifestPath = 'android/app/src/main/AndroidManifest.xml';
let manifest = fs.readFileSync(manifestPath, 'utf8');
const permissions = [
  '    <uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />',
  '    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />',
  '    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />',
  '    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />',
  '    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />',
  '    <uses-permission android:name="android.permission.INTERNET" />'
];
for (const permission of permissions) {
  const name = permission.match(/android:name="([^"]+)"/)[1];
  if (!manifest.includes(name)) manifest = manifest.replace('<application', permission + '\n    <application');
}
fs.writeFileSync(manifestPath, manifest);

const javaDir = 'android/app/src/main/java/com/rakitlabs/thermalprintstudio';
fs.mkdirSync(javaDir, { recursive: true });
let plugin = fs.readFileSync('android-template/ThermalPrinterPlugin.java', 'utf8');
if (!plugin.startsWith('package com.rakitlabs.thermalprintstudio;')) {
  plugin = 'package com.rakitlabs.thermalprintstudio;\n\n' + plugin;
}
if (!plugin.includes('import com.getcapacitor.PermissionState;')) {
  plugin = plugin.replace('import com.getcapacitor.PermissionCallback;', 'import com.getcapacitor.PermissionCallback;\nimport com.getcapacitor.PermissionState;');
}
fs.writeFileSync(path.join(javaDir, 'ThermalPrinterPlugin.java'), plugin);

const mainPath = path.join(javaDir, 'MainActivity.java');
let main = fs.readFileSync(mainPath, 'utf8');
if (!main.includes('registerPlugin(ThermalPrinterPlugin.class)')) {
  main = main.replace('super.onCreate(savedInstanceState);', 'registerPlugin(ThermalPrinterPlugin.class);\n        super.onCreate(savedInstanceState);');
}
fs.writeFileSync(mainPath, main);
console.log('Android permissions and native Bluetooth/TCP printer plugin registered.');
