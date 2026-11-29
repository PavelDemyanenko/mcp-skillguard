package io.github.paveldemyanenko.skillguard.elicitation;

import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;

/**
 * SPI for URL confirmation verification (URL_REDIRECT).
 *
 * <p>Integration with an external confirmation / checkout / Vault service: it stores the one-time
 * link state and matches the user who completed the URL confirmation
 * against the authenticated MCP request initiator (session fixation / confused deputy protection).
 * The starter is stateless and keeps no one-time tokens in replica memory.
 */
public interface UrlElicitationVerifier {

	/**
	 * Checks confirmation status by the one-time requestId.
	 * @param requestId identifier passed into the external link
	 * @param initiator authenticated MCP request initiator
	 * @return verification result
	 */
	UrlVerification verify(String requestId, SkillPrincipal initiator);
}