package io.github.paveldemyanenko.skillguard.elicitation;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import org.springframework.beans.factory.ObjectProvider;

/**
 * Synchronizes runtime skill registrations with the Legacy Sync server:
 * addTool/removeTool and notifications/tools/list_changed.
 */
public class LegacySyncToolSynchronizer {

	private final SkillRegistry registry;

	private final LegacySyncElicitationHandler handler;

	private final ObjectProvider<McpSyncServer> serverProvider;

	private final int maxContextLength;

	private final Set<String> published = ConcurrentHashMap.newKeySet();

	public LegacySyncToolSynchronizer(SkillRegistry registry, LegacySyncElicitationHandler handler,
			ObjectProvider<McpSyncServer> serverProvider, int maxContextLength) {
		this.registry = registry;
		this.handler = handler;
		this.serverProvider = serverProvider;
		this.maxContextLength = maxContextLength;
		this.registry.findAll().forEach(definition -> this.published.add(definition.name()));
		this.registry.addChangeListener(this::synchronize);
	}

	private void synchronize() {
		McpSyncServer server = this.serverProvider.getIfAvailable();
		if (server == null) {
			return;
		}
		Set<String> current = new HashSet<>();
		for (SkillDefinition definition : this.registry.findAll()) {
			current.add(definition.name());
			if (this.published.add(definition.name())) {
				server.addTool(LegacyToolSpecifications.sync(definition, this.handler, this.maxContextLength));
			}
		}
		for (String name : Set.copyOf(this.published)) {
			if (!current.contains(name)) {
				server.removeTool(name);
				this.published.remove(name);
			}
		}
		server.notifyToolsListChanged();
	}
}