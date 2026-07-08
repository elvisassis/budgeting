# Budgeting AI Project 🎙️💰

Este é um sistema inteligente de orçamento e gerenciamento de transações financeiras desenvolvido com **Java 25** e **Spring Boot 4.x**, integrado com os recursos avançados de Inteligência Artificial do **Google Gemini** e **OpenAI**. 

O grande diferencial do projeto é o **registro de transações por comando de voz**: o usuário envia um arquivo de áudio contendo uma descrição de gastos em linguagem natural (ex: *"Comprei remédio na farmácia e deu 45 reais"*). O sistema transcreve o áudio para texto, utiliza modelos de LLM configurados com ferramentas (*Function Calling*) do **Spring AI** para interpretar e persistir a transação no banco de dados na categoria apropriada, e responde gerando um áudio confirmando a ação realizada.

---

## 🏗️ Arquitetura e Fluxo do Sistema

O fluxo de processamento de transações por voz ocorre de forma síncrona através do endpoint `/transactions/ai`:

```mermaid
sequenceDiagram
    actor Usuario as Usuário
    participant API as TransactionController
    participant TM as GeminiAudioTranscriptionModel
    participant CC as ChatClient (Spring AI)
    participant DB as MySQL (PersistTransactionUseCase)
    participant TTS as TextToSpeechService
    participant GeminiLive as Gemini Live API (WebSockets)

    Usuario->>API: POST /transactions/ai (Envia arquivo de áudio)
    API->>TM: Transcrever Áudio
    TM-->>API: Retorna texto transcrito ("gastei 45 reais na farmácia")
    API->>CC: Envia texto da transcrição
    Note over CC: LLM interpreta o texto e<br/>identifica a ferramenta correta
    CC->>DB: Executa tool 'persistTransaction'
    DB-->>CC: Retorna confirmação do banco de dados
    CC-->>API: Resposta textual ("Gasto de R$ 45,00 registrado em PHARMA.")
    API->>TTS: Converter texto de resposta para áudio
    TTS->>GeminiLive: Inicia Live Connection (Envia texto)
    GeminiLive-->>TTS: Retorna stream de áudio PCM
    TTS-->>GeminiLive: Recebe stream de áudio PCM
    TTS->>TTS: Converte PCM para arquivo de áudio WAV (24kHz)
    TTS-->>API: Retorna bytes do áudio WAV
    API-->>Usuario: Retorna arquivo audio.wav com a confirmação falada
```

---

## 🛠️ Tecnologias e Dependências

- **Linguagem:** Java 25
- **Framework Principal:** Spring Boot 4.0.6
- **IA e LLM:** Spring AI 2.0.0-M6 (Google GenAI Starter & OpenAI Starter)
- **SDK oficial do Google GenAI:** `google-genai` 1.56.0 (para interação de baixa latência e streaming de áudio multimodal via Live API)
- **Banco de Dados:** MySQL 9.7 (gerenciado via Docker Compose)
- **Mapeamento de Objetos:** MapStruct 1.6.3
- **Utilidades:** Lombok (para redução de código boilerplate) e Guava

---

## 📂 Estrutura do Domínio

