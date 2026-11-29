package io.github.paveldemyanenko.skillguard.elicitation;

import java.util.LinkedHashMap;
import java.util.Map;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;

/**
 * JSON Schema форм подтверждения: плоские {@code type: "object"} схемы.
 */
public final class ElicitationSchemas {

	private ElicitationSchemas() {
	}

	/** BOOLEAN_FORM: обязательный {@code confirmed}, опциональный {@code comment} (до 200 символов). */
	public static Map<String, Object> booleanForm() {
		Map<String, Object> properties = new LinkedHashMap<>();
		properties.put("confirmed", Map.of("type", "boolean", "description", "Confirm to receive the instruction"));
		properties.put("comment", Map.of("type", "string", "maxLength", 200));
		return Map.of("type", "object", "properties", properties, "required", java.util.List.of("confirmed"));
	}

	/** CHALLENGE_TEXT_FORM: обязательное строковое поле подтверждения. */
	public static Map<String, Object> challengeForm(String fieldName) {
		Map<String, Object> properties = new LinkedHashMap<>();
		properties.put(fieldName, Map.of("type", "string", "description", "Type the exact expected value to confirm"));
		return Map.of("type", "object", "properties", properties, "required", java.util.List.of(fieldName));
	}

	/** Входная схема fallback-инструмента: operationContext и challenge-поле (если применимо). */
	public static Map<String, Object> toolInputSchema(SkillDefinition definition, int maxContextLength) {
		Map<String, Object> properties = new LinkedHashMap<>();
		java.util.List<String> required = new java.util.ArrayList<>();
		if (definition.acceptOperationContext()) {
			properties.put("operationContext", Map.of("type", "string", "maxLength", maxContextLength,
					"description", "Optional context of the operation requesting the skill"));
		}
		if (definition.elicitationStrategy() == ElicitationStrategy.CHALLENGE_TEXT_FORM) {
			properties.put(definition.challengeFieldName(),
					Map.of("type", "string", "description", "Target identifier the user must re-type to confirm"));
			required.add(definition.challengeFieldName());
		}
		Map<String, Object> schema = new LinkedHashMap<>();
		schema.put("type", "object");
		schema.put("properties", properties);
		if (!required.isEmpty()) {
			schema.put("required", required);
		}
		return schema;
	}
}