package com.rusty.sofa.util

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Android removed any API for a normal app to read the currently-connected
 * network's password years ago (API 26+) - there's no way to auto-detect
 * "what wifi is this device on and what's its password" from app code, so
 * the SSID/password have to be entered once in Settings rather than
 * discovered automatically.
 *
 * The generated content follows the standard `WIFI:` URI scheme every
 * phone's camera app already recognizes for auto-joining a network from a
 * QR code (no custom app needed on the scanning side).
 */
fun wifiQrContent(ssid: String, password: String): String {
    fun escape(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")
    val security = if (password.isBlank()) "nopass" else "WPA"
    return "WIFI:T:$security;S:${escape(ssid)};${if (password.isNotBlank()) "P:${escape(password)};" else ""};"
}

/** Renders [content] as a black-on-white QR bitmap, [sizePx] square. zxing-core has no Android Bitmap helper, so BitMatrix -> Bitmap is done by hand here. */
fun renderQrBitmap(content: String, sizePx: Int): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
    for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
            bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
    return bitmap
}
