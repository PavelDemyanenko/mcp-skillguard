package io.github.paveldemyanenko.skillguard.elicitation;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.modelcontextprotocol.server.McpAsyncServer;
import org.springframework.beans.factory.ObjectProvider;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Synchronizes runtime skill registrations with the Legacy Async server (WebFlux):
 * addTool/removeTool and notifications/tools/list_changed, without blocking the event loop.
 */
public class LegacyAsyncToolSynchronizer {

	private final SkillRegistry registry;

	private final LegacyAsyncElicitationHandler handler;

	private final ObjectProvider<McpAsyncServer> serverProvider;

	private final int maxContextLength;

	private final Set<String> published = ConcurrentHashMap.newKeySet();

	public LegacyAsyncToolSynchronizer(SkillRegistry registry, LegacyAsyncElicitationHandler handler,
			ObjectProvider<McpAsyncServer> serverProvider, int maxContextLength) {
		this.registry = registry;
		this.handler = handler;
		this.serverProvider = serverProvider;
		this.maxContextLength = maxContextLength;
		this.registry.findAll().forEach(definition -> this.published.add(definition.name()));
		this.registry.addChangeListener(this::synchronize);
	}

	private void synchronize() {
		McpAsyncServer server = this.serverProvider.getIfAvailable();
		if (server == null) {
			return;
		}
		Set<String> current = new HashSet<>();
		for (SkillDefinition definition : this.registry.findAll()) {
			current.add(definition.name());
		}
		Flux.fromIterable(this.registry.findAll())
				.filter(definition -> this.published.add(definition.name()))
				.flatMap(definition -> server
						.addTool(LegacyToolSpecifications.async(definition, this.handler, this.maxContextLength)))
				.thenMany(Flux.fromIterable(Set.copyOf(this.published)).filter(name -> !current.contains(name))
						.flatMap(name -> server.removeTool(name).then(Mono.fromRunnable(() -> this.published.remove(name)))))
				.then(server.notifyToolsListChanged())
				.subscribe();
	}
}