/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.graph.Triple;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;

/**
 * cimtool-cli reads a namespace ending in "/#" as one ending in "/" wherever a
 * project gives one for its schema: in the {@code .namespaces} and
 * {@code .namespace-prefixes} files, in an OWL schema file, and in the settings
 * and preferences that CIMTool stores (issue #377).
 */
@NoNetwork
class SlashNamespaceSchemaTest {

	private static final String DCTERMS = "http://purl.org/dc/terms/";

	private static boolean uses(OntModel model, String namespace) {
		for (Iterator<Triple> it = model.getGraph().find(Node.ANY, Node.ANY, Node.ANY); it.hasNext();) {
			Node subject = it.next().getSubject();
			if (subject.isURI() && subject.getURI().startsWith(namespace))
				return true;
		}
		return false;
	}

	/** The sample project's companion files give the namespace of 'dcterms' as http://purl.org/dc/terms/#. */
	@Test
	void sampleSchemaHasItsDublinCoreTermsInTheSlashNamespace() throws Exception {
		Path schemaFolder = TestProjects.sampleProject().resolve("Schema");
		assertTrue(Files.readString(schemaFolder.resolve(TestProjects.CGMES_SCHEMA + ".namespaces"))
				.contains("purl.org/dc/terms/#"), "the file has the old form");

		assertTrue(uses(TestProjects.sampleSchema(), DCTERMS), "terms in the slash namespace");
		assertFalse(uses(TestProjects.sampleSchema(), DCTERMS + "#"), "terms in the old namespace");
		Map<String, String> prefixes = TestProjects.sampleNamespacePrefixes();
		assertEquals(DCTERMS, prefixes.get("dct"));
		assertFalse(prefixes.values().stream().anyMatch(namespace -> namespace.endsWith("/#")), "prefixes");
	}

	private static final String OWL_SCHEMA = "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"\n"
			+ "    xmlns:owl=\"http://www.w3.org/2002/07/owl#\">\n"
			+ "  <owl:Class rdf:about=\"http://example.org/s/#Widget\"/>\n</rdf:RDF>\n";

	private static OntModel parse(Path project, String location) throws Exception {
		Path schema = project.resolve(location);
		Files.createDirectories(schema.getParent());
		Files.writeString(schema, OWL_SCHEMA, StandardCharsets.UTF_8);
		return new CLISchemaParser(new CLISettings(project.toFile()), project.toFile()).parse(schema.toFile());
	}

	@Test
	void owlSchemaFileIsCorrected(@TempDir Path project) throws Exception {
		OntModel model = parse(project, "Schema/Widgets.owl");
		assertTrue(model.createResource("http://example.org/s/Widget").isClass());
		assertFalse(uses(model, "http://example.org/s/#"));
	}

	/** Only the files directly in the Schema folder are the project's schema. */
	@Test
	void fileBelowTheSchemaFolderIsNot(@TempDir Path project) throws Exception {
		OntModel model = parse(project, "Schema/Other/Widgets.owl");
		assertTrue(model.createResource("http://example.org/s/#Widget").isClass());
	}

	// ---------------------------------------------------------------------
	// Stored namespaces
	// ---------------------------------------------------------------------

	private static void settings(Path project, String namespace) throws IOException {
		Files.writeString(project.resolve(CLISettings.SETTINGS_FILENAME),
				"@prefix tool: <http://cimtoole.langdale.com.au/2009/setting#> .\n"
						+ "<http://cimtoole.langdale.com.au/2009/project/Schema/Flat.xmi>\n"
						+ "        tool:schema_namespace \"" + namespace + "\" .\n");
	}

	@Test
	void storedSchemaNamespace(@TempDir Path project) throws Exception {
		Path schema = project.resolve("Schema/Flat.xmi");
		settings(project, "http://example.org/s/#");
		assertEquals("http://example.org/s/", new CLISettings(project.toFile()).getSchemaNamespace(schema.toFile()));
		settings(project, "http://example.org/s#");
		assertEquals("http://example.org/s#", new CLISettings(project.toFile()).getSchemaNamespace(schema.toFile()));
	}

	/** A schema file with no namespace of its own takes the workspace preference. */
	@Test
	void schemaNamespacePreference(@TempDir Path project) throws Exception {
		Path schema = Files.createDirectories(project.resolve("Schema")).resolve("Flat.xmi");
		try (var in = getClass().getResourceAsStream("/namespace-rules/FlatExtensionExport.xmi")) {
			Files.copy(in, schema);
		}
		Files.writeString(project.resolve(".cimtool-global-preferences"),
				"@prefix prefs: <http://cimtoole.langdale.com.au/2009/builder-prefs#> .\n"
						+ "<http://cimtoole.langdale.com.au/2009/global-prefs#>\n"
						+ "      prefs:schema_namespace \"http://example.org/s/#\" .\n");

		OntModel model = new CLISchemaParser(new CLISettings(project.toFile()), project.toFile())
				.parse(schema.toFile());

		assertTrue(uses(model, "http://example.org/s/IdentifiedObject"), "type placeholder in the schema namespace");
		assertFalse(uses(model, "http://example.org/s/#"));
		assertTrue(model.createResource("http://example.org/s/").hasProperty(RDF.type, OWL.Ontology), "schema header");
	}
}
