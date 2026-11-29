package io.github.paveldemyanenko.skillguard.elicitation;

import java.util.Map;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * Внутренний payload requestState: только нечувствительные идентификаторы и хэши.
 * Запечатывается платформенным {@code RequestStateCodec} (HMAC-SHA256) и проходит через клиента.
 *
 * @param v версия схемы payload
 * @param skillName имя скилла
 * @param contextHash SHA-256 санитизированного operationContext
 * @param challengeHash SHA-256 ожидаемого challenge-токена (CHALLENGE_TEXT_FORM)
 * @param principalHash SHA-256 principalId
 * @param requestId идентификатор URL-подтверждения (URL_REDIRECT)
 * @param strategy имя стратегии подтверждения
 */
public record RequestStatePayload(int v, String skillName, String contextHash, @Nullable String challengeHash,
		@Nullable String principalHash, @Nullable String requestId, String strategy) {

	/** Текущая версия схемы. */
	public static final int VERSION = 1;

	private static final JsonMapper MAPPER = JsonMapper.builder().build();

	public String toJson() {
		return MAPPER.writeValueAsString(this);
	}

	/** Разбирает payload; {@code null} при невалидном JSON (fail-closed). */
	public static @Nullable RequestStatePayload fromJson(String json) {
		try {
			return MAPPER.readValue(json, RequestStatePayload.class);
		}
		catch (RuntimeException ex) {
			return null;
		}
	}

	/** Извлекает поле {@code exp} из внешнего platform-payload для классификации STATE_EXPIRED. */
	public static @Nullable Long outerExpiry(String sealed) {
		int dot = sealed.lastIndexOf('.');
		if (dot <= 0) {
			return null;
		}
		try {
			byte[] json = java.util.Base64.getUrlDecoder().decode(sealed.substring(0, dot));
			Map<?, ?> payload = MAPPER.readValue(json, Map.class);
			return payload.get("exp") instanceof Number exp ? exp.longValue() : null;
		}
		catch (RuntimeException ex) {
			return null;
		}
	}
}