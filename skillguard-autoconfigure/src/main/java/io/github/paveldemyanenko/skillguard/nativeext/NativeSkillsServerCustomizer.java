package io.github.paveldemyanenko.skillguard.nativeext;

import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.modelcontextprotocol.modern.server.McpServer;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;

/**
 * {@link McpServerCustomizer} for native skill publication:
 * registers {@link NativeSkillsFeature} and declares the extension
 * {@code io.modelcontextprotocol/skills} in server/discover.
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