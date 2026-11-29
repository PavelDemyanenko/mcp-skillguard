# Changelog

All notable changes to this project are documented here.
Format: [Keep a Changelog](https://keepachangelog.com/), versioning: [SemVer](https://semver.org/).

## [0.1.0] - Unreleased

### Added
- Multi-module Spring Boot starter: `skillguard-autoconfigure`,
  `skillguard-spring-boot-starter`, optional `skillguard-policy-decision`
  (Spring AI 2.1 Decision Models API, local-Ollama friendly).
- Hybrid skill publication (`HYBRID` / `NATIVE_ONLY` / `TOOL_FALLBACK_ONLY`):
  native `io.modelcontextprotocol/skills` extension (`skills/list`, `skills/get`,
  `resources/read`, SHA-256 / `sizeBytes` manifests, `server/discover` declaration)
  and fallback MCP tools with Elicitation.
- Stateless MRTR Elicitation for MCP `2026-07-28`: `BOOLEAN_FORM`, `CHALLENGE_TEXT_FORM`,
  `URL_REDIRECT`; sealed `requestState` (HMAC-SHA256 + skill/context/challenge/principal
  binding), key rotation, fail-fast secret validation (>= 32 bytes).
- Legacy adapters (2025-06-18 / 2025-11-25): Sync (`McpSyncServerExchange`) and
  Async WebFlux (`McpAsyncServerExchange`), configurable timeout and
  `on-elicitation-unsupported` policy.
- Tenant/principal isolation at every read point (`skills/list`, `skills/get`,
  `resources/read`, `tools/list`, `tools/call`); denials never reveal skill existence.
- SPIs: `SkillAccessAuthorizer`, `SkillPrincipalResolver`, `SkillPolicyValidator`,
  `UrlElicitationVerifier`, `SkillResourceLoader`, `OperationContextSanitizer`,
  `SkillMetrics`, elicitation handlers.
- Policy layer `OFF` / `AUDIT_ONLY` / `ENFORCE` (fail-closed), `operationContext` sanitization.
- Leak-free audit logging; Micrometer metrics with bounded tag cardinality.
- Change notifications: `subscriptions/listen` (Modern), `notifications/tools/list_changed` (Legacy).
- Integration tests via the SDK 2.2 `McpClient` (Modern MRTR, native skills, Legacy Sync/Async),
  BlockHound, ArchUnit Jackson 3 hygiene, JaCoCo gate >= 80%; CI on Java 21 / 25.
- Samples: `demo-modern-app` (all 3 MRTR strategies), `demo-legacy-webflux-app`.

### Known limitations
- BlockHound 1.0.19 cannot instrument JDK 22+; the blocking-call check runs on Java 21 in CI
  (with `-XX:+AllowRedefinitionToAddDeleteMethods`). Platform session/stream id generation
  (`UUID`/`SecureRandom` in the SDK transport) is whitelisted in the test; SkillGuard's own
  async handlers run off the event loop.
- In `HYBRID` mode the native channel returns instructions without Elicitation
  (guidance-level; see the README threat model).
- The `io.modelcontextprotocol/skills` extension is public beta; the protocol layer is
  isolated in `NativeSkillsFeature` / `NativeSkillsServerCustomizer`.