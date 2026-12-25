/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import com.hp.hpl.jena.rdf.model.Model;
import com.hp.hpl.jena.rdf.model.ModelFactory;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;
import au.com.langdale.profiles.cl.builders.BuilderConfig;
import au.com.langdale.profiles.cl.builders.BuilderRegistry;
import au.com.langdale.profiles.cl.builders.JavaGeneratorType;

/**
 * cimtool-cli builds a profile made by CIMTool 2.3.1, which refers to the terms
 * of a slash namespace as {@code http://x/y/#Term}, as it builds the same profile
 * with the addresses {@code http://x/y/Term} (issue #377).
 *
 * <p>
 * The profiles in {@code test-resources/slash-profiles} were made with the code
 * of release 2.3.1 against the sample project's CGMES schema. The schema of the
 * last two is the same one, with other namespaces in the project's files.
 * </p>
 *
 * <p>
 * These tests show that the old addresses are read as the new ones. They do not
 * show that a builder's output is right for a slash namespace.
 * </p>
 */
@NoNetwork
class SlashProfileCLITest {

	private static final String OLD_FORM = "/#";
	private static final int ATTEMPTS = 5;

	/** Attributes and associations in the namespace of Dublin Core terms. */
	@Test
	void dublinCoreTerms(@TempDir Path folder) throws Exception {
		assertSameOutput(folder, "DublinCoreTerms", TestProjects.sampleSchema(),
				TestProjects.sampleNamespacePrefixes());
	}

	/** Classes and enumeration literals too, in two extension namespaces. */
	@Test
	void extensionNamespaces(@TempDir Path folder) throws Exception {
		Path project = copyProject(TestProjects.sampleProject(), folder);
		replace(project.resolve("Schema/" + TestProjects.CGMES_SCHEMA + ".namespaces"),
				Map.of("http://entsoe.eu/ns/nc#", "http://entsoe.eu/ns/nc/#", TestProjects.CIM100_EUROPEAN,
						"http://iec.ch/TC57/CIM100-European/#"));
		CLISchemaParser parser = parser(project);
		assertSameOutput(folder, "Extensions", parser.parse(schemaFile(project)), parser.getNamespacePrefixes());
	}

	/**
	 * The schema's own namespace, and with it the import of its header. The profile
	 * XML names the schema's terms by their own addresses.
	 */
	@Test
	void schemaNamespace(@TempDir Path folder) throws Exception {
		Path project = copyProject(TestProjects.sampleProject(), folder);
		replace(project.resolve(CLISettings.SETTINGS_FILENAME),
				Map.of("\"" + TestProjects.CIM100 + "\"", "\"http://example.com/CIM/#\""));
		CLISchemaParser parser = parser(project);
		OntModel schema = parser.parse(schemaFile(project));
		assertEquals("http://example.com/CIM/", schema.getValidOntology().getURI());
		assertSameOutput(folder, "SchemaNamespace", schema, parser.getNamespacePrefixes());

		String xml = Files.readString(folder.resolve("out/old/Profile.xml"));
		assertTrue(xml.contains("schemaNamespace=\"http://example.com/CIM/\""), "schema namespace");
		assertTrue(xml.contains("cimDatatype=\"http://example.com/CIM/Float\""), "type of a value");
		assertTrue(xml.contains("baseClass=\"http://example.com/CIM/UnitSymbol\""), "type of a unit");
		assertTrue(xml.contains("baseClass=\"http://example.com/CIM/UnitMultiplier\""), "type of a multiplier");
		assertFalse(xml.contains("unresolved=\"true\""), "every class is resolved");
		assertFalse(xml.contains(OLD_FORM), "no address in the old form");
	}

	/** The profile declares the prefixes dct and prof in the old form, as 2.3.1 saved it. */
	@Test
	void prefixesDeclaredInTheProfile(@TempDir Path folder) throws Exception {
		Path profile = folder.resolve("ProfileP1.owl");
		TestProjects.copyResource("/profile-p1/ProfileP1-2.3.1.owl", profile);
		assertTrue(Files.readString(profile).contains("xmlns:dct=\"http://purl.org/dc/terms/#\""));
		String ttl = build("ttl", profile, TestProjects.sampleSchema(), Map.of(), folder.resolve("out"));
		assertTrue(ttl.lines().anyMatch(line -> line.matches("@prefix dct: +<http://purl.org/dc/terms/> \\.")), ttl);
		assertFalse(ttl.contains(OLD_FORM), ttl);
	}

	// ---------------------------------------------------------------------

	private static void assertSameOutput(Path folder, String name, OntModel schema, Map<String, String> prefixes)
			throws Exception {
		Path old = folder.resolve("old/Profile.owl"), corrected = folder.resolve("new/Profile.owl");
		TestProjects.copyResource("/slash-profiles/" + name + ".owl", old);
		String content = Files.readString(old);
		assertTrue(content.contains(OLD_FORM), "the profile has the old addresses");
		Files.createDirectories(corrected.getParent());
		Files.writeString(corrected, content.replace(OLD_FORM, "/")
				.replace("<owl:imports rdf:resource=\"http://example.com/CIM\"/>",
						"<owl:imports rdf:resource=\"http://example.com/CIM/\"/>"));

		List<Executable> checks = new ArrayList<>();
		for (String builder : new TreeSet<>(BuilderRegistry.getInstance().getBuilderNames()))
			checks.add(() -> assertSame(builder,
					() -> Map.of(builder, build(builder, corrected, schema, prefixes, folder.resolve("out/new"))),
					() -> Map.of(builder, build(builder, old, schema, prefixes, folder.resolve("out/old")))));
		checks.add(() -> assertSame("flagged builders",
				() -> buildFlagged(corrected, schema, prefixes, folder.resolve("flagged/new")),
				() -> buildFlagged(old, schema, prefixes, folder.resolve("flagged/old"))));
		assertAll(checks);
	}

