package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * Стратегия подтверждения Human-in-the-loop.
 */
public enum ElicitationStrategy {

	/** Плоская форма с обязательным булевым полем {@code confirmed} и опциональным {@code comment}. */
	BOOLEAN_FORM,

	/** Плоская форма с обязательным строковым полем, точное совпадение с challenge-токеном. */
	CHALLENGE_TEXT_FORM,

	/** Одноразовая ссылка на защищённую внешнюю страницу вне контекста LLM (ELICITATION_URL). */
	URL_REDIRECT
}