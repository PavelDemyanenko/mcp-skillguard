package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import io.github.paveldemyanenko.skillguard.core.LoadedSkill;
import io.github.paveldemyanenko.skillguard.core.SkillManifest;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.modelcontextprotocol.modern.McpSchema.Resource;

/**
 * Shared access to skill files as MCP resources with URI {@code skill://<name>/<path>}.
 * Visibility is filtered by the registry; denials never reveal skill existence.
 */
public class SkillResourceAccess {

	/** URI scheme of skill resources. */
	public static final String URI_SCHEME = "skill://";

	private static final String MIME_TYPE = "text/markdown";

	private final SkillRegistry registry;

	public SkillResourceAccess(SkillRegistry registry) {
		this.registry = registry;
	}

	/** Resources of all visible skills for resources/list. */
	public List<Resource> visibleResources(SkillPrincipal principal) {
		List<Resource> resources = new ArrayList<>();
		for (var definition : this.registry.findVisibleFor(principal)) {
			this.registry.getVisible(definition.name(), principal).ifPresent(skill -> {
				for (SkillManifest.SkillFile file : skill.manifest().files()) {
					resources.add(Resource.builder(URI_SCHEME + definition.name() + "/" + file.path(), file.path())
							.description(definition.description()).mimeType(MIME_TYPE).size(file.sizeBytes()).build());
				}
			});
		}
		return resources;
	}

	/** Skill file content if visible; empty otherwise. */
	public Optional<String> read(String uri, SkillPrincipal principal) {
		if (!uri.startsWith(URI_SCHEME)) {
			return Optional.empty();
		}
		String rest = uri.substring(URI_SCHEME.length());
		int slash = rest.indexOf('/');
		if (slash <= 0 || slash == rest.length() - 1) {
			return Optional.empty();
		}
		String name = rest.substring(0, slash);
		String path = rest.substring(slash + 1);
		return this.registry.getVisible(name, principal).map(skill -> content(skill, path));
	}

	/** {@code true} if the URI belongs to the skill namespace. */
	public static boolean isSkillUri(String uri) {
		return uri.startsWith(URI_SCHEME);
	}

	private static String content(LoadedSkill skill, String path) {
		if ("SKILL.md".equals(path)) {
			return skill.instructionText();
		}
		String reference = skill.referenceTexts().get(path);
		if (reference == null) {
			throw io.modelcontextprotocol.modern.McpException.invalidParams("Unknown resource: " + URI_SCHEME
					+ skill.definition().name() + "/" + path);
		}
		return reference;
	}

	/** MIME type of skill resources. */
	public static String mimeType() {
		return MIME_TYPE;
	}
}