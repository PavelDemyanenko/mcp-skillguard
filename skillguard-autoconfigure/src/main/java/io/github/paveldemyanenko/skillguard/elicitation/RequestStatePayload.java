package io.github.paveldemyanenko.skillguard.elicitation;

import java.util.Map;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * Inner requestState payload: non-sensitive identifiers and hashes only.
 * Sealed by the platform {@code RequestStateCodec} (HMAC-SHA256) and travels through the client.
 *
 * @param v payload schema version
 * @param skillName skill name
 * @param contextHash SHA-256 of the sanitized operationContext
 * @param challengeHash SHA-256 of the expected challenge token (CHALLENGE_TEXT_FORM)
 * @param principalHash SHA-256 principalId
 * @param requestId URL confirmation identifier (URL_REDIRECT)
 * @param strategy confirmation strategy name
 */
public record RequestStatePayload(int v, String skillName, String contextHash, @Nullable String challengeHash,
		@Nullable String principalHash, @Nullable String requestId, String strategy) {

	/** Current schema version. */
	public static final int VERSION = 1;

	private static final JsonMapper MAPPER = JsonMapper.builder().build();

	public String toJson() {
		return MAPPER.writeValueAsString(this);
	}

	/** Parses the payload; {@code null} on invalid JSON (fail-closed). */
	public static @Nullable RequestStatePayload fromJson(String json) {
		try {
			return MAPPER.readValue(json, RequestStatePayload.class);
		}
		catch (RuntimeException ex) {
			return null;
		}
	}

	/** Extracts the {@code exp} field from the outer platform payload to classify STATE_EXPIRED. */
	public static @Nullable Long outerExpiry(String sealed) {
		int dot = sealed.lastIndexOf('.');
		if (dot <= 0) {
			return null;
		}
		try {
			byte[] json = java.util.Base64.getUrlDecoder().decode(sealed.substring(0, dot));
			Map<?, ?> payload = MAPPER.readValue(json, Map.class);
			return payload.get("exp") instanceof Number exp ? exp.longValue() : null;
		}
		catch (RuntimeException ex) {
			return null;
		}
	}
}