package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.Map;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.elicitation.ElicitationSchemas;
import io.github.paveldemyanenko.skillguard.elicitation.ElicitationStrategy;
import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities.Elicitation;
import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities.Elicitation.Form;
import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities.Elicitation.Url;
import io.modelcontextprotocol.modern.McpSchema.Tool;

/**
 * Определения fallback-инструментов Modern: входная схема и декларативные
 * requiredCapabilities  — платформа отклоняет неподдерживающих клиентов
 * кодом -32021 до выполнения логики.
 */
public final class SkillToolDefinitions {

	private SkillToolDefinitions() {
	}

	public static Tool tool(SkillDefinition definition, int maxContextLength) {
		return Tool.builder(definition.name(), ElicitationSchemas.toolInputSchema(definition, maxContextLength))
				.description(definition.description()).build();
	}

	public static ClientCapabilities requiredCapabilities(SkillDefinition definition) {
		if (!definition.requireConfirmation()) {
			return ClientCapabilities.NONE;
		}
		Elicitation elicitation = definition.elicitationStrategy() == ElicitationStrategy.URL_REDIRECT
				? new Elicitation(null, new Url()) : new Elicitation(new Form(), null);
		return ClientCapabilities.builder().elicitation(elicitation).build();
	}

	/** Схема inputSchema как JSON-строка не требуется; Map используется платформой напрямую. */
	public static Map<String, Object> inputSchema(SkillDefinition definition, int maxContextLength) {
		return ElicitationSchemas.toolInputSchema(definition, maxContextLength);
	}
}