/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.graph.Triple;

import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.SlashNamespaces;
import au.com.langdale.xmi.UML;

/**
 * Tests that a profile's references to schema terms whose namespace used to end
 * in "/#" are read as the terms the schema now has, and that everything else in
 * the profile is left alone (issue #377).
 */
public class SlashProfileTest {

	/** In these models, ext: is the old form of the namespace that new: is. */
	private static final String PREFIXES = "@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .\n"
			+ "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
			+ "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n" //
			+ "@prefix uml: <http://langdale.com.au/2005/UML#> .\n" //
			+ "@prefix cim: <http://iec.ch/TC57/CIM100#> .\n" //
			+ "@prefix ext: <http://example.org/ext/#> .\n" //
			+ "@prefix new: <http://example.org/ext/> .\n" //
			+ "@prefix web: <http://example.org/web/#> .\n" //
			+ "@prefix p: <http://example.com/Profile#> .\n";

	private static final String SCHEMA = "<http://iec.ch/TC57/CIM100> a owl:Ontology .\n"
			+ "new:Meter a owl:Class ; rdfs:subClassOf cim:Asset .\n"
			+ "new:Meter.size a owl:DatatypeProperty ; rdfs:domain new:Meter .\n"
			+ "new:Meter.Parts a owl:ObjectProperty ; rdfs:domain new:Meter ; rdfs:range new:Undefined .\n"
			+ "new:MeterKind a owl:Class . new:MeterKind.smart a new:MeterKind .\n";

	private static final String HEADER = "<http://example.com/Profile> a owl:Ontology ; owl:imports <http://iec.ch/TC57/CIM100> .\n";

	private static OntModel read(String statements) {
		OntModel model = ModelFactory.createMem();
		IO.read(model, new ByteArrayInputStream((PREFIXES + statements).getBytes(StandardCharsets.UTF_8)),
				"http://example.org/file#", Format.TURTLE.toFormat());
		// IO.read does not set the model's own prefixes; CIMTool adds them from the project
		model.setNsPrefix("cim", "http://iec.ch/TC57/CIM100#");
		return model;
	}

	/** Checks the correction, and that the given model is not changed by it. */
	private static void assertCorrected(String expected, String profile, String schema) {
		OntModel model = read(profile);
		OntModel corrected = SlashNamespaces.correctProfile(model, read(schema));
		assertNotSame(model, corrected);
		assertTrue(read(expected).getGraph().isIsomorphicWith(corrected.getGraph()),
				() -> "expected " + expected + " but was " + corrected.getGraph());
		assertTrue(read(profile).getGraph().isIsomorphicWith(model.getGraph()), "the given model is unchanged");
	}

	private static void assertUnchanged(String profile, String schema) {
		OntModel model = read(profile);
		// prefixes are tested on their own
		for (String prefix : new String[] { "ext", "web" })
			model.getGraph().getPrefixMapping().removeNsPrefix(prefix);
		assertSame(model, SlashNamespaces.correctProfile(model, read(schema)), profile);
	}

	// ---------------------------------------------------------------------
	// Terms
	// ---------------------------------------------------------------------

	@ParameterizedTest
	@ValueSource(strings = { //
			"p:Meter a owl:Class ; rdfs:subClassOf ext:Meter .",
			"p:Meter rdfs:subClassOf [ a owl:Restriction ; owl:onProperty ext:Meter.size ; owl:minCardinality 1 ] .",
			"p:Meter rdfs:subClassOf [ a owl:Restriction ; owl:onProperty ext:Meter.Parts ; owl:allValuesFrom p:Part ] .",
			"p:MeterKind rdfs:subClassOf ext:MeterKind ; owl:equivalentClass [ a owl:Class ; owl:oneOf ( ext:MeterKind.smart ) ] .",
			"ext:MeterKind.smart a p:MeterKind .", // the subject
			"p:Part rdfs:subClassOf ext:Undefined .", // the schema refers to this class but does not declare it
			"p:Meter ext:Meter.size \"1\" ." })
	public void referenceToATermIsCorrected(String statements) {
		assertCorrected(HEADER + statements.replaceAll("ext:", "new:"), HEADER + statements, SCHEMA);
	}

	@ParameterizedTest
	@ValueSource(strings = { //
			"p:Meter rdfs:subClassOf ext:Missing .", // the schema has it in neither form
			"p:Meter rdfs:seeAlso web:page .", // a web link
			"p:Meter rdfs:comment \"See http://example.org/ext/#Meter\" .", //
			"p:Meter rdfs:subClassOf new:Meter ." })
	public void otherAddressesAreUnchanged(String statements) {
		assertUnchanged(HEADER + statements, SCHEMA);
	}

