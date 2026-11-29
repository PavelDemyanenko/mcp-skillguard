<p align="center">
  <img src="docs/assets/logo-512.png" width="220" alt="MCP SkillGuard logo">
</p>

<h1 align="center">MCP SkillGuard</h1>

<p align="center">
  Skills over MCP with human-in-the-loop guardrails, run by your AI agent<br>
  (Claude Code, Cursor, any MCP client): declarative SKILL.md instructions, tenant isolation,<br>
  and nothing sensitive is handed over until a human <b>confirms</b>.
</p>

<p align="center">
  <a href="https://github.com/PavelDemyanenko/mcp-skillguard/actions/workflows/ci.yml"><img src="https://github.com/PavelDemyanenko/mcp-skillguard/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a>
  <a href="https://central.sonatype.com/artifact/io.github.paveldemyanenko/skillguard-spring-boot-starter"><img src="https://img.shields.io/maven-central/v/io.github.paveldemyanenko/skillguard-spring-boot-starter" alt="Maven Central"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="MIT license"></a>
  <img src="https://img.shields.io/badge/Java-21%2B-blue" alt="Java 21+">
</p>

<p align="center"><a href="README.ru.md">Русская версия</a></p>

---

MCP SkillGuard turns any Spring Boot MCP server into a skill provider: declarative
`SKILL.md` instructions, SHA-256 manifests, tenant isolation, prompt-injection policy
checks, and built-in confirmation (Elicitation) before an agent receives a sensitive
instruction.

- **Protocols**: MCP `2026-07-28` (stateless Multi-Round-Trip Requests) and Legacy
  `2025-06-18` / `2025-11-25` (Sync + WebFlux Async).
- **Publication**: native `io.modelcontextprotocol/skills` extension
  (`skills/list`, `skills/get`, `resources/read`, `server/discover`) **and** fallback
  MCP tools with Elicitation — hybrid by default.
- **Confirmation strategies**: `BOOLEAN_FORM`, `CHALLENGE_TEXT_FORM` (type the exact
  target name), `URL_REDIRECT` (one-time link to a protected page outside the LLM context).
- **Stack**: Java 21+, Spring Boot 4.2, Spring AI 2.1, MCP Java SDK 2.2, Jackson 3.