As transações contêm as seguintes propriedades fundamentais definidas na entidade [Transaction](file:///home/elvis/projetos/DIO/Globant%20-%20Java%20&%20Spring%20Boot%20AI%20Developer/budgeting/src/main/java/br/com/elvisassis/budgeting/project/domain/Transaction.java):

*   **id:** Identificador único gerado automaticamente ([TransactionID](file:///home/elvis/projetos/DIO/Globant%20-%20Java%20&%20Spring%20Boot%20AI%20Developer/budgeting/src/main/java/br/com/elvisassis/budgeting/project/domain/TransactionID.java) que encapsula um UUID).
*   **description:** Descrição textual do gasto (ex: "gasolina", "compras do mês").
*   **amount:** Valor da transação armazenado em **centavos** (`long`) para evitar problemas de arredondamento de float.
*   **category:** Categoria da transação, utilizando o enum [Category](file:///home/elvis/projetos/DIO/Globant%20-%20Java%20&%20Spring%20Boot%20AI%20Developer/budgeting/src/main/java/br/com/elvisassis/budgeting/project/domain/Category.java):
    *   `GROCERIES` (Supermercado / Alimentos)
    *   `PHARMA` (Farmácia / Saúde)
    *   `AUTO` (Automotivo / Combustível)
*   **createdAt:** Data e hora do registro da transação.

---

## 🚀 Como Executar o Projeto

### 1. Clonar e Acessar o Diretório do Projeto
```bash
cd "/home/elvis/projetos/DIO/Globant - Java & Spring Boot AI Developer/budgeting"
```

### 2. Iniciar o Banco de Dados MySQL
Utilize o Docker Compose fornecido na pasta `docker` para subir a instância do MySQL na porta `3307`:
```bash
docker compose -f docker/docker-compose.yml up -d
```

### 3. Configurar as Chaves de API
Você precisará exportar a sua chave do Gemini Google AI e, opcionalmente, a da OpenAI como variáveis de ambiente no terminal em que executará a aplicação:

```bash
export GENAI_API_KEY="SUA_CHAVE_API_DO_GEMINI"
export OPENAI_API_KEY="SUA_CHAVE_API_DA_OPENAI"
```

> [!IMPORTANT]
> A chave do Gemini será usada tanto para a transcrição inteligente de áudio no [GeminiAudioTranscriptionModel](/budgeting/src/main/java/br/com/elvisassis/budgeting/project/gemini/GeminiAudioTranscriptionModel.java) quanto pelo [TextToSpeechService](/budgeting/src/main/java/br/com/elvisassis/budgeting/project/gemini/services/TextToSpeechService.java) usando a Live API Multimodal.

### 4. Compilar e Rodar o Projeto
Execute o comando Maven para inicializar a aplicação Spring Boot:
```bash
./mvnw spring-boot:run
```
A API estará de pé e disponível na porta `8081` por padrão (conforme configurado no [application.yaml](/budgeting/src/main/resources/application.yaml)).

---

## 🔌 Referência da API REST

Abaixo estão listados os endpoints expostos no sistema:

### 🎙️ Processamento Inteligente com Inteligência Artificial

#### 1. Registrar Transação via Áudio (Principal)
Transcreve o áudio, salva a transação utilizando *Function Calling* e retorna uma resposta confirmando por áudio.
*   **Endpoint:** `POST /transactions/ai`
*   **Content-Type:** `multipart/form-data`
*   **Parâmetros de Requisição (Form):**
    *   `file`: O arquivo de áudio (formatos aceitos: `.wav`, `.mp3`, etc.).
*   **Resposta:** Retorna o cabeçalho `Content-Type: audio/wav` contendo o áudio sintetizado com a fala da confirmação. A resposta física também é gravada no diretório `audio-output/` na raiz do projeto para fins de cache/log.

#### 2. Transcrição Simples de Áudio
Gera e retorna a transcrição de um áudio em formato de texto.
*   **Endpoint:** `POST /api/transcribe`
*   **Content-Type:** `multipart/form-data`
*   **Parâmetros de Requisição (Form):**
    *   `file`: O arquivo de áudio.
*   **Resposta:** Retorna o texto transcrito em formato de string.

#### 3. Conversão de Texto para Fala (TTS)
Converte um texto em um áudio falado utilizando a Gemini Multimodal Live API.
*   **Endpoint:** `POST /tts/generate`
*   **Content-Type:** `application/json`
*   **Corpo da Requisição:**
    ```json
    {
      "text": "Seu gasto no mercado no valor de 150 reais foi registrado com sucesso."
    }
    ```
*   **Resposta:** Retorna o arquivo de áudio no formato `.wav`.

---

### 💳 Operações Manuais e Consultas de Transações

Essas operações são expostas na rota `/transactions` e interagem de forma direta com o banco de dados MySQL:

#### 1. Criar Transação Manualmente
*   **Endpoint:** `POST /transactions/`
*   **Content-Type:** `application/json`
*   **Corpo da Requisição:**
    ```json
    {
      "description": "Supermercado Carrefour",
      "amount": 25050, 
      "category": "GROCERIES"
    }
    ```
    *(Nota: `amount` de 25050 equivale a R$ 250,50)*
*   **Resposta:** `201 Created` com os dados do objeto persistido.

#### 2. Listar Todas as Transações (Paginado)
*   **Endpoint:** `GET /transactions/`
*   **Parâmetros de Query:** `page` (número da página), `size` (tamanho do lote), `sort` (campo de ordenação).
*   **Resposta:** `200 OK` com a lista paginada de transações.

#### 3. Buscar Transação por ID
*   **Endpoint:** `GET /transactions/{id}`
*   **Parâmetros de Path:** `id` (UUID correspondente à transação).
*   **Resposta:** `200 OK` com os detalhes da transação correspondente.

#### 4. Listar Transações por Categoria (Paginado)
*   **Endpoint:** `GET /transactions/category/{category}/`
*   **Parâmetros de Path:** `category` (Valores válidos: `GROCERIES`, `PHARMA`, `AUTO`).
*   **Resposta:** `200 OK` com a lista filtrada por categoria.

---

## 🧪 Executando Testes de Integração

O projeto conta com testes de integração configurados sob o diretório `src/test`. Eles executam validações sobre as chamadas do Chat Model, Tool Calling e a API da Google. 

Para rodar os testes, certifique-se de que a variável de ambiente `GENAI_API_KEY` esteja configurada, pois os testes possuem a condição `@EnabledIfEnvironmentVariable(named = "GENAI_API_KEY", matches = ".*")`.

```bash
./mvnw clean test
```
