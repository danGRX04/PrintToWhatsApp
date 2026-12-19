package com.printtowhatsapp.app;

import android.content.Intent;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.print.PrintAttributes;
import android.print.PrinterCapabilitiesInfo;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.printservice.PrintDocument;
import android.printservice.PrintJob;
import android.printservice.PrintService;
import android.printservice.PrinterDiscoverySession;
import android.widget.Toast;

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
        sharePdfToWhatsApp(outFile);
    }

    private void sharePdfToWhatsApp(File pdfFile) {
        Uri pdfUri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".fileprovider",
                pdfFile
        );

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("application/pdf");
        shareIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            if (getPackageManager().getLaunchIntentForPackage("com.whatsapp") != null) {
                shareIntent.setPackage("com.whatsapp");
                startActivity(shareIntent);
            } else if (getPackageManager().getLaunchIntentForPackage("com.whatsapp.w4b") != null) {
                shareIntent.setPackage("com.whatsapp.w4b");
                startActivity(shareIntent);
            } else {
                Intent chooser = Intent.createChooser(shareIntent, "Compartir PDF con");
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(chooser);
            }
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir WhatsApp automaticamente", Toast.LENGTH_LONG).show();
        }
    }
}
