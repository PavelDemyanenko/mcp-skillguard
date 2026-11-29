package io.github.paveldemyanenko.skillguard.policy;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;

/**
 * Валидатор по умолчанию: пропускает все скиллы.
 *
 * <p>Для продакшена подключите {@code skillguard-policy-decision} или собственный бин
 * {@link SkillPolicyValidator}.
 */
public class NoOpSkillPolicyValidator implements SkillPolicyValidator {

	@Override
	public PolicyVerdict validate(SkillDefinition definition, String instructionText) {
		return PolicyVerdict.allow();
	}
}