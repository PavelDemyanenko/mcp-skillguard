package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.paveldemyanenko.skillguard.core.LoadedSkill;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillManifest;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.McpSchema.Result;
import io.modelcontextprotocol.modern.McpSchema.ServerCapabilities;
import io.modelcontextprotocol.modern.McpSchema.SubscriptionFilter;
import io.modelcontextprotocol.modern.server.McpAsyncResponse;
import io.modelcontextprotocol.modern.server.McpFeature;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import reactor.core.publisher.Mono;

/**
 * Native {@code io.modelcontextprotocol/skills} extension (SEP-2640 / SEP-3392).
 *
 * <p>Implements {@code skills/list} and {@code skills/get} as an {@link McpFeature}; support
 * for the extension is declared in {@code server/discover}. The protocol layer is isolated here —
 * the business model stays in {@link SkillRegistry} (mitigates the extension's beta-status risk).
 * All reads are filtered by principal/tenant.
 */
public class NativeSkillsFeature implements McpFeature {

	/** Extension identifier. */
	public static final String EXTENSION_ID = "io.modelcontextprotocol/skills";

	/** Skill list method. */
	public static final String METHOD_LIST = "skills/list";

	/** Skill get method. */
	public static final String METHOD_GET = "skills/get";

	private final SkillRegistry registry;

	private final SkillPrincipalResolver principalResolver;

	private final McpJsonMapper jsonMapper;

	public NativeSkillsFeature(SkillRegistry registry, SkillPrincipalResolver principalResolver,
			McpJsonMapper jsonMapper) {
		this.registry = registry;
		this.principalResolver = principalResolver;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public Set<String> methods() {
		return Set.of(METHOD_LIST, METHOD_GET);
	}

	@Override
	public void capabilities(ServerCapabilities.Builder builder) {
		builder.extension(EXTENSION_ID, Map.of("version", "1.0"));
	}

	@Override
	public Mono<? extends McpAsyncResponse<? extends Result>> handle(McpRequestContext ctx, Object params) {
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		if (METHOD_LIST.equals(ctx.method())) {
			List<SkillSummary> skills = this.registry.findVisibleFor(principal).stream()
					.map(definition -> new SkillSummary(definition.name(), definition.description())).toList();
			return Mono.just(McpAsyncResponse.result(new SkillsListResult(skills)));
		}
		SkillsGetParams getParams = params == null ? null
				: this.jsonMapper.convertValue(params, SkillsGetParams.class);
		if (getParams == null || getParams.name() == null || getParams.name().isBlank()) {
			return Mono.error(McpException.invalidParams("skills/get requires a skill name"));
		}
		LoadedSkill skill = this.registry.getVisible(getParams.name(), principal)
				.orElseThrow(() -> McpException.invalidParams("Unknown skill: " + getParams.name()));
		SkillDefinition definition = skill.definition();
		SkillGetResult result = new SkillGetResult(definition.name(), definition.description(),
				skill.instructionText(), skill.manifest().files(), definition.requireConfirmation(),
				definition.elicitationStrategy().name());
		return Mono.just(McpAsyncResponse.result(result));
	}

	@Override
	public SubscriptionFilter honouredSubscriptions(McpRequestContext ctx, SubscriptionFilter requested) {
		return requested;
	}

	/** Skill catalog (skills/list). */
	public record SkillsListResult(List<SkillSummary> skills) implements Result {

		@Override
		public String resultType() {
			return METHOD_LIST;
		}

		@Override
		public Map<String, Object> meta() {
			return Map.of();
		}
	}

	/** Short catalog entry. */
	public record SkillSummary(String name, String description) {
	}

	/** Full skill with instruction and SHA-256 manifest (skills/get). */
	public record SkillGetResult(String name, String description, String instruction,
			List<SkillManifest.SkillFile> files, boolean requireConfirmation,
			String elicitationStrategy) implements Result {

		@Override
		public String resultType() {
			return METHOD_GET;
		}

		@Override
		public Map<String, Object> meta() {
			return Map.of();
		}
	}

	/** skills/get parameters. */
	public record SkillsGetParams(String name) {
	}
}