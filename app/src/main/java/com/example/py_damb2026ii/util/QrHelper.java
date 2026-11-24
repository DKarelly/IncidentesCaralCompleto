package com.example.py_damb2026ii.util;

import android.content.Context;
import android.widget.Toast;

import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

/**
 * QrHelper
 * Utilidad de escaneo de códigos QR mediante Google ML Kit Code Scanner API (GmsBarcodeScanning).
 * Proporciona una interfaz simplificada sin requerir permisos de cámara complejos ni vistas personalizadas.
 */
public class QrHelper {

    /** Callback para notificar los eventos del escáner QR. */
    public interface OnQrScannedListener {
        void onScanned(String rawValue);
        void onError(Exception e);
        void onCancelled();
    }

    /** Lanza el módulo de escaneo de código QR en pantalla completa de Google Play Services. */
    public static void escanearQr(Context context, OnQrScannedListener listener) {
        if (context == null) return;

        GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build();

        GmsBarcodeScanner scanner = GmsBarcodeScanning.getClient(context, options);

        scanner.startScan()
                .addOnSuccessListener(barcode -> {
                    String rawValue = barcode.getRawValue();
                    if (rawValue != null && !rawValue.isEmpty()) {
                        if (listener != null) {
                            listener.onScanned(rawValue);
                        }
                    } else {
                        Toast.makeText(context, "No se pudo leer el código QR", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnCanceledListener(() -> {
                    Toast.makeText(context, "Escaneo cancelado", Toast.LENGTH_SHORT).show();
                    if (listener != null) {
                        listener.onCancelled();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(context, "Error al escanear QR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    if (listener != null) {
                        listener.onError(e);
                    }
                });
    }
}
