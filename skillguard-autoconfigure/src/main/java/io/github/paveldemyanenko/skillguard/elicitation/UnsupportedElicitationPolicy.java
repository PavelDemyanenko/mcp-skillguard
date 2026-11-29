package io.github.paveldemyanenko.skillguard.elicitation;

/**
 * Policy when the client does not support Elicitation (Legacy).
 */
public enum UnsupportedElicitationPolicy {

	/** Deny the instruction (fail-closed). */
	FAIL,

	/** Return the instruction without confirmation, silently. */
	SKIP,

	/** Return the instruction without confirmation, with an audit warning. */
	WARN
}