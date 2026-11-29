package io.github.paveldemyanenko.skillguard.core;

import java.util.List;

/**
 * SHA-256 манифест файлов скилла для нативной публикации {@code io.modelcontextprotocol/skills}
 *. Контрольные суммы защищают клиента от скрытой модификации одобренного скилла,
 * но не являются независимой подписью доверия (см. модель угроз в README).
 *
 * @param skillName имя скилла
 * @param files файлы скилла (SKILL.md и references) с хэшами и размерами
 */
public record SkillManifest(String skillName, List<SkillFile> files) {

	public SkillManifest {
		files = List.copyOf(files);
	}

	/**
	 * Файл скилла с контрольной суммой и размером.
	 *
	 * @param path логический путь файла (например, {@code SKILL.md} или {@code references/checklist.md})
	 * @param sha256 hex-код SHA-256 содержимого (UTF-8)
	 * @param sizeBytes размер содержимого в байтах (UTF-8)
	 */
	public record SkillFile(String path, String sha256, long sizeBytes) {
	}
}