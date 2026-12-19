package com.printtowhatsapp.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.print.PrintAttributes;
import android.print.PrinterCapabilitiesInfo;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.printservice.PrintDocument;
import android.printservice.PrintJob;
import android.printservice.PrintService;
import android.printservice.PrinterDiscoverySession;
import android.provider.Settings;

import androidx.core.app.NotificationCompat;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

public class WhatsAppPrintService extends PrintService {

    private static final String PRINTER_LOCAL_ID = "whatsapp_pdf_printer";

    @Override
    protected PrinterDiscoverySession onCreatePrinterDiscoverySession() {
        return new PrinterDiscoverySession() {

            @Override
            public void onStartPrinterDiscovery(List<PrinterId> priorityList) {
                addPrinters(Collections.singletonList(buildVirtualPrinter()));
            }

            @Override
            public void onStopPrinterDiscovery() {
            }

            @Override
            public void onValidatePrinters(List<PrinterId> printerIds) {
                addPrinters(Collections.singletonList(buildVirtualPrinter()));
            }

            @Override
            public void onStartPrinterStateTracking(PrinterId printerId) {
                addPrinters(Collections.singletonList(buildVirtualPrinter()));
            }

            @Override
            public void onStopPrinterStateTracking(PrinterId printerId) {
            }

            @Override
            public void onDestroy() {
            }
        };
    }

    private PrinterInfo buildVirtualPrinter() {
        PrinterId printerId = generatePrinterId(PRINTER_LOCAL_ID);
        PrinterCapabilitiesInfo capabilities = new PrinterCapabilitiesInfo.Builder(printerId)
                .addMediaSize(PrintAttributes.MediaSize.ISO_A4, true)
                .addMediaSize(PrintAttributes.MediaSize.NA_LETTER, false)
                .addResolution(new PrintAttributes.Resolution("pdf_300", "PDF 300 DPI", 300, 300), true)
                .setColorModes(
                        PrintAttributes.COLOR_MODE_COLOR | PrintAttributes.COLOR_MODE_MONOCHROME,
                        PrintAttributes.COLOR_MODE_COLOR)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build();

        return new PrinterInfo.Builder(printerId, "Enviar a WhatsApp (PDF)", PrinterInfo.STATUS_IDLE)
                .setDescription("Genera un PDF local y abre WhatsApp")
                .setCapabilities(capabilities)
                .build();
    }

    @Override
    protected void onRequestCancelPrintJob(PrintJob printJob) {
        printJob.cancel();
    }

    @Override
    protected void onPrintJobQueued(PrintJob printJob) {
        if (printJob.isQueued()) {
            printJob.start();
        }

        PrintDocument document = printJob.getDocument();
        if (document == null) {
            printJob.fail("No se recibio el documento");
            return;
        }

        ParcelFileDescriptor pfd = document.getData();
        if (pfd == null) {
            printJob.fail("No se pudo leer el PDF");
            return;
        }

        File pdfDir = new File(getCacheDir(), "pdfs");
        if (!pdfDir.exists()) {
            pdfDir.mkdirs();
        }

        // Eliminar PDFs temporales anteriores para mantener privacidad y espacio libre
        File[] oldFiles = pdfDir.listFiles();
        if (oldFiles != null) {
            for (File oldFile : oldFiles) {
                oldFile.delete();
            }
        }

        String rawName = printJob.getInfo().getLabel();
        if (rawName == null || rawName.trim().isEmpty()) {
            rawName = "correo";
        }
        String safeName = rawName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!safeName.toLowerCase().endsWith(".pdf")) {
            safeName = safeName + ".pdf";
        }

        File outFile = new File(pdfDir, safeName);

        try (FileInputStream in = new FileInputStream(pfd.getFileDescriptor());
             FileOutputStream out = new FileOutputStream(outFile)) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) > 0) {
                out.write(buffer, 0, len);
            }
            out.flush();
        } catch (IOException e) {
            printJob.fail("Error al guardar el PDF");
            return;
        } finally {
            try {
                pfd.close();
            } catch (IOException ignored) {
            }
        }

        printJob.complete();
        openWhatsAppOrNotify(outFile);
    }

    private void openWhatsAppOrNotify(File pdfFile) {
        Uri pdfUri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".fileprovider",
                pdfFile
        );

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("application/pdf");
        shareIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);

        boolean hasWhatsApp = false;
        if (getPackageManager().getLaunchIntentForPackage("com.whatsapp") != null) {
            shareIntent.setPackage("com.whatsapp");
            hasWhatsApp = true;
        } else if (getPackageManager().getLaunchIntentForPackage("com.whatsapp.w4b") != null) {
            shareIntent.setPackage("com.whatsapp.w4b");
            hasWhatsApp = true;
        }

        Intent targetIntent = hasWhatsApp
                ? shareIntent
                : Intent.createChooser(shareIntent, "Compartir PDF con");
        targetIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);

        if (Settings.canDrawOverlays(this)) {
            try {
                startActivity(targetIntent);
                return;
            } catch (Exception ignored) {
            }
        }

        showNotificationForWhatsApp(targetIntent);
    }

    private void showNotificationForWhatsApp(Intent targetIntent) {
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                targetIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = "print_to_whatsapp_channel";

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    "Envio de PDFs a WhatsApp",
                    NotificationManager.IMPORTANCE_HIGH
            );
            manager.createNotificationChannel(channel);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentTitle("PDF listo para enviar")
                .setContentText("Toca aqui para compartir el documento en WhatsApp")
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        manager.notify(1, builder.build());
    }
}
