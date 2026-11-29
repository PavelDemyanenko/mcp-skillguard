package io.github.paveldemyanenko.skillguard.elicitation;

import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;

/**
 * SPI верификации URL-подтверждения (URL_REDIRECT).
 *
 * <p>Интеграция с внешним сервисом подтверждений / чекаута / Vault: сервис хранит одноразовое
 * состояние ссылки и сопоставляет пользователя, завершившего подтверждение по URL,
 * с аутентифицированным инициатором MCP-запроса (защита от session fixation / confused deputy).
 * Стартер stateless и не хранит one-time токены в памяти реплики.
 */
public interface UrlElicitationVerifier {

	/**
	 * Проверяет статус подтверждения по одноразовому requestId.
	 * @param requestId идентификатор, переданный во внешнюю ссылку
	 * @param initiator аутентифицированный инициатор MCP-запроса
	 * @return результат верификации
	 */
	UrlVerification verify(String requestId, SkillPrincipal initiator);
}