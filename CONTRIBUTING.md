# Contributing to MCP SkillGuard

Thanks for considering a contribution!

## Development setup

- Java 21+ (CI also runs 25), Maven via the included wrapper (`./mvnw`).
- Build and test everything: `./mvnw verify` (includes the JaCoCo >= 80% line/branch gate).
- Run a sample: `./mvnw -pl samples/demo-modern-app spring-boot:run`.

## Project layout

| Module | Purpose |
|---|---|
| `skillguard-autoconfigure` | core registry, native skills extension, elicitation handlers, auto-configuration |
| `skillguard-policy-decision` | optional policy validator on the Spring AI Decision Models API |
| `skillguard-spring-boot-starter` | dependency aggregator |
| `samples/` | runnable demo applications |

## Ground rules

- Keep the core protocol-agnostic; MCP-specific code stays in `nativeext` / `elicitation`
  adapters and auto-configuration.
- Fail-closed by default: any confirmation/state/policy failure must not return the instruction.
- Never log instruction texts, `operationContext`, form field values or URL tokens at
  INFO/WARN/ERROR; never add high-cardinality values to metric tags.
- Public SPI and configuration changes need an ADR in `docs/adr/` (numbering starts at ADR-0001).
- Tests are part of the change: unit tests for logic, integration tests via the SDK `McpClient`
  for protocol behavior. WebFlux paths must stay non-blocking (BlockHound).
- Jackson 3 only (`tools.jackson.*`); `com.fasterxml.jackson` imports are enforced against
  by an ArchUnit test.

## Pull requests

1. Fork and branch from `main`.
2. Make your change with tests; run `./mvnw verify`.
3. Update `CHANGELOG.md` (Unreleased section) and docs if behavior changes.
4. Open a PR describing the motivation and the trade-offs.

## Reporting bugs / security issues

- Functional bugs: GitHub Issues.
- Security vulnerabilities: see [SECURITY.md](SECURITY.md) — please do not open public issues.