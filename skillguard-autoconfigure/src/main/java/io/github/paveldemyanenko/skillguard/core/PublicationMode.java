package io.github.paveldemyanenko.skillguard.core;

/**
 * Skill publication mode.
 */
public enum PublicationMode {

	/** Native extension and fallback tools together. */
	HYBRID,

	/** Native io.modelcontextprotocol/skills extension only. */
	NATIVE_ONLY,

	/** MCP Tools + Elicitation only. */
	TOOL_FALLBACK_ONLY
}