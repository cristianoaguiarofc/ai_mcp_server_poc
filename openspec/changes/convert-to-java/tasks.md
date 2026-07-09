## 1. Project Scaffolding

- [x] 1.1 Create the `mcp-score-server/` directory at the same level as the root project
- [x] 1.2 Create `pom.xml` with Spring Boot 4.1.0 parent, Spring AI BOM 2.0.0, `spring-boot-starter-web`, and `spring-ai-starter-mcp-server-webmvc` dependencies
- [x] 1.3 Create `.mvn/wrapper/maven-wrapper.properties` and generate `mvnw` / `mvnw.cmd` wrappers (`mvn wrapper:wrapper`)

## 2. Entry Point

- [x] 2.1 Create `src/main/java/com/example/mcp_score_server/McpScoreServerApplication.java` with `@SpringBootApplication` and `main` method

## 3. Configuration

- [x] 3.1 Create `src/main/resources/application.yml` with `server.port: 8090`, `spring.ai.mcp.server.name: score-mock`, `version: 1.0.0`, `type: SYNC`, and debug logging for `com.example.mcp_score_server`

## 4. Model Layer

- [x] 4.1 Create `src/main/java/com/example/mcp_score_server/models/ScoreResponse.java` as a Java 21 `record` with fields `cpf` (String) and `score` (int)

## 5. Service Layer

- [x] 5.1 Create `src/main/java/com/example/mcp_score_server/services/ScoreService.java` annotated `@Service` with method `calculate(String cpf)` implementing the deterministic score: strip non-digits, compute weighted digit sum, return `(seed * 37 + 113) % 1001`

## 6. Tools Layer

- [x] 6.1 Create `src/main/java/com/example/mcp_score_server/tools/ScoreTools.java` as a plain POJO (no Spring annotation) with constructor injecting `ScoreService` and `ObjectMapper`
- [x] 6.2 Add `getScore(String cpf)` method annotated with `@Tool(name = "get_score", description = "...")` and `@ToolParam` on the `cpf` parameter; return JSON string of `ScoreResponse`

## 7. Configuration Bean

- [x] 7.1 Create `src/main/java/com/example/mcp_score_server/configurations/McpServerConfiguration.java` annotated `@Configuration`
- [x] 7.2 Add `scoreToolCallbackProvider` bean method that instantiates `ScoreTools` and registers it via `MethodToolCallbackProvider.builder().toolObjects(...).build()`

## 8. Build and Smoke Test

- [x] 8.1 Compile: `./mvnw clean package -DskipTests` — verify BUILD SUCCESS
- [x] 8.2 Start server: `./mvnw spring-boot:run` — verify it listens on port 8090
- [ ] 8.3 Test `initialize`: `curl -s -X POST http://localhost:8090/mcp -H "Content-Type: application/json" -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"test","version":"1.0"}}}' | jq .`
- [ ] 8.4 Test `tools/list`: `curl -s -X POST http://localhost:8090/mcp -H "Content-Type: application/json" -d '{"jsonrpc":"2.0","id":2,"method":"tools/list"}' | jq .` — verify `get_score` appears
- [ ] 8.5 Test `tools/call`: `curl -s -X POST http://localhost:8090/mcp -H "Content-Type: application/json" -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"get_score","arguments":{"cpf":"123.456.789-09"}}}' | jq .` — verify `content[0].text` contains `{"cpf":"123.456.789-09","score":<integer>}`

## 9. Integration Verification

- [ ] 9.1 Start root project (`ai_agent_poc_v2`) with `mcp-score-server` already running — verify MCP handshake completes in root project startup logs
- [ ] 9.2 Invoke `get_score` through the root project's `ChatClient` and verify the response is consistent with direct curl test
