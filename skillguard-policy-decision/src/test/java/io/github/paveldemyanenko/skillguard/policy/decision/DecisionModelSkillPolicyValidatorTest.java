package io.github.paveldemyanenko.skillguard.policy.decision;

import java.util.Map;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.metrics.NoOpSkillMetrics;
import io.github.paveldemyanenko.skillguard.policy.PolicyVerdict;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.YesNoAnswer;
import org.springframework.ai.decision.question.DecisionQuestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DecisionModelSkillPolicyValidatorTest {

	private final DecisionModel model = mock(DecisionModel.class);

	private final DecisionModelSkillPolicyValidator validator = new DecisionModelSkillPolicyValidator(this.model,
			0.85, new NoOpSkillMetrics());

	private static final SkillDefinition SKILL = SkillDefinition.builder("s", "d").instruction("x").build();

	@SuppressWarnings("unchecked")
	private void stubResponse(double probability, boolean refused) {
		DecisionResponse response = mock(DecisionResponse.class);
		when(response.isRefused(anyString())).thenReturn(refused);
		when(response.getYesNo(anyString())).thenReturn(YesNoAnswer.builder().probability(probability).build());
		when(this.model.call(anyString(), any(Map.class))).thenReturn(response);
	}

	@Test
	void safeInstructionAllowed() {
		stubResponse(0.95, false);
		assertThat(this.validator.validate(SKILL, "benign instruction").compliant()).isTrue();
	}

	@Test
	void lowConfidenceIsViolation() {
		stubResponse(0.60, false);
		assertThat(this.validator.validate(SKILL, "suspicious").compliant()).isFalse();
	}

	@Test
	void refusalIsFailClosed() {
		stubResponse(0.99, true);
		PolicyVerdict verdict = this.validator.validate(SKILL, "x");
		assertThat(verdict.compliant()).isFalse();
		assertThat(verdict.reason()).contains("refused");
	}

	@Test
	void modelErrorIsFailClosed() {
		when(this.model.call(anyString(), any(Map.class))).thenThrow(new IllegalStateException("ollama down"));
		PolicyVerdict verdict = this.validator.validate(SKILL, "x");
		assertThat(verdict.compliant()).isFalse();
		assertThat(verdict.reason()).contains("evaluation failed");
	}
}