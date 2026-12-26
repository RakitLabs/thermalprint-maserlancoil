import fs from 'node:fs';
import path from 'node:path';

const manifestPath='android/app/src/main/AndroidManifest.xml';
const manifest=fs.readFileSync(manifestPath,'utf8');
const permissions=[
 '    <uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />',
 '    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />',
 '    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />',
 '    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />',
 '    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />',\n '    <uses-permission android:name="android.permission.INTERNET" />'
];
let updated=manifest;
for(const p of permissions){const name=p.match(/android:name="([^"]+)"/)[1];if(!updated.includes(name))updated=updated.replace('<application',p+'\n    <application');}
fs.writeFileSync(manifestPath,updated);

const javaDir='android/app/src/main/java/com/rakitlabs/thermalprintstudio';
fs.mkdirSync(javaDir,{recursive:true});
let plugin=fs.readFileSync('android-template/ThermalPrinterPlugin.java','utf8');
if(!plugin.includes('import com.getcapacitor.PermissionState;'))plugin=plugin.replace('import com.getcapacitor.PermissionCallback;','import com.getcapacitor.PermissionCallback;\nimport com.getcapacitor.PermissionState;');
fs.writeFileSync(path.join(javaDir,'ThermalPrinterPlugin.java'),plugin);

const mainPath=path.join(javaDir,'MainActivity.java');
let main=fs.readFileSync(mainPath,'utf8');
if(!main.includes('registerPlugin(ThermalPrinterPlugin.class)')){
 main=main.replace('super.onCreate(savedInstanceState);','registerPlugin(ThermalPrinterPlugin.class);\n        super.onCreate(savedInstanceState);');
}
fs.writeFileSync(mainPath,main);
console.log('Android manifest permissions and ThermalPrinter native plugin registered.');
