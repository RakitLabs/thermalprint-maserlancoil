declare global { interface Window { bluetoothSerial?: any } }
export const bluetoothAvailable=()=>!!window.bluetoothSerial;
export function listPaired():Promise<any[]>{return new Promise((resolve,reject)=>{const b=window.bluetoothSerial;if(!b)return reject(new Error('Bluetooth SPP plugin belum tersedia. Jalankan aplikasi Android.'));b.list(resolve,reject);});}
export function connect(address:string):Promise<void>{return new Promise((resolve,reject)=>window.bluetoothSerial.connect(address,resolve,reject));}
export function disconnect():Promise<void>{return new Promise(resolve=>window.bluetoothSerial?.disconnect(resolve,resolve));}
export function writeTspl(data:string):Promise<void>{return new Promise((resolve,reject)=>window.bluetoothSerial.write(data,resolve,reject));}
