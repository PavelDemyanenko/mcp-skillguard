package io.github.paveldemyanenko.skillguard.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

/**
 * Загрузчик скиллов по умолчанию: inline-инструкции и ресурсы {@code classpath:} / {@code file:}.
 * SHA-256 и sizeBytes рассчитываются один раз при загрузке (NFR производительности).
 */
public class DefaultSkillResourceLoader implements SkillResourceLoader {

	private static final String INSTRUCTION_PATH = "SKILL.md";

	private static final String REFERENCES_MARKER = "references/";

	private final ResourceLoader resourceLoader;

	private final long maxSkillSizeBytes;

	public DefaultSkillResourceLoader(ResourceLoader resourceLoader, long maxSkillSizeBytes) {
		this.resourceLoader = resourceLoader;
		this.maxSkillSizeBytes = maxSkillSizeBytes;
	}

	@Override
	public LoadedSkill load(SkillDefinition definition) {
		List<SkillManifest.SkillFile> files = new ArrayList<>();
		Map<String, String> referenceTexts = new LinkedHashMap<>();

		String instructionText;
		if (definition.instruction() != null && !definition.instruction().isBlank()) {
			byte[] bytes = definition.instruction().getBytes(StandardCharsets.UTF_8);
			checkSize(definition.name(), INSTRUCTION_PATH, bytes.length);
			instructionText = definition.instruction();
			files.add(new SkillManifest.SkillFile(INSTRUCTION_PATH, sha256(bytes), bytes.length));
		}
		else {
			String location = definition.instructionLocation();
			byte[] bytes = read(definition.name(), location);
			instructionText = new String(bytes, StandardCharsets.UTF_8);
			files.add(new SkillManifest.SkillFile(INSTRUCTION_PATH, sha256(bytes), bytes.length));
		}

		for (String referenceLocation : definition.references()) {
			byte[] bytes = read(definition.name(), referenceLocation);
			String path = logicalReferencePath(referenceLocation);
			if (referenceTexts.putIfAbsent(path, new String(bytes, StandardCharsets.UTF_8)) != null) {
				throw new SkillLoadException("Duplicate reference path '" + path + "' for skill " + definition.name());
			}
			files.add(new SkillManifest.SkillFile(path, sha256(bytes), bytes.length));
		}

		return new LoadedSkill(definition, new SkillManifest(definition.name(), files), instructionText, referenceTexts);
	}

	private byte[] read(String skillName, String location) {
		Resource resource = this.resourceLoader.getResource(location);
		if (!resource.exists()) {
			throw new SkillLoadException("Skill file not found for skill " + skillName + ": " + location);
		}
		try (InputStream in = resource.getInputStream()) {
			byte[] bytes = in.readAllBytes();
			checkSize(skillName, location, bytes.length);
			return bytes;
		}
		catch (IOException ex) {
			throw new SkillLoadException("Failed to read skill file for skill " + skillName + ": " + location, ex);
		}
	}

	private void checkSize(String skillName, String location, long size) {
		if (size > this.maxSkillSizeBytes) {
			throw new SkillLoadException("Skill file exceeds max-skill-size-bytes (" + this.maxSkillSizeBytes + "): "
					+ skillName + " / " + location);
		}
	}

	private static String logicalReferencePath(String location) {
		int marker = location.indexOf(REFERENCES_MARKER);
		if (marker >= 0) {
			return location.substring(marker);
		}
		int slash = Math.max(location.lastIndexOf('/'), location.lastIndexOf('\\'));
		return slash >= 0 ? location.substring(slash + 1) : location;
	}

	private static String sha256(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 unavailable", ex);
		}
	}
}