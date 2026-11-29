# AGENTS.md — MCP SkillGuard

Guide for AI coding agents and engineers working on this repository.

## 1. Project purpose and boundaries

Multi-module Spring Boot Starter for hybrid publication of server-side skills
(**Skills over MCP**) and standardized human-in-the-loop confirmation (**MCP Elicitation**)
in MCP servers.

In scope:
- Skill loading, caching, SHA-256 / `sizeBytes` manifests, tenant/principal filtering
  (`SkillRegistry`).
- Hybrid publication (`HYBRID` | `NATIVE_ONLY` | `TOOL_FALLBACK_ONLY`):
  native `io.modelcontextprotocol/skills` extension via `McpServerCustomizer`,
  fallback MCP tools with built-in Elicitation.
- Stateless MRTR Elicitation for MCP `2026-07-28` and backward-compatible adapters
  (Sync + WebFlux Async) for Legacy `2025-06-18` / `2025-11-25`.
- Confirmation strategies: `BOOLEAN_FORM`, `CHALLENGE_TEXT_FORM`, `URL_REDIRECT`.
- Pre-publication policy validation (`SkillPolicyValidator` SPI + optional
  `skillguard-policy-decision` module on the Spring AI Decision Models API).
- Leak-free audit logging and optional Micrometer metrics.

Strictly out of scope:
- **MCP Tasks** (background operations / sub-agent loops) and **File Uploads** —
  do not add these primitives to the starter.

Changes to the public SPI, the `requestState` cryptographic scheme, protocol formats,
or major dependency versions require an ADR in `docs/adr/ADR-XXXX-*.md` before code
(numbering starts at ADR-0001).

## 2. Stack and hard version rules

Versions are managed through official BOMs (`spring-boot-dependencies`, `spring-ai-bom`).
Never override transitive artifact versions from the BOMs manually.

| Component | Version | Rule |
|---|---|---|
| Java | 21 baseline, CI on 25 | records, pattern matching, Virtual Threads compatibility |
| Spring Boot | 4.2.x | `AutoConfiguration.imports`, full AOT compatibility |
| Spring AI | 2.1.x (`spring-ai-bom`) | Modern MCP, Decision Models API |
| MCP Java SDK | 2.2.x | transitively from `spring-ai-bom` |
| Jackson | Jackson 3 (`tools.jackson.*`) | `com.fasterxml.jackson.*` 2.x imports are forbidden (ArchUnit-enforced) |
| Validation | Jakarta Bean Validation 3.1 | `@Validated` on `@ConfigurationProperties` |
| Metrics | Micrometer (optional) | automatic `NoOpSkillMetrics` fallback |
| Testing | JUnit (Jupiter), AssertJ, Mockito, Reactor Test, BlockHound | integration tests use the SDK `McpClient`, no Testcontainers for MCP itself |

## 3. Module and package layout

```text
mcp-skillguard/
├── skillguard-autoconfigure/
│   └── src/main/java/io/github/paveldemyanenko/skillguard/
│       ├── autoconfigure/   # SkillStarterAutoConfiguration, SkillModernMcpAutoConfiguration,
│       │                    # SkillLegacySyncAutoConfiguration, SkillLegacyAsyncAutoConfiguration,
│       │                    # SkillStarterProperties, publication conditions
│       ├── core/            # SkillDefinition, SkillManifest, SkillResourceLoader,
│       │                    # SkillAccessAuthorizer, SkillRegistry, SkillPrincipal(+Resolver)
│       ├── nativeext/       # NativeSkillsFeature, NativeSkillsServerCustomizer,
│       │                    # dynamic tool/resource repositories, change notifications
│       ├── elicitation/     # strategies, outcomes, ModernMrtr / LegacySync / LegacyAsync handlers,
│       │                    # requestState payload + rotating codec, UrlElicitationVerifier, sanitizer
│       ├── policy/          # SkillPolicyValidator, PolicyMode, NoOpSkillPolicyValidator
│       ├── metrics/         # SkillMetrics, MicrometerSkillMetrics, NoOpSkillMetrics
│       └── audit/           # SkillAuditLogger
├── skillguard-policy-decision/   # DecisionModelSkillPolicyValidator + auto-configuration
├── skillguard-spring-boot-starter/  # aggregator (pom only)
├── samples/
│   ├── demo-modern-app/
│   └── demo-legacy-webflux-app/
└── docs/adr/
```

## 4. Non-negotiable engineering rules

- **Fail-closed**: any confirmation, state-binding or policy failure must not return the
  skill instruction. Denials must not reveal whether a skill exists.
- **Stateless Modern**: no per-session in-memory MRTR state; everything travels in the
  sealed `requestState`. Cluster-shared secret >= 32 bytes, fail-fast at startup.
- **No data leaks**: never log instruction texts, `operationContext`, `ElicitResult.content()`
  or URL tokens at INFO/WARN/ERROR; `principalId` only as SHA-256. No high-cardinality
  metric tags (traceId, principalId, sessionId, user arguments).
- **Isolation everywhere**: tenant/principal checks on `skills/list`, `skills/get`,
  `resources/read`, `tools/list`, `tools/call`.
- **Non-blocking WebFlux**: no blocking calls on the Netty event loop; BlockHound-tested.
  File I/O only at startup/registration.
- **AOT-friendly auto-configuration**: explicit `@Bean` + `@ConditionalOnMissingBean`,
  no `@ComponentScan`, no runtime classpath scanning.
- **Performance**: skill overhead <= 5 ms p99 excluding user wait; manifests precomputed.
- **Tests are deliverables**: unit + integration (real `McpClient`), JaCoCo >= 80%
  line/branch gate in `verify`.

## 5. Workflow

1. Read the README (configuration reference, threat model) before changing behavior.
2. For SPI/crypto/protocol/major-version changes: write the ADR first.
3. Implement with tests; run `./mvnw verify` (Java 21 and 25 when possible).
4. Update `CHANGELOG.md` (Unreleased) and docs; keep README.md and README.ru.md in sync.
5. Conventional-style commit messages (`feat:`, `fix:`, `test:`, `docs:`, `ci:`, `build:`).