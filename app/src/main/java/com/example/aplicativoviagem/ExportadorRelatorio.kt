package com.example.aplicativoviagem

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.aplicativoviagem.models.ItemRelatorio
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class ExportadorRelatorio(private val context: Context) {

    private val COR_PRIMARIA = Color.parseColor("#1565C0")
    private val COR_SECUNDARIA = Color.parseColor("#E3F2FD")
    private val COR_TEXTO_ESCURO = Color.parseColor("#212121")
    private val COR_TEXTO_CLARO = Color.parseColor("#757575")
    private val COR_ZEBRA = Color.parseColor("#FAFAFA")
    private val COR_LINHA = Color.parseColor("#E0E0E0")

    private val CORES_GRAFICO = listOf(
        "#FF9800", "#4CAF50", "#2196F3", "#E91E63", "#9C27B0", "#00BCD4", "#8BC34A", "#F44336"
    )

    fun gerarECompartilhar(nomeViagem: String, totalGeral: String, itens: List<ItemRelatorio>, valorPago: Double, valorAtualizado: Double) {
        val pdfDocument = PdfDocument()
        var numeroPagina = 1
        var page = iniciarNovaPagina(pdfDocument, numeroPagina)
        var canvas = page.canvas
        var yAtual: Float

        yAtual = desenharCabecalhoPrincipal(canvas, nomeViagem, totalGeral)

        if (itens.isNotEmpty()) {
            yAtual = desenharGraficoEImpactoCambial(canvas, itens, yAtual, valorPago, valorAtualizado)
        }

        yAtual += 40f
        yAtual = desenharCabecalhoTabela(canvas, yAtual)

        var linhaPar = false

        itens.forEach { item ->
            if (yAtual > 750f) {
                desenharRodape(canvas, numeroPagina)
                pdfDocument.finishPage(page)

                numeroPagina++
                page = iniciarNovaPagina(pdfDocument, numeroPagina)
                canvas = page.canvas

                yAtual = 50f
                yAtual = desenharCabecalhoTabela(canvas, yAtual)
            }

            yAtual = desenharLinhaTabela(canvas, item, yAtual, linhaPar)
            linhaPar = !linhaPar
        }

        desenharRodape(canvas, numeroPagina)
        pdfDocument.finishPage(page)
        salvarNoDispositivo(pdfDocument)
    }

    private fun iniciarNovaPagina(pdfDocument: PdfDocument, numero: Int): PdfDocument.Page {
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, numero).create()
        return pdfDocument.startPage(pageInfo)
    }

    private fun desenharCabecalhoPrincipal(canvas: Canvas, nomeViagem: String, total: String): Float {
        val paint = Paint().apply { isAntiAlias = true }

        paint.color = COR_PRIMARIA
        canvas.drawRect(0f, 0f, 595f, 160f, paint)

        paint.color = Color.WHITE
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.alpha = 210
        canvas.drawText("RELATÓRIO DE VIAGEM", 40f, 52f, paint)

        paint.alpha = 255
        paint.textSize = 24f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val nomeTratado = nomeViagem.replace("Relatório de Viagem", "", ignoreCase = true)
            .replace("-", "")
            .trim()

        val nomeFinal = if (nomeTratado.isEmpty()) "GERAL" else nomeTratado.uppercase()
        val nomeExibicao = if (nomeFinal.length > 20) nomeFinal.substring(0, 18) + "..." else nomeFinal
        canvas.drawText(nomeExibicao, 40f, 85f, paint)

        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.alpha = 180
        val dataStr = SimpleDateFormat("dd 'de' MMMM 'de' yyyy • HH:mm", Locale("pt", "BR")).format(Date())
        canvas.drawText("Gerado em: $dataStr", 40f, 112f, paint)

        paint.alpha = 255
        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("CUSTO TOTAL DA VIAGEM", 555f, 65f, paint)

        paint.textSize = 32f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("R$ $total", 555f, 105f, paint)

        return 200f
    }

    private fun desenharGraficoEImpactoCambial(canvas: Canvas, itens: List<ItemRelatorio>, startY: Float, valorPago: Double, valorAtualizado: Double): Float {
        val paint = Paint().apply { isAntiAlias = true }

        paint.color = COR_TEXTO_ESCURO
        paint.textSize = 16f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("Resumo por Categoria", 40f, startY, paint)

        val rectGrafico = RectF(40f, startY + 20f, 190f, startY + 170f)
        val somaTotal = itens.sumOf { it.valorNumerico }

        val grupos = itens.groupBy {
            val partes = it.subInfo.split("|").map { p -> p.trim() }
            if (partes.size > 1) partes[1] else "Geral"
        }.mapValues { entry -> entry.value.sumOf { it.valorNumerico } }
            .toList().sortedByDescending { it.second }

        var anguloInicial = -90f
        var legendaY = startY + 30f
        val legendaX = 210f

        grupos.forEachIndexed { index, (categoria, valorCat) ->
            val proporcao = (valorCat.toFloat() / somaTotal.toFloat())
            val sweepAngle = proporcao * 360f
            paint.color = Color.parseColor(CORES_GRAFICO[index % CORES_GRAFICO.size])
            paint.style = Paint.Style.FILL
            canvas.drawArc(rectGrafico, anguloInicial, sweepAngle, true, paint)

            canvas.drawRect(legendaX, legendaY - 10f, legendaX + 10f, legendaY, paint)
            paint.color = COR_TEXTO_ESCURO
            paint.textSize = 10f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText("$categoria (${String.format("%.1f%%", proporcao * 100)})", legendaX + 18f, legendaY, paint)

            anguloInicial += sweepAngle
            legendaY += 22f
        }

        val boxLeft = 380f
        val boxTop = startY + 20f
        val boxRight = 555f
        val boxBottom = startY + 160f

        paint.color = Color.parseColor("#F8F9FA")
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(RectF(boxLeft, boxTop, boxRight, boxBottom), 8f, 8f, paint)
        paint.color = COR_LINHA
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        canvas.drawRoundRect(RectF(boxLeft, boxTop, boxRight, boxBottom), 8f, 8f, paint)

        paint.style = Paint.Style.FILL
        paint.color = COR_TEXTO_ESCURO
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 11f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("IMPACTO CAMBIAL", boxLeft + (boxRight - boxLeft) / 2, boxTop + 20f, paint)

        canvas.drawLine(boxLeft + 15f, boxTop + 28f, boxRight - 15f, boxTop + 28f, paint.apply { color = COR_LINHA; strokeWidth = 1f })

        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = COR_TEXTO_CLARO
        canvas.drawText("Total Pago:", boxLeft + 15f, boxTop + 45f, paint)

        paint.color = COR_TEXTO_ESCURO
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("R$ ${String.format("%.2f", valorPago)}", boxLeft + 15f, boxTop + 58f, paint)

        paint.color = COR_TEXTO_CLARO
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Cotação Hoje:", boxLeft + 15f, boxTop + 75f, paint)

        paint.color = COR_TEXTO_ESCURO
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("R$ ${String.format("%.2f", valorAtualizado)}", boxLeft + 15f, boxTop + 88f, paint)

        val diferenca = valorAtualizado - valorPago
        val diferencaAbsoluta = Math.abs(diferenca)
        val sinal = if (diferenca < 0) "-" else ""

        val textoResultado = "Diferença: ${sinal}R$ ${String.format("%.2f", diferencaAbsoluta)}"
        val corResultado = if (diferenca >= 0) Color.parseColor("#4CAF50") else Color.parseColor("#F44336")

        paint.color = corResultado
        paint.alpha = 30
        canvas.drawRoundRect(RectF(boxLeft + 10f, boxTop + 100f, boxRight - 10f, boxTop + 125f), 6f, 6f, paint)

        paint.alpha = 255
        paint.color = corResultado
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(textoResultado, boxLeft + (boxRight - boxLeft) / 2, boxTop + 117f, paint)

        return startY + 200f
    }

    private fun desenharCabecalhoTabela(canvas: Canvas, startY: Float): Float {
        val paint = Paint().apply { isAntiAlias = true }

        paint.color = COR_SECUNDARIA
        canvas.drawRect(40f, startY, 555f, startY + 30f, paint)

        paint.color = COR_PRIMARIA
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        // DISTRIBUIÇÃO MAIS ESPAÇADA (Movidos para a direita)
        canvas.drawText("DATA", 45f, startY + 20f, paint)
        canvas.drawText("DESCRIÇÃO", 105f, startY + 20f, paint)
        canvas.drawText("CATEGORIA", 245f, startY + 20f, paint) // Movido de 220 para 245
        canvas.drawText("MOEDA/COT.", 345f, startY + 20f, paint) // Movido de 300 para 345

        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("VALOR ORIG.", 475f, startY + 20f, paint)
        canvas.drawText("CONV. (R$)", 550f, startY + 20f, paint)

        paint.textAlign = Paint.Align.LEFT
        return startY + 30f
    }

    private fun desenharLinhaTabela(canvas: Canvas, item: ItemRelatorio, startY: Float, linhaPar: Boolean): Float {
        val paint = Paint().apply { isAntiAlias = true }

        if (linhaPar) {
            paint.color = COR_ZEBRA
            canvas.drawRect(40f, startY, 555f, startY + 30f, paint)
        }

        paint.color = COR_LINHA
        paint.strokeWidth = 0.5f
        canvas.drawLine(40f, startY + 30f, 555f, startY + 30f, paint)

        paint.color = COR_TEXTO_ESCURO
        paint.textSize = 10f
        paint.typeface = Typeface.DEFAULT
        paint.textAlign = Paint.Align.LEFT

        val partes = item.subInfo.split("|").map { it.trim() }
        val dataTxt = if (partes.isNotEmpty()) partes[0] else ""
        val categoriaTxt = if (partes.size > 1) partes[1] else ""
        val moedaCotacaoTxt = if (partes.size > 2) partes[2] else ""
        val valorOrigTxt = if (partes.size > 3) partes[3] else ""

        // AUMENTO DE LIMITE: Com o novo espaço, descrições e categorias maiores são permitidas
        val descCurta = if (item.titulo.length > 25) item.titulo.substring(0, 22) + "..." else item.titulo
        val catCurta = if (categoriaTxt.length > 17) categoriaTxt.substring(0, 15) + "..." else categoriaTxt

        canvas.drawText(dataTxt, 45f, startY + 20f, paint)
        canvas.drawText(descCurta, 105f, startY + 20f, paint)

        paint.color = COR_TEXTO_CLARO
        canvas.drawText(catCurta, 245f, startY + 20f, paint) // Movido de 220 para 245
        canvas.drawText(moedaCotacaoTxt, 345f, startY + 20f, paint) // Movido de 300 para 345

        paint.color = COR_TEXTO_ESCURO
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(valorOrigTxt, 475f, startY + 20f, paint)
        canvas.drawText(item.valor, 550f, startY + 20f, paint)

        paint.textAlign = Paint.Align.LEFT
        return startY + 30f
    }

    private fun desenharRodape(canvas: Canvas, numeroPagina: Int) {
        val paint = Paint().apply {
            isAntiAlias = true; color = COR_TEXTO_CLARO; textSize = 10f; textAlign = Paint.Align.CENTER
        }
        canvas.drawLine(40f, 800f, 555f, 800f, Paint().apply { color = COR_LINHA })
        canvas.drawText("Página $numeroPagina - Gerado por Minha Viagem App", 297.5f, 815f, paint)
    }

    private fun salvarNoDispositivo(pdf: PdfDocument) {
        try {
            val file = File(context.cacheDir, "Relatorio_Viagem.pdf")
            val outputStream = FileOutputStream(file)
            pdf.writeTo(outputStream)
            pdf.close()
            outputStream.close()

            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Compartilhar Relatório Profissional"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}