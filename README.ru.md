<p align="center">
  <img src="docs/assets/logo-512.png" width="220" alt="Логотип MCP SkillGuard">
</p>

<h1 align="center">MCP SkillGuard</h1>

<p align="center">
  Skills over MCP с human-in-the-loop guardrails для вашего AI-агента<br>
  (Claude Code, Cursor, любой MCP-клиент): декларативные инструкции SKILL.md, tenant-изоляция,<br>
  и ничего чувствительного агенту, пока человек не <b>подтвердил</b>.
</p>

<p align="center">
  <a href="https://github.com/PavelDemyanenko/mcp-skillguard/actions/workflows/ci.yml"><img src="https://github.com/PavelDemyanenko/mcp-skillguard/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a>
  <a href="https://central.sonatype.com/artifact/io.github.paveldemyanenko/skillguard-spring-boot-starter"><img src="https://img.shields.io/maven-central/v/io.github.paveldemyanenko/skillguard-spring-boot-starter" alt="Maven Central"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="MIT license"></a>
  <img src="https://img.shields.io/badge/Java-21%2B-blue" alt="Java 21+">
</p>

<p align="center"><a href="README.md">English version</a></p>

---

MCP SkillGuard превращает любой Spring Boot MCP-сервер в провайдер скиллов: декларативные
инструкции `SKILL.md`, SHA-256 манифесты, tenant-изоляция, policy-проверки на prompt-инъекции
и встроенное подтверждение (Elicitation) перед выдачей чувствительной инструкции агенту.

- **Протоколы**: MCP `2026-07-28` (stateless MRTR) и Legacy `2025-06-18` / `2025-11-25`
  (Sync + WebFlux Async).
- **Публикация**: нативное расширение `io.modelcontextprotocol/skills`
  (`skills/list`, `skills/get`, `resources/read`, `server/discover`) **и** fallback
  MCP-инструменты с Elicitation — по умолчанию гибрид.
- **Стратегии подтверждения**: `BOOLEAN_FORM`, `CHALLENGE_TEXT_FORM` (ввод точного имени
  объекта), `URL_REDIRECT` (одноразовая ссылка на защищённую страницу вне контекста LLM).
- **Стек**: Java 21+, Spring Boot 4.2, Spring AI 2.1, MCP Java SDK 2.2, Jackson 3.

