package io.github.paveldemyanenko.skillguard.core;

/**
 * SPI for loading skill content.
 *
 * <p>The default implementation reads inline instructions and {@code classpath:} / {@code file:} resources,
 * computes SHA-256 and {@code sizeBytes}. Override with a bean to load from DB, Git, S3
 * or Config Server.
 */
public interface SkillResourceLoader {

	/**
	 * Loads skill content and computes its manifest.
	 * @param definition skill model
	 * @return loaded skill with manifest
	 * @throws SkillLoadException if files are missing, unreadable or exceed the size limit
	 */
	LoadedSkill load(SkillDefinition definition);
}