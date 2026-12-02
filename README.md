Minhas Viagens (AplicativoViagemTrabalho)

Aplicativo Android autoral desenvolvido como Atividade Prática Final da disciplina de Fundamentos do Desenvolvimento Mobile (Centro Universitário Internacional UNINTER – 2026).

📱 Sobre o Aplicativo

O Minhas Viagens é um MVP (Produto Mínimo Viável) voltado para viajantes que desejam registrar e consultar seus roteiros de forma simples, rápida e offline diretamente no celular.

Funcionalidades Implementadas

Listagem de viagens (Tela 1 — Minhas Viagens): Exibe todos os registros salvos localmente ou uma mensagem orientativa quando ainda não há viagens cadastradas.

Cadastro de nova viagem (Tela 2 — Nova Viagem): Formulário acessível pelo botão flutuante (+) para registrar Destino, Data e Observação.

Validação de campos: Impede o salvamento de registros sem os dados obrigatórios, exibindo retorno visual ao usuário.

Persistência local: Salva automaticamente a lista de viagens no dispositivo em formato JSON via SharedPreferences, mantendo os dados preservados mesmo após fechar e reabrir o aplicativo.

🛠️ Tecnologias Utilizadas

IDE: Android Studio

Linguagem: Kotlin

Interface: Jetpack Compose (Material 3)

Persistência: SharedPreferences + serialização JSON (org.json.JSONArray / JSONObject)

SDK: minSdk 24 | targetSdk 36

📂 Estrutura Principal do Código

MainActivity.kt: Contém as telas em Jetpack Compose, navegação entre a tela inicial e o formulário de cadastro, gerenciamento de estado (remember / mutableStateOf) e validação de entrada.

ViagemTrabalhoStorage.kt: Contém a data class ViagemRegistro e o objeto ViagemTrabalhoStorage, responsável por salvar (salvarViagens) e recuperar (carregarViagens) os registros no SharedPreferences.

▶️ Como Abrir e Executar o Projeto

Clone o repositório em uma pasta sem acentos ou espaços no caminho (ex.: C:\Projetos\AplicativoViagemTrabalho):

git clone https://github.com/Ricardozan36/aplicativoviagemtrabalho.git


Abra o Android Studio e selecione Open, apontando para a pasta clonada.

Aguarde a conclusão da sincronização do Gradle (Gradle Sync).

Selecione um Emulador Android (API 24 ou superior) ou conecte um dispositivo físico via USB com a Depuração USB ativada.

Clique no botão Run (▶) para compilar e executar o aplicativo.

Observação: O aplicativo funciona de forma totalmente offline, não exige chaves de API externas e não solicita permissões sensíveis do dispositivo.

👤 Identificação

Estudante: Ricardo Zan

RU: 5164357

Disciplina: Fundamentos do Desenvolvimento Mobile — UNINTER (2026)
