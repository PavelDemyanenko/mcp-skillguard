package io.github.paveldemyanenko.skillguard.core;

/**
 * Режим публикации скиллов.
 */
public enum PublicationMode {

	/** Нативное расширение и fallback-инструменты одновременно. */
	HYBRID,

	/** Только нативное расширение io.modelcontextprotocol/skills. */
	NATIVE_ONLY,

	/** Только MCP Tools + Elicitation. */
	TOOL_FALLBACK_ONLY
}