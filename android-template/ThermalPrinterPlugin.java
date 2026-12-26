import java.io.OutputStream;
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
        @Permission(alias = "legacyLocation", strings = { Manifest.permission.ACCESS_FINE_LOCATION })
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
}
