package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.Map;

import io.modelcontextprotocol.modern.McpSchema.SubscriptionFilter;
import io.modelcontextprotocol.modern.server.feature.ServerChange;

/**
 * Уведомление об изменении списков для subscriptions/listen (Modern).
 *
 * @param method метод уведомления (notifications/tools/list_changed и т.п.)
 */
public record SkillServerChange(String method) implements ServerChange {

	/** Изменение списка инструментов. */
	public static final String TOOLS_LIST_CHANGED = "notifications/tools/list_changed";

	/** Изменение списка ресурсов. */
	public static final String RESOURCES_LIST_CHANGED = "notifications/resources/list_changed";

	/** Изменение списка скиллов (расширение io.modelcontextprotocol/skills). */
	public static final String SKILLS_LIST_CHANGED = "notifications/skills/list_changed";

	@Override
	public Object params() {
		return Map.of();
	}

	@Override
	public boolean isHonouredBy(SubscriptionFilter filter) {
		return switch (this.method) {
			case TOOLS_LIST_CHANGED -> filter.get(SubscriptionFilter.TOOLS_LIST_CHANGED) != null;
			case RESOURCES_LIST_CHANGED -> filter.get(SubscriptionFilter.RESOURCES_LIST_CHANGED) != null;
			default -> !filter.isEmpty();
		};
	}
}