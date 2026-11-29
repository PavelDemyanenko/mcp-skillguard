package io.github.paveldemyanenko.skillguard.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultSkillResourceLoaderTest {

	private final DefaultSkillResourceLoader loader = new DefaultSkillResourceLoader(new DefaultResourceLoader(),
			131072);

	@Test
	void loadsClasspathSkillWithManifest() throws Exception {
		SkillDefinition definition = SkillDefinition.builder("test-skill", "desc")
				.instructionLocation("classpath:skills/test-skill/SKILL.md")
				.references(List.of("classpath:skills/test-skill/references/checklist.md")).build();

		LoadedSkill loaded = this.loader.load(definition);

		assertThat(loaded.instructionText()).contains("Instruction body");
		assertThat(loaded.manifest().files()).hasSize(2);
		SkillManifest.SkillFile instruction = loaded.manifest().files().get(0);
		assertThat(instruction.path()).isEqualTo("SKILL.md");
		byte[] expected = loaded.instructionText().getBytes(StandardCharsets.UTF_8);
		assertThat(instruction.sha256())
				.isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(expected)));
		assertThat(instruction.sizeBytes()).isEqualTo(expected.length);
		SkillManifest.SkillFile reference = loaded.manifest().files().get(1);
		assertThat(reference.path()).isEqualTo("references/checklist.md");
		assertThat(loaded.referenceTexts()).containsKey("references/checklist.md");
	}

	@Test
	void loadsInlineInstruction() {
		SkillDefinition definition = SkillDefinition.builder("inline", "desc").instruction("inline body").build();
		LoadedSkill loaded = this.loader.load(definition);
		assertThat(loaded.instructionText()).isEqualTo("inline body");
		assertThat(loaded.manifest().files()).singleElement()
				.satisfies(file -> assertThat(file.path()).isEqualTo("SKILL.md"));
	}

	@Test
	void missingFileFailsFast() {
		SkillDefinition definition = SkillDefinition.builder("missing", "desc")
				.instructionLocation("classpath:skills/nope/SKILL.md").build();
		assertThatThrownBy(() -> this.loader.load(definition)).isInstanceOf(SkillLoadException.class)
				.hasMessageContaining("not found");
	}

	@Test
	void sizeLimitEnforced() {
		DefaultSkillResourceLoader tiny = new DefaultSkillResourceLoader(new DefaultResourceLoader(), 4);
		SkillDefinition definition = SkillDefinition.builder("big", "desc").instruction("more than four bytes").build();
		assertThatThrownBy(() -> tiny.load(definition)).isInstanceOf(SkillLoadException.class)
				.hasMessageContaining("max-skill-size-bytes");
	}

	@Test
	void duplicateReferencePathsRejected() {
		SkillDefinition definition = SkillDefinition.builder("dup", "desc").instruction("x")
				.references(List.of("classpath:skills/test-skill/references/checklist.md",
						"classpath:skills/test-skill/references/checklist.md"))
				.build();
		assertThatThrownBy(() -> this.loader.load(definition)).isInstanceOf(SkillLoadException.class)
				.hasMessageContaining("Duplicate reference path");
	}
}