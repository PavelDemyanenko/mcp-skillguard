package io.github.paveldemyanenko.skillguard.core;

import java.util.List;
import java.util.Set;

import io.github.paveldemyanenko.skillguard.elicitation.ElicitationStrategy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class SkillDefinitionEdgeCasesTest {

	@Test
	void nullCollectionsBecomeEmpty() {
		SkillDefinition definition = new SkillDefinition("s", "d", "x", null, null, null, null, true,
				ElicitationStrategy.BOOLEAN_FORM, null, null, null, null, true);
		assertThat(definition.references()).isEmpty();
		assertThat(definition.allowedTenants()).isEmpty();
		assertThat(definition.requiredAuthorities()).isEmpty();
	}

	@Test
	void blankInlineFallsBackToLocation() {
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("   ")
				.instructionLocation("classpath:x").build();
		assertThat(definition.instructionLocation()).isEqualTo("classpath:x");
	}

	@Test
	void blankChallengeFieldNameRejected() {
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).challengeFieldName(" ").build());
	}

	@Test
	void defaultPromptWhenNoneConfigured() {
		SkillDefinition definition = SkillDefinition.builder("my-skill", "d").instruction("x").build();
		assertThat(definition.effectiveConfirmationPrompt()).contains("my-skill");
	}

	@Test
	void challengePromptFallbackToConfirmationPrompt() {
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).challengeFieldName("f")
				.confirmationPrompt("generic").build();
		assertThat(definition.effectiveConfirmationPrompt()).isEqualTo("generic");
	}

	@Test
	void builderCollectionsCopied() {
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("x")
				.references(List.of("a")).allowedTenants(Set.of("t")).requiredAuthorities(Set.of("ROLE")).build();
		assertThat(definition.references()).containsExactly("a");
		assertThat(definition.allowedTenants()).containsExactly("t");
		assertThat(definition.requiredAuthorities()).containsExactly("ROLE");
	}
}