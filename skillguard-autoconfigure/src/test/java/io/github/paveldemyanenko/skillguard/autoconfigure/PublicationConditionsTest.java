package io.github.paveldemyanenko.skillguard.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class PublicationConditionsTest {

	private final NativePublicationCondition nativeCondition = new NativePublicationCondition();

	private final ToolFallbackCondition fallbackCondition = new ToolFallbackCondition();

	private final LegacyToolFallbackCondition legacyCondition = new LegacyToolFallbackCondition();

	private boolean matches(org.springframework.context.annotation.Condition condition, MockEnvironment env) {
		return condition.matches(new org.springframework.context.annotation.ConditionContext() {
			@Override
			public org.springframework.core.env.Environment getEnvironment() {
				return env;
			}

			@Override
			public org.springframework.beans.factory.support.BeanDefinitionRegistry getRegistry() {
				return null;
			}

			@Override
			public org.springframework.beans.factory.config.ConfigurableListableBeanFactory getBeanFactory() {
				return null;
			}

			@Override
			public org.springframework.core.io.ResourceLoader getResourceLoader() {
				return null;
			}

			@Override
			public ClassLoader getClassLoader() {
				return getClass().getClassLoader();
			}
		}, null);
	}

	@Test
	void nativePublicationModes() {
		assertThat(matches(this.nativeCondition, new MockEnvironment())).isTrue();
		assertThat(matches(this.nativeCondition, new MockEnvironment().withProperty("mcp.skill.publication-mode", "HYBRID"))).isTrue();
		assertThat(matches(this.nativeCondition, new MockEnvironment().withProperty("mcp.skill.publication-mode", "NATIVE_ONLY"))).isTrue();
		assertThat(matches(this.nativeCondition, new MockEnvironment().withProperty("mcp.skill.publication-mode", "TOOL_FALLBACK_ONLY"))).isFalse();
	}

	@Test
	void toolFallbackModes() {
		assertThat(matches(this.fallbackCondition, new MockEnvironment())).isTrue();
		assertThat(matches(this.fallbackCondition, new MockEnvironment().withProperty("mcp.skill.publication-mode", "TOOL_FALLBACK_ONLY"))).isTrue();
		assertThat(matches(this.fallbackCondition, new MockEnvironment().withProperty("mcp.skill.publication-mode", "NATIVE_ONLY"))).isFalse();
	}

	@Test
	void legacyProtocolAndModeMatrix() {
		assertThat(matches(this.legacyCondition, new MockEnvironment())).isTrue();
		assertThat(matches(this.legacyCondition, new MockEnvironment().withProperty("spring.ai.mcp.server.protocol", "SSE"))).isTrue();
		assertThat(matches(this.legacyCondition, new MockEnvironment().withProperty("spring.ai.mcp.server.protocol", "MODERN"))).isFalse();
		assertThat(matches(this.legacyCondition, new MockEnvironment().withProperty("spring.ai.mcp.server.protocol", "STATELESS"))).isFalse();
		assertThat(matches(this.legacyCondition, new MockEnvironment().withProperty("mcp.skill.publication-mode", "NATIVE_ONLY"))).isFalse();
	}
}