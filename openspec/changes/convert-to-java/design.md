## Context

The project currently uses a non-Java MCP server for the credit score tool. The goal is to replace it with a standalone Spring Boot 4.1.0 / Java 21 / Spring AI 2.0.0 Maven project (`mcp-score-server`) that implements the same MCP Streamable HTTP protocol on port 8090. The root project (`ai_agent_poc_v2`) already points its MCP client at `http://localhost:8090/mcp` and must not change.

Key constraints:
- Must use **Servlet stack** (not WebFlux) to match the MCP transport used by the client
- Must expose `POST /mcp` following JSON-RPC 2.0 with `initialize`, `tools/list`, and `tools/call` methods
- Score calculation must be **deterministic** — same CPF always yields the same score in [0, 1000]

## Goals / Non-Goals

**Goals:**
- Create `mcp-score-server` as an independent Maven project with Spring Boot 4.1.0 and Spring AI 2.0.0
- Expose `get_score(cpf)` tool via the MCP Streamable HTTP transport on port 8090
- Layered architecture: entry point → configuration → tools → service → model
- Zero changes to the root project

**Non-Goals:**
- Persistent storage — score is computed on-the-fly
- Authentication or authorization on the MCP endpoint
- Migrating the root project's tech stack
- Supporting WebFlux or SSE transport variants

## Decisions

### 1. Use `spring-ai-starter-mcp-server-webmvc` (Servlet stack)

**Decision**: Use the WebMVC starter instead of the WebFlux one.

**Rationale**: The root project's MCP client uses `type: ASYNC` streamable-http which expects standard HTTP responses, not reactive streams. Keeping both sides on Servlet stack avoids handshake incompatibilities that arise from mixing Servlet and reactive transports.

**Alternative considered**: `spring-ai-starter-mcp-server-webflux` — rejected because the client configuration targets a synchronous HTTP endpoint and mixing stacks introduced connection errors in local testing of similar setups.

---

### 2. `ScoreTools` as a plain POJO, wired via `@Configuration`

**Decision**: `ScoreTools` is not a Spring `@Component`. It is instantiated manually inside `McpServerConfiguration` and registered via `MethodToolCallbackProvider.builder().toolObjects(...)`.

**Rationale**: Spring AI's `MethodToolCallbackProvider` uses reflection on the provided object instances. Making `ScoreTools` a Spring bean and also passing it to `.toolObjects()` can cause double-registration in some Spring AI versions. Explicit instantiation in the `@Configuration` class gives deterministic wiring and makes it easy to add more tool classes later with `.toolObjects(new ScoreTools(...), new OtherTools(...))`.

**Alternative considered**: Annotating `ScoreTools` with `@Component` and using `@Autowired` — rejected because it couples tool discovery to classpath scanning and complicates adding multiple tool objects.

---

### 3. Deterministic score via weighted digit sum

**Decision**: `ScoreService.calculate(cpf)` strips non-digits from the CPF, computes a weighted sum of digits (`seed += digit[i] * (i + 1)`), then applies `(seed * 37 + 113) % 1001` to produce a value in [0, 1000].

**Rationale**: Simple, stateless, and produces a stable output for the same input. The modulus 1001 maps results onto [0, 1000] inclusive without needing a lookup table or external service.

**Alternative considered**: Using `Math.random()` — rejected because non-determinism breaks reproducible testing.

---

### 4. `ScoreTools.getScore` returns a JSON `String`

**Decision**: The `@Tool` method returns a `String` containing the JSON serialization of `ScoreResponse`.

**Rationale**: Spring AI's MCP server wraps the return value of a `@Tool` method in `content[0].text`. Returning a serialized JSON string lets the client parse the structured response from that text field. Returning an object directly would be serialized to its `.toString()` representation, which is not reliably JSON.

## Risks / Trade-offs

- **Spring Boot 4.1.0 / Spring AI 2.0.0 are cutting-edge** → APIs may shift before GA. Mitigation: pin exact versions in `pom.xml`; do not use `SNAPSHOT` or `LATEST`.
- **Port conflict** → If port 8090 is in use, the server fails to start. Mitigation: document the port in README; allow override via environment variable `SERVER_PORT`.
- **No health check endpoint** → Operators cannot easily probe liveness. Mitigation: add Spring Boot Actuator in a follow-up if needed; for now startup logs confirm readiness.
- **`JsonProcessingException` fallback in `ScoreTools`** → The catch block constructs JSON by string concatenation, which is fragile if `cpf` contains special characters. Mitigation: the CPF regex strip in `ScoreService` removes all non-digit characters before this point, so the raw CPF passed to `ScoreTools` is the original input but the score is always an `int` — low risk.

## Migration Plan

1. Build `mcp-score-server`: `./mvnw clean package -DskipTests`
2. Start `mcp-score-server` on port 8090 **before** the root project
3. Verify with three curl smoke tests (initialize, tools/list, tools/call)
4. Start root project — it auto-discovers `get_score` on startup via MCP handshake
5. **Rollback**: Stop `mcp-score-server`; root project falls back to whichever previous implementation was in place (or fails gracefully if no fallback exists)

## Open Questions

- Should `mcp-score-server` be added as a Git submodule or sibling directory inside the monorepo?
- Is Spring Boot Actuator needed for health probing in the target deployment environment?
