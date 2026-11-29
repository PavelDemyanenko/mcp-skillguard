package io.github.paveldemyanenko.skillguard.nativeext;

import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.modelcontextprotocol.modern.server.feature.McpChangeFeed;

/**
 * Translates {@link SkillRegistry} changes into subscriber notifications
 * subscriptions/listen (Modern).
 */
public class SkillChangeNotifier {

	public SkillChangeNotifier(SkillRegistry registry, McpChangeFeed changeFeed) {
		registry.addChangeListener(() -> {
			changeFeed.broadcast(new SkillServerChange(SkillServerChange.TOOLS_LIST_CHANGED));
			changeFeed.broadcast(new SkillServerChange(SkillServerChange.RESOURCES_LIST_CHANGED));
			changeFeed.broadcast(new SkillServerChange(SkillServerChange.SKILLS_LIST_CHANGED));
		});
	}
}