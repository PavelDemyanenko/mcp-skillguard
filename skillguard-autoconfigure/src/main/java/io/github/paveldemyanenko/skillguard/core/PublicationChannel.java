package io.github.paveldemyanenko.skillguard.core;

/**
 * Канал публикации скилла.
 */
public enum PublicationChannel {

	/** Нативное расширение io.modelcontextprotocol/skills. */
	NATIVE_SKILLS,

	/** Fallback MCP-инструмент с Elicitation. */
	TOOL_FALLBACK
}