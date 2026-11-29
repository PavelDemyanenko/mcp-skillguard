package io.github.paveldemyanenko.skillguard.core;

import io.modelcontextprotocol.common.McpTransportContext;

/**
 * SPI извлечения {@link SkillPrincipal} из transport-контекста MCP-запроса.
 *
 * <p>Хостовое приложение может определить бин {@code McpTransportContextExtractor}, кладущий
 * аутентификационные данные в контекст, либо переопределить этот resolver напрямую
 * (интеграция со Spring Security / корпоративной SSO).
 */
@FunctionalInterface
public interface SkillPrincipalResolver {

	/**
	 * Извлекает инициатора запроса из transport-контекста.
	 * @param transportContext контекст MCP-транспорта
	 * @return инициатор; {@link SkillPrincipal#anonymous()}, если аутентификация отсутствует
	 */
	SkillPrincipal resolve(McpTransportContext transportContext);
}