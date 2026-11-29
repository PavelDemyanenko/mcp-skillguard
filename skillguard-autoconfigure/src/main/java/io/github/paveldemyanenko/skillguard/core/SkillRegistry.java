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
 * Потокобезопасный реестр скиллов.
 *
 * <p>Единый источник для гибридной публикации: нативное расширение
 * {@code io.modelcontextprotocol/skills} и fallback MCP-инструменты читают из одного реестра.
 * Видимость фильтруется {@link SkillAccessAuthorizer} во всех точках чтения; отказ не раскрывает
 * факт существования скилла. Регистрация проходит policy-валидацию.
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
	 * Регистрирует скилл: загрузка содержимого, расчёт манифеста, policy-валидация.
	 * @param definition модель скилла
	 * @throws IllegalArgumentException если имя занято или модель невалидна
	 * @throws SkillLoadException если файлы нечитаемы
	 * @throws SkillPolicyViolationException если policy-проверка провалена в режиме ENFORCE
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
	 * Удаляет скилл из реестра.
	 * @param name имя скилла
	 * @return {@code true}, если скилл был зарегистрирован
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
	 * Скиллы, видимые инициатору (для skills/list и tools/list).
	 * @param principal инициатор запроса
	 * @return отфильтрованный список моделей
	 */
	public List<SkillDefinition> findVisibleFor(SkillPrincipal principal) {
		return this.skills.values().stream().map(LoadedSkill::definition)
				.filter(definition -> this.accessAuthorizer.isVisible(definition, principal)).toList();
	}

	/**
	 * Загруженный скилл, видимый инициатору (для skills/get, resources/read, tools/call).
	 * Пустой результат и для несуществующего, и для недоступного скилла.
	 * @param name имя скилла
	 * @param principal инициатор запроса
	 * @return загруженный скилл, если видим
	 */
	public Optional<LoadedSkill> getVisible(String name, SkillPrincipal principal) {
		LoadedSkill loaded = this.skills.get(name);
		if (loaded == null || !this.accessAuthorizer.isVisible(loaded.definition(), principal)) {
			return Optional.empty();
		}
		return Optional.of(loaded);
	}

	/**
	 * Все зарегистрированные скиллы без фильтрации.
	 *
	 * <p><b>Только для административных задач</b> (диагностика, экспорт манифестов);
	 * не использовать в точках чтения MCP — там обязателен {@link #findVisibleFor}.
	 * @return список всех моделей
	 */
	public List<SkillDefinition> findAll() {
		return this.skills.values().stream().map(LoadedSkill::definition).toList();
	}

	/**
	 * Подписывается на изменения списка скиллов (для notifications/tools/list_changed
	 * и subscriptions/listen).
	 * @param listener колбэк изменения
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