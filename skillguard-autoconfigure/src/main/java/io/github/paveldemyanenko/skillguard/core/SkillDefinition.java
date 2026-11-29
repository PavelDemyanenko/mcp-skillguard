package io.github.paveldemyanenko.skillguard.core;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import io.github.paveldemyanenko.skillguard.elicitation.ElicitationStrategy;
import org.jspecify.annotations.Nullable;

/**
 * Неизменяемая модель скилла.
 *
 * <p>Ровно одно из {@code instruction} / {@code instructionLocation} должно быть задано.
 * Видимость ограничивается {@code allowedTenants} и {@code requiredAuthorities}
 * через {@link SkillAccessAuthorizer}.
 */
public record SkillDefinition(String name, String description, @Nullable String instruction,
		@Nullable String instructionLocation, List<String> references, Set<String> allowedTenants,
		Set<String> requiredAuthorities, boolean requireConfirmation, ElicitationStrategy elicitationStrategy,
		@Nullable String challengeFieldName, @Nullable String challengePrompt, @Nullable String confirmationPrompt,
		@Nullable String confirmationUrlTemplate, boolean acceptOperationContext) {

	/** Паттерн имени скилла. */
	public static final Pattern NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

	public SkillDefinition {
		if (name == null || !NAME_PATTERN.matcher(name).matches()) {
			throw new IllegalArgumentException("Skill name must match " + NAME_PATTERN.pattern() + ": " + name);
		}
		if (description == null || description.isBlank()) {
			throw new IllegalArgumentException("Skill description must not be blank: " + name);
		}
		boolean hasInline = instruction != null && !instruction.isBlank();
		boolean hasLocation = instructionLocation != null && !instructionLocation.isBlank();
		if (hasInline == hasLocation) {
			throw new IllegalArgumentException(
					"Exactly one of instruction / instruction-location is required for skill: " + name);
		}
		if (elicitationStrategy == null) {
			throw new IllegalArgumentException("Elicitation strategy must not be null: " + name);
		}
		if (elicitationStrategy == ElicitationStrategy.CHALLENGE_TEXT_FORM
				&& (challengeFieldName == null || challengeFieldName.isBlank())) {
			throw new IllegalArgumentException("challenge-field-name is required for CHALLENGE_TEXT_FORM: " + name);
		}
		if (elicitationStrategy == ElicitationStrategy.URL_REDIRECT
				&& (confirmationUrlTemplate == null || !confirmationUrlTemplate.contains("{requestId}"))) {
			throw new IllegalArgumentException(
					"confirmation-url-template with {requestId} placeholder is required for URL_REDIRECT: " + name);
		}
		references = references == null ? List.of() : List.copyOf(references);
		allowedTenants = allowedTenants == null ? Set.of() : Set.copyOf(allowedTenants);
		requiredAuthorities = requiredAuthorities == null ? Set.of() : Set.copyOf(requiredAuthorities);
	}

	/** Текст запроса подтверждения для данной стратегии (challenge-prompt приоритетнее). */
	public String effectiveConfirmationPrompt() {
		if (elicitationStrategy == ElicitationStrategy.CHALLENGE_TEXT_FORM && challengePrompt != null
				&& !challengePrompt.isBlank()) {
			return challengePrompt;
		}
		if (confirmationPrompt != null && !confirmationPrompt.isBlank()) {
			return confirmationPrompt;
		}
		return "Confirm access to skill '" + name + "'?";
	}

	public static Builder builder(String name, String description) {
		return new Builder(name, description);
	}

	/** Builder для программного создания скиллов. */
	public static final class Builder {

		private final String name;

		private final String description;

		private @Nullable String instruction;

		private @Nullable String instructionLocation;

		private List<String> references = List.of();

		private Set<String> allowedTenants = Set.of();

		private Set<String> requiredAuthorities = Set.of();

		private boolean requireConfirmation = true;

		private ElicitationStrategy elicitationStrategy = ElicitationStrategy.BOOLEAN_FORM;

		private @Nullable String challengeFieldName;

		private @Nullable String challengePrompt;

		private @Nullable String confirmationPrompt;

		private @Nullable String confirmationUrlTemplate;

		private boolean acceptOperationContext = true;

		private Builder(String name, String description) {
			this.name = name;
			this.description = description;
		}

		public Builder instruction(String instruction) {
			this.instruction = instruction;
			return this;
		}

		public Builder instructionLocation(String instructionLocation) {
			this.instructionLocation = instructionLocation;
			return this;
		}

		public Builder references(List<String> references) {
			this.references = references;
			return this;
		}

		public Builder allowedTenants(Set<String> allowedTenants) {
			this.allowedTenants = allowedTenants;
			return this;
		}

		public Builder requiredAuthorities(Set<String> requiredAuthorities) {
			this.requiredAuthorities = requiredAuthorities;
			return this;
		}

		public Builder requireConfirmation(boolean requireConfirmation) {
			this.requireConfirmation = requireConfirmation;
			return this;
		}

		public Builder elicitationStrategy(ElicitationStrategy elicitationStrategy) {
			this.elicitationStrategy = elicitationStrategy;
			return this;
		}

		public Builder challengeFieldName(String challengeFieldName) {
			this.challengeFieldName = challengeFieldName;
			return this;
		}

		public Builder challengePrompt(String challengePrompt) {
			this.challengePrompt = challengePrompt;
			return this;
		}

		public Builder confirmationPrompt(String confirmationPrompt) {
			this.confirmationPrompt = confirmationPrompt;
			return this;
		}

		public Builder confirmationUrlTemplate(String confirmationUrlTemplate) {
			this.confirmationUrlTemplate = confirmationUrlTemplate;
			return this;
		}

		public Builder acceptOperationContext(boolean acceptOperationContext) {
			this.acceptOperationContext = acceptOperationContext;
			return this;
		}

		public SkillDefinition build() {
			return new SkillDefinition(name, description, instruction, instructionLocation, references, allowedTenants,
					requiredAuthorities, requireConfirmation, elicitationStrategy, challengeFieldName, challengePrompt,
					confirmationPrompt, confirmationUrlTemplate, acceptOperationContext);
		}
	}
}