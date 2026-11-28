# Spring AI Hello World

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI-2.1.0-6DB33F)
![Ollama](https://img.shields.io/badge/Ollama-Cloud-000000?logo=ollama&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.9.16-C71A36?logo=apachemaven&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-yellow.svg)

Este projeto é uma API REST mínima, sem interface gráfica própria, que envia prompts para um
modelo de linguagem usando **Spring AI** e **Ollama**. O endpoint `POST /api/v1/chat` recebe uma
mensagem, chama o modelo configurado e devolve o texto gerado junto com o nome do modelo, o
consumo de tokens, a latência e o instante da resposta. A aplicação demonstra, de forma didática,
os blocos básicos de uma integração com LLM em Java: `ChatClient`, DTOs com Bean Validation,
tratamento de erros com `ProblemDetail` (RFC 9457), política de retentativa curta, health check
do Ollama, Actuator, virtual threads e documentação OpenAPI/Swagger. O modelo padrão é
`gpt-oss:120b-cloud`, um modelo **cloud** servido pelo Ollama Cloud — mas, como explicado abaixo,
ele continua exigindo o Ollama instalado e em execução na sua máquina.

> **PRÉ-REQUISITO: Ollama instalado e em execução.**
> A aplicação conversa com o daemon local em `http://localhost:11434`. Sem o Ollama rodando,
> autenticado (`ollama signin` ou login no aplicativo desktop) e com o modelo disponível para a
> sua conta, o chat responde **503** ou **502**. O sufixo `-cloud` **não** elimina essa
> dependência: ele apenas indica que a inferência acontece nos servidores da Ollama, e não no seu
> hardware.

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
    end

    DEV["Cliente HTTP<br/>curl, REST Client, Postman"] --> API
    SW["Swagger UI<br/>localhost:8080/swagger-ui.html"] --> API
    API -->|"HTTP :11434"| OLL
    OLL -->|"HTTPS - conta Ollama autenticada"| CLOUD["Ollama Cloud<br/>gpt-oss:120b-cloud"]
```

O fluxo de uma chamada é:

1. O cliente envia `POST /api/v1/chat` com um JSON contendo `message`.
2. O `ChatController` valida o corpo e delega ao `ChatService`.
3. O `ChatService` usa o `ChatClient` (configurado em `AiConfig`) para montar o prompt com o
   system prompt padrão e chamar o `ChatModel`.
4. O `OllamaChatModel`, criado pelo starter do Spring AI, faz uma requisição HTTP ao daemon
   local do Ollama em `OLLAMA_BASE_URL`.
5. O daemon encaminha a inferência para o Ollama Cloud quando o modelo tem o sufixo `-cloud`.
6. A resposta volta pelo mesmo caminho e é convertida no DTO `ChatResponseDto`.

### Por que um modelo cloud ainda exige o Ollama local?

Esse é o ponto que mais confunde quem começa. O Spring AI não fala com a API pública do Ollama
Cloud: o starter `spring-ai-starter-model-ollama` fala o protocolo HTTP do **daemon do Ollama**,
que escuta em `http://localhost:11434`. O daemon funciona como um gateway:

- Ele resolve o nome do modelo (`gpt-oss:120b-cloud`) junto ao catálogo da Ollama Cloud e
  verifica se a sua conta tem acesso a ele. Modelos cloud **não são baixados**: o daemon apenas
  encaminha a requisição.
- Ele autentica a chamada com a conta obtida em `ollama signin` (ou no login do aplicativo
  desktop) e aplica as condições e quotas do seu plano.
- Ele encaminha os tokens para a nuvem e devolve a resposta ao Spring AI.

O `gpt-oss:120b-cloud` é listado na biblioteca oficial da Ollama como um modelo cloud com 128K de
contexto e suporte a texto/thinking: <https://ollama.com/library/gpt-oss>.

Consequências práticas:

- **Sem o daemon rodando**, a API nem consegue iniciar a conversa: a conexão é recusada e o
  resultado é `503 Service Unavailable`.
- **Sem `ollama signin`**, o daemon não consegue autorizar o modelo cloud; o erro tende a virar
  `502 Bad Gateway` com a mensagem do provedor.
- **Com nome de modelo errado ou sem acesso/cota**, o daemon devolve um erro que a API mapeia
  para `502`. Para modelos **locais**, também é necessário baixá-los antes com `ollama pull`.
- **Sem internet**, o modelo cloud não funciona. Para uso offline, troque `OLLAMA_MODEL` por um
  modelo local.
- **GPU não é necessária** para modelos `-cloud`: o daemon apenas transporta a requisição. Os
  pesos e o processamento ficam na nuvem.

## Pré-requisitos

| Item | Observação |
| --- | --- |
| JDK 21 ou superior | `java -version` deve mostrar 21+. O `maven-enforcer-plugin` falha o build se a versão for menor. |
| Maven | Não é preciso instalar: o Maven Wrapper (`mvnw`/`mvnw.cmd`) baixa o Maven 3.9.16 na primeira execução. Requer internet. |
| Ollama | Instalado e em execução. Necessário para qualquer chamada real ao modelo. |
| Conta na Ollama | Necessária para modelos com sufixo `-cloud`. Faça login com `ollama signin` ou pelo aplicativo desktop. |
| Portas livres | `8080` para a API e `11434` para o Ollama. |
| Internet | Necessária para modelos cloud, para a primeira build e para baixar dependências. |

## Configurando o Ollama

A instalação é feita uma única vez. Depois, o daemon precisa estar em execução sempre que você
for usar a API.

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

### macOS

1. Baixe o aplicativo em <https://ollama.com/download> e arraste para a pasta **Applications**.
2. Abra o Ollama; ele mantém o daemon em execução e adiciona o comando `ollama` ao `PATH`.
3. Confira em um terminal:

   ```bash
   ollama --version
   ```

4. Se necessário, rode `ollama serve` em um terminal dedicado.

### Passos comuns a todos os sistemas

Com o daemon em execução, faça login e faça um teste rápido:

```bash
ollama signin
ollama run gpt-oss:120b-cloud "Olá"
ollama list
```

O que cada comando faz:

- `ollama signin` autentica sua conta da Ollama. Em máquinas sem navegador, o comando imprime uma
  URL para concluir o login em outro dispositivo. No Windows e no macOS, também é possível entrar
  pelo próprio aplicativo desktop.
- `ollama run gpt-oss:120b-cloud "Olá"` faz uma inferência de teste. Modelos `-cloud` **não
  precisam ser baixados**: o comando já executa o modelo na nuvem. A primeira chamada pode demorar
  mais por causa do "cold start".
- `ollama list` mostra os modelos baixados na sua máquina. Modelos cloud não precisam aparecer
  nessa lista; use `ollama run` para validar o acesso.

> **`ollama pull` e modelos cloud:** o comando `ollama pull` serve para baixar modelos **locais**.
> Para modelos com sufixo `-cloud`, ele é desnecessário — a inferência acontece na nuvem e o
> acesso é validado pela conta.

> **Atenção:** não execute `ollama serve` se o daemon já estiver rodando pelo aplicativo ou pelo
> systemd. Nesse caso, o comando falha com "address already in use". Para checar se ele está no ar,
> acesse `http://localhost:11434/api/tags` ou rode `ollama list`.

### Modelos disponíveis e alternativas

O modelo padrão do projeto é definido em `application.yml` e pode ser trocado pela variável
`OLLAMA_MODEL`. Alguns exemplos:

| Modelo | Tipo | Observação |
| --- | --- | --- |
| `gpt-oss:120b-cloud` | Cloud | Padrão do projeto. 128K de contexto, text/thinking. Latência e consumo de cota tendem a ser maiores. |
| `gpt-oss:20b-cloud` | Cloud | Alternativa mais leve e rápida para testes do dia a dia. |
| `llama3.2` | Local | Exemplo de modelo que roda na sua máquina. Exige download, RAM/GPU e não usa a nuvem. |

A ficha oficial do modelo padrão está em <https://ollama.com/library/gpt-oss>. Para usar outro
modelo cloud, basta executá-lo uma vez para validar o acesso:

```bash
ollama run gpt-oss:20b-cloud "Olá"
```

```powershell
$env:OLLAMA_MODEL = "gpt-oss:20b-cloud"
.\mvnw.cmd spring-boot:run
```

```bash
OLLAMA_MODEL=gpt-oss:20b-cloud ./mvnw spring-boot:run
```

Para usar um modelo local, baixe-o com `ollama pull <modelo>` e ajuste `OLLAMA_MODEL`. Nesse caso,
a inferência roda no seu hardware, não há consumo de cota da nuvem e o download pode ser grande.

### Ollama Cloud: conta, plano e quotas

Modelos com o sufixo `-cloud` são executados nos servidores da Ollama. Os dois modos de uso — CLI
ou aplicativo desktop — exigem uma conta Ollama. A disponibilidade dos modelos e as quotas
dependem da conta/plano; consulte <https://ollama.com/cloud> e a lista de modelos cloud em
<https://ollama.com/search?c=cloud>. Na prática:

- Faça login com `ollama signin` (CLI) ou pelo aplicativo desktop antes de usar um modelo cloud.
- Modelos cloud não precisam ser baixados; `ollama run <modelo>` já os executa na nuvem.
- Erros de autenticação, indisponibilidade ou cota aparecem como falha do provedor e chegam à API
  como **502**, com uma mensagem em `providerMessage`.
- O texto enviado no prompt sai da sua máquina e é processado na nuvem. Evite enviar dados
  sensíveis em um projeto de exemplo.

## Início rápido (Quick start)

### Opção 1: rodando com o Maven Wrapper

Clone o repositório (ou baixe o ZIP) e entre na pasta do projeto. No Windows (PowerShell ou cmd):

```powershell
cd spring-ai-hello-world
.\mvnw.cmd spring-boot:run
```

No Linux ou macOS:

```bash
cd spring-ai-hello-world
./mvnw spring-boot:run
```

Quando o log mostrar que a aplicação iniciou na porta 8080, abra:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- A raiz <http://localhost:8080/> redireciona para o Swagger UI.
- Health check: <http://localhost:8080/actuator/health>

Expanda `POST /api/v1/chat`, clique em **Try it out**, envie um prompt e clique em **Execute**.

### Opção 2: jar empacotado

Pare a instância anterior (as duas opções usam a porta 8080) e execute:

```powershell
.\mvnw.cmd clean package
java -jar target\spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

```bash
./mvnw clean package
java -jar target/spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

O `clean package` também executa os testes. Para pular os testes, use `-DskipTests`.

### Trocando configurações sem editar arquivos

As variáveis de ambiente têm precedência sobre o `application.yml`. Exemplos:

```powershell
$env:OLLAMA_MODEL = "gpt-oss:20b-cloud"
$env:SERVER_PORT = "8081"
.\mvnw.cmd spring-boot:run
```

```bash
OLLAMA_MODEL=gpt-oss:20b-cloud SERVER_PORT=8081 ./mvnw spring-boot:run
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
  "model": "gpt-oss:120b-cloud",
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

O campo `answer` é texto livre. Este projeto não usa *structured outputs* (JSON schema); modelos
cloud atualmente não oferecem esse recurso, e a API não depende dele.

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

Modelo inexistente ou indisponível para a conta (exemplo ilustrativo):

```json
{
  "title": "Erro no provedor de IA",
  "status": 502,
  "detail": "O Ollama recusou ou não conseguiu processar a requisição. Confira se o modelo configurado existe e está disponível.",
  "instance": "/api/v1/chat",
  "providerMessage": "model \"gpt-oss:120b-cloud\" not found"
}
```

O campo `providerMessage` é truncado em 500 caracteres. Falhas de login, indisponibilidade ou cota
da Ollama Cloud também chegam por esse caminho.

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
| `OLLAMA_MODEL` | `gpt-oss:120b-cloud` | `spring.ai.ollama.chat.model` | Modelo usado no chat. Modelos cloud são resolvidos pela conta; modelos locais precisam estar baixados (`ollama pull`). |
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
  no startup. Modelos cloud não precisam de download; modelos locais devem ser baixados
  manualmente com `ollama pull <modelo>`.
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

```powershell
.\mvnw.cmd test
```

```bash
./mvnw test
```

Para rodar uma classe específica:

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

```powershell
.\mvnw.cmd clean package
java -jar target\spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

```bash
./mvnw clean package
java -jar target/spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

O `package` gera um jar executável do Spring Boot em
`target/spring-ai-hello-world-0.0.1-SNAPSHOT.jar`. Para pular os testes:

```powershell
.\mvnw.cmd clean package -DskipTests
```

Para subir em outra porta sem recompilar:

```powershell
$env:SERVER_PORT = "8081"
java -jar target\spring-ai-hello-world-0.0.1-SNAPSHOT.jar
```

## Validação deste projeto

O que foi verificado:

- `.\mvnw.cmd clean verify` compila o projeto e executa os **13 testes** com sucesso, sem o Ollama
  instalado.
- O caminho de indisponibilidade foi exercitado com o Ollama parado: `POST /api/v1/chat` responde
  **503** com o `ProblemDetail` "Ollama indisponível" mostrado acima, em cerca de 2 s.
- `/actuator/health` responde **503** com o componente `ollama` em `DOWN` nesse cenário.
- Os caminhos `404` (rota inexistente), `405` (método errado), `406` (`Accept` inválido) e `415`
  (`Content-Type` inválido) foram exercitados com o jar empacotado e retornam `ProblemDetail`.

O que **não** foi verificado: chamadas reais à LLM. Este ambiente não possui Ollama instalado, e
nenhum prompt foi enviado a um modelo. Para obter uma resposta de verdade, conclua a configuração
do Ollama descrita neste README e envie um prompt pelo Swagger ou por `curl`.

## Solução de problemas

| Sintoma | Causa provável | O que fazer |
| --- | --- | --- |
| `503` com "Não foi possível conectar ao Ollama" | Daemon parado, endereço errado ou porta diferente. | Inicie o Ollama (`ollama serve` ou o aplicativo) e confira `http://localhost:11434/api/tags`. Verifique se `OLLAMA_BASE_URL` aponta para o endereço correto. |
| `502` com "model ... not found" | Nome do modelo errado ou modelo indisponível para a conta. | Confira se `OLLAMA_MODEL` usa o nome exato (ex.: `gpt-oss:120b-cloud`) e se sua conta tem acesso. Para modelos **locais**, rode `ollama pull <modelo>` e confira `ollama list`. |
| `502` com mensagem de `401`, `403`, `unauthorized` ou cota | Login não feito, conta sem acesso ou quota esgotada. | Rode `ollama signin` (ou entre pelo app desktop), confira a conta/plano em <https://ollama.com/cloud> e teste `ollama run gpt-oss:20b-cloud "Olá"`. |
| Ollama instalado, mas "não está rodando" | O aplicativo foi fechado ou o serviço não iniciou. | Windows/macOS: abra o Ollama. Linux: `sudo systemctl start ollama`. Alternativa: `ollama serve` em um terminal. |
| `ollama serve` falha com "address already in use" | O daemon já está em execução. | Não inicie duas vezes. Teste `ollama list` ou acesse `/api/tags`. |
| Porta 8080 em uso | Outra instância da API ou outro processo ocupa a porta. | Pare o processo anterior ou use `SERVER_PORT=8081`. Lembre de ajustar a URL do Swagger. No Windows: `netstat -ano` (procure por `:8080`). No Linux/macOS: `lsof -i :8080`. |
| Swagger não abre (404) | URL errada, porta diferente ou aplicação não iniciou. | Use exatamente `http://localhost:8080/swagger-ui.html`; confira o log de startup e a porta configurada. |
| Resposta demora muito | Latência do modelo cloud, fila no provedor ou prompt grande. | A chamada é síncrona e não há streaming. Teste com um prompt curto ou outro modelo. O read timeout padrão é de `120s`; ajuste `HTTP_CLIENT_READ_TIMEOUT` se necessário. |
| `/actuator/health` DOWN, mas o chat funciona | O health check usa timeouts curtos e pode falhar em uma lentidão momentânea. | Confirme com `ollama run gpt-oss:120b-cloud "Olá"` ou acesse `/api/tags` e observe se o chat responde. Se ambos funcionam, foi falso negativo do health. |
| `/actuator/health` UP, mas o chat falha | O daemon está acessível, porém o modelo, o login ou a cota estão com problema. | Verifique `ollama signin`, o nome em `OLLAMA_MODEL` e a mensagem em `providerMessage` no `502`. Para modelos locais, confira `ollama list`. |
| Perguntas de acompanhamento "esquecem" o que foi dito | Comportamento esperado: a API é stateless e de turno único. | Envie o contexto necessário na própria mensagem ou implemente memória de conversa. |
| `.\mvnw.cmd` não reconhecido no PowerShell | Falta o prefixo `.\` ou o terminal está em outra pasta. | Use `.\mvnw.cmd clean package`. Em caso de bloqueio, rode `cmd /c mvnw.cmd clean package`. No Git Bash, use `./mvnw`. |
| Build falha no `maven-enforcer-plugin` | Java ou Maven abaixo do mínimo. | Instale o JDK 21 e confira `java -version`. O wrapper já garante o Maven 3.9.16. |
| `400` mesmo com JSON aparentemente válido | JSON malformado, corpo ausente ou `message` em branco. | Valide o JSON, envie o campo `message` e garanta texto não vazio. |
| `400` com `message` acima de 4000 caracteres | Limite de tamanho da requisição. | Reduza o prompt. O limite é intencional para um projeto de exemplo. |
| `405` ao acessar o endpoint | Método HTTP diferente de `POST`. | Use `POST /api/v1/chat`; o campo `supportedMethods` na resposta confirma o método aceito. |
| `406` ao enviar um prompt | Cabeçalho `Accept` sem `application/json`. | Envie `Accept: application/json` ou omita o cabeçalho. |
| `415` ao enviar o corpo | `Content-Type` diferente de `application/json`. | Envie `Content-Type: application/json` e um corpo JSON válido. |
| `502` com "Resposta inválida do provedor" | O Ollama respondeu em formato inesperado/incompleto. | Confira a versão do Ollama e teste o modelo com `ollama run`; veja `providerMessage` nos logs/resposta. |

## Limitações e próximos passos

Este é um projeto de exemplo, deliberadamente pequeno. Limitações atuais:

- **Sem memória de conversa**: a API é stateless e de turno único. Cada requisição envia apenas a
  mensagem atual + system prompt; perguntas de acompanhamento não lembram turnos anteriores. Não
  há `ChatMemory`, advisor de memória, `conversationId` nem persistência.
- **Sem streaming**: a resposta só chega ao final da geração. Não há SSE nem `Flux`.
- **Sem ferramentas**: não há function calling, tools ou integração com APIs externas.
- **Sem RAG**: não há vector store, embeddings nem base de conhecimento.
- **Sem saída estruturada**: `answer` é texto livre; não há JSON schema/structured outputs.
  Modelos cloud atualmente não suportam esse recurso, e o projeto não depende dele.
- **Sem autenticação ou autorização**: o endpoint é aberto; também não há rate limiting nem CORS
  configurado.
- **Sem persistência**: nada é salvo em banco; não há auditoria de prompts/respostas.
- **Sem Docker**: não há `Dockerfile` nem `compose.yaml`.
- **Observabilidade limitada**: Actuator e logs, sem tracing distribuído nem métricas de negócio.
- **Sem testes de integração reais**: os testes usam mocks e não exercitam o Ollama.
- **Sem limite de tokens de saída**: há timeouts HTTP globais (2 s de conexão e 120 s de leitura),
  mas não um limite de tokens específico por modelo.
- **Sem validação antecipada do `OLLAMA_BASE_URL`**: uma URL inválida só aparece na primeira chamada
  (ou no health check), não no startup.
- **Sem guardrails**: não há filtro de prompt injection, moderação ou proteção de dados sensíveis.
- **Actuator detalhado e API aberta**: o health check expõe caminho de disco e base URL, e o chat
  não tem autenticação/rate limiting. Adequado para uso local, não para exposição pública.

Ideias realistas de evolução:

1. Adicionar `ChatMemory` com `MessageChatMemoryAdvisor` para conversas com contexto.
2. Expor um endpoint com streaming SSE usando `stream()`.
3. Registrar ferramentas com `@Tool` e habilitar function calling.
4. Implementar RAG com `VectorStore` e uma fonte de documentos.
5. Proteger a API com Spring Security, rate limiting e validação de tamanho por cliente.
6. Empacotar em Docker e subir API + Ollama com `compose.yaml`.
7. Adicionar testes de integração com Testcontainers ou um Ollama real em CI.
8. Instrumentar com Micrometer Tracing e métricas de latência/tokens por modelo.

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
- Ollama Cloud: <https://ollama.com/cloud>
- Ollama — modelos cloud: <https://ollama.com/search?c=cloud>
- Ollama — ficha do `gpt-oss` (128K, text/thinking): <https://ollama.com/library/gpt-oss>
- Download do Ollama: <https://ollama.com/download>
- springdoc-openapi: <https://springdoc.org/>
- RFC 9457 — Problem Details for HTTP APIs: <https://www.rfc-editor.org/rfc/rfc9457>
