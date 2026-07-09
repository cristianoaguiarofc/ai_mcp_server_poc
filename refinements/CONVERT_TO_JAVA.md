# Prompt: Criar servidor MCP de score em Java com Spring AI

## Objetivo

ATUALIZE OU REFATORE ESTE PROJETO

O servidor deve:
- Expor um endpoint `POST /mcp` seguindo o protocolo MCP Streamable HTTP (JSON-RPC 2.0).
- Disponibilizar a ferramenta `get_score(cpf)` que retorna um score de crédito determinístico entre 0 e 1000.
- Rodar na porta **8090**.

---

## Arquitetura em camadas

```
┌─────────────────────────────────────────────────────────────────────┐
│                    Cliente MCP (projeto raiz)                        │
│           POST http://localhost:8090/mcp  (JSON-RPC 2.0)            │
└────────────────────────────┬────────────────────────────────────────┘
                             │
┌────────────────────────────▼────────────────────────────────────────┐
│  CAMADA AUTO-CONFIGURADA — spring-ai-starter-mcp-server-webmvc      │
│                                                                      │
│  McpStreamableHttpServerTransportProvider                            │
│    └── Servlet registrado em /mcp                                    │
│         ├── "initialize"   → responde com serverInfo + capabilities  │
│         ├── "tools/list"   → lê ToolCallbackProvider e monta lista  │
│         └── "tools/call"   → despacha para o método @Tool correto   │
└────────────────────────────┬────────────────────────────────────────┘
                             │ injeta
┌────────────────────────────▼────────────────────────────────────────┐
│  CAMADA DE CONFIGURAÇÃO — McpServerConfiguration.java               │
│                                                                      │
│  @Configuration                                                      │
│  Cria o bean ToolCallbackProvider apontando para ScoreTools          │
└────────────────────────────┬────────────────────────────────────────┘
                             │ instancia
┌────────────────────────────▼────────────────────────────────────────┐
│  CAMADA DE TOOLS (equivalente ao Controller no MCP)                  │
│  ScoreTools.java                                                     │
│                                                                      │
│  Método @Tool(name = "get_score")                                    │
│    └── define o schema JSON de entrada (parâmetros do método)        │
│    └── define a descrição da ferramenta                              │
│    └── devolve String que vira content[0].text na resposta JSON-RPC  │
└────────────────────────────┬────────────────────────────────────────┘
                             │ delega
┌────────────────────────────▼────────────────────────────────────────┐
│  CAMADA DE SERVIÇO — ScoreService.java                               │
│                                                                      │
│  @Service                                                            │
│  Contém a lógica de negócio: cálculo determinístico do score         │
└────────────────────────────┬────────────────────────────────────────┘
                             │ usa
┌────────────────────────────▼────────────────────────────────────────┐
│  CAMADA DE MODELO — ScoreResponse.java                               │
│                                                                      │
│  record ScoreResponse(String cpf, int score)                         │
│  Representa a resposta serializada como JSON                         │
└─────────────────────────────────────────────────────────────────────┘
```

---

## Como o `spring-ai-starter-mcp-server-webmvc` funciona

O starter faz a seguinte auto-configuração ao subir:

1. **Detecta** todos os beans do tipo `ToolCallbackProvider` registrados no contexto Spring.
2. **Cria** um `McpSyncServer` com a lista de ferramentas extraídas desses providers.
3. **Registra** um Servlet que escuta `POST /mcp`.
4. **Mapeia** cada requisição JSON-RPC 2.0 para seu handler interno:

```
POST /mcp  { "method": "initialize" }   →  responde com protocolVersion, capabilities, serverInfo
POST /mcp  { "method": "tools/list" }   →  itera os ToolCallbackProvider e devolve a lista
POST /mcp  { "method": "tools/call" }   →  usa reflexão para chamar o método @Tool cujo
                                             name bate com params.name; empacota o retorno
                                             em {"content": [{"type": "text", "text": "..."}]}
```

O schema JSON de cada ferramenta é **gerado automaticamente** a partir dos tipos dos parâmetros do método anotado com `@Tool`. O desenvolvedor escreve apenas a lógica de negócio.

---

## Estrutura de pastas

```
mcp-score-server/
├── pom.xml
├── mvnw
├── mvnw.cmd
├── .mvn/
│   └── wrapper/
│       └── maven-wrapper.properties
└── src/
    └── main/
        ├── java/
        │   └── com/
        │       └── example/
        │           └── mcp_score_server/
        │               ├── McpScoreServerApplication.java
        │               ├── configurations/
        │               │   └── McpServerConfiguration.java
        │               ├── tools/
        │               │   └── ScoreTools.java
        │               ├── services/
        │               │   └── ScoreService.java
        │               └── models/
        │                   └── ScoreResponse.java
        └── resources/
            └── application.yml
```

---

