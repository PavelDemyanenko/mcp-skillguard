package io.github.paveldemyanenko.skillguard.core;

import java.util.List;
import java.util.Set;

import io.github.paveldemyanenko.skillguard.elicitation.ElicitationStrategy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class SkillDefinitionTest {

	@Test
	void inlineInstructionIsValid() {
		SkillDefinition definition = SkillDefinition.builder("sql-guard", "desc").instruction("do it").build();
		assertThat(definition.requireConfirmation()).isTrue();
		assertThat(definition.elicitationStrategy()).isEqualTo(ElicitationStrategy.BOOLEAN_FORM);
		assertThat(definition.acceptOperationContext()).isTrue();
	}

	@Test
	void namePatternEnforced() {
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("bad name!", "d").instruction("x").build());
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("a".repeat(65), "d").instruction("x").build());
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("", "d").instruction("x").build());
	}

	@Test
	void exactlyOneInstructionSourceRequired() {
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("s", "d").build());
		assertThatIllegalArgumentException()
				.isThrownBy(() -> SkillDefinition.builder("s", "d").instruction("x").instructionLocation("classpath:x").build());
	}

	@Test
	void blankDescriptionRejected() {
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("s", " ").instruction("x").build());
	}

	@Test
	void challengeStrategyRequiresFieldName() {
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).build());
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).challengeFieldName("db").build();
		assertThat(definition.challengeFieldName()).isEqualTo("db");
	}

	@Test
	void urlStrategyRequiresTemplateWithRequestId() {
		assertThatIllegalArgumentException().isThrownBy(() -> SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.URL_REDIRECT).confirmationUrlTemplate("https://x/confirm").build());
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.URL_REDIRECT)
				.confirmationUrlTemplate("https://x/confirm/{requestId}").build();
		assertThat(definition.confirmationUrlTemplate()).contains("{requestId}");
	}

	@Test
	void challengePromptHasPriorityForChallengeStrategy() {
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("x")
				.elicitationStrategy(ElicitationStrategy.CHALLENGE_TEXT_FORM).challengeFieldName("db")
				.challengePrompt("challenge text").confirmationPrompt("generic text").build();
		assertThat(definition.effectiveConfirmationPrompt()).isEqualTo("challenge text");
	}

	@Test
	void confirmationPromptUsedForOtherStrategies() {
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("x")
				.confirmationPrompt("generic text").build();
		assertThat(definition.effectiveConfirmationPrompt()).isEqualTo("generic text");
	}

	@Test
	void collectionsAreImmutableCopies() {
		SkillDefinition definition = SkillDefinition.builder("s", "d").instruction("x")
				.references(List.of("classpath:r.md")).allowedTenants(Set.of("t1")).requiredAuthorities(Set.of("ROLE_A"))
				.build();
		assertThat(definition.references()).containsExactly("classpath:r.md");
		assertThat(definition.allowedTenants()).containsExactly("t1");
		assertThat(definition.requiredAuthorities()).containsExactly("ROLE_A");
	}
}