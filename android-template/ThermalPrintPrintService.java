package com.rakitlabs.thermalprintstudio;

import android.content.Intent;
import android.os.ParcelFileDescriptor;
import android.printservice.PrintJob;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.print.PrintAttributes;
import android.printservice.PrintService;
import android.printservice.PrinterDiscoverySession;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Collections;

public class ThermalPrintPrintService extends PrintService {
  @Override protected PrinterDiscoverySession onCreatePrinterDiscoverySession() { return new Discovery(); }
  private Intent createPreviewIntent(File file) {
    Intent intent = new Intent(this, MainActivity.class);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    intent.putExtra("thermalprint_file_path", file.getAbsolutePath());
    intent.putExtra("thermalprint_mime", "application/pdf");
    intent.putExtra("thermalprint_name", "print-job.pdf");
    return intent;
  }

  private void showPrintReadyNotification(Intent launchIntent) {
    android.app.NotificationManager manager = (android.app.NotificationManager)
      getSystemService(android.content.Context.NOTIFICATION_SERVICE);
    if (manager == null) return;
    final String channelId = "thermal_print_ready";
    if (android.os.Build.VERSION.SDK_INT >= 26) {
      android.app.NotificationChannel channel = new android.app.NotificationChannel(
        channelId, "Dokumen siap dicetak", android.app.NotificationManager.IMPORTANCE_HIGH);
      channel.setDescription("Dokumen dari dialog cetak Android siap dibuka.");
      channel.enableVibration(true);
      manager.createNotificationChannel(channel);
    }
    int flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
    if (android.os.Build.VERSION.SDK_INT >= 23) flags |= android.app.PendingIntent.FLAG_IMMUTABLE;
    android.app.PendingIntent contentIntent = android.app.PendingIntent.getActivity(this, 7401, launchIntent, flags);
    android.app.Notification.Builder builder = android.os.Build.VERSION.SDK_INT >= 26
      ? new android.app.Notification.Builder(this, channelId)
      : new android.app.Notification.Builder(this);
    builder.setSmallIcon(getApplicationInfo().icon)
      .setContentTitle("ThermalPrint Studio")
      .setContentText("Ketuk untuk cetak label di ThermalPrint Studio")
      .setStyle(new android.app.Notification.BigTextStyle().bigText("Ketuk untuk cetak label di ThermalPrint Studio"))
      .setCategory(android.app.Notification.CATEGORY_MESSAGE)
      .setPriority(android.app.Notification.PRIORITY_MAX)
      .setAutoCancel(true)
      .setContentIntent(contentIntent);
    if (android.os.Build.VERSION.SDK_INT >= 34 && manager.canUseFullScreenIntent()) {
      builder.setFullScreenIntent(contentIntent, true);
    }
    if (android.os.Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
      manager.notify(7401, builder.build());
    }
  }

  @Override protected void onPrintJobQueued(PrintJob job) {
    try {
      job.start();
      File file = new File(getCacheDir(), "incoming-print-" + System.currentTimeMillis() + ".pdf");
      try (ParcelFileDescriptor pfd = job.getDocument().getData();
           InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd);
           FileOutputStream out = new FileOutputStream(file)) {
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        out.flush();
      }
      Intent launch = createPreviewIntent(file);
      // Android 10+ may defer this background activity launch; the notification is the one-tap fallback.
      try { startActivity(launch); } catch (Exception ignored) { }
      showPrintReadyNotification(launch);
      job.complete();
    } catch (Exception e) {
      job.fail("Gagal menyerahkan PDF: " + e.getMessage());
    }
  }
  @Override protected void onRequestCancelPrintJob(PrintJob job) { job.cancel(); }
  private final class Discovery extends PrinterDiscoverySession {
    private PrinterInfo buildReadyPrinter() {
      PrinterId id = generatePrinterId("thermalprint-studio");
      PrintAttributes.MediaSize a6 = PrintAttributes.MediaSize.ISO_A6;
      PrintAttributes.MediaSize mm70x50 = new PrintAttributes.MediaSize("thermal_70x50", "70 × 50 mm", 2756, 1969);
      PrintAttributes.MediaSize mm100x150 = new PrintAttributes.MediaSize("thermal_100x150", "100 × 150 mm", 3937, 5906);
      PrintAttributes.MediaSize mm40x30 = new PrintAttributes.MediaSize("thermal_40x30", "40 × 30 mm", 1575, 1181);
      PrintAttributes.MediaSize inch3x3 = new PrintAttributes.MediaSize("thermal_3x3", "3 × 3 in", 3000, 3000);
      PrintAttributes.Resolution dpi203 = new PrintAttributes.Resolution("thermal_203dpi", "203 dpi", 203, 203);
      android.print.PrinterCapabilitiesInfo capabilities = new android.print.PrinterCapabilitiesInfo.Builder(id)
        .addMediaSize(a6, true).addMediaSize(mm70x50, false).addMediaSize(mm100x150, false)
        .addMediaSize(mm40x30, false).addMediaSize(inch3x3, false)
        .addResolution(dpi203, true)
        .setColorModes(PrintAttributes.COLOR_MODE_MONOCHROME, PrintAttributes.COLOR_MODE_MONOCHROME)
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS).build();
      return new PrinterInfo.Builder(id, "ThermalPrint Studio", PrinterInfo.STATUS_IDLE)
        .setDescription("Siap menerima dokumen · A6, 70×50, 100×150, 40×30 mm, dan 3×3 in")
        .setCapabilities(capabilities).build();
    }
    private void publishReadyPrinter() { addPrinters(Collections.singletonList(buildReadyPrinter())); }
    @Override public void onStartPrinterDiscovery(java.util.List<PrinterId> priority) { publishReadyPrinter(); }
    @Override public void onStopPrinterDiscovery() {}
    @Override public void onValidatePrinters(java.util.List<PrinterId> ids) { publishReadyPrinter(); }
    @Override public void onStartPrinterStateTracking(PrinterId id) { publishReadyPrinter(); }
    @Override public void onStopPrinterStateTracking(PrinterId id) {}
    @Override public void onDestroy() {}
  }
}
}