> Elicitation — **guardrail, а не криптографическая гарантия одобрения человеком**: часть
> MCP-клиентов умеет автоподтверждать формы. Исполняющие инструменты, меняющие состояние,
> обязаны иметь независимую серверную авторизацию (RBAC). См. [модель угроз](#модель-угроз-и-ограничения).

## Установка

```xml
<dependency>
  <groupId>io.github.paveldemyanenko</groupId>
  <artifactId>skillguard-spring-boot-starter</artifactId>
  <version>0.1.0</version>
</dependency>
```

Стартер активируется автоматически при наличии Spring AI MCP Server в classpath
(`spring-ai-starter-mcp-server-webmvc` или `-webflux`). Без `@ComponentScan` и лишнего кода.

### Modern (MCP 2026-07-28)

```yaml
spring:
  ai:
    mcp:
      server:
        protocol: MODERN
        modern:
          request-state-secret: ${MCP_REQUEST_STATE_SECRET}  # >= 32 байта, общий для реплик
          request-state-ttl: 5m

mcp:
  skill:
    publication-mode: HYBRID
    skills:
      - name: destructive-sql-guard
        description: "Безопасное выполнение деструктивных SQL-операций"
        instruction-location: classpath:skills/destructive-sql-guard/SKILL.md
        elicitation-strategy: CHALLENGE_TEXT_FORM
        challenge-field-name: targetDatabase
        challenge-prompt: "Введите точное имя целевой БД:"
```

Первый вызов инструмента возвращает `InputRequiredResult` с запечатанным `requestState`;
клиент повторяет вызов с `inputResponses` + `requestState`. Клиенты с поддержкой
`2026-07-28` выполняют цикл автоматически; клиенты без Elicitation отклоняются кодом
`-32021` до выполнения бизнес-логики.

### Legacy (2025-06-18 / 2025-11-25)

```yaml
spring:
  ai:
    mcp:
      server:
        protocol: STREAMABLE   # или SSE; type: SYNC (default) | ASYNC (WebFlux)

mcp:
  skill:
    publication-mode: TOOL_FALLBACK_ONLY
    on-elicitation-unsupported: FAIL   # FAIL | SKIP | WARN
    elicitation-timeout: 60s
```

### Запуск примеров

```bash
./mvnw -pl samples/demo-modern-app spring-boot:run          # все 3 стратегии MRTR
./mvnw -pl samples/demo-legacy-webflux-app spring-boot:run  # Legacy Async WebFlux
```

## Режимы публикации

| `mcp.skill.publication-mode` | Native `skills/*` + ресурсы `skill://` | Fallback tools + Elicitation |
|---|---|---|
| `HYBRID` (default) | да | да |
| `NATIVE_ONLY` | да | нет |
| `TOOL_FALLBACK_ONLY` | нет | да |

Файлы скиллов публикуются как ресурсы `skill://<name>/<path>` с SHA-256 и `sizeBytes`.
Изменения реестра транслируются в `subscriptions/listen` (Modern) и
`notifications/tools/list_changed` (Legacy).

Полный справочник свойств `mcp.skill.*`, настройка кластера и ротация ключей —
в [английском README](README.md#configuration-reference-mcp-skill) (идентичны для обеих версий).

## Модель угроз и ограничения

- **Elicitation — guardrail, а не криптографическая гарантия одобрения человеком.**
  Инструменты, меняющие состояние (SQL, платежи, удаления), обязаны иметь независимый
  RBAC/ABAC и/или собственный Elicitation в точке исполнения.
- **Скиллы — guidance-level контроль**: агент может не загрузить скилл или отклониться.
- **В `HYBRID` нативный канал отдаёт инструкцию без Elicitation** (`skills/get`,
  `resources/read`). Где подтверждение обязательно — `TOOL_FALLBACK_ONLY` + независимый RBAC.
- **SHA-256 манифест** защищает от скрытой модификации одобренного скилла, но не является
  независимой подписью доверия.
- **Prompt-инъекции**: подключите policy-валидатор; `ENFORCE` блокирует нарушителей
  до публикации (fail-closed).
- **URL_REDIRECT**: одноразовость ссылки и сопоставление пользователя SSO с инициатором
  запроса — ответственность внешнего сервиса через SPI `UrlElicitationVerifier`.
- **Аудит**: тексты инструкций, `operationContext`, поля форм и URL-токены никогда
  не логируются; `principalId` — только как SHA-256 хэш.

## Точки расширения (SPI)

`SkillAccessAuthorizer`, `SkillPrincipalResolver`, `SkillPolicyValidator`,
`UrlElicitationVerifier`, `SkillResourceLoader`, `OperationContextSanitizer`, `SkillMetrics`,
обработчики Elicitation — все переопределяются обычным `@Bean`. Примеры интеграции со
Spring Security и policy-модуль на Decision Models API (локальная Ollama) —
в [английском README](README.md#extension-points-spi).

## Сборка и тестирование

```bash
./mvnw verify   # unit + интеграционные тесты, JaCoCo-гейт >= 80%
```

Интеграционные тесты ходят в реальные MCP-серверы клиентом из SDK 2.2; BlockHound
проверяет отсутствие блокировок event loop (инструментация — на Java 21, ограничение
BlockHound 1.0.19 на JDK 22+). CI: GitHub Actions, Java 21 / 25.

## Вне области

MCP Tasks (фоновые операции / субагентные циклы) и File Uploads не реализуются —
это ответственность хостового приложения.

## Лицензия

[MIT](LICENSE)