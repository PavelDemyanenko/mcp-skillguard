package io.github.paveldemyanenko.skillguard.core;

import java.util.List;

/**
 * SHA-256 manifest of skill files for native publication {@code io.modelcontextprotocol/skills}
 *. Checksums protect the client against silent modification of an approved skill,
 * but are not an independent trust signature (see the threat model in README).
 *
 * @param skillName skill name
 * @param files skill files (SKILL.md and references) with hashes and sizes
 */
public record SkillManifest(String skillName, List<SkillFile> files) {

	public SkillManifest {
		files = List.copyOf(files);
	}

	/**
	 * Skill file with checksum and size.
	 *
	 * @param path logical file path (e.g. {@code SKILL.md} or {@code references/checklist.md})
	 * @param sha256 hex SHA-256 of the content (UTF-8)
	 * @param sizeBytes content size in bytes (UTF-8)
	 */
	public record SkillFile(String path, String sha256, long sizeBytes) {
	}
}