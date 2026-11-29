package io.github.paveldemyanenko.skillguard.core;

import java.util.Map;

/**
 * Skill with loaded content and computed manifest.
 * Content is cached in memory and recomputed only on update (performance NFR).
 *
 * @param definition skill model
 * @param manifest SHA-256 file manifest
 * @param instructionText instruction text (SKILL.md / inline)
 * @param referenceTexts reference content by logical path
 */
public record LoadedSkill(SkillDefinition definition, SkillManifest manifest, String instructionText,
		Map<String, String> referenceTexts) {

	public LoadedSkill {
		referenceTexts = Map.copyOf(referenceTexts);
	}
}