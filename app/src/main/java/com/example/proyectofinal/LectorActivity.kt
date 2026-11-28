package com.example.proyectofinal

import android.os.Bundle
import com.google.zxing.BarcodeFormat
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.ReaderException
import com.google.zxing.Result
import com.google.zxing.common.BitArray
import com.google.zxing.oned.MultiFormatOneDReader
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.Decoder
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.ScanOptions

class LectorActivity : CaptureActivity() {
    private lateinit var visor: DecoratedBarcodeView

    override fun initializeContent(): DecoratedBarcodeView =
        super.initializeContent().also { visor = it }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        visor.setDecoderFactory { hints ->
            val opciones = hints.toMutableMap().apply {
                put(DecodeHintType.POSSIBLE_FORMATS, ScanOptions.ONE_D_CODE_TYPES.map(BarcodeFormat::valueOf))
            }
            val lector = MultiFormatReader().apply { setHints(opciones) }
            object : Decoder(lector) {
                private val lineal = MultiFormatOneDReader(opciones)
                override fun decode(source: LuminanceSource): Result? {
                    super.decode(source)?.let { return it }
                    // Una etiqueta de alto contraste puede perder barras finas al realzar los bordes.
                    // Reintenta sobre la línea central con un umbral entre el papel y la tinta.
                    val y = source.height / 2
                    val fila = source.getRow(y, null)
                    var oscuro = 255
                    var claro = 0
                    for (i in 0 until source.width) {
                        val tono = fila[i].toInt() and 255
                        oscuro = minOf(oscuro, tono)
                        claro = maxOf(claro, tono)
                    }
                    if (claro - oscuro < 48) return null
                    val umbral = (claro + oscuro) / 2
                    val barras = BitArray(source.width)
                    for (i in 0 until source.width) {
                        if ((fila[i].toInt() and 255) < umbral) barras.set(i)
                    }
                    repeat(2) {
                        try {
                            return lineal.decodeRow(y, barras, opciones)
                        } catch (_: ReaderException) {
                            barras.reverse()
                        } finally {
                            lineal.reset()
                        }
                    }
                    return null
                }
            }
        }
    }
}