> Elicitation is a **guardrail, not a cryptographic proof of human approval** — some MCP
> clients can auto-approve forms. Always keep independent server-side authorization (RBAC)
> on tools that change state. See [Threat model](#threat-model--limitations).

## Install

```xml
<dependency>
  <groupId>io.github.paveldemyanenko</groupId>
  <artifactId>skillguard-spring-boot-starter</artifactId>
  <version>0.1.0</version>
</dependency>
```

The starter activates automatically when a Spring AI MCP server is on the classpath
(`spring-ai-starter-mcp-server-webmvc` or `-webflux`). No `@ComponentScan`, no extra code.

### Modern (MCP 2026-07-28)

```yaml
spring:
  ai:
    mcp:
      server:
        protocol: MODERN
        modern:
          request-state-secret: ${MCP_REQUEST_STATE_SECRET}  # >= 32 bytes, shared across replicas
          request-state-ttl: 5m

mcp:
  skill:
    publication-mode: HYBRID
    skills:
      - name: destructive-sql-guard
        description: "Safe execution of destructive SQL operations"
        instruction-location: classpath:skills/destructive-sql-guard/SKILL.md
        references:
          - classpath:skills/destructive-sql-guard/references/backup-checklist.md
        elicitation-strategy: CHALLENGE_TEXT_FORM
        challenge-field-name: targetDatabase
        challenge-prompt: "Type the exact target database name:"
```

The first tool call returns `InputRequiredResult` with a sealed `requestState`; the client
repeats the call with `inputResponses` + `requestState`. MCP 2026-07-28 clients handle the
round-trip automatically. Clients without Elicitation support are rejected with `-32021`
before any business logic runs.

### Legacy (2025-06-18 / 2025-11-25)

```yaml
spring:
  ai:
    mcp:
      server:
        protocol: STREAMABLE   # or SSE; type: SYNC (default) | ASYNC (WebFlux)

mcp:
  skill:
    publication-mode: TOOL_FALLBACK_ONLY
    on-elicitation-unsupported: FAIL   # FAIL | SKIP | WARN
    elicitation-timeout: 60s
    skills:
      - name: repo-delete-guard
        description: "Irreversible git repository deletion procedure"
        instruction-location: file:/etc/mcp-skills/repo-delete-guard.md
        elicitation-strategy: BOOLEAN_FORM
```

### Run the demos

```bash
./mvnw -pl samples/demo-modern-app spring-boot:run          # all 3 MRTR strategies
./mvnw -pl samples/demo-legacy-webflux-app spring-boot:run  # Legacy Async WebFlux
```

## Publication modes

| `mcp.skill.publication-mode` | Native `skills/*` + `skill://` resources | Fallback tools + Elicitation |
|---|---|---|
| `HYBRID` (default) | yes | yes |
| `NATIVE_ONLY` | yes | no |
| `TOOL_FALLBACK_ONLY` | no | yes |

Skill files are published as `skill://<name>/<path>` resources with SHA-256 and `sizeBytes`
in the manifest. Registry changes are broadcast via `subscriptions/listen` (Modern) and
`notifications/tools/list_changed` (Legacy).

## Configuration reference (`mcp.skill.*`)

| Property | Default | Description |
|---|---|---|
| `enabled` | `true` | starter activation |
| `publication-mode` | `HYBRID` | `HYBRID` / `NATIVE_ONLY` / `TOOL_FALLBACK_ONLY` |
| `on-elicitation-unsupported` | `FAIL` | `FAIL` / `SKIP` / `WARN` (Legacy) |
| `elicitation-timeout` | `60s` | user response timeout (Legacy) |
| `max-context-length` | `500` | `operationContext` limit after sanitization |
| `max-skill-size-bytes` | `131072` | per-file size limit |
| `modern.request-state-previous-secrets` | `[]` | previous keys for rotation |
| `policy.mode` | `ENFORCE` | `OFF` / `AUDIT_ONLY` / `ENFORCE` |
| `policy.min-confidence` | `0.85` | Decision Models validator threshold |
| `skills[]` | — | declarative skills (below) |

Skill fields: `name` (`^[a-zA-Z0-9_-]{1,64}$`, unique), `description`,
`instruction` **XOR** `instruction-location` (`classpath:` / `file:`), `references[]`,
`allowed-tenants[]`, `required-authorities[]`, `require-confirmation` (default `true`,
fail-safe), `elicitation-strategy`, `challenge-field-name`, `challenge-prompt`,
`confirmation-prompt`, `confirmation-url-template` (with `{requestId}`),
`accept-operation-context` (default `true`).

`requestState` secret and TTL live in the platform namespace:
`spring.ai.mcp.server.modern.request-state-secret` / `request-state-ttl`.

## Cluster setup & key rotation

Modern mode is fully stateless: MRTR state travels through the client inside a sealed
`requestState` (HMAC-SHA256 bound to principal / method / primitive name / TTL, plus
skill name / hash(operationContext) / hash(challenge) / hash(principalId)).

1. Set a **shared secret of at least 32 bytes** on every replica
   (`MCP_REQUEST_STATE_SECRET`). Missing or short secret = startup failure (fail-fast).
2. Rotation: put the new secret into `request-state-secret`, move the old one into
   `mcp.skill.modern.request-state-previous-secrets[]`. State is sealed with the active
   key and opened with any configured key. Drop the old secret after the TTL expires.
3. No sticky sessions required.

## Threat model & limitations

- **Elicitation is a guardrail, not a cryptographic guarantee of human approval.**
  Some clients auto-approve forms via hooks. Tools that change state (SQL, payments,
  deletions) must keep independent RBAC/ABAC checks and/or their own Elicitation at the
  execution point.
- **Skills are guidance-level controls.** An agent may skip a skill or deviate from it.
- **In `HYBRID` mode the native channel returns instructions without Elicitation**
  (`skills/get`, `resources/read`); native-channel protection relies on client-side
  approval via SHA-256. Use `TOOL_FALLBACK_ONLY` plus independent RBAC where confirmation
  is mandatory.
- **SHA-256 manifests** detect silent modification of an already-approved skill, but the
  hashes come from the same server — this is not an independent trust signature.
- **Prompt injection**: every skill is a potential injection vector. Enable the policy
  validator; `ENFORCE` blocks violators before publication (fail-closed).
- **URL_REDIRECT**: one-time link semantics and cryptographic matching of the SSO user
  to the MCP request initiator are the responsibility of your external confirmation
  service via the `UrlElicitationVerifier` SPI. URL skills fail fast at startup without it.
- **Audit**: instruction texts, `operationContext`, `ElicitResult.content()` and URL tokens
  are never logged at INFO/WARN/ERROR; `principalId` appears only as a SHA-256 hash.
  Metric tags never include high-cardinality identifiers.

## Extension points (SPI)

Every SPI is overridable with a plain `@Bean` (`@ConditionalOnMissingBean`):

| SPI | Purpose |
|---|---|
| `SkillAccessAuthorizer` | tenant/principal filtering at every read point; RBAC/ABAC integration |
| `SkillPrincipalResolver` | extract `SkillPrincipal` from `McpTransportContext` |
| `SkillPolicyValidator` | prompt-injection / forbidden-pattern checks before publication |
| `UrlElicitationVerifier` | URL confirmation status + user matching |
| `SkillResourceLoader` | load SKILL.md from DB / Git / S3 / Config Server |
| `OperationContextSanitizer` | context sanitization policy |
| `SkillMetrics` | custom monitoring |
| `ModernMrtrElicitationHandler`, `LegacySyncElicitationHandler`, `LegacyAsyncElicitationHandler` | custom confirmation flows |

Spring Security integration example (transport context extractor):

```java
@Bean
McpTransportContextExtractor<ServerRequest> securityContextExtractor() {
  return request -> McpTransportContext.create(Map.of(
      "principal", request.principal().orElse(null),
      "tenantId", request.headers().firstHeader("X-Tenant-Id")));
}
```

Default context keys: `principal` (`java.security.Principal`), `tenantId`, `authorities`.
The default authorizer checks the skill's `allowed-tenants` / `required-authorities`;
**empty restrictions mean access for everyone** — override the bean for production.

### Policy module (Decision Models API)

```xml
<dependency>
  <groupId>io.github.paveldemyanenko</groupId>
  <artifactId>skillguard-policy-decision</artifactId>
  <version>0.1.0</version>
</dependency>
```

With a `DecisionModel` bean present (e.g. local Ollama — corporate skills never leave your
perimeter), the starter uses a typed yes/no decision with the `mcp.skill.policy.min-confidence`
threshold. Validation runs at startup/registration only, never on the hot path.
Model failure = fail-closed.

## Observability

Micrometer metrics (automatic no-op fallback without Micrometer):

- `mcp.skill.invocations` (Counter): `skill`, `channel`, `outcome`
- `mcp.skill.elicitation.duration` (Timer): `skill`, `strategy`, `outcome`
- `mcp.skill.overhead.duration` (Timer): `skill`, `channel`
- `mcp.skill.policy.validations` (Counter): `skill`, `decision`

## Build & test

```bash
./mvnw verify   # unit + integration tests, JaCoCo gate >= 80% (line/branch)
```

- Integration tests start real MCP servers and talk to them with the SDK 2.2 `McpClient`.
- BlockHound verifies the WebFlux event loop stays non-blocking. BlockHound 1.0.19 cannot
  instrument JDK 22+, so CI runs it on Java 21 (flow tests run on both 21 and 25).
  Known platform limitation: the SDK transport generates session/stream ids via
  `UUID`/`SecureRandom` on the event loop at initialize — whitelisted in the test;
  SkillGuard's own async handlers run on `boundedElastic`.
- CI: GitHub Actions, Java 21 / 25 matrix.

## Out of scope

SkillGuard does **not** implement MCP Tasks (background operations / sub-agent loops) or
File Uploads — those belong to the host application. Skills may describe orchestration
scenarios for Task tools and uploaded-file processing.

## Documentation

- [Migration guide](docs/MIGRATION.md)
- [Changelog](CHANGELOG.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)
- Russian README: [README.ru.md](README.ru.md)

## License

[MIT](LICENSE)