package io.github.paveldemyanenko.skillguard.nativeext;

import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.modelcontextprotocol.modern.server.McpServer;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;

/**
 * {@link McpServerCustomizer} для нативной публикации скиллов:
 * регистрирует {@link NativeSkillsFeature} и объявляет расширение
 * {@code io.modelcontextprotocol/skills} в server/discover.
 */
public class NativeSkillsServerCustomizer implements McpServerCustomizer<McpServer.Builder> {

	private final NativeSkillsFeature feature;

	public NativeSkillsServerCustomizer(NativeSkillsFeature feature) {
		this.feature = feature;
	}

	@Override
	public void customize(McpServer.Builder builder) {
		builder.feature(this.feature);
	}
}