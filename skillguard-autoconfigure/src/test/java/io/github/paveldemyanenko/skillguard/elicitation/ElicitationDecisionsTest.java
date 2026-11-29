package io.github.paveldemyanenko.skillguard.elicitation;

import java.util.Map;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ElicitationDecisionsTest {

	private static final SkillDefinition BOOLEAN = SkillDefinition.builder("s", "d").instruction("x").build();

	private static final SkillDefinition CHALLENGE = SkillDefinition.builder("s", "d").instruction("x")
			.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).challengeFieldName("f").build();

	@Test
	void unknownActionIsCancelled() {
		assertThat(ElicitationDecisions.decide("WEIRD", Map.of(), BOOLEAN, null))
				.isEqualTo(ElicitationOutcome.CANCELLED);
	}

	@Test
	void nullContentIsConfirmedFalse() {
		assertThat(ElicitationDecisions.decide("ACCEPT", null, BOOLEAN, null))
				.isEqualTo(ElicitationOutcome.CONFIRMED_FALSE);
	}

	@Test
	void nonStringChallengeIsMismatch() {
		assertThat(ElicitationDecisions.decide("ACCEPT", Map.of("f", 42), CHALLENGE, "hash"))
				.isEqualTo(ElicitationOutcome.CHALLENGE_MISMATCH);
	}

	@Test
	void nullExpectedHashIsMismatch() {
		assertThat(ElicitationDecisions.decide("ACCEPT", Map.of("f", "v"), CHALLENGE, null))
				.isEqualTo(ElicitationOutcome.CHALLENGE_MISMATCH);
	}

	@Test
	void urlStrategyFormDecisionIsCancelled() {
		SkillDefinition url = SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.URL_REDIRECT)
				.confirmationUrlTemplate("https://x/{requestId}").build();
		assertThat(ElicitationDecisions.decide("ACCEPT", Map.of(), url, null))
				.isEqualTo(ElicitationOutcome.CANCELLED);
	}

	@Test
	void constantTimeComparison() {
		assertThat(ElicitationDecisions.constantTimeEquals("abc", "abc")).isTrue();
		assertThat(ElicitationDecisions.constantTimeEquals("abc", "abd")).isFalse();
	}
}