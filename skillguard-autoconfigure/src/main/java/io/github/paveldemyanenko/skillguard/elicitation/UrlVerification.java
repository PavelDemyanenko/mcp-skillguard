package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * Результат верификации URL-подтверждения.
 *
 * @param completed подтверждение по ссылке завершено
 * @param userMatches завершивший пользователь криптографически совпадает с инициатором запроса
 */
public record UrlVerification(boolean completed, boolean userMatches) {

	/** Подтверждение завершено и пользователь совпадает. */
	public static UrlVerification matched() {
		return new UrlVerification(true, true);
	}

	/** Подтверждение завершено, но пользователь не совпадает (confused deputy). */
	public static UrlVerification userMismatch() {
		return new UrlVerification(true, false);
	}

	/** Подтверждение ещё не завершено. */
	public static UrlVerification pending() {
		return new UrlVerification(false, false);
	}
}