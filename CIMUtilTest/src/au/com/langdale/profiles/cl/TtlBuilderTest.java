/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;

/**
 * The {@code ttl} builder writes the profile model as CIMTool writes it: the
 * empty prefix is bound to the profile's namespace, so profile classes and
 * properties are written in the short form {@code :Name} (issue #422). The
 * binding is made only for the write, so the builders that run after
 * {@code ttl} see the profile model unchanged.
 */
@NoNetwork
class TtlBuilderTest {

	private static final String ONTOLOGY_TYPE = "    <rdf:type rdf:resource=\"http://www.w3.org/2002/07/owl#Ontology\"/>";

	@Test
	void ttlBindsTheEmptyPrefixToTheProfileNamespace(@TempDir Path output) throws Exception {
		String text = build(TestProjects.sample(), "ttl", output);
		assertTrue(Pattern.compile("@prefix : +<" + Pattern.quote(TestProjects.SAMPLE_PROFILE_NAMESPACE) + "> \\.")
				.matcher(text).find(), "ttl declares the empty prefix for the profile namespace");
		assertTrue(Pattern.compile("(?m)^:ACLineSegment$").matcher(text).find(),
				"a profile class is written in the short form");
		assertFalse(text.contains("<" + TestProjects.SAMPLE_PROFILE_NAMESPACE + "ACLineSegment>"),
				"no profile class is written in full");
	}

	/** A profile with no ontology header is written with no empty prefix, as CIMTool writes it. */
	@Test
	void aProfileWithNoOntologyHeaderIsWrittenWithoutTheEmptyPrefix(@TempDir Path folder, @TempDir Path output)
			throws Exception {
		String name = "Profiles/" + TestProjects.SAMPLE_PROFILE + ".owl";
		String owl = Files.readString(TestProjects.sampleProject().resolve(name), StandardCharsets.UTF_8);
		assertEquals(1, owl.split(Pattern.quote(ONTOLOGY_TYPE), -1).length - 1,
				"the sample profile declares its ontology header once");
		Path profile = folder.resolve(name);
		Files.createDirectories(profile.getParent());
		Files.writeString(profile, owl.replace(ONTOLOGY_TYPE, ""), StandardCharsets.UTF_8);

		CLIProfileTransformer transformer = TestProjects.sample();
		transformer.setProfile(profile.toFile());
		String text = build(transformer, "ttl", output);
		assertFalse(text.contains("@prefix : "), "no empty prefix is declared");
		assertTrue(text.contains("ACLineSegment"), "the profile is written");
	}

	/**
	 * The empty prefix is removed from the profile model after the write. The
	 * model is private to the transformer, so the test reads it directly.
	 */
	@Test
	void theEmptyPrefixDoesNotReachLaterBuilders(@TempDir Path ttl, @TempDir Path adoc, @TempDir Path alone)
			throws Exception {
		CLIProfileTransformer transformer = TestProjects.sample();
		build(transformer, "ttl", ttl);
		assertNull(profileModel(transformer).getNsPrefixMap().getNsPrefixURI(""),
				"the profile model has no empty prefix after the ttl build");
		assertEquals(build(TestProjects.sample(), "adoc-inline-rdfs", alone),
				build(transformer, "adoc-inline-rdfs", adoc), "a later builder's output is unchanged");
	}

	private static OntModel profileModel(CLIProfileTransformer transformer) throws Exception {
		Field field = CLIProfileTransformer.class.getDeclaredField("profileModel");
		field.setAccessible(true);
		return (OntModel) field.get(transformer);
	}

	private static String build(CLIProfileTransformer transformer, String builder, Path output) throws Exception {
		transformer.setBuilder(builder);
		transformer.setOutputDirectory(output.toFile());
		transformer.transform();
		return Files.readString(transformer.getOutputFile().toPath(), StandardCharsets.UTF_8);
	}
}
