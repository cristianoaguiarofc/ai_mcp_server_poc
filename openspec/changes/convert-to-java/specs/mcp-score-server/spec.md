## ADDED Requirements

### Requirement: MCP server exposes Streamable HTTP endpoint
The system SHALL expose a `POST /mcp` endpoint implementing the MCP Streamable HTTP transport (JSON-RPC 2.0) on port 8090.

#### Scenario: Initialize handshake
- **WHEN** a client sends `POST /mcp` with `{"method": "initialize", "params": {"protocolVersion": "2024-11-05", "capabilities": {}, "clientInfo": {...}}}`
- **THEN** the server responds HTTP 200 with a JSON-RPC 2.0 result containing `serverInfo`, `protocolVersion`, and `capabilities`

#### Scenario: Tools list
- **WHEN** a client sends `POST /mcp` with `{"method": "tools/list"}`
- **THEN** the server responds HTTP 200 with a JSON-RPC 2.0 result listing the `get_score` tool including its name, description, and `inputSchema`

#### Scenario: Tool call dispatch
- **WHEN** a client sends `POST /mcp` with `{"method": "tools/call", "params": {"name": "get_score", "arguments": {"cpf": "<value>"}}}`
- **THEN** the server responds HTTP 200 with a JSON-RPC 2.0 result containing `content[0].text` with a JSON string

### Requirement: get_score tool returns deterministic credit score
The system SHALL provide the `get_score(cpf)` MCP tool that accepts a CPF string and returns a deterministic credit score integer in the range [0, 1000].

#### Scenario: Same CPF always produces same score
- **WHEN** `get_score` is called with the same CPF value multiple times
- **THEN** the response MUST contain the identical score integer on every call

#### Scenario: Score is within valid range
- **WHEN** `get_score` is called with any valid CPF
- **THEN** the returned score SHALL be an integer between 0 and 1000 inclusive

#### Scenario: CPF with formatting characters is accepted
- **WHEN** `get_score` is called with a CPF formatted as `"123.456.789-09"`
- **THEN** the system SHALL strip non-digit characters before computing the score and return a valid result

### Requirement: Response payload contains CPF and score
The `get_score` tool response text SHALL be a JSON object with fields `cpf` (the original input string) and `score` (the computed integer).

#### Scenario: Response structure
- **WHEN** `get_score("123.456.789-09")` is called
- **THEN** `content[0].text` SHALL be a JSON string of the form `{"cpf":"123.456.789-09","score":<integer>}`

### Requirement: Server runs on port 8090
The system SHALL listen on TCP port 8090 by default.

#### Scenario: Startup on correct port
- **WHEN** the application starts without any port override
- **THEN** it SHALL accept HTTP connections on port 8090

### Requirement: Server uses Servlet stack (not WebFlux)
The system SHALL use the Spring MVC (Servlet) stack via `spring-ai-starter-mcp-server-webmvc`.

#### Scenario: Compatible with synchronous MCP client
- **WHEN** the root project's MCP client (configured with `type: ASYNC`, streamable-http) connects
- **THEN** the handshake SHALL complete successfully with no transport errors
