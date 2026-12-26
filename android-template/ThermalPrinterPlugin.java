import java.io.OutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.PackageManager;
import androidx.core.content.ContextCompat;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(
    name = "ThermalPrinter",
    permissions = {
        @Permission(alias = "bluetooth", strings = { Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN }),
        @Permission(alias = "legacyLocation", strings = { Manifest.permission.ACCESS_FINE_LOCATION }),
        @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS })
    }
)
public class ThermalPrinterPlugin extends Plugin {
    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private BluetoothSocket socket;

    @PluginMethod
    public void requestBluetoothPermissions(PluginCall call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (getPermissionState("bluetooth") == PermissionState.GRANTED) { JSObject r=new JSObject(); r.put("granted",true); call.resolve(r); }
            else requestPermissionForAlias("bluetooth", call, "bluetoothPermissionResult");
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (getPermissionState("legacyLocation") == PermissionState.GRANTED) { JSObject r=new JSObject(); r.put("granted",true); call.resolve(r); }
            else requestPermissionForAlias("legacyLocation", call, "locationPermissionResult");
        } else { JSObject r=new JSObject(); r.put("granted",true); call.resolve(r); }
    }

    @PermissionCallback
    private void bluetoothPermissionResult(PluginCall call) {
        boolean granted = getPermissionState("bluetooth") == PermissionState.GRANTED;
        JSObject r=new JSObject(); r.put("granted",granted);
        if (granted) call.resolve(r); else call.reject("Izin Nearby devices / Perangkat di sekitar ditolak. Aktifkan izin Bluetooth di pengaturan aplikasi.");
    }

    @PermissionCallback
    private void locationPermissionResult(PluginCall call) {
        boolean granted = getPermissionState("legacyLocation") == PermissionState.GRANTED;
        JSObject r=new JSObject(); r.put("granted",granted);
        if (granted) call.resolve(r); else call.reject("Izin lokasi diperlukan untuk pemindaian Bluetooth pada Android versi lama.");
    }

    private boolean hasBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return getPermissionState("bluetooth") == PermissionState.GRANTED;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) return getPermissionState("legacyLocation") == PermissionState.GRANTED;
        return true;
    }

    @PluginMethod
    public void listPaired(PluginCall call) {
        if (!hasBluetoothPermission()) { call.reject("Izin Nearby devices / Perangkat di sekitar belum diberikan. Tekan Cari perangkat paired lalu izinkan."); return; }
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) { call.reject("HP tidak mendukung Bluetooth."); return; }
            Set<BluetoothDevice> paired = adapter.getBondedDevices();
            JSArray devices = new JSArray();
            for (BluetoothDevice d : paired) {
                JSObject item = new JSObject();
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || getPermissionState("bluetooth") == PermissionState.GRANTED) {
                    item.put("name", d.getName()); item.put("address", d.getAddress()); devices.put(item);
                }
            }
            JSObject result = new JSObject(); result.put("devices", devices); call.resolve(result);
        } catch (SecurityException e) { call.reject("Android menolak izin Bluetooth. Izinkan Nearby devices / Perangkat di sekitar.", e); }
    }

    @PluginMethod
    public void connect(PluginCall call) {
        if (!hasBluetoothPermission()) { call.reject("Izin Nearby devices / Perangkat di sekitar belum diberikan."); return; }
        String address=call.getString("address");
        if (address == null) { call.reject("Alamat Bluetooth kosong."); return; }
        executor.execute(() -> {
            try {
                BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
                BluetoothDevice device=adapter.getRemoteDevice(address);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && getPermissionState("bluetooth") != PermissionState.GRANTED) { call.reject("Izin Nearby devices belum diberikan."); return; }
                if (adapter.isDiscovering()) adapter.cancelDiscovery();
                BluetoothSocket candidate=device.createRfcommSocketToServiceRecord(SPP_UUID);
                candidate.connect(); socket=candidate; call.resolve();
            } catch (Exception e) { call.reject("Gagal menghubungkan printer SPP: "+e.getMessage(), e); }
        });
    }

    @PluginMethod
    public void disconnect(PluginCall call) {
        try { if(socket!=null){socket.close();socket=null;} call.resolve(); }
        catch(Exception e){call.reject("Gagal memutus Bluetooth: "+e.getMessage(),e);}
    }

    @PluginMethod
    public void write(PluginCall call) {
        String encoded=call.getString("data");
        if(socket==null||!socket.isConnected()){call.reject("Printer Bluetooth belum terhubung.");return;}
        executor.execute(() -> {
            try { byte[] bytes=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT); OutputStream out=socket.getOutputStream(); out.write(bytes); out.flush(); call.resolve(); }
            catch(Exception e){call.reject("Gagal mengirim data TSPL: "+e.getMessage(),e);}
        });
    }

    @PluginMethod
    public void tcpPrint(PluginCall call) {
        String host=call.getString("host"); int port=call.getInt("port",9100); String encoded=call.getString("data");
        if(host==null||host.trim().isEmpty()){call.reject("IP Address printer wajib diisi.");return;}
        executor.execute(() -> {
            try(Socket tcp=new Socket()){
                tcp.connect(new InetSocketAddress(host.trim(),port),8000);
                tcp.setSoTimeout(10000);
                byte[] bytes=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
                OutputStream out=tcp.getOutputStream();out.write(bytes);out.flush();
                JSObject result=new JSObject();result.put("sentBytes",bytes.length);call.resolve(result);
            }catch(Exception e){call.reject("Gagal mengirim TSPL ke printer jaringan: "+e.getMessage(),e);}
        });
    }
    @PluginMethod public void getIncomingDocument(PluginCall call) {
        try {
            Intent intent=getActivity().getIntent(); String path=intent.getStringExtra("thermalprint_file_path");
            String mime=intent.getStringExtra("thermalprint_mime"); String name=intent.getStringExtra("thermalprint_name"); InputStream in=null;
            if(path!=null) in=new FileInputStream(path); else {
                Uri uri=intent.getData();
                if(uri==null && Intent.ACTION_SEND.equals(intent.getAction())) { Object stream=intent.getParcelableExtra(Intent.EXTRA_STREAM); if(stream instanceof Uri) uri=(Uri)stream; }
                if(uri!=null) in=getContext().getContentResolver().openInputStream(uri); if(mime==null) mime=intent.getType();
            }
            if(in==null){call.resolve(new JSObject());return;} ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] b=new byte[8192]; int n;
            while((n=in.read(b))!=-1) out.write(b,0,n); in.close();
            JSObject r=new JSObject(); r.put("base64",android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP));
            r.put("mimeType",mime==null?"application/pdf":mime); r.put("name",name==null?"dokumen":name);
            intent.removeExtra("thermalprint_file_path"); call.resolve(r);
        } catch(Exception e){call.reject("Gagal membuka dokumen Android: "+e.getMessage(),e);}
    }
    @PluginMethod public void requestPrintNotifications(PluginCall call) {
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(getContext(),Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) requestPermissionForAlias("notifications",call,"notificationPermissionResult"); else call.resolve();
    }
    @PermissionCallback private void notificationPermissionResult(PluginCall call){call.resolve();}
    @PluginMethod public void updatePrintNotification(PluginCall call) {
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(getContext(),Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){call.resolve();return;}
        String msg=call.getString("message","Mencetak dokumen…"); NotificationManager nm=(NotificationManager)getContext().getSystemService(android.content.Context.NOTIFICATION_SERVICE);
        if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel("thermal_print","Progres cetak",NotificationManager.IMPORTANCE_LOW));
        Notification.Builder nb=Build.VERSION.SDK_INT>=26?new Notification.Builder(getContext(),"thermal_print"):new Notification.Builder(getContext());
        nm.notify(7319,nb.setSmallIcon(getContext().getApplicationInfo().icon).setContentTitle("ThermalPrint Studio").setContentText(msg).setOngoing(true).build()); call.resolve();
    }
    @PluginMethod public void clearPrintNotification(PluginCall call){((NotificationManager)getContext().getSystemService(android.content.Context.NOTIFICATION_SERVICE)).cancel(7319);call.resolve();}
}
