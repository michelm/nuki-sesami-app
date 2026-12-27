package com.example.nuki_sesami_app.ui.misc

import android.content.Context
import com.example.nuki_sesami_app.R
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Launches Google Play Services Code Scanner (no CAMERA permission required) for QR setup codes.
 */
fun launchQrCodeScanner(context: Context, onScanned: (String) -> Unit, onError: (String) -> Unit) {
    try {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue
                if (!raw.isNullOrBlank()) {
                    onScanned(raw)
                } else {
                    onError(context.getString(R.string.settings_import_invalid))
                }
            }
            .addOnFailureListener { err ->
                onError(err.localizedMessage ?: context.getString(R.string.settings_import_qr_failed))
            }
    } catch (err: Exception) {
        onError(err.localizedMessage ?: context.getString(R.string.settings_import_qr_failed))
    }
}