	/** So it is with a vocabulary, whose addresses stay as they are published. */
	@ParameterizedTest
	@ValueSource(strings = { "ext:Published", "ext:Meter" })
	public void namespaceTheSchemaUsesInTheOldFormIsUnchanged(String term) {
		assertUnchanged(HEADER + "p:Meter rdfs:subClassOf " + term + " .", SCHEMA + "ext:Published a owl:Class .");
	}

	/** Its terms follow its header, which gives the old namespace until the header rule changes. */
	@Test
	public void namespaceOfTheProfileIsUnchanged() {
		assertUnchanged("<http://example.org/ext/> a owl:Ontology . ext:Meter a owl:Class .", SCHEMA);
	}

	@Test
	public void projectWithoutASchema() {
		OntModel model = read(HEADER + "p:Meter rdfs:subClassOf ext:Meter .");
		assertSame(model, SlashNamespaces.correctProfile(model, null));
		assertNull(SlashNamespaces.correctProfile(null, read(SCHEMA)));
	}

	/** The builders take the stereotypes of a property in the order Jena lists them. */
	@Test
	public void statementsKeepTheirOrder() {
		OntModel model = read(HEADER + "p:Meter rdfs:subClassOf ext:Meter ; uml:hasStereotype uml:one, uml:two, uml:three .");
		List<Node> before = stereotypes(model);
		assertEquals(3, before.size());
		assertEquals(before, stereotypes(SlashNamespaces.correctProfile(model, read(SCHEMA))));
	}

	private static List<Node> stereotypes(OntModel model) {
		List<Node> found = new ArrayList<>();
		for (Iterator<Triple> it = model.getGraph().find(Node.createURI("http://example.com/Profile#Meter"),
				UML.hasStereotype.asNode(), Node.ANY); it.hasNext();)
			found.add(it.next().getObject());
		return found;
	}

	// ---------------------------------------------------------------------
	// The import of the schema
	// ---------------------------------------------------------------------

	private static String importing(String header) {
		return "<http://example.com/Profile> a owl:Ontology ; owl:imports <" + header + "> .";
	}

	private static String header(String uri) {
		return "<" + uri + "> a owl:Ontology .";
	}

	@ParameterizedTest
	@CsvSource({ "http://example.org/s, http://example.org/s/", //
			"http://example.org/s, http://example.org/s//" })
	public void importOfTheOldHeaderIsCorrected(String imported, String schemaHeader) {
		assertCorrected(importing(schemaHeader), importing(imported), header(schemaHeader));
	}

	@ParameterizedTest
	@CsvSource({ "http://example.org/ss, http://example.org/s/", //
			"http://example.org, http://example.org/s/", //
			"http://example.org/s/, http://example.org/s/", //
			"http://example.org/s, http://example.org/s" })
	public void otherImportsAreUnchanged(String imported, String schemaHeader) {
		assertUnchanged(importing(imported), header(schemaHeader));
	}

	/** Another schema file has the header that the profile imports. The base schema imports it. */
	@Test
	public void importOfAnotherSchemaFileIsUnchanged() {
		assertUnchanged(importing("http://example.org/s"), header("http://example.org/s/")
				+ "<http://example.org/s/> owl:imports <http://example.org/s> . " + header("http://example.org/s"));
	}

	// ---------------------------------------------------------------------
	// Prefixes
	// ---------------------------------------------------------------------

	private static Map<String, String> filePrefixes(OntModel model) {
		return model.getGraph().getPrefixMapping().getNsPrefixMap();
	}

	/** cimtool-cli keeps the prefixes a profile declares, whether it uses them or not. */
	@Test
	public void prefixesTheFileDeclaresAreCorrected() {
		OntModel model = read(HEADER + "p:Meter a owl:Class .");
		OntModel corrected = SlashNamespaces.correctProfile(model, read(SCHEMA));
		assertEquals("http://example.org/ext/", filePrefixes(corrected).get("ext"));
		assertEquals("http://example.org/web/", filePrefixes(corrected).get("web"));
		assertEquals("http://iec.ch/TC57/CIM100#", filePrefixes(corrected).get("cim"));
		assertEquals(filePrefixes(model).keySet(), filePrefixes(corrected).keySet());
		assertEquals("http://example.org/ext/#", filePrefixes(model).get("ext"), "the given model is unchanged");
		assertEquals(model.getNsPrefixMap().getNsPrefixMap(), corrected.getNsPrefixMap().getNsPrefixMap(),
				"the model's own prefixes");
	}

	@Test
	public void prefixesOfTheProfileAndOfAPublishedNamespaceAreUnchanged() {
		OntModel corrected = SlashNamespaces.correctProfile(
				read("<http://example.org/ext/> a owl:Ontology . ext:Meter rdfs:subClassOf cim:Asset ."),
				read(SCHEMA + "web:Published a owl:Class ."));
		assertEquals("http://example.org/ext/#", filePrefixes(corrected).get("ext"));
		assertEquals("http://example.org/web/#", filePrefixes(corrected).get("web"));
	}
}
