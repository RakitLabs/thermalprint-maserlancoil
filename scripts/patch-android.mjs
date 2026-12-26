import fs from 'node:fs';
import path from 'node:path';
const manifestPath='android/app/src/main/AndroidManifest.xml';
let manifest=fs.readFileSync(manifestPath,'utf8');
const permissions=[
['android.permission.BLUETOOTH','<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />'],
['android.permission.BLUETOOTH_ADMIN','<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />'],
['android.permission.BLUETOOTH_CONNECT','<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />'],
['android.permission.BLUETOOTH_SCAN','<uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />'],
['android.permission.ACCESS_FINE_LOCATION','<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />'],
['android.permission.INTERNET','<uses-permission android:name="android.permission.INTERNET" />'],
['android.permission.POST_NOTIFICATIONS','<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />']];
for(const [name,line] of permissions) if(!manifest.includes('android:name="'+name+'"')) manifest=manifest.replace('<application','    '+line+'\n    <application');
const activity=manifest.match(/<activity[\s\S]*?<\/activity>/);
if(activity && !activity[0].includes('android.intent.action.SEND')) {
 const filters='\n            <intent-filter><action android:name="android.intent.action.SEND"/><category android:name="android.intent.category.DEFAULT"/><data android:mimeType="application/pdf"/><data android:mimeType="image/*"/></intent-filter>'+
 '\n            <intent-filter><action android:name="android.intent.action.VIEW"/><category android:name="android.intent.category.DEFAULT"/><category android:name="android.intent.category.BROWSABLE"/><data android:scheme="content" android:mimeType="application/pdf"/><data android:scheme="content" android:mimeType="image/*"/><data android:scheme="file" android:mimeType="application/pdf"/><data android:scheme="file" android:mimeType="image/*"/></intent-filter>';
 manifest=manifest.replace(activity[0],activity[0].replace('</activity>',filters+'\n        </activity>'));
}
if(!manifest.includes('ThermalPrintPrintService')) manifest=manifest.replace('</application>','    <service android:name=".ThermalPrintPrintService" android:label="ThermalPrint Studio" android:permission="android.permission.BIND_PRINT_SERVICE" android:exported="true"><intent-filter><action android:name="android.printservice.PrintService"/></intent-filter><meta-data android:name="android.printservice" android:resource="@xml/thermal_print_service"/></service>\n    </application>');
fs.writeFileSync(manifestPath,manifest);
const javaDir='android/app/src/main/java/com/rakitlabs/thermalprintstudio'; fs.mkdirSync(javaDir,{recursive:true});
let plugin=fs.readFileSync('android-template/ThermalPrinterPlugin.java','utf8');
if(!plugin.startsWith('package ')) plugin='package com.rakitlabs.thermalprintstudio;\n\n'+plugin;
if(!plugin.includes('import com.getcapacitor.PermissionState;')) plugin=plugin.replace('import com.getcapacitor.Plugin;','import com.getcapacitor.Plugin;\nimport com.getcapacitor.PermissionState;');
fs.writeFileSync(path.join(javaDir,'ThermalPrinterPlugin.java'),plugin);
fs.copyFileSync('android-template/ThermalPrintPrintService.java',path.join(javaDir,'ThermalPrintPrintService.java'));
fs.writeFileSync(path.join(javaDir,'MainActivity.java'),"package com.rakitlabs.thermalprintstudio;\n\nimport android.os.Bundle;\nimport android.content.Intent;\nimport com.getcapacitor.BridgeActivity;\n\npublic class MainActivity extends BridgeActivity {\n    @Override public void onCreate(Bundle savedInstanceState) {\n        registerPlugin(ThermalPrinterPlugin.class);\n        super.onCreate(savedInstanceState);\n    }\n    @Override protected void onNewIntent(Intent intent) {\n        super.onNewIntent(intent);\n        setIntent(intent);
        if (getBridge() != null) getBridge().triggerWindowJSEvent("thermalprint-incoming", "{}");\n    }\n}");
fs.mkdirSync('android/app/src/main/res/xml',{recursive:true});
fs.copyFileSync('android-template/thermal_print_service.xml','android/app/src/main/res/xml/thermal_print_service.xml');
console.log('Android PrintService, PDF/image share targets and notifications patched.');