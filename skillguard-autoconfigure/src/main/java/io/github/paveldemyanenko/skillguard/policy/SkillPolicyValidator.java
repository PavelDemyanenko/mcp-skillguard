package io.github.paveldemyanenko.skillguard.policy;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;

/**
 * SPI проверки скиллов на prompt-инъекции и запрещённые паттерны до публикации.
 *
 * <p>Вызывается при старте приложения и при каждой runtime-регистрации через
 * {@code SkillRegistry.register(...)} — не на hot-path вызова инструмента.
 * Эталонная реализация на Spring AI Decision Models API — в опциональном модуле
 * {@code skillguard-policy-decision}.
 */
public interface SkillPolicyValidator {

	/**
	 * Проверяет скилл до публикации.
	 * @param definition модель скилла
	 * @param instructionText загруженный текст инструкции (может содержать чувствительные данные —
	 * не логировать)
	 * @return вердикт проверки
	 */
	PolicyVerdict validate(SkillDefinition definition, String instructionText);
}