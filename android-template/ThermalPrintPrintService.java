package com.rakitlabs.thermalprintstudio;

import android.content.Intent;
import android.os.ParcelFileDescriptor;
import android.printservice.PrintJob;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.printservice.PrintService;
import android.printservice.PrinterDiscoverySession;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Collections;

public class ThermalPrintPrintService extends PrintService {
  @Override protected PrinterDiscoverySession onCreatePrinterDiscoverySession() { return new Discovery(); }
  @Override protected void onPrintJobQueued(PrintJob job) {
    try {
      job.start();
      File file = new File(getCacheDir(), "incoming-print-" + System.currentTimeMillis() + ".pdf");
      ParcelFileDescriptor pfd = job.getDocument().getData();
      InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd);
      FileOutputStream out = new FileOutputStream(file);
      byte[] buffer = new byte[8192]; int n;
      while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
      out.flush(); out.close(); in.close();
      Intent launch = new Intent(this, MainActivity.class);
      launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
      launch.putExtra("thermalprint_file_path", file.getAbsolutePath());
      launch.putExtra("thermalprint_mime", "application/pdf");
      launch.putExtra("thermalprint_name", "print-job.pdf");
      startActivity(launch);
      job.complete();
    } catch (Exception e) { job.fail("Gagal menyerahkan PDF: " + e.getMessage()); }
  }
  @Override protected void onRequestCancelPrintJob(PrintJob job) { job.cancel(); }
  private final class Discovery extends PrinterDiscoverySession {
    @Override public void onStartPrinterDiscovery(java.util.List<PrinterId> priority) {
      PrinterId id = generatePrinterId("thermalprint-studio");
      PrinterInfo info = new PrinterInfo.Builder(id, "ThermalPrint Studio", PrinterInfo.STATUS_IDLE)
        .setDescription("Kirim PDF ke ThermalPrint Studio untuk cetak label thermal").build();
      addPrinters(Collections.singletonList(info));
    }
    @Override public void onStopPrinterDiscovery() {}
    @Override public void onValidatePrinters(java.util.List<PrinterId> ids) {}
    @Override public void onStartPrinterStateTracking(PrinterId id) {}
    @Override public void onStopPrinterStateTracking(PrinterId id) {}
    @Override public void onDestroy() {}
  }
}