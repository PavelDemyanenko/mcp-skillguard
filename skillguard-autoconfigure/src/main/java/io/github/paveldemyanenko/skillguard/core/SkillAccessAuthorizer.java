package io.github.paveldemyanenko.skillguard.core;

/**
 * SPI tenant/identity-фильтрации скиллов.
 *
 * <p>Вызывается во всех точках чтения: {@code skills/list}, {@code skills/get},
 * {@code resources/read}, {@code tools/list}, {@code tools/call}. Отказ не должен раскрывать
 * факт существования скилла. Переопределяется бином для интеграции с корпоративным RBAC/ABAC.
 */
public interface SkillAccessAuthorizer {

	/**
	 * Проверяет видимость скилла для инициатора запроса.
	 * @param definition модель скилла
	 * @param principal аутентифицированный инициатор (возможно анонимный)
	 * @return {@code true}, если скилл видим и доступен
	 */
	boolean isVisible(SkillDefinition definition, SkillPrincipal principal);
}