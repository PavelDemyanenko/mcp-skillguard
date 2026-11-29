package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.Map;

import io.modelcontextprotocol.modern.McpSchema.SubscriptionFilter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SkillServerChangeTest {

	@Test
	void toolsChangeHonouredByToolsFilter() {
		SkillServerChange change = new SkillServerChange(SkillServerChange.TOOLS_LIST_CHANGED);
		assertThat(change.isHonouredBy(SubscriptionFilter.of(Map.of(SubscriptionFilter.TOOLS_LIST_CHANGED, true))))
				.isTrue();
		assertThat(change.isHonouredBy(SubscriptionFilter.EMPTY)).isFalse();
		assertThat(change.params()).isEqualTo(Map.of());
	}

	@Test
	void resourcesChangeHonouredByResourcesFilter() {
		SkillServerChange change = new SkillServerChange(SkillServerChange.RESOURCES_LIST_CHANGED);
		assertThat(change.isHonouredBy(
				SubscriptionFilter.of(Map.of(SubscriptionFilter.RESOURCES_LIST_CHANGED, true)))).isTrue();
		assertThat(change.isHonouredBy(SubscriptionFilter.of(Map.of(SubscriptionFilter.TOOLS_LIST_CHANGED, true))))
				.isFalse();
	}

	@Test
	void skillsChangeHonouredByAnyNonEmptyFilter() {
		SkillServerChange change = new SkillServerChange(SkillServerChange.SKILLS_LIST_CHANGED);
		assertThat(change.isHonouredBy(SubscriptionFilter.of(Map.of("skillsListChanged", true)))).isTrue();
		assertThat(change.isHonouredBy(SubscriptionFilter.EMPTY)).isFalse();
	}
}