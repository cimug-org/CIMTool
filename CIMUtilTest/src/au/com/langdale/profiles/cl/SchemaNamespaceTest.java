/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.vocabulary.OWL2;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.profiles.ProfileModel;
import au.com.langdale.profiles.ProfileSerializer;

/**
 * The builders are given the namespace of the schema, for a schema whose
 * namespace ends in "#" and for one whose namespace ends in "/", and the profile
 * XML recognises the classes of both (issue #377).
 */
@NoNetwork
class SchemaNamespaceTest {

	private static final String SLASH = "http://iec.ch/TC57/CIM100/";

	/** Given to a stylesheet as a parameter, and on the root element of the profile XML. */
	@ParameterizedTest(name = "header {0}")
	@CsvSource({ "http://example.com/CIM, http://example.com/CIM#", "http://example.com/CIM/, http://example.com/CIM/" })
	void givenToAStylesheet(String header, String namespace, @TempDir Path folder) throws Exception {
		CLIProfileTransformer transformer = TestProjects.minimal(folder.resolve("project"));
		OntModel schema = ModelFactory.createMem();
		schema.createIndividual(header, OWL2.Ontology);
		transformer.addSchema(schema);
		assertEquals(namespace + " " + namespace, report(transformer, folder));
	}

	/** The minimal project's schema has no header, so there is no name to put before the "#". */
	@Test
	void givenToAStylesheetWithoutAHeader(@TempDir Path folder) throws Exception {
		assertEquals("# #", report(TestProjects.minimal(folder.resolve("project")), folder));
	}

	/** A caller that has no ontology URI to give leaves the namespace as it is. */
	@Test
	void withoutAnOntologyURI() {
		ProfileSerializer serializer = new ProfileSerializer(new ProfileModel());
		assertEquals("#", serializer.getSchemaNamespace());
		serializer.setOntologyURI("http://example.com/CIM/");
		serializer.setOntologyURI(null);
		assertEquals("http://example.com/CIM/", serializer.getSchemaNamespace());
	}

	/**
	 * A project whose shadow classes were left unmerged gives the same profile XML
	 * with a slash namespace as with a hash namespace. The lines are compared in
	 * sorted order, because the XML is ordered by address and "/" does not sort
	 * where "#" does.
	 */
	@Test
	void unmergedShadowClasses(@TempDir Path folder) throws Exception {
		Path project = SlashProfileCLITest.copyProject(TestProjects.sampleUnmergedProject(), folder);
		SlashProfileCLITest.replace(project.resolve(CLISettings.SETTINGS_FILENAME),
				Map.of("\"" + TestProjects.CIM100 + "\"", "\"" + SLASH + "\""));
		String name = "Profiles/" + TestProjects.SAMPLE_PROFILE + ".owl";
		SlashProfileCLITest.replace(project.resolve(name), Map.of(TestProjects.CIM100, SLASH));
		CLISchemaParser parser = SlashProfileCLITest.parser(project);

		String slash = SlashProfileCLITest.build("xml", project.resolve(name),
				parser.parse(SlashProfileCLITest.schemaFile(project)), parser.getNamespacePrefixes(),
				folder.resolve("slash"));
		String hash = SlashProfileCLITest.build("xml", TestProjects.sampleUnmergedProject().resolve(name),
				TestProjects.sampleUnmergedSchema(), TestProjects.sampleNamespacePrefixes(), folder.resolve("hash"));

		assertTrue(hash.contains("classShadowedByThisType="), "the profile has a shadow class");
		assertFalse(hash.contains(SLASH), "nothing in the hash form is mistaken for the slash form");
		assertEquals(sorted(hash.replace("ontologyURI=\"http://iec.ch/TC57/CIM100\"", "ontologyURI=\"" + SLASH + "\"")
				.replace(TestProjects.CIM100, SLASH)), sorted(slash));
	}

	/**
	 * A class in another namespace that a schema class of the same name specialises
	 * is a shadow class, with no stereotype to say so.
	 */
	@ParameterizedTest(name = "schema namespace {0}")
	@ValueSource(strings = { "http://example.com/CIM#", "http://example.com/CIM/" })
	void shadowClassKnownByItsName(String namespace, @TempDir Path folder) throws Exception {
		String header = namespace.replace("#", "");
		OntModel schema = ModelFactory.createMem();
		IO.read(schema, new ByteArrayInputStream(rdf(ontology(header) //
				+ owlClass("http://example.com/ext#Root", "Root") //
				+ owlClass("http://example.com/ext#Widget", "Widget", "http://example.com/ext#Root") //
				+ owlClass(namespace + "Widget", "Widget", "http://example.com/ext#Widget"))
						.getBytes(StandardCharsets.UTF_8)),
				namespace, Format.RDF_XML.toFormat());
		Path profile = folder.resolve("Profile.owl");
		Files.writeString(profile, rdf(ontology("http://example.com/Profile") //
				+ owlClass("http://example.com/Profile#ExtWidget", "ExtWidget", "http://example.com/ext#Widget") //
				+ owlClass("http://example.com/Profile#Widget", "Widget", namespace + "Widget",
						"http://example.com/Profile#ExtWidget")));

		String xml = SlashProfileCLITest.build("xml", profile, schema, Map.of(), folder.resolve("out"));

		assertTrue(xml.contains("baseClassIsShadowExtension=\"true\""), xml);
		assertTrue(xml.contains("classShadowedByThisType=\"" + namespace + "Widget\""), xml);
	}

	// ---------------------------------------------------------------------

	private static String report(CLIProfileTransformer transformer, Path folder) throws Exception {
		Path stylesheet = folder.resolve("schema-namespace.xsl");
		TestProjects.copyResource("/custom-xslt/schema-namespace.xsl", stylesheet);
		transformer.setXslt(stylesheet.toFile(), "txt");
		transformer.setOutputDirectory(folder.resolve("output").toFile());
		transformer.transform();
		return Files.readString(transformer.getOutputFile().toPath()).strip();
	}

	private static List<String> sorted(String xml) {
		return xml.lines().sorted().collect(Collectors.toList());
	}

	private static String rdf(String content) {
		return "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"\n"
				+ "    xmlns:rdfs=\"http://www.w3.org/2000/01/rdf-schema#\"\n"
				+ "    xmlns:owl=\"http://www.w3.org/2002/07/owl#\">\n" + content + "</rdf:RDF>\n";
	}

	private static String ontology(String uri) {
		return "  <owl:Ontology rdf:about=\"" + uri + "\"/>\n";
	}

	private static String owlClass(String uri, String label, String... parents) {
		StringBuilder content = new StringBuilder("  <owl:Class rdf:about=\"" + uri + "\">\n    <rdfs:label>" + label
				+ "</rdfs:label>\n");
		for (String parent : parents)
			content.append("    <rdfs:subClassOf rdf:resource=\"").append(parent).append("\"/>\n");
		return content.append("  </owl:Class>\n").toString();
	}
}
