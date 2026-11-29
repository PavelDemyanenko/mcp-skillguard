package io.github.paveldemyanenko.skillguard.elicitation;

import java.time.Duration;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillResourceLoader;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.metrics.NoOpSkillMetrics;
import io.github.paveldemyanenko.skillguard.nativeext.SkillChangeNotifier;
import io.github.paveldemyanenko.skillguard.nativeext.SkillServerChange;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import io.modelcontextprotocol.modern.server.feature.McpChangeFeed;
import io.modelcontextprotocol.server.McpSyncServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.io.DefaultResourceLoader;
import reactor.test.StepVerifier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@Timeout(60)
class ToolSynchronizerAndNotifierTest {

	private SkillRegistry registry() {
		return new SkillRegistry(new DefaultSkillResourceLoader(new DefaultResourceLoader(), 131072),
				new DefaultSkillAccessAuthorizer(), new NoOpSkillPolicyValidator(), PolicyMode.OFF);
	}

	private LegacySyncElicitationHandler syncHandler(SkillRegistry registry) {
		return new LegacySyncElicitationHandler(registry, tc -> SkillPrincipal.anonymous(),
				new DefaultOperationContextSanitizer(500), new NoOpSkillMetrics(), new SkillAuditLogger(), null,
				Duration.ofSeconds(5), UnsupportedElicitationPolicy.FAIL);
	}

	@Test
	void syncSynchronizerAddsRemovesAndNotifies() {
		SkillRegistry registry = registry();
		registry.register(SkillDefinition.builder("initial", "d").instruction("x").build());
		McpSyncServer server = mock(McpSyncServer.class);
		StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
		beanFactory.addBean("mcpSyncServer", server);

		new LegacySyncToolSynchronizer(registry, syncHandler(registry),
				beanFactory.getBeanProvider(McpSyncServer.class), 500);

		registry.register(SkillDefinition.builder("added", "d").instruction("x").build());
		verify(server, times(1)).addTool(any());
		verify(server, times(1)).notifyToolsListChanged();

		registry.unregister("initial");
		verify(server, times(1)).removeTool("initial");
	}

	@Test
	void changeNotifierBroadcastsAllListChanges() {
		SkillRegistry registry = registry();
		McpChangeFeed feed = new McpChangeFeed();
		new SkillChangeNotifier(registry, feed);

		StepVerifier.create(feed.changes().take(3))
				.then(() -> registry.register(SkillDefinition.builder("s", "d").instruction("x").build()))
				.assertNext(change -> org.assertj.core.api.Assertions.assertThat(((SkillServerChange) change).method())
						.isEqualTo(SkillServerChange.TOOLS_LIST_CHANGED))
				.assertNext(change -> org.assertj.core.api.Assertions.assertThat(((SkillServerChange) change).method())
						.isEqualTo(SkillServerChange.RESOURCES_LIST_CHANGED))
				.assertNext(change -> org.assertj.core.api.Assertions.assertThat(((SkillServerChange) change).method())
						.isEqualTo(SkillServerChange.SKILLS_LIST_CHANGED))
				.verifyComplete();
	}
}