package io.github.paveldemyanenko.skillguard.core;

/**
 * SPI загрузки содержимого скилла.
 *
 * <p>Реализация по умолчанию читает inline-инструкции и ресурсы {@code classpath:} / {@code file:},
 * вычисляет SHA-256 и {@code sizeBytes}. Переопределяется бином для загрузки из БД, Git, S3
 * или Config Server.
 */
public interface SkillResourceLoader {

	/**
	 * Загружает содержимое скилла и рассчитывает его манифест.
	 * @param definition модель скилла
	 * @return загруженный скилл с манифестом
	 * @throws SkillLoadException если файлы отсутствуют, нечитаемы или превышают лимит размера
	 */
	LoadedSkill load(SkillDefinition definition);
}