package com.example.aplicativoviagem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class TrabalhoViagemActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppViagemTrabalho()
                }
            }
        }
    }
}

@Composable
fun AppViagemTrabalho() {
    val context = LocalContext.current
    var telaAtual by remember { mutableStateOf("lista") }
    var viagens by remember { mutableStateOf(ViagemTrabalhoStorage.carregarViagens(context)) }
    var mensagemFeedback by remember { mutableStateOf<String?>(null) }

    when (telaAtual) {
        "lista" -> ListaViagensScreen(
            viagens = viagens,
            mensagemFeedback = mensagemFeedback,
            onLimparFeedback = { mensagemFeedback = null },
            onNovaViagemClick = { telaAtual = "cadastro" },
            onExcluirViagem = { viagem ->
                val novaLista = viagens.filterNot { it.id == viagem.id }
                viagens = novaLista
                ViagemTrabalhoStorage.salvarViagens(context, novaLista)
                mensagemFeedback = "Viagem para ${viagem.destino} removida."
            }
        )

        "cadastro" -> CadastroViagemScreen(
            onVoltar = { telaAtual = "lista" },
            onSalvar = { destino, data, observacao ->
                val novaViagem = ViagemRegistro(
                    id = System.currentTimeMillis(),
                    destino = destino,
                    data = data,
                    observacao = observacao
                )
                val novaLista = listOf(novaViagem) + viagens
                viagens = novaLista
                ViagemTrabalhoStorage.salvarViagens(context, novaLista)
                mensagemFeedback = "Viagem para $destino salva com sucesso!"
                telaAtual = "lista"
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaViagensScreen(
    viagens: List<ViagemRegistro>,
    mensagemFeedback: String?,
    onLimparFeedback: () -> Unit,
    onNovaViagemClick: () -> Unit,
    onExcluirViagem: (ViagemRegistro) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(mensagemFeedback) {
        if (mensagemFeedback != null) {
            snackbarHostState.showSnackbar(mensagemFeedback)
            onLimparFeedback()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Minhas Viagens", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = onNovaViagemClick) {
                Icon(Icons.Default.Add, contentDescription = "Nova Viagem")
            }
        }
    ) { padding ->
        if (viagens.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nenhuma viagem registrada.\nToque no botão + para adicionar a primeira.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(viagens, key = { it.id }) { viagem ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = viagem.destino,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (viagem.data.isNotBlank()) {
                                    Text(
                                        text = "Data: ${viagem.data}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (viagem.observacao.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = viagem.observacao,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            IconButton(onClick = { onExcluirViagem(viagem) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Excluir viagem"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadastroViagemScreen(
    onVoltar: () -> Unit,
    onSalvar: (destino: String, data: String, observacao: String) -> Unit
) {
    var destino by remember { mutableStateOf("") }
    var data by remember { mutableStateOf("") }
    var observacao by remember { mutableStateOf("") }
    var erroDestino by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nova Viagem", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = destino,
                onValueChange = {
                    destino = it
                    if (erroDestino != null) erroDestino = null
                },
                label = { Text("Destino *") },
                isError = erroDestino != null,
                supportingText = {
                    if (erroDestino != null) {
                        Text(erroDestino!!)
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = data,
                onValueChange = { data = it },
                label = { Text("Data prevista (ex: 10/10/2026)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = observacao,
                onValueChange = { observacao = it },
                label = { Text("Observações ou orçamento") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onVoltar,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Voltar")
                }

                Button(
                    onClick = {
                        if (destino.trim().isEmpty()) {
                            erroDestino = "Informe o destino antes de salvar."
                        } else {
                            onSalvar(destino.trim(), data.trim(), observacao.trim())
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Salvar")
                }
            }
        }
    }
}