## 1. `pom.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>4.1.0</version>
        <relativePath/>
    </parent>

    <groupId>com.example</groupId>
    <artifactId>mcp-score-server</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <name>mcp-score-server</name>
    <description>MCP Score Server</description>

    <properties>
        <java.version>21</java.version>
        <spring-ai.version>2.0.0</spring-ai.version>
    </properties>

    <dependencies>

        <!--
            Spring Web (Servlet stack / Tomcat).
            Obrigatório porque o starter webmvc depende da Servlet API.
            Sobe o Tomcat embutido que hospeda o endpoint /mcp.
        -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>

        <!--
            Servidor MCP com transporte Streamable HTTP (Servlet stack).
            Auto-configura o endpoint POST /mcp e gerencia todo o protocolo
            JSON-RPC 2.0 (initialize, tools/list, tools/call).
            Descobre automaticamente beans do tipo ToolCallbackProvider.
            NÃO use o webflux: manter Servlet stack em ambos os projetos
            garante compatibilidade no handshake MCP.
        -->
        <dependency>
            <groupId>org.springframework.ai</groupId>
            <artifactId>spring-ai-starter-mcp-server-webmvc</artifactId>
        </dependency>

        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>

    </dependencies>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.ai</groupId>
                <artifactId>spring-ai-bom</artifactId>
                <version>${spring-ai.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>

</project>
```

---

## 2. `McpScoreServerApplication.java`

```java
package com.example.mcp_score_server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class McpScoreServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(McpScoreServerApplication.class, args);
    }
}
```

---

## 3. `models/ScoreResponse.java`

DTO de resposta. Usando `record` do Java 21. O Jackson serializa automaticamente para JSON.

```java
package com.example.mcp_score_server.models;

public record ScoreResponse(String cpf, int score) {
}
```

---

## 4. `services/ScoreService.java`

Responsável exclusivamente pela lógica de negócio: cálculo determinístico do score a partir do CPF. O mesmo CPF sempre produz o mesmo score. O resultado está sempre entre 0 e 1000.

```java
package com.example.mcp_score_server.services;

import org.springframework.stereotype.Service;

@Service
public class ScoreService {

    public int calculate(String cpf) {
        String digits = cpf.replaceAll("[^\\d]", "");
        int seed = 0;
        for (int i = 0; i < digits.length(); i++) {
            seed += Character.getNumericValue(digits.charAt(i)) * (i + 1);
        }
        return (seed * 37 + 113) % 1001;
    }
}
```

---

## 5. `tools/ScoreTools.java`

Esta é a camada equivalente a um controller, mas no mundo MCP. Um método anotado com `@Tool` define uma ferramenta que o cliente MCP pode chamar. A classe é um POJO simples, sem anotação Spring, porque o wiring é feito pela camada de configuração.

- `@Tool` define o nome e a descrição da ferramenta expostos via `tools/list`.
- `@ToolParam` define a descrição de cada parâmetro, que compõe o `inputSchema` gerado automaticamente.
- O retorno `String` é empacotado pelo starter no formato `content[0].text` da resposta JSON-RPC.

```java
package com.example.mcp_score_server.tools;

import com.example.mcp_score_server.models.ScoreResponse;
import com.example.mcp_score_server.services.ScoreService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class ScoreTools {

    private final ScoreService scoreService;
    private final ObjectMapper objectMapper;

    public ScoreTools(ScoreService scoreService, ObjectMapper objectMapper) {
        this.scoreService = scoreService;
        this.objectMapper = objectMapper;
    }

    @Tool(
        name = "get_score",
        description = "Consulta o score de crédito de um CPF. Retorna um valor entre 0 e 1000."
    )
    public String getScore(
        @ToolParam(description = "CPF do cliente (apenas dígitos ou formatado com pontos e traço)")
        String cpf
    ) {
        int score = scoreService.calculate(cpf);
        try {
            return objectMapper.writeValueAsString(new ScoreResponse(cpf, score));
        } catch (JsonProcessingException e) {
            return "{\"cpf\":\"" + cpf + "\",\"score\":" + score + "}";
        }
    }
}
```

---

## 6. `configurations/McpServerConfiguration.java`

Conecta todas as camadas. Instancia `ScoreTools` injetando suas dependências e expõe o bean `ToolCallbackProvider`, que o starter MCP detecta automaticamente para popular `tools/list` e rotear `tools/call`.

Se o projeto crescer com mais ferramentas, basta adicioná-las em `.toolObjects(...)`:

```java
.toolObjects(new ScoreTools(...), new OutraFerramenta(...))
```

```java
package com.example.mcp_score_server.configurations;

import com.example.mcp_score_server.services.ScoreService;
import com.example.mcp_score_server.tools.ScoreTools;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpServerConfiguration {

    @Bean
    public ToolCallbackProvider scoreToolCallbackProvider(
            ScoreService scoreService,
            ObjectMapper objectMapper
    ) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(new ScoreTools(scoreService, objectMapper))
                .build();
    }
}
```

---

## 7. `application.yml`

```yaml
spring:
  application:
    name: mcp-score-server
  ai:
    mcp:
      server:
        name: score-mock
        version: 1.0.0
        type: SYNC

