import { registerPlugin, Capacitor } from '@capacitor/core';
type PairedDevice={name:string;address:string};
interface NativePrinter {
 requestBluetoothPermissions():Promise<{granted:boolean;message?:string}>;
 listPaired():Promise<{devices:PairedDevice[]}>;
 connect(options:{address:string}):Promise<void>;
 disconnect():Promise<void>;
 write(options:{data:string}):Promise<void>;
 tcpPrint(options:{host:string;port:number;data:string}):Promise<void>;
 getIncomingDocument():Promise<{base64?:string;mimeType?:string;name?:string}>;
 requestPrintNotifications():Promise<void>;
 updatePrintNotification(options:{message:string}):Promise<void>;
 clearPrintNotification():Promise<void>;
}
const Native=registerPlugin<NativePrinter>('ThermalPrinter');
export const isNativeAndroid=()=>Capacitor.isNativePlatform()&&Capacitor.getPlatform()==='android';
export async function requestBluetoothPermissions(){if(!isNativeAndroid())throw new Error('Bluetooth SPP hanya tersedia pada APK Android.');try{const r=await Native.requestBluetoothPermissions();if(!r.granted)throw new Error('denied');}catch(e){throw new Error('Izin Nearby devices / Perangkat di sekitar belum diberikan. Izinkan Bluetooth saat dialog muncul atau aktifkan izin Perangkat di sekitar pada Pengaturan aplikasi.');}}
export async function listPaired():Promise<PairedDevice[]>{await requestBluetoothPermissions();const r=await Native.listPaired();return r.devices||[];}
export async function connect(address:string){await requestBluetoothPermissions();await Native.connect({address});}
export async function disconnect(){await Native.disconnect();}
export async function writeTspl(data:Uint8Array){const binary=Array.from(data,b=>String.fromCharCode(b)).join('');const encoded=btoa(binary);await Native.write({data:encoded});}
export async function tcpPrint(host:string,port:number,data:Uint8Array){const binary=Array.from(data,b=>String.fromCharCode(b)).join('');await Native.tcpPrint({host,port,data:btoa(binary)});}

export async function getIncomingDocument(){if(!isNativeAndroid())return {};return Native.getIncomingDocument();}
export async function requestPrintNotifications(){if(isNativeAndroid())await Native.requestPrintNotifications();}
export async function updatePrintNotification(message:string){if(isNativeAndroid())await Native.updatePrintNotification({message});}
export async function clearPrintNotification(){if(isNativeAndroid())await Native.clearPrintNotification();}