	/**
	 * Compares what two profiles give, as text for a builder's text and as
	 * statements for RDF, which is written in no fixed order.
	 * <p>
	 * Now and then, about once in 250 builds of the same file, two stereotypes change
	 * places in the text, with the old addresses and with the new. A difference
	 * therefore counts only if it is there every time.
	 */
	private static void assertSame(String message, Callable<Map<String, String>> expected,
			Callable<Map<String, String>> actual) throws Exception {
		for (int attempt = 1; attempt < ATTEMPTS; attempt++)
			if (comparable(expected.call()).equals(comparable(actual.call())))
				return;
		assertEquals(comparable(expected.call()), comparable(actual.call()), message);
	}

	/** Replaces each RDF output, by the name of its builder or file, with its statements. */
	private static Map<String, Object> comparable(Map<String, String> outputs) {
		Map<String, Object> comparable = new TreeMap<>();
		for (Map.Entry<String, String> output : outputs.entrySet()) {
			String name = output.getKey();
			assertFalse(output.getValue().isBlank(), name);
			BuilderConfig builder = BuilderRegistry.getInstance().getBuilder(name);
			boolean rdf = builder != null && builder.isJavaBuilder()
					&& builder.getJavaGenerator() != JavaGeneratorType.PROFILE_SERIALIZER;
			comparable.put(name, rdf ? new Statements(output.getValue(), name.equals("ttl") ? "TURTLE" : "RDF/XML")
					: output.getValue());
		}
		return comparable;
	}

	/** The statements of an RDF output, equal to others whatever their blank nodes are called. */
	private static final class Statements {
		private final Model model = ModelFactory.createDefaultModel();

		Statements(String content, String syntax) {
			model.read(new StringReader(content), "http://example.com/base", syntax);
			assertFalse(model.isEmpty());
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Statements && model.isIsomorphicWith(((Statements) other).model);
		}

		@Override
		public int hashCode() {
			return Long.hashCode(model.size());
		}
	}

	/** Builds the builders selected in the profile, and returns their output by builder. */
	private static Map<String, String> buildFlagged(Path profile, OntModel schema, Map<String, String> prefixes,
			Path output) throws Exception {
		Map<String, String> outputs = new TreeMap<>();
		for (File file : transformer(profile, schema, prefixes, output).transformFlagged()) {
			String extension = file.getName().substring("Profile.".length());
			outputs.put(extension.equals("draft-07.schema.json") ? "json-schema-draft-07" : extension,
					Files.readString(file.toPath()));
		}
		assertEquals(Set.of("json-schema-draft-07", "simple-owl", "ttl", "xml", "xsd"), outputs.keySet());
		return outputs;
	}

	static String build(String builder, Path profile, OntModel schema, Map<String, String> prefixes,
			Path output) throws Exception {
		CLIProfileTransformer transformer = transformer(profile, schema, prefixes, output);
		transformer.setBuilder(builder);
		transformer.transform();
		return Files.readString(transformer.getOutputFile().toPath());
	}

	private static CLIProfileTransformer transformer(Path profile, OntModel schema, Map<String, String> prefixes,
			Path output) throws IOException {
		CLIProfileTransformer transformer = new CLIProfileTransformer(
				new CLIBuilderPreferences(profile.getParent().toFile()));
		transformer.setProfile(profile.toFile());
		transformer.addSchema(schema);
		transformer.setNamespacePrefixes(prefixes);
		transformer.setOutputDirectory(Files.createDirectories(output).toFile());
		return transformer;
	}

	/** Copies a project of {@link TestProjects}, so that its files can be changed. */
	static Path copyProject(Path source, Path folder) throws IOException {
		Path project = folder.resolve("project");
		try (Stream<Path> paths = Files.walk(source)) {
			for (Path path : (Iterable<Path>) paths::iterator)
				if (Files.isRegularFile(path)) {
					Path target = project.resolve(source.relativize(path).toString());
					Files.createDirectories(target.getParent());
					Files.copy(path, target);
				}
		}
		return project;
	}

	static void replace(Path file, Map<String, String> replacements) throws IOException {
		String content = Files.readString(file, StandardCharsets.UTF_8);
		for (Map.Entry<String, String> replacement : replacements.entrySet()) {
			assertTrue(content.contains(replacement.getKey()), replacement.getKey());
			content = content.replace(replacement.getKey(), replacement.getValue());
		}
		Files.writeString(file, content, StandardCharsets.UTF_8);
	}

	static CLISchemaParser parser(Path project) throws Exception {
		return new CLISchemaParser(new CLISettings(project.toFile()), project.toFile());
	}

	static File schemaFile(Path project) {
		return project.resolve("Schema/" + TestProjects.CGMES_SCHEMA + ".qea").toFile();
	}
}
