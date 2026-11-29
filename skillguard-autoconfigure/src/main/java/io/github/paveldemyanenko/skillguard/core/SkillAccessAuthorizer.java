package io.github.paveldemyanenko.skillguard.core;

/**
 * SPI for tenant/identity filtering of skills.
 *
 * <p>Invoked at every read point: {@code skills/list}, {@code skills/get},
 * {@code resources/read}, {@code tools/list}, {@code tools/call}. Denials must not reveal
 * whether a skill exists. Override with a bean for corporate RBAC/ABAC integration.
 */
public interface SkillAccessAuthorizer {

	/**
	 * Checks skill visibility for the request initiator.
	 * @param definition skill model
	 * @param principal authenticated initiator (possibly anonymous)
	 * @return {@code true} if the skill is visible and accessible
	 */
	boolean isVisible(SkillDefinition definition, SkillPrincipal principal);
}