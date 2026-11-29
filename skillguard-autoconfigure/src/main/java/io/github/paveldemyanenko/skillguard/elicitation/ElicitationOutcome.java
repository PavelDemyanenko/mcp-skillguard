package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * Типизированные исходы Elicitation для аудита и метрик.
 */
public enum ElicitationOutcome {

	/** Подтверждение получено, инструкция выдана. */
	ACCEPTED,

	/** Action.ACCEPT, но {@code confirmed=false}. */
	CONFIRMED_FALSE,

	/** Challenge-текст не совпал с ожидаемым значением. */
	CHALLENGE_MISMATCH,

	/** Пользователь, завершивший URL-подтверждение, не совпадает с инициатором запроса. */
	URL_USER_MISMATCH,

	/** Action.DECLINE. */
	DECLINED,

	/** Action.CANCEL. */
	CANCELLED,

	/** Истёк срок жизни requestState / таймаут Legacy-ожидания. */
	STATE_EXPIRED,

	/** Подпись requestState невалидна или нарушена привязка к контексту. */
	STATE_INVALID,

	/** Таймаут ожидания ответа пользователя (Legacy). */
	TIMEOUT,

	/** Клиент не поддерживает Elicitation, политика FAIL. */
	UNSUPPORTED_FAIL,

	/** Клиент не поддерживает Elicitation, политика SKIP. */
	UNSUPPORTED_SKIP,

	/** Клиент не поддерживает Elicitation, политика WARN. */
	UNSUPPORTED_WARN;

	/** {@code true}, если исход означает выдачу инструкции. */
	public boolean isAccepted() {
		return this == ACCEPTED;
	}
}