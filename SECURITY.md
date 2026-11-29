# Security Policy

## Supported versions

| Version | Supported |
|---|---|
| 0.1.x   | yes |

## Reporting a vulnerability

Please report security issues privately via GitHub Security Advisories
("Report a vulnerability" in the Security tab) or by email to the repository owner.
Do not open public issues for vulnerabilities. We aim to acknowledge reports within
7 days.

## Threat model summary

MCP SkillGuard implements **guidance-level and guardrail-level** controls, not a
cryptographic proof of human approval:

- Elicitation confirms intent inside the MCP client; some clients can auto-approve
  forms. Tools that change state must keep independent server-side authorization.
- In `HYBRID` publication mode the native skills channel returns instructions without
  Elicitation; use `TOOL_FALLBACK_ONLY` plus RBAC where confirmation is mandatory.
- `requestState` is HMAC-SHA256 sealed and bound to principal, method, primitive name,
  TTL, skill name, context hash and challenge hash; replay across skills, contexts or
  users is rejected. Secrets must be >= 32 bytes and shared across replicas; rotation
  is supported via previous-secrets.
- URL_REDIRECT one-time semantics and SSO-user matching are delegated to the host's
  `UrlElicitationVerifier` implementation; the starter fails fast without it.
- Audit logs never contain instruction texts, operation contexts, form values or URL
  tokens; principal ids are hashed.

See the README "Threat model & limitations" section for the full list.