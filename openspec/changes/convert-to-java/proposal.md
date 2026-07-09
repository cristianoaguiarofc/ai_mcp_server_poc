## Why

The existing MCP score server is implemented in a runtime without strong typing and long-term enterprise maintainability. Converting to Java with Spring Boot and Spring AI provides a production-grade, type-safe foundation aligned with the broader ecosystem used in enterprise environments — and enables native use of Spring AI's `@Tool` annotation model for clean MCP protocol integration.

## What Changes

- Create a new standalone Maven project `mcp-score-server` using Spring Boot 4.1.0, Java 21, and Spring AI 2.0.0
- Expose a `POST /mcp` endpoint following the MCP Streamable HTTP transport (JSON-RPC 2.0) via `spring-ai-starter-mcp-server-webmvc`
- Implement `get_score(cpf)` tool returning a deterministic credit score between 0 and 1000
- Configure the server to run on port 8090, compatible with the existing root project's MCP client configuration
- Structure code in layers: entry point, configuration, tools (MCP controller), service, and model

## Capabilities

### New Capabilities
- `mcp-score-server`: Standalone Java/Spring Boot MCP server exposing the `get_score` tool via the Streamable HTTP transport on port 8090

### Modified Capabilities

## Impact

- **New project**: `mcp-score-server/` directory alongside the root project — no changes to the existing root project
- **Dependencies**: Spring Boot 4.1.0 parent POM, Spring AI BOM 2.0.0, `spring-ai-starter-mcp-server-webmvc`, `spring-boot-starter-web`
- **Integration**: Root project (`ai_agent_poc_v2`) already configured to consume `http://localhost:8090/mcp` — no changes needed there
- **Runtime**: Requires Java 21 and Maven; server must be started before the root project
