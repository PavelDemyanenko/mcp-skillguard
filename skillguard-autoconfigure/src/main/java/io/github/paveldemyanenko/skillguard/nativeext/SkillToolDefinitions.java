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
 * Modern fallback tool definitions: input schema and declarative
 * requiredCapabilities — the platform rejects unsupported clients
 * with -32021 before any logic runs.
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

	/** inputSchema as a JSON string is not needed; the Map is used by the platform directly. */
	public static Map<String, Object> inputSchema(SkillDefinition definition, int maxContextLength) {
		return ElicitationSchemas.toolInputSchema(definition, maxContextLength);
	}
}