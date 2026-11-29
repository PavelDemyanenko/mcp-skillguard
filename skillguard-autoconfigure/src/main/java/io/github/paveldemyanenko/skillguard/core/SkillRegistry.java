package io.github.paveldemyanenko.skillguard.core;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import io.github.paveldemyanenko.skillguard.policy.PolicyMode;
import io.github.paveldemyanenko.skillguard.policy.PolicyVerdict;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Thread-safe skill registry.
 *
 * <p>Single source for hybrid publication: the native extension
 * {@code io.modelcontextprotocol/skills} and fallback MCP tools read from the same registry.
 * Visibility is filtered by {@link SkillAccessAuthorizer} at every read point; denials never reveal
 * whether a skill exists. Registration goes through policy validation.
 */
public class SkillRegistry {

	private static final Logger logger = LoggerFactory.getLogger(SkillRegistry.class);

	private final Map<String, LoadedSkill> skills = new ConcurrentHashMap<>();

	private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();

	private final SkillResourceLoader resourceLoader;

	private final SkillAccessAuthorizer accessAuthorizer;

	private final SkillPolicyValidator policyValidator;

	private final PolicyMode policyMode;

	public SkillRegistry(SkillResourceLoader resourceLoader, SkillAccessAuthorizer accessAuthorizer,
			SkillPolicyValidator policyValidator, PolicyMode policyMode) {
		this.resourceLoader = resourceLoader;
		this.accessAuthorizer = accessAuthorizer;
		this.policyValidator = policyValidator;
		this.policyMode = policyMode;
	}

	/**
	 * Registers a skill: content loading, manifest computation, policy validation.
	 * @param definition skill model
	 * @throws IllegalArgumentException if the name is taken or the model is invalid
	 * @throws SkillLoadException if files are unreadable
	 * @throws SkillPolicyViolationException if the policy check fails in ENFORCE mode
	 */
	public void register(SkillDefinition definition) {
		if (this.skills.containsKey(definition.name())) {
			throw new IllegalArgumentException("Duplicate skill name: " + definition.name());
		}
		LoadedSkill loaded = this.resourceLoader.load(definition);
		if (this.policyMode != PolicyMode.OFF) {
			PolicyVerdict verdict = this.policyValidator.validate(definition, loaded.instructionText());
			if (!verdict.compliant()) {
				if (this.policyMode == PolicyMode.ENFORCE) {
					throw new SkillPolicyViolationException(definition.name(), verdict.reason());
				}
				logger.warn("Skill '{}' flagged by policy (AUDIT_ONLY): {}", definition.name(), verdict.reason());
			}
		}
		this.skills.put(definition.name(), loaded);
		logger.info("Skill registered: {}", definition.name());
		notifyChanged();
	}

	/**
	 * Removes a skill from the registry.
	 * @param name skill name
	 * @return {@code true} if the skill was registered
	 */
	public boolean unregister(String name) {
		boolean removed = this.skills.remove(name) != null;
		if (removed) {
			logger.info("Skill unregistered: {}", name);
			notifyChanged();
		}
		return removed;
	}

	/**
	 * Skills visible to the initiator (for skills/list and tools/list).
	 * @param principal request initiator
	 * @return filtered list of models
	 */
	public List<SkillDefinition> findVisibleFor(SkillPrincipal principal) {
		return this.skills.values().stream().map(LoadedSkill::definition)
				.filter(definition -> this.accessAuthorizer.isVisible(definition, principal)).toList();
	}

	/**
	 * Loaded skill visible to the initiator (for skills/get, resources/read, tools/call).
	 * Empty for both nonexistent and inaccessible skills.
	 * @param name skill name
	 * @param principal request initiator
	 * @return the loaded skill if visible
	 */
	public Optional<LoadedSkill> getVisible(String name, SkillPrincipal principal) {
		LoadedSkill loaded = this.skills.get(name);
		if (loaded == null || !this.accessAuthorizer.isVisible(loaded.definition(), principal)) {
			return Optional.empty();
		}
		return Optional.of(loaded);
	}

	/**
	 * All registered skills without filtering.
	 *
	 * <p><b>Administrative use only</b> (diagnostics, manifest export);
	 * do not use at MCP read points — {@link #findVisibleFor} is mandatory there.
	 * @return list of all models
	 */
	public List<SkillDefinition> findAll() {
		return this.skills.values().stream().map(LoadedSkill::definition).toList();
	}

	/**
	 * Subscribes to skill list changes (for notifications/tools/list_changed
	 * and subscriptions/listen).
	 * @param listener change callback
	 */
	public void addChangeListener(Runnable listener) {
		this.changeListeners.add(listener);
	}

	private void notifyChanged() {
		for (Runnable listener : this.changeListeners) {
			try {
				listener.run();
			}
			catch (RuntimeException ex) {
				logger.warn("Skill change listener failed", ex);
			}
		}
	}
}