server:
  port: 8090

logging:
  level:
    root: INFO
    com.example.mcp_score_server: DEBUG
```

O endpoint `POST /mcp` é registrado automaticamente pelo starter. Não é necessário criar nenhum controller.

---

## 8. Fluxo completo de uma requisição `tools/call`

```
POST /mcp  {"method": "tools/call", "params": {"name": "get_score", "arguments": {"cpf": "123.456.789-09"}}}
      │
      ▼
McpStreamableHttpServerTransportProvider  (starter — recebe a requisição HTTP)
      │
      ▼
McpSyncServer  (starter — identifica method = "tools/call", busca tool pelo name)
      │
      ▼
MethodToolCallbackProvider  (configurado em McpServerConfiguration)
      │  usa reflexão para localizar o método @Tool com name = "get_score"
      ▼
ScoreTools.getScore("123.456.789-09")
      │
      ▼
ScoreService.calculate("123.456.789-09")
      │  digits = "12345678909"
      │  seed = soma ponderada dos dígitos
      │  retorna (seed * 37 + 113) % 1001  →  ex.: 850
      ▼
ScoreTools  serializa ScoreResponse("123.456.789-09", 850)
      │  retorna String: {"cpf":"123.456.789-09","score":850}
      ▼
McpSyncServer  empacota em:
      │  {"content": [{"type": "text", "text": "{\"cpf\":\"123.456.789-09\",\"score\":850}"}]}
      ▼
McpStreamableHttpServerTransportProvider  envolve em JSON-RPC 2.0:
      {
        "jsonrpc": "2.0",
        "id": 3,
        "result": {
          "content": [{"type": "text", "text": "{\"cpf\":\"123.456.789-09\",\"score\":850}"}]
        }
      }
      ▼
HTTP 200 → cliente
```

---

## 9. Resumo das responsabilidades por arquivo

| Arquivo | Camada | Responsabilidade |
|---|---|---|
| `McpScoreServerApplication.java` | Entry Point | Inicializa o contexto Spring e o Tomcat |
| `application.yml` | Configuração | Porta, nome/versão do servidor MCP, log |
| `McpServerConfiguration.java` | Configuração | Wiring: cria `ToolCallbackProvider` com `ScoreTools` |
| `ScoreTools.java` | Tools (MCP Controller) | Define contrato MCP: nome, descrição, schema, retorno |
| `ScoreService.java` | Serviço | Lógica de negócio: cálculo determinístico do score |
| `ScoreResponse.java` | Modelo | DTO serializado como JSON pelo Jackson |

---

## 10. Checklist de criação

- [ ] Criar `pom.xml` com `spring-ai-starter-mcp-server-webmvc` e `spring-boot-starter-web`.
- [ ] Criar `McpScoreServerApplication.java` com `@SpringBootApplication`.
- [ ] Criar `models/ScoreResponse.java` como `record`.
- [ ] Criar `services/ScoreService.java` com `@Service` e o método `calculate(String cpf)`.
- [ ] Criar `tools/ScoreTools.java` como POJO com `@Tool` e `@ToolParam`.
- [ ] Criar `configurations/McpServerConfiguration.java` com `@Configuration` e o bean `ToolCallbackProvider`.
- [ ] Criar `application.yml` com `server.port: 8090`, `spring.ai.mcp.server.name` e `version`.
- [ ] Compilar: `./mvnw clean package -DskipTests`.
- [ ] Iniciar: `./mvnw spring-boot:run`.
- [ ] Testar `initialize`:
  ```bash
  curl -s -X POST http://localhost:8090/mcp \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"test","version":"1.0"}}}' | jq .
  ```
- [ ] Testar `tools/list`:
  ```bash
  curl -s -X POST http://localhost:8090/mcp \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","id":2,"method":"tools/list"}' | jq .
  ```
- [ ] Testar `get_score`:
  ```bash
  curl -s -X POST http://localhost:8090/mcp \
    -H "Content-Type: application/json" \
    -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"get_score","arguments":{"cpf":"123.456.789-09"}}}' | jq .
  ```

---

## 11. Integração com o projeto raiz

O projeto raiz (`ai_agent_poc_v2`) já está configurado para consumir este servidor. Não altere nada nele.

```yaml
# application.yml do projeto raiz — já configurado
spring:
  ai:
    mcp:
      client:
        type: ASYNC
        streamable-http:
          connections:
            score-service:
              url: http://localhost:8090
              endpoint: /mcp
```

**Ordem de inicialização:**

```bash
# Terminal 1 — deve estar rodando ANTES do agente
cd mcp-score-server
./mvnw spring-boot:run

# Terminal 2
cd ai_agent_poc_v2
./mvnw spring-boot:run
```

Ao subir, o projeto raiz executa automaticamente o handshake `initialize`, descobre `get_score` via `tools/list` e disponibiliza a ferramenta para o `ChatClient`.
