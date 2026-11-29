package io.github.paveldemyanenko.skillguard.elicitation;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;

/**
 * Factories for Legacy tool specifications (classic schema 2025-06-18 / 2025-11-25).
 */
public final class LegacyToolSpecifications {

	private LegacyToolSpecifications() {
	}

	public static McpSchema.Tool tool(SkillDefinition definition, int maxContextLength) {
		return McpSchema.Tool.builder().name(definition.name()).description(definition.description())
				.inputSchema(ElicitationSchemas.toolInputSchema(definition, maxContextLength)).build();
	}

	public static McpServerFeatures.SyncToolSpecification sync(SkillDefinition definition,
			LegacySyncElicitationHandler handler, int maxContextLength) {
		return new McpServerFeatures.SyncToolSpecification(tool(definition, maxContextLength), handler::handle);
	}

	public static McpServerFeatures.AsyncToolSpecification async(SkillDefinition definition,
			LegacyAsyncElicitationHandler handler, int maxContextLength) {
		return new McpServerFeatures.AsyncToolSpecification(tool(definition, maxContextLength), handler::handle);
	}
}