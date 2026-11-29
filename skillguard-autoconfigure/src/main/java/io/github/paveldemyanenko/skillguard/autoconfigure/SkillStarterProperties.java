package io.github.paveldemyanenko.skillguard.autoconfigure;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import io.github.paveldemyanenko.skillguard.core.PublicationMode;
import io.github.paveldemyanenko.skillguard.elicitation.ElicitationStrategy;
import io.github.paveldemyanenko.skillguard.elicitation.UnsupportedElicitationPolicy;
import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Типобезопасная конфигурация стартера {@code mcp.skill.*}.
 */
@Validated
@ConfigurationProperties(prefix = "mcp.skill")
public class SkillStarterProperties {

	/** Активация стартера. */
	private boolean enabled = true;

	/** Режим публикации. */
	private PublicationMode publicationMode = PublicationMode.HYBRID;

	/** Политика при отсутствии поддержки Elicitation клиентом. */
	private UnsupportedElicitationPolicy onElicitationUnsupported = UnsupportedElicitationPolicy.FAIL;

	/** Таймаут ожидания Elicitation в Legacy-режиме. */
	private Duration elicitationTimeout = Duration.ofSeconds(60);

	/** Максимальная длина operationContext после санитизации. */
	@Min(1)
	@Max(500)
	private int maxContextLength = 500;

	/** Лимит размера одного файла скилла в байтах. */
	@Min(1)
	private long maxSkillSizeBytes = 131072;

	private final Modern modern = new Modern();

	private final Policy policy = new Policy();

	private List<@Valid Skill> skills = new ArrayList<>();

	public boolean isEnabled() {
		return this.enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public PublicationMode getPublicationMode() {
		return this.publicationMode;
	}

	public void setPublicationMode(PublicationMode publicationMode) {
		this.publicationMode = publicationMode;
	}

	public UnsupportedElicitationPolicy getOnElicitationUnsupported() {
		return this.onElicitationUnsupported;
	}

	public void setOnElicitationUnsupported(UnsupportedElicitationPolicy onElicitationUnsupported) {
		this.onElicitationUnsupported = onElicitationUnsupported;
	}

	public Duration getElicitationTimeout() {
		return this.elicitationTimeout;
	}

	public void setElicitationTimeout(Duration elicitationTimeout) {
		this.elicitationTimeout = elicitationTimeout;
	}

	public int getMaxContextLength() {
		return this.maxContextLength;
	}

	public void setMaxContextLength(int maxContextLength) {
		this.maxContextLength = maxContextLength;
	}

	public long getMaxSkillSizeBytes() {
		return this.maxSkillSizeBytes;
	}

	public void setMaxSkillSizeBytes(long maxSkillSizeBytes) {
		this.maxSkillSizeBytes = maxSkillSizeBytes;
	}

	public Modern getModern() {
		return this.modern;
	}

	public Policy getPolicy() {
		return this.policy;
	}

	public List<Skill> getSkills() {
		return this.skills;
	}

	public void setSkills(List<Skill> skills) {
		this.skills = skills;
	}

	/** Modern-спефичные настройки стартера (секрет и TTL — в {@code spring.ai.mcp.server.modern.*}). */
	public static class Modern {

		/** Предыдущие секреты requestState для ротации ключей. */
		private List<String> requestStatePreviousSecrets = new ArrayList<>();

		public List<String> getRequestStatePreviousSecrets() {
			return this.requestStatePreviousSecrets;
		}

		public void setRequestStatePreviousSecrets(List<String> requestStatePreviousSecrets) {
			this.requestStatePreviousSecrets = requestStatePreviousSecrets;
		}
	}

	/** Policy-слой. */
	public static class Policy {

		/** Режим реакции на нарушения. */
		private PolicyMode mode = PolicyMode.ENFORCE;

		/** Порог уверенности DecisionModelSkillPolicyValidator. */
		@DecimalMin("0.0")
		@DecimalMax("1.0")
		private double minConfidence = 0.85;

		public PolicyMode getMode() {
			return this.mode;
		}

		public void setMode(PolicyMode mode) {
			this.mode = mode;
		}

		public double getMinConfidence() {
			return this.minConfidence;
		}

		public void setMinConfidence(double minConfidence) {
			this.minConfidence = minConfidence;
		}
	}

	/** Декларативное описание скилла. */
	public static class Skill {

		@NotBlank
		@Pattern(regexp = "^[a-zA-Z0-9_-]{1,64}$")
		private String name;

		@NotBlank
		private String description;

		private @Nullable String instruction;

		private @Nullable String instructionLocation;

		private List<String> references = new ArrayList<>();

		private List<String> allowedTenants = new ArrayList<>();

		private List<String> requiredAuthorities = new ArrayList<>();

		private boolean requireConfirmation = true;

		private ElicitationStrategy elicitationStrategy = ElicitationStrategy.BOOLEAN_FORM;

		private @Nullable String challengeFieldName;

		private @Nullable String challengePrompt;

		private @Nullable String confirmationPrompt;

		private @Nullable String confirmationUrlTemplate;

		private boolean acceptOperationContext = true;

		@AssertTrue(message = "Exactly one of instruction / instruction-location must be set")
		public boolean isInstructionSourceValid() {
			boolean hasInline = this.instruction != null && !this.instruction.isBlank();
			boolean hasLocation = this.instructionLocation != null && !this.instructionLocation.isBlank();
			return hasInline != hasLocation;
		}

		@AssertTrue(message = "challenge-field-name is required for CHALLENGE_TEXT_FORM")
		public boolean isChallengeConfigValid() {
			return this.elicitationStrategy != ElicitationStrategy.CHALLENGE_TEXT_FORM
					|| (this.challengeFieldName != null && !this.challengeFieldName.isBlank());
		}

		@AssertTrue(message = "confirmation-url-template with {requestId} is required for URL_REDIRECT")
		public boolean isUrlConfigValid() {
			return this.elicitationStrategy != ElicitationStrategy.URL_REDIRECT
					|| (this.confirmationUrlTemplate != null && this.confirmationUrlTemplate.contains("{requestId}"));
		}

		public String getName() {
			return this.name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public String getDescription() {
			return this.description;
		}

		public void setDescription(String description) {
			this.description = description;
		}

		public @Nullable String getInstruction() {
			return this.instruction;
		}

		public void setInstruction(@Nullable String instruction) {
			this.instruction = instruction;
		}

		public @Nullable String getInstructionLocation() {
			return this.instructionLocation;
		}

		public void setInstructionLocation(@Nullable String instructionLocation) {
			this.instructionLocation = instructionLocation;
		}

		public List<String> getReferences() {
			return this.references;
		}

		public void setReferences(List<String> references) {
			this.references = references;
		}

		public List<String> getAllowedTenants() {
			return this.allowedTenants;
		}

		public void setAllowedTenants(List<String> allowedTenants) {
			this.allowedTenants = allowedTenants;
		}

		public List<String> getRequiredAuthorities() {
			return this.requiredAuthorities;
		}

		public void setRequiredAuthorities(List<String> requiredAuthorities) {
			this.requiredAuthorities = requiredAuthorities;
		}

		public boolean isRequireConfirmation() {
			return this.requireConfirmation;
		}

		public void setRequireConfirmation(boolean requireConfirmation) {
			this.requireConfirmation = requireConfirmation;
		}

		public ElicitationStrategy getElicitationStrategy() {
			return this.elicitationStrategy;
		}

		public void setElicitationStrategy(ElicitationStrategy elicitationStrategy) {
			this.elicitationStrategy = elicitationStrategy;
		}

		public @Nullable String getChallengeFieldName() {
			return this.challengeFieldName;
		}

		public void setChallengeFieldName(@Nullable String challengeFieldName) {
			this.challengeFieldName = challengeFieldName;
		}

		public @Nullable String getChallengePrompt() {
			return this.challengePrompt;
		}

		public void setChallengePrompt(@Nullable String challengePrompt) {
			this.challengePrompt = challengePrompt;
		}

		public @Nullable String getConfirmationPrompt() {
			return this.confirmationPrompt;
		}

		public void setConfirmationPrompt(@Nullable String confirmationPrompt) {
			this.confirmationPrompt = confirmationPrompt;
		}

		public @Nullable String getConfirmationUrlTemplate() {
			return this.confirmationUrlTemplate;
		}

		public void setConfirmationUrlTemplate(@Nullable String confirmationUrlTemplate) {
			this.confirmationUrlTemplate = confirmationUrlTemplate;
		}

		public boolean isAcceptOperationContext() {
			return this.acceptOperationContext;
		}

		public void setAcceptOperationContext(boolean acceptOperationContext) {
			this.acceptOperationContext = acceptOperationContext;
		}
	}
}