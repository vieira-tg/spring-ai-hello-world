# Spring AI Hello World

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI-2.1.0-6DB33F)
![Ollama](https://img.shields.io/badge/Ollama-local-000000?logo=ollama&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.9.16-C71A36?logo=apachemaven&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-yellow.svg)

Este projeto é uma API REST mínima, sem interface gráfica própria, que envia prompts para um
modelo de linguagem usando **Spring AI** e **Ollama**. O endpoint `POST /api/v1/chat` recebe uma
mensagem, chama o modelo configurado e devolve o texto gerado junto com o nome do modelo, o
consumo de tokens, a latência e o instante da resposta. A aplicação demonstra, de forma didática,
os blocos básicos de uma integração com LLM em Java: `ChatClient`, DTOs com Bean Validation,
tratamento de erros com `ProblemDetail` (RFC 9457), política de retentativa curta, health check
do Ollama, Actuator, virtual threads e documentação OpenAPI/Swagger. O modelo padrão é
`llama3.2:1b`, um modelo **local** leve (cerca de 1,3 GB) que roda na sua própria máquina, sem
conta, sem chave de API e sem custo por token.

> **PRÉ-REQUISITO: Ollama instalado e em execução, com o modelo baixado.**
> A aplicação conversa com o daemon local em `http://localhost:11434`. Sem o Ollama rodando, o
> chat responde **503**; com o daemon ativo mas sem o modelo baixado, responde **502**. Baixe o
> modelo uma vez com `ollama pull llama3.2:1b` antes de usar a API. Não é preciso login nem
> créditos: a inferência acontece no seu hardware.

## Visão geral

O projeto foi pensado como um "hello world" de chat para quem já programa em Java e quer entender
o caminho completo de uma requisição até a LLM. Não há banco de dados, autenticação, memória de
conversa nem streaming: cada requisição é independente e síncrona. Perguntas de acompanhamento,
portanto, não têm contexto dos turnos anteriores. A única forma de interagir é pela API REST ou
pelo Swagger UI.

O que você encontra aqui:

- Um endpoint de chat com validação de entrada e resposta em JSON com metadados.
- Integração com o Ollama via Spring AI (`spring-ai-starter-model-ollama`).
- Erros padronizados em `application/problem+json`, com mensagens úteis para os problemas mais
  comuns (Ollama parado, modelo inexistente, prompt inválido).
- Health check customizado que mostra se o Ollama está acessível.
- Swagger UI com o endpoint documentado e pronto para testar.
- Testes automatizados que **não** precisam do Ollama instalado.

## Arquitetura

```mermaid
flowchart LR
    subgraph LOCAL["Sua máquina"]
        API["Spring Boot API<br/>ChatController -> ChatService -> ChatClient"]
        OLL["Daemon Ollama<br/>http://localhost:11434"]
        MODEL["llama3.2:1b<br/>inferência local"]
    end

    DEV["Cliente HTTP<br/>curl, REST Client, Postman"] --> API
    SW["Swagger UI<br/>localhost:8080/swagger-ui.html"] --> API
    API -->|"HTTP :11434"| OLL
    OLL -->|"pesos locais"| MODEL
```

O fluxo de uma chamada é:

1. O cliente envia `POST /api/v1/chat` com um JSON contendo `message`.
2. O `ChatController` valida o corpo e delega ao `ChatService`.
3. O `ChatService` usa o `ChatClient` (configurado em `AiConfig`) para montar o prompt com o
   system prompt padrão e chamar o `ChatModel`.
4. O `OllamaChatModel`, criado pelo starter do Spring AI, faz uma requisição HTTP ao daemon
   local do Ollama em `OLLAMA_BASE_URL`.
5. O daemon carrega o modelo local (`llama3.2:1b`, baixado previamente com `ollama pull`) e faz
   a inferência na sua própria máquina.
6. A resposta volta pelo mesmo caminho e é convertida no DTO `ChatResponseDto`.

### Por que o Ollama local continua necessário?

O Spring AI não conversa diretamente com um modelo: o starter
`spring-ai-starter-model-ollama` fala o protocolo HTTP do **daemon do Ollama**, que escuta em
`http://localhost:11434`. O daemon é quem carrega os pesos e executa a inferência:

- Na primeira chamada, ele carrega o modelo em memória; nas seguintes, reaproveita o carregamento
  (controlado por `OLLAMA_KEEP_ALIVE`).
- O modelo precisa existir localmente. Baixe uma vez com `ollama pull llama3.2:1b` e confirme com
  `ollama list`.
- A ficha oficial do modelo está em <https://ollama.com/library/llama3.2>.

Consequências práticas:

- **Sem o daemon rodando**, a conexão é recusada e a API responde `503 Service Unavailable`.
- **Sem o modelo baixado**, o daemon devolve um erro que a API mapeia para `502 Bad Gateway`.
- **Funciona offline**: depois do download, não é preciso internet para gerar respostas.
- **CPU é suficiente** para o `llama3.2:1b`: ele foi escolhido justamente por ser leve (cerca de
  1,3 GB e ~1 GB de RAM em uso). GPU é opcional e só acelera a geração.
- **Não há cobrança por token nem conta necessária**. Se quiser modelos maiores ou cloud, troque
  `OLLAMA_MODEL` (modelos `-cloud` exigem conta e créditos no Ollama Cloud).

## Pré-requisitos

| Item | Observação |
| --- | --- |
| JDK 21 ou superior | `java -version` deve mostrar 21+. O `maven-enforcer-plugin` falha o build se a versão for menor. |
| Maven | Não é preciso instalar: o Maven Wrapper (`mvnw`/`mvnw.cmd`) baixa o Maven 3.9.16 na primeira execução. Requer internet. No Linux, se aparecer `Permission denied` ao rodar `./mvnw`, restaure a permissão com `chmod +x mvnw`. |
| Ollama | Instalado e em execução. Necessário para qualquer chamada real ao modelo. |
| Modelo local | `ollama pull llama3.2:1b` (uma vez, ~1,3 GB). Não exige conta nem créditos. |
| Portas livres | `8080` para a API e `11434` para o Ollama. Se a `8080` já estiver ocupada por outro serviço, suba com `SERVER_PORT=8081` em vez de parar o serviço alheio. |
| Internet | Necessária para a primeira build, para baixar dependências e para o `ollama pull` inicial. Depois disso, o chat funciona offline. |

## Configurando o Ollama

A instalação é feita uma única vez. Depois, o daemon precisa estar em execução sempre que você
for usar a API.

### Linux

1. Instale com o script oficial:

   ```bash
   curl -fsSL https://ollama.com/install.sh | sh
   ```

2. Confira a versão e o serviço:

   ```bash
   ollama --version
   sudo systemctl status ollama
   ```

3. Se o serviço não estiver ativo, inicie com `sudo systemctl start ollama`. Em ambientes sem
   systemd, rode `ollama serve` em um terminal.

> Se o Ollama já estiver instalado por usuário (por exemplo, `~/.local/bin/ollama`), não é
> preciso `sudo` nem reinstalar: garanta apenas que `~/.local/bin` esteja no `PATH`
> (`export PATH="$HOME/.local/bin:$PATH"`) e que o daemon esteja rodando
> (`curl http://localhost:11434/api/tags`). Foi assim que a validação no Linux foi feita.

### Windows

1. Baixe o instalador em <https://ollama.com/download> e execute `OllamaSetup.exe`.
2. Após instalar, o Ollama inicia em segundo plano e fica disponível na bandeja do sistema.
   Verifique se o endereço <http://localhost:11434> responde.
3. Abra um **novo** terminal (para carregar o `PATH`) e confira:

   ```powershell
   ollama --version
   ```

4. Se o comando não for reconhecido, feche e abra o terminal novamente. Se o daemon não estiver
   rodando, execute `ollama serve` em um terminal dedicado e mantenha-o aberto.

### macOS

1. Baixe o aplicativo em <https://ollama.com/download> e arraste para a pasta **Applications**.
2. Abra o Ollama; ele mantém o daemon em execução e adiciona o comando `ollama` ao `PATH`.
3. Confira em um terminal:

   ```bash
   ollama --version
   ```

4. Se necessário, rode `ollama serve` em um terminal dedicado.

### Passos comuns a todos os sistemas

Com o daemon em execução, baixe o modelo e faça um teste rápido:

```bash
ollama pull llama3.2:1b
ollama run llama3.2:1b "Olá"
ollama list
```

O que cada comando faz:

- `ollama pull llama3.2:1b` baixa os pesos (~1,3 GB) uma única vez. Se o download for interrompido,
  execute novamente; ele retoma de onde parou.
- `ollama run llama3.2:1b "Olá"` faz uma inferência de teste direto pela CLI, sem passar pela API.
  A primeira chamada após o download pode demorar mais por causa do carregamento em memória.
- `ollama list` mostra os modelos baixados na sua máquina. O `llama3.2:1b` deve aparecer nessa lista.

> **Não é preciso `ollama signin`:** o modelo padrão é local, roda no seu hardware e não consome
> conta, chave ou créditos. O login só seria necessário para modelos com sufixo `-cloud`.

> **Atenção:** não execute `ollama serve` se o daemon já estiver rodando pelo aplicativo ou pelo
> systemd. Nesse caso, o comando falha com "address already in use". Para checar se ele está no ar,
> acesse `http://localhost:11434/api/tags` ou rode `ollama list`.

### Modelos disponíveis e alternativas

O modelo padrão do projeto é definido em `application.yml` e pode ser trocado pela variável
`OLLAMA_MODEL`. Alguns exemplos:

| Modelo | Tipo | Observação |
| --- | --- | --- |
| `llama3.2:1b` | Local | Padrão do projeto. ~1,3 GB, roda em CPU, resposta rápida. Ideal para este hello world. |
| `gemma3:1b` | Local | Alternativa um pouco menor (~1 GB), com boa qualidade em português. |
| `qwen2.5:0.5b` | Local | Menor ainda (~400 MB), bem rápido, mas com respostas mais simples. |
| `llama3.2:3b` | Local | Mais qualidade (~2 GB), exige um pouco mais de RAM. |
| `gpt-oss:120b-cloud` | Cloud | Opcional. Exige conta e créditos no Ollama Cloud; sem crédito o daemon responde 402. |

A ficha oficial do modelo padrão está em <https://ollama.com/library/llama3.2>. Para usar outro
modelo local, baixe-o e ajuste `OLLAMA_MODEL`:

```bash
ollama pull gemma3:1b
```

```bash
OLLAMA_MODEL=gemma3:1b ./mvnw spring-boot:run
```

```powershell
$env:OLLAMA_MODEL = "gemma3:1b"
.\mvnw.cmd spring-boot:run
```

### Se quiser voltar a usar modelos cloud

Modelos com o sufixo `-cloud` são executados nos servidores da Ollama e **exigem conta e créditos**.
O daemon local continua sendo necessário como gateway: ele autentica com a conta obtida em
`ollama signin` e encaminha a requisição para a nuvem. Sem crédito, a chamada falha com
**HTTP 402 Payment Required** ("Add usage credits or subscribe"), que a API devolve como **502**
com o texto em `providerMessage`.

- Faça login com `ollama signin` (CLI) ou pelo aplicativo desktop.
- Modelos cloud não precisam ser baixados; `ollama run <modelo>` já os executa na nuvem.
- Consulte planos em <https://ollama.com/plans> e catálogo em <https://ollama.com/search?c=cloud>.
- O texto enviado sai da sua máquina e é processado na nuvem. Evite dados sensíveis.

## Início rápido (Quick start)

### Opção 1: rodando com o Maven Wrapper

Clone o repositório (ou baixe o ZIP) e entre na pasta do projeto:

```bash
cd spring-ai-hello-world
./mvnw spring-boot:run
```

No Windows (PowerShell ou cmd):

```powershell
cd spring-ai-hello-world
.\mvnw.cmd spring-boot:run
```

> **Linux com o projeto em disco externo/NTFS ou caminho com espaços:** entre na pasta com
> aspas, por exemplo `cd "/caminho/com espaços/spring-ai-hello-world"`. O projeto funciona
> assim, mas um filesystem nativo Linux (ext4 etc.) é preferível para build e IDE: ele
> preserva permissões executáveis de verdade, é mais rápido e evita diferenças de caixa
> de nomes. Em NTFS, o Git não consegue representar o bit executável localmente
> (`core.filemode=false`); por isso o `mvnw` é mantido como executável no índice do Git.

Quando o log mostrar que a aplicação iniciou na porta 8080, abra:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- A raiz <http://localhost:8080/> redireciona para o Swagger UI.
- Health check: <http://localhost:8080/actuator/health>

Expanda `POST /api/v1/chat`, clique em **Try it out**, envie um prompt e clique em **Execute**.

### Opção 2: jar empacotado

Pare a instância anterior (as duas opções usam a porta 8080) e execute:

```bash
./mvnw clean package
java -jar target/spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

```powershell
.\mvnw.cmd clean package
java -jar target\spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

O `clean package` também executa os testes. Para pular os testes, use `-DskipTests`.

### Trocando configurações sem editar arquivos

As variáveis de ambiente têm precedência sobre o `application.yml`. Exemplos:

```bash
OLLAMA_MODEL=gemma3:1b SERVER_PORT=8081 ./mvnw spring-boot:run
```

```powershell
$env:OLLAMA_MODEL = "gemma3:1b"
$env:SERVER_PORT = "8081"
.\mvnw.cmd spring-boot:run
```

Se mudar `SERVER_PORT`, o Swagger passa a responder em `http://localhost:8081/swagger-ui.html`.
O projeto **não** carrega arquivos `.env` automaticamente; defina as variáveis no terminal, na
IDE ou no serviço que executa a aplicação.

## Usando o Swagger UI

1. Suba a aplicação e acesse <http://localhost:8080/swagger-ui.html>.
2. Localize o grupo **Chat** e expanda `POST /api/v1/chat`.
3. Clique em **Try it out**.
4. Substitua o corpo pelo exemplo abaixo.
5. Clique em **Execute**.
6. Confira o código HTTP, o corpo da resposta e o tempo de execução exibido pela interface.

Corpo da requisição:

```json
{
  "message": "Explique em uma frase o que é Spring AI."
}
```

Exemplo ilustrativo de resposta `200 OK` (os números variam a cada chamada):

```json
{
  "answer": "Spring AI é um framework do ecossistema Spring que simplifica a integração de aplicações Java com modelos de IA generativa.",
  "model": "llama3.2:1b",
  "usage": {
    "promptTokens": 92,
    "completionTokens": 38,
    "totalTokens": 130
  },
  "latencyMs": 2317,
  "answeredAt": "2026-11-28T14:30:00.123456Z"
}
```

O documento OpenAPI bruto fica em <http://localhost:8080/v3/api-docs>.

## Exemplos de requisição

### curl no Linux, macOS ou Git Bash

```bash
curl -sS -i -X POST http://localhost:8080/api/v1/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"Explique em uma frase o que é Spring AI."}'
```

### PowerShell no Windows

Evite passar JSON inline pelo PowerShell: as aspas internas podem ser interpretadas pelo shell.
A forma mais segura é gravar o corpo em um arquivo UTF-8 sem BOM e usar `curl.exe`:

```powershell
$json = '{"message":"Explique em uma frase o que é Spring AI."}'
[System.IO.File]::WriteAllText("$PWD\body.json", $json, [System.Text.UTF8Encoding]::new($false))

curl.exe -sS -i -X POST "http://localhost:8080/api/v1/chat" `
  -H "Content-Type: application/json; charset=utf-8" `
  --data-binary "@body.json"
```

Alternativa nativa do PowerShell, sem arquivo intermediário:

```powershell
$body = @{ message = "Explique o que faz o Spring AI." } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/chat" `
  -ContentType "application/json; charset=utf-8" -Body $body
```

### requests.http

O arquivo `requests.http` na raiz do projeto contém quatro requisições prontas:

1. `GET /actuator/health` — inclui o status do Ollama.
2. `GET /v3/api-docs` — documento OpenAPI.
3. `POST /api/v1/chat` — prompt válido.
4. `POST /api/v1/chat` — prompt em branco, para observar o `400`.

Abra o arquivo no IntelliJ IDEA (HTTP Client) ou no VS Code com a extensão **REST Client** e clique
em **Send Request** acima de cada bloco. A variável `@baseUrl` já aponta para
`http://localhost:8080`.

## Referência da API

### Endpoints

| Método | Caminho | Descrição |
| --- | --- | --- |
| `GET` | `/` | Redireciona (302) para o Swagger UI. |
| `POST` | `/api/v1/chat` | Envia um prompt e retorna a resposta da LLM. |
| `GET` | `/swagger-ui.html` | Interface do Swagger UI. |
| `GET` | `/v3/api-docs` | Documento OpenAPI em JSON. |
| `GET` | `/actuator/health` | Saúde da aplicação, incluindo o Ollama. |
| `GET` | `/actuator/info` | Informações da aplicação e do build. |
| `GET` | `/actuator/metrics` | Métricas expostas pelo Actuator. |

Com `management.endpoint.health.probes.enabled: true`, também estão disponíveis
`/actuator/health/liveness` e `/actuator/health/readiness`.

### Corpo da requisição

`Content-Type: application/json`

| Campo | Tipo | Obrigatório | Regras |
| --- | --- | --- | --- |
| `message` | string | Sim | Não pode ser vazio ou apenas espaços (`@NotBlank`) e deve ter entre 1 e 4000 caracteres (`@Size`). |

### Corpo da resposta

`Content-Type: application/json`

| Campo | Tipo | Descrição |
| --- | --- | --- |
| `answer` | string | Texto gerado pela LLM. |
| `model` | string | Nome do modelo configurado usado na chamada. |
| `usage.promptTokens` | inteiro | Tokens consumidos pelo prompt. |
| `usage.completionTokens` | inteiro | Tokens gerados na resposta. |
| `usage.totalTokens` | inteiro | Total informado pelo provedor ou a soma dos dois anteriores. |
| `latencyMs` | inteiro | Tempo da chamada ao modelo, em milissegundos, medido dentro do serviço. |
| `answeredAt` | string | Instante da resposta em UTC, no formato ISO-8601. |

Quando o provedor não informa o consumo, os três campos de `usage` vêm com `0`.

O campo `answer` é texto livre. Este projeto não usa *structured outputs* (JSON schema): a API
não depende desse recurso e o modelo local é tratado apenas como gerador de texto.

### Códigos de status

| Código | Quando ocorre | Corpo |
| --- | --- | --- |
| `200` | Resposta gerada com sucesso. | `ChatResponseDto`. |
| `400` | `message` ausente, em branco ou com mais de 4000 caracteres; JSON inválido. | `ProblemDetail` com `errors` (validação) ou mensagem de corpo inválido. |
| `404` | Rota inexistente. | `ProblemDetail` "Recurso não encontrado". |
| `405` | Método HTTP não suportado (por exemplo, `GET` no endpoint de chat). | `ProblemDetail` com `supportedMethods`. |
| `406` | Cabeçalho `Accept` incompatível com `application/json`. | `ProblemDetail` "Tipo de resposta não suportado". |
| `415` | `Content-Type` diferente de `application/json`. | `ProblemDetail` "Tipo de conteúdo não suportado". |
| `502` | O Ollama respondeu com erro (modelo inexistente, requisição recusada, falha de autenticação/cota), devolveu resposta vazia ou um formato inválido. | `ProblemDetail`, podendo incluir `providerMessage`. |
| `503` | Não foi possível conectar ao Ollama, ou houve uma falha transitória. | `ProblemDetail`, podendo incluir `ollamaBaseUrl`. |
| `500` | Erro inesperado não mapeado. | `ProblemDetail` genérico; detalhes ficam nos logs. |

A diferença entre `502` e `503` é importante: **502** significa que o daemon respondeu, mas
recusou ou não conseguiu processar a requisição; **503** significa que a API não conseguiu falar
com o daemon ou que ele está temporariamente indisponível.

> Rotas inexistentes, métodos não suportados e mídias inválidas têm handlers específicos e
> retornam **404**, **405**, **406** ou **415**. O handler genérico de **500** fica reservado para
> falhas realmente inesperadas.

#### 400 Bad Request

Prompt em branco:

```json
{
  "title": "Requisição inválida",
  "status": 400,
  "detail": "Um ou mais campos estão inválidos. Corrija-os e tente novamente.",
  "instance": "/api/v1/chat",
  "errors": {
    "message": "O campo 'message' é obrigatório."
  }
}
```

Prompt com mais de 4000 caracteres: o mapa `errors.message` traz
`"O campo 'message' deve ter entre 1 e 4000 caracteres."`.

JSON malformado ou corpo ausente:

```json
{
  "title": "Corpo da requisição inválido",
  "status": 400,
  "detail": "Envie um JSON válido com o campo 'message'.",
  "instance": "/api/v1/chat"
}
```

#### 502 Bad Gateway

Modelo não baixado (exemplo real, com o daemon ativo e sem o `ollama pull`):

```json
{
  "title": "Erro no provedor de IA",
  "status": 502,
  "detail": "O Ollama recusou ou não conseguiu processar a requisição. Confira se o modelo configurado existe e está disponível.",
  "instance": "/api/v1/chat",
  "providerMessage": "model \"llama3.2:1b\" not found, try pulling it first"
}
```

O campo `providerMessage` é truncado em 500 caracteres. Erros de modelos cloud sem crédito
(HTTP 402) também chegam por esse caminho.

Resposta vazia do provedor:

```json
{
  "title": "Resposta inválida do provedor de IA",
  "status": 502,
  "detail": "O modelo retornou uma resposta vazia.",
  "instance": "/api/v1/chat"
}
```

#### 503 Service Unavailable

Exemplo real do caminho offline, com o Ollama parado:

```json
{
  "title": "Ollama indisponível",
  "status": 503,
  "detail": "Não foi possível conectar ao Ollama em http://localhost:11434. Verifique se o Ollama está instalado e em execução (comando: ollama serve).",
  "instance": "/api/v1/chat",
  "ollamaBaseUrl": "http://localhost:11434"
}
```

Falha transitória (o daemon respondeu, mas não concluiu):

```json
{
  "title": "Ollama temporariamente indisponível",
  "status": 503,
  "detail": "O Ollama não conseguiu concluir a requisição. Tente novamente em alguns instantes.",
  "instance": "/api/v1/chat"
}
```

#### 500 Internal Server Error

```json
{
  "title": "Erro interno",
  "status": 500,
  "detail": "Ocorreu um erro inesperado. Consulte os logs da aplicação para mais detalhes.",
  "instance": "/api/v1/chat"
}
```

## Configuração

Todas as variáveis abaixo são opcionais e têm valores padrão no `application.yml`. Variáveis de
ambiente sobrescrevem o arquivo.

| Variável | Padrão | Propriedade equivalente | Para que serve |
| --- | --- | --- | --- |
| `SERVER_PORT` | `8080` | `server.port` | Porta HTTP da API e do Actuator. |
| `HTTP_CLIENT_CONNECT_TIMEOUT` | `2s` | `spring.http.clients.connect-timeout` | Tempo máximo para abrir conexão HTTP com o Ollama. |
| `HTTP_CLIENT_READ_TIMEOUT` | `120s` | `spring.http.clients.read-timeout` | Tempo máximo de leitura da resposta do Ollama. |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | `spring.ai.ollama.base-url` | Endereço do daemon do Ollama. Precisa incluir o esquema (`http://`). |
| `OLLAMA_MODEL` | `llama3.2:1b` | `spring.ai.ollama.chat.model` | Modelo usado no chat. O padrão é local e precisa ser baixado uma vez com `ollama pull llama3.2:1b`. |
| `OLLAMA_TEMPERATURE` | `0.7` | `spring.ai.ollama.chat.temperature` | Criatividade da geração. Valores baixos deixam a resposta mais determinística. |
| `OLLAMA_KEEP_ALIVE` | `5m` | `spring.ai.ollama.chat.keep-alive` | Por quanto tempo o modelo permanece carregado. Relevante para modelos locais. |
| `OLLAMA_NUM_CTX` | `8192` | `spring.ai.ollama.chat.num-ctx` | Tamanho da janela de contexto, em tokens. Valores maiores consomem mais memória em modelos locais. |
| `AI_SYSTEM_PROMPT` | Texto em pt-BR em `application.yml` | `app.ai.system-prompt` | Instrução de sistema aplicada a todas as conversas. |
| `AI_RETRY_MAX_RETRIES` | `2` | `app.ai.retry.max-retries` | Número máximo de retentativas (além da tentativa inicial). |
| `AI_RETRY_INITIAL_DELAY` | `500ms` | `app.ai.retry.initial-delay` | Espera antes da primeira retentativa. |
| `AI_RETRY_MAX_DELAY` | `3s` | `app.ai.retry.max-delay` | Teto do backoff exponencial (multiplicador 2). |

Observações:

- As propriedades `spring.ai.ollama.*` são mapeadas pelo Spring AI. Além das variáveis acima, o
  Spring Boot aceita a forma relaxada, por exemplo `SPRING_AI_OLLAMA_CHAT_MODEL`. Variáveis de
  ambiente têm precedência sobre o `application.yml`.
- O system prompt padrão pede respostas em português do Brasil, de forma concisa e sem invenções.
- `spring.ai.ollama.init.pull-model-strategy` está como `never`: a aplicação **não** baixa modelos
  no startup. Baixe o modelo manualmente com `ollama pull llama3.2:1b` antes de iniciar a API;
  isso evita surpresas (e um download grande) durante o boot.
- Os timeouts HTTP evitam que uma conexão fique pendurada indefinidamente. O read timeout de
  `120s` é generoso porque a geração de texto pode demorar; ajuste conforme o modelo usado.

## Estrutura do projeto

```text
spring-ai-hello-world/
├── pom.xml                         # Dependências, Java 21, Spring AI BOM e enforcer
├── mvnw / mvnw.cmd                 # Maven Wrapper (Maven 3.9.16)
├── .mvn/wrapper/                   # Configuração do wrapper
├── requests.http                   # 4 requisições prontas para IntelliJ/VS Code
├── README.md
└── src
    ├── main
    │   ├── java/com/example/springaihelloworld
    │   │   ├── SpringAiHelloWorldApplication.java   # Bootstrap + @ConfigurationPropertiesScan
    │   │   ├── chat
    │   │   │   ├── ChatController.java              # POST /api/v1/chat + anotações OpenAPI
    │   │   │   ├── ChatService.java                 # Chamada ao ChatClient e montagem do DTO
    │   │   │   ├── AiResponseException.java         # Resposta vazia/sem conteúdo
    │   │   │   └── dto
    │   │   │       ├── ChatRequest.java             # message + Bean Validation
    │   │   │       ├── ChatResponseDto.java         # answer, model, usage, latencyMs, answeredAt
    │   │   │       └── TokenUsageDto.java           # Contagem de tokens
    │   │   ├── common
    │   │   │   └── GlobalExceptionHandler.java      # ProblemDetail para todos os erros
    │   │   ├── config
    │   │   │   ├── AiConfig.java                    # Bean ChatClient + system prompt padrão
    │   │   │   ├── AiProperties.java                # app.ai.system-prompt
    │   │   │   ├── OllamaHealthIndicator.java       # GET /api/tags no health check
    │   │   │   ├── OllamaRetryConfig.java           # RetryTemplate curto e configurável
    │   │   │   └── OpenApiConfig.java               # Metadados do Swagger/OpenAPI
    │   │   └── web
    │   │       └── HomeController.java              # "/" -> /swagger-ui.html
    │   └── resources
    │       └── application.yml                      # Porta, Ollama, retry, Actuator, springdoc
    └── test/java/com/example/springaihelloworld
        ├── SpringAiHelloWorldApplicationTests.java  # Contexto sobe
        ├── chat/ChatControllerTest.java             # 200, 400 (branco) e 400 (ausente)
        ├── chat/ChatServiceTest.java                # Sucesso com usage e resposta sem geração
        └── common/GlobalExceptionHandlerTest.java   # Connection refused -> 503
```

## Como funciona

### ChatClient e ChatModel

O starter `spring-ai-starter-model-ollama` cria um `OllamaChatModel` apontando para
`spring.ai.ollama.base-url`. A propriedade `spring.ai.model.chat: ollama` indica ao Spring AI qual
implementação de chat usar, o que facilita trocar de provedor no futuro.

O `AiConfig` constrói um `ChatClient` de alto nível com o system prompt padrão vindo de
`AiProperties` (`app.ai.system-prompt`). O `ChatService` então executa:

```java
ChatResponse response = this.chatClient.prompt()
        .user(message)
        .call()
        .chatResponse();
```

O `ChatClient` monta a lista de mensagens (system + user), aplica as opções do modelo e delega ao
`ChatModel`. A chamada é **síncrona**: a resposta HTTP só retorna quando a LLM terminar de gerar
o texto. Não há streaming nesta versão.

**A aplicação é stateless e de turno único.** Cada `POST` envia apenas o system prompt fixo e a
mensagem atual: não existe `ChatMemory`, advisor de memória, `conversationId` nem persistência.
Por isso, uma pergunta de acompanhamento ("e o segundo ponto?") **não** terá acesso aos turnos
anteriores. Se precisar de contexto, envie o histórico dentro do próprio `message` ou implemente
memória em uma evolução futura.

### DTOs, validação e serialização

- `ChatRequest` é um `record` com `@NotBlank` e `@Size(min = 1, max = 4000)`. O `@Valid` no controller
  dispara a validação antes de o serviço ser chamado.
- `ChatResponseDto` e `TokenUsageDto` são `records` imutáveis, serializados pelo Jackson.
- `ChatService` valida a resposta do modelo: se não houver `result` ou se o texto vier nulo/vazio,
  lança `AiResponseException`, que vira `502`.
- `latencyMs` é medido com `System.nanoTime()` em volta da chamada ao `ChatClient`.
- `answeredAt` é um `Instant`, serializado em UTC no formato ISO-8601.
- Quando o provedor não informa tokens, `usage` retorna zeros em vez de `null`.

### Tratamento de erros com ProblemDetail

O `GlobalExceptionHandler` (`@RestControllerAdvice`) converte exceções em `ProblemDetail`
(RFC 9457), sempre com `title`, `status`, `detail` e `instance`:

| Exceção | Status | Título |
| --- | --- | --- |
| `MethodArgumentNotValidException` | 400 | Requisição inválida (inclui o mapa `errors`) |
| `HttpMessageNotReadableException` | 400 | Corpo da requisição inválido |
| `NoResourceFoundException` / `NoHandlerFoundException` | 404 | Recurso não encontrado |
| `HttpRequestMethodNotSupportedException` | 405 | Método HTTP não suportado |
| `HttpMediaTypeNotAcceptableException` | 406 | Tipo de resposta não suportado |
| `HttpMediaTypeNotSupportedException` | 415 | Tipo de conteúdo não suportado |
| `ResourceAccessException` | 503 | Ollama indisponível (inclui `ollamaBaseUrl`) |
| `TransientAiException` | 503 | Ollama temporariamente indisponível |
| `NonTransientAiException` | 502 | Erro no provedor de IA (inclui `providerMessage`) |
| `RestClientException` | 502 | Resposta do provedor malformada/incompleta |
| `AiResponseException` | 502 | Resposta inválida do provedor de IA |
| Qualquer outra | 500 | Erro interno |

Os detalhes técnicos completos ficam nos logs; o cliente recebe uma mensagem acionável.

### Política de retentativa

O `RetryTemplate` padrão do Spring AI pode fazer muitas tentativas com backoff longo. Este projeto
substitui essa política por uma curta, definida em `OllamaRetryConfig`:

- Até 2 retentativas (3 tentativas no total).
- Espera inicial de 500 ms, multiplicador 2, teto de 3 s.
- Só entram na retentativa `TransientAiException` e `ResourceAccessException`.
- Erros permanentes (`NonTransientAiException`) e respostas vazias não são repetidos.

O efeito prático é falhar rápido: com o Ollama parado, a API responde `503` em torno de 2 segundos
(500 ms + 1 s de espera, mais o tempo das tentativas de conexão), em vez de ficar pendurada por
minutos. Se a conexão TCP ficar "faminta" (firewall/NAT), o `connect-timeout` de 2 s limita cada
tentativa; nesse cenário, as 3 tentativas podem levar cerca de 8 s antes do `503`.

Cada retentativa é registrada em `WARN` pelo listener configurado em `OllamaRetryConfig`. Como o
bean `RetryTemplate` substitui o do Spring AI, as propriedades `spring.ai.retry.*` não são usadas;
neste projeto, use as variáveis `AI_RETRY_*`.

### Health indicator do Ollama

O `OllamaHealthIndicator` faz `GET {OLLAMA_BASE_URL}/api/tags` com timeouts de 2 s para conexão e
3 s para leitura. Se o daemon estiver acessível, o componente `ollama` fica `UP`; caso contrário,
fica `DOWN` e o Actuator responde **HTTP 503** no agregado.

Trecho da resposta com o Ollama parado:

```json
"ollama": {
  "status": "DOWN",
  "details": {
    "baseUrl": "http://localhost:11434",
    "error": "I/O error on GET request for \"http://localhost:11434/api/tags\": Connection refused"
  }
}
```

O health check verifica apenas a **conectividade** com o daemon. Ele não valida se o modelo está
disponível para a conta, se o login foi feito ou se há cota disponível. Por isso, `health UP` não
garante que o chat funcione; e `health DOWN` pode ocorrer por uma lentidão momentânea no
`/api/tags` mesmo que o chat ainda responda.

### Virtual threads, Actuator e shutdown

- `spring.threads.virtual.enabled: true` faz o Tomcat usar virtual threads. Como a chamada à LLM é
  bloqueante, isso permite atender muitas requisições concorrentes sem esgotar threads de
  plataforma — o limite real passa a ser a cota e a latência do provedor.
- O Actuator expõe `health`, `info` e `metrics`. O `info` inclui dados do build graças ao goal
  `build-info` do `spring-boot-maven-plugin`.
- `server.shutdown: graceful` com `spring.lifecycle.timeout-per-shutdown-phase: 20s` permite
  finalizar requisições em andamento antes de encerrar.
- `spring.http.clients.connect-timeout=2s` e `read-timeout=120s` limitam conexões penduradas. O
  read timeout é generoso porque a geração pode demorar; ajuste conforme o modelo.
- `server.error.include-message` e `include-stacktrace` estão como `never`: detalhes internos não
  vazam para o cliente.
- `management.endpoint.health.show-details=always` é conveniente para o exemplo, mas expõe caminho
  de disco, base URL e mensagens internas. Em produção, use `never` ou `when-authorized` e restrinja
  o acesso ao Actuator. O endpoint de chat também não tem autenticação: qualquer cliente com acesso
  à porta pode consumir a cota da sua conta Ollama.

## Testes

Execute na raiz do projeto:

```bash
./mvnw test
```

```powershell
.\mvnw.cmd test
```

Para rodar uma classe específica:

```bash
./mvnw test -Dtest=ChatControllerTest
```

```powershell
.\mvnw.cmd test -Dtest=ChatControllerTest
```

| Classe | Testes | O que cobre |
| --- | --- | --- |
| `ChatControllerTest` | 5 | Resposta `200`; `400` para mensagem em branco e ausente; `405` para método errado; `415` para `Content-Type` inválido. |
| `ChatServiceTest` | 3 | Sucesso com `usage`; resposta sem geração e resposta em branco viram `AiResponseException`. |
| `GlobalExceptionHandlerTest` | 4 | `503` para conexão recusada; `404` para rota inexistente; `406` para `Accept` inválido; `502` para resposta malformada do provedor. |
| `SpringAiHelloWorldApplicationTests` | 1 | O contexto Spring sobe com a configuração padrão. |
| **Total** | **13** | — |

Os testes **não precisam do Ollama**: o `ChatModel` é mockado nos testes de serviço e o contexto
não abre conexão com o daemon no startup. A primeira execução pode demorar porque o Maven baixa as
dependências.

## Build, empacotamento e execução

```bash
./mvnw clean package
java -jar target/spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

```powershell
.\mvnw.cmd clean package
java -jar target\spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

O `package` gera um jar executável do Spring Boot em
`target/spring-ai-hello-world-0.0.1-SNAPSHOT.jar`. Para pular os testes:

```bash
./mvnw clean package -DskipTests
```

```powershell
.\mvnw.cmd clean package -DskipTests
```

Para subir em outra porta sem recompilar:

```bash
SERVER_PORT=8081 java -jar target/spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

```powershell
$env:SERVER_PORT = "8081"
java -jar target\spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

## Validação deste projeto

### Linux — Ubuntu 26.04.1 LTS (2026-12-06)

Ambiente refeito do zero após sair do Windows, sem `sudo`:

- `./mvnw clean verify` compilou o projeto e executou os **13 testes** com sucesso
  (`BUILD SUCCESS`): JDK 21.0.13.1 do Ubuntu, Maven Wrapper 3.9.16, sem o Ollama para os
  testes unitários (o `ChatModel` é mockado). A primeira build baixou dependências que
  faltavam no cache local.
- Artefatos do Windows removidos e recriados no Linux: `target/` apagado e reconstruído;
  `.idea/` recriada sem o JDK `graalvm-jdk-ea-26` e sem o `workspace.xml` com o caminho
  Windows (`H:/...`) — ao abrir o projeto na IDE, selecione o JDK 21 local ao importar o
  `pom.xml`; `mvnw` mantido executável no Git (modo `100755`).
- **Smoke test real na porta 8081:** como a `8080` da máquina de validação já estava ocupada
  por outro serviço (não foi parado nem alterado), a API subiu com `SERVER_PORT=8081` e o
  Ollama já instalado por usuário (`~/.local/bin/ollama`, versão 0.40.21, modelo
  `llama3.2:1b` já baixado, sem `sudo`). Resultados: `GET /actuator/health` → **200 `UP`**
  com o componente `ollama` `UP`; `GET /v3/api-docs` → **200**; `GET /swagger-ui.html` →
  **302**; `POST /api/v1/chat` válido → **200** com `model: "llama3.2:1b"` e
  `usage` (`promptTokens: 81`, `completionTokens: 55`, `totalTokens: 136`); prompt em branco
  → **400**; rota inexistente → **404**.
- Os tempos dessa validação (build e startup lentos, geração de ~32 s) **não são
  referência de desempenho**: o projeto estava em disco NTFS externo, com caminho contendo
  espaços, e havia outra inferência/build concorrendo na máquina. Num filesystem nativo
  Linux o mesmo projeto deve iniciar e compilar bem mais rápido.

### Windows — validação anterior

O que foi verificado originalmente no Windows:

- `.\mvnw.cmd clean verify` compila o projeto e executa os **13 testes** com sucesso, sem o Ollama
  instalado.
- **Chamada real ao modelo:** com `ollama pull llama3.2:1b` e a API rodando, `POST /api/v1/chat`
  respondeu **200** com `model: "llama3.2:1b"`, texto gerado em português, contagem de tokens
  (`promptTokens`, `completionTokens`, `totalTokens`) e latência registrada no log da aplicação.
- O caminho de indisponibilidade foi exercitado com o Ollama parado: `POST /api/v1/chat` responde
  **503** com o `ProblemDetail` "Ollama indisponível" mostrado acima, em cerca de 2 s.
- `/actuator/health` responde **503** com o componente `ollama` em `DOWN` nesse cenário.
- Os caminhos `404` (rota inexistente), `405` (método errado), `406` (`Accept` inválido) e `415`
  (`Content-Type` inválido) foram exercitados com o jar empacotado e retornam `ProblemDetail`.

O que **não** foi verificado: chamadas a modelos cloud. Neste ambiente a conta Ollama Cloud
respondeu **402 Payment Required** (sem créditos), por isso o projeto passou a usar por padrão o
modelo local `llama3.2:1b`. Para usar cloud, adicione créditos em <https://ollama.com/plans> e
defina `OLLAMA_MODEL=gpt-oss:20b-cloud`.

## Licença

Este projeto está licenciado sob a **MIT License**. Consulte o arquivo [LICENSE](LICENSE).

Em resumo, você pode usar, copiar, modificar, mesclar, publicar, distribuir, sublicenciar e/ou vender
cópias do software, desde que mantenha o aviso de copyright e a permissão em todas as cópias ou
partes substanciais. O software é fornecido "como está", sem garantias de qualquer tipo.

## Referências

- Spring AI — documentação oficial: <https://docs.spring.io/spring-ai/reference/>
- Spring Boot — documentação oficial: <https://docs.spring.io/spring-boot/>
- Ollama — documentação: <https://docs.ollama.com/>
- Ollama — repositório e documentação: <https://github.com/ollama/ollama>
- Ollama — biblioteca de modelos: <https://ollama.com/library>
- Ollama — ficha do `llama3.2` (1B, 3B e variantes): <https://ollama.com/library/llama3.2>
- Ollama Cloud (opcional, exige créditos): <https://ollama.com/cloud>
- Download do Ollama: <https://ollama.com/download>
- springdoc-openapi: <https://springdoc.org/>
- RFC 9457 — Problem Details for HTTP APIs: <https://www.rfc-editor.org/rfc/rfc9457>
