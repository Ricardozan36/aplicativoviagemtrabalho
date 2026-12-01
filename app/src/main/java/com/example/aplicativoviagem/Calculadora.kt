package com.example.aplicativoviagem

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

class CalculadoraActivity : AppCompatActivity() {

    private lateinit var tvVisor: TextView
    private lateinit var tvOperacao: TextView

    private var primeiroNumero: Double = 0.0
    private var operacaoAtual: String = ""
    private var novoNumero: Boolean = true
    private var historicoAcumulado: String = "" // Variável para manter tudo o que foi feito

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calculadora)

        tvVisor = findViewById(R.id.tvVisor)
        tvOperacao = findViewById(R.id.tvOperacao)

        val idsNumeros = listOf(
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9, R.id.btnPonto
        )

        for (id in idsNumeros) {
            findViewById<Button>(id).setOnClickListener {
                clicouNoNumero((it as Button).text.toString())
            }
        }

        findViewById<Button>(R.id.btnSoma).setOnClickListener { clicarOperacao("+") }
        findViewById<Button>(R.id.btnSub).setOnClickListener { clicarOperacao("-") }
        findViewById<Button>(R.id.btnMult).setOnClickListener { clicarOperacao("×") }
        findViewById<Button>(R.id.btnDiv).setOnClickListener { clicarOperacao("÷") }

        findViewById<Button>(R.id.btnIgual).setOnClickListener { calcularResultadoFinal() }

        // Botão C limpa tudo, inclusive o histórico acumulado
        findViewById<Button>(R.id.btnC).setOnClickListener {
            tvVisor.text = "0"
            tvOperacao.text = ""
            primeiroNumero = 0.0
            operacaoAtual = ""
            novoNumero = true
            historicoAcumulado = ""
        }

        findViewById<Button>(R.id.btnApagar).setOnClickListener {
            val texto = tvVisor.text.toString()
            if (texto.length > 1) {
                tvVisor.text = texto.dropLast(1)
            } else {
                tvVisor.text = "0"
                novoNumero = true
            }
        }
    }

    private fun clicouNoNumero(numero: String) {
        if (novoNumero) {
            tvVisor.text = if (numero == ".") "0." else numero
            novoNumero = false
        } else {
            if (numero == "." && tvVisor.text.contains(".")) return
            tvVisor.append(numero)
        }
    }

    private fun clicarOperacao(op: String) {
        val valorAtual = tvVisor.text.toString().toDoubleOrNull() ?: 0.0

        if (operacaoAtual.isNotEmpty() && !novoNumero) {
            executarCalculo(valorAtual)
        } else {
            primeiroNumero = valorAtual
        }

        operacaoAtual = op
        novoNumero = true

        // Mantém o que já existia e adiciona a nova etapa
        historicoAcumulado += "${formatarResultado(valorAtual)} $op "
        tvOperacao.text = historicoAcumulado
    }

    private fun executarCalculo(segundoNumero: Double) {
        when (operacaoAtual) {
            "+" -> primeiroNumero += segundoNumero
            "-" -> primeiroNumero -= segundoNumero
            "×" -> primeiroNumero *= segundoNumero
            "÷" -> {
                if (segundoNumero != 0.0) {
                    primeiroNumero /= segundoNumero
                } else {
                    tvVisor.text = "Erro"
                    return
                }
            }
        }
        tvVisor.text = formatarResultado(primeiroNumero)
    }

    private fun calcularResultadoFinal() {
        if (operacaoAtual.isEmpty()) return

        val segundoNumero = tvVisor.text.toString().toDoubleOrNull() ?: 0.0

        // Finaliza a linha do histórico com o sinal de "="
        val resultadoTexto = "$historicoAcumulado${formatarResultado(segundoNumero)} ="
        tvOperacao.text = resultadoTexto

        executarCalculo(segundoNumero)

        // Limpa a variável de acúmulo para a próxima conta começar do zero,
        // mas o texto permanece visível no tvOperacao até o próximo clique
        historicoAcumulado = ""
        operacaoAtual = ""
        novoNumero = true
    }

    private fun formatarResultado(numero: Double): String {
        val simbolos = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("0.#######", simbolos)
        return df.format(numero)
    }
}