package io.github.paveldemyanenko.skillguard.core;

import java.util.Map;

/**
 * Скилл с загруженным содержимым и рассчитанным манифестом.
 * Содержимое кешируется в памяти и пересчитывается только при обновлении (NFR производительности).
 *
 * @param definition модель скилла
 * @param manifest SHA-256 манифест файлов
 * @param instructionText текст инструкции (SKILL.md / inline)
 * @param referenceTexts содержимое references по логическим путям
 */
public record LoadedSkill(SkillDefinition definition, SkillManifest manifest, String instructionText,
		Map<String, String> referenceTexts) {

	public LoadedSkill {
		referenceTexts = Map.copyOf(referenceTexts);
	}
}