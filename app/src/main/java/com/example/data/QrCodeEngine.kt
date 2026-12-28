package com.example.data

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

enum class QrPayloadType(val label: String) {
    URL("URL"),
    TEXT("Text"),
    EMAIL("Email"),
    PHONE("Phone"),
    WIFI("Wi-Fi"),
    VCARD("Contact"),
}

enum class QrEcLevel(val code: String, val label: String, val zxing: ErrorCorrectionLevel) {
    L("L", "L (7%)", ErrorCorrectionLevel.L),
    M("M", "M (15%)", ErrorCorrectionLevel.M),
    Q("Q", "Q (25%)", ErrorCorrectionLevel.Q),
    H("H", "H (30%)", ErrorCorrectionLevel.H),
}

object QrCodeEngine {

    fun buildPayload(
        type: QrPayloadType,
        primary: String,
        secondary: String = "",
        tertiary: String = "",
        quaternary: String = "",
    ): String {
        val raw = primary.trim()
        return when (type) {
            QrPayloadType.URL -> raw
            QrPayloadType.TEXT -> primary
            QrPayloadType.EMAIL -> {
                val addr = raw
                if (addr.isBlank()) "" else buildString {
                    append("mailto:").append(addr)
                    val params = mutableListOf<String>()
                    if (secondary.isNotBlank()) params.add("subject=${encodeQuery(secondary)}")
                    if (tertiary.isNotBlank()) params.add("body=${encodeQuery(tertiary)}")
                    if (params.isNotEmpty()) append("?").append(params.joinToString("&"))
                }
            }
            QrPayloadType.PHONE -> if (raw.isBlank()) "" else "tel:$raw"
            QrPayloadType.WIFI -> {
                if (raw.isBlank()) "" else {
                    val security = tertiary.ifBlank { "WPA" }.uppercase()
                    val ssid = escapeWifi(raw)
                    val pass = escapeWifi(secondary)
                    if (security == "NOPASS") "WIFI:T:nopass;S:$ssid;;"
                    else "WIFI:T:$security;S:$ssid;P:$pass;;"
                }
            }
            QrPayloadType.VCARD -> {
                if (raw.isBlank()) "" else buildString {
                    appendLine("BEGIN:VCARD")
                    appendLine("VERSION:3.0")
                    appendLine("FN:$raw")
                    if (secondary.isNotBlank()) appendLine("TEL:$secondary")
                    if (tertiary.isNotBlank()) appendLine("EMAIL:$tertiary")
                    if (quaternary.isNotBlank()) appendLine("ORG:$quaternary")
                    append("END:VCARD")
                }
            }
        }
    }

    private fun escapeWifi(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace(":", "\\:")

    private fun encodeQuery(value: String): String = value
        .replace("%", "%25")
        .replace(" ", "%20")
        .replace("&", "%26")
        .replace("?", "%3F")
        .replace("=", "%3D")
        .replace("\n", "%0A")

    fun encodeMatrix(
        payload: String,
        sizePx: Int = 512,
        ecLevel: QrEcLevel = QrEcLevel.M,
        margin: Int = 2,
    ): BitMatrix {
        require(payload.isNotEmpty()) { "QR payload cannot be empty." }
        val safeSize = sizePx.coerceIn(128, 2048)
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ecLevel.zxing,
            EncodeHintType.MARGIN to margin.coerceIn(0, 8),
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        return QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, safeSize, safeSize, hints)
    }

    fun renderArgbPixels(
        matrix: BitMatrix,
        fgArgb: Int,
        bgArgb: Int,
    ): IntArray {
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        var offset = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                pixels[offset++] = if (matrix.get(x, y)) fgArgb else bgArgb
            }
        }
        return pixels
    }

    fun decodeArgbPixels(pixels: IntArray, width: Int, height: Int): String {
        val source = RGBLuminanceSource(width, height, pixels)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8",
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        )
        return MultiFormatReader().decode(bitmap, hints).text
    }

    fun matrixToSvg(
        matrix: BitMatrix,
        fgHex: String = "#000000",
        bgHex: String = "#FFFFFF",
    ): String {
        val w = matrix.width
        val h = matrix.height
        return buildString {
            append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $w $h" width="$w" height="$h" shape-rendering="crispEdges">""")
            append("""<rect width="100%" height="100%" fill="$bgHex"/>""")
            append("""<path fill="$fgHex" d="""")
            for (y in 0 until h) {
                var x = 0
                while (x < w) {
                    if (matrix.get(x, y)) {
                        val start = x
                        while (x < w && matrix.get(x, y)) x++
                        append("M$start,${y}h${x - start}v1h-${x - start}z")
                    } else {
                        x++
                    }
                }
            }
            append(""""/></svg>""")
        }
    }
}
