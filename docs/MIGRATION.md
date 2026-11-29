# Migration Guide

## 1. From hand-rolled skills / elicitation to SkillGuard

1. Add the `skillguard-spring-boot-starter` dependency (and a Spring AI MCP server
   transport starter if you don't have one yet).
2. Move instruction texts into `SKILL.md` files (`classpath:` or `file:`) and declare
   skills under `mcp.skill.skills[]` (see the README configuration reference).
3. Replace custom confirmations with the built-in strategies:
   - boolean confirmation → `BOOLEAN_FORM`;
   - type-the-target-name → `CHALLENGE_TEXT_FORM` (`challenge-field-name`);
   - external page / checkout / secret entry → `URL_REDIRECT` + a `UrlElicitationVerifier` bean.
4. Remove your own skill `tools/list` handlers — publication is handled by the starter.
5. Move tenant authorization rules into `allowed-tenants` / `required-authorities`
   or a custom `SkillAccessAuthorizer` bean.
6. Review the threat model: Elicitation does not replace RBAC on executing tools.

## 2. From Legacy (2025-xx) to Modern (2026-07-28)

1. Upgrade the host to Spring Boot 4.2 / Spring AI 2.1 (MCP SDK 2.2).
2. Set `spring.ai.mcp.server.protocol=MODERN`.
3. Configure a shared cluster secret:
   `spring.ai.mcp.server.modern.request-state-secret` (>= 32 bytes) and `request-state-ttl`.
   Without a valid secret the application fails fast at startup.
4. Legacy session-bound waiting is replaced by stateless MRTR: the first tool call returns
   `InputRequiredResult`; the client repeats the call with `inputResponses` and `requestState`.
   Modern clients perform the round-trip automatically; clients without Elicitation support
   receive `-32021` before any logic runs.
5. `elicitation-timeout` and `on-elicitation-unsupported` apply to Legacy mode only;
   in Modern mode the lifetime is governed by `request-state-ttl`.
6. For clusters, configure key rotation (README, "Cluster setup & key rotation").
7. Legacy clients keep working through the built-in Legacy auto-configurations
   (`protocol=STREAMABLE|SSE`, `type=SYNC|ASYNC`) — no fork required.

## 3. Configuration compatibility

The canonical property schema is documented in the README configuration reference.
Draft-era names (`confirmation-mode`, `required-roles`, `skill-directory`,
`policy.on-violation`) are **not supported**; use `elicitation-strategy`,
`required-authorities`, `instruction-location`, `policy.mode`.