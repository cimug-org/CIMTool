/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.graph.Node;

import au.com.langdale.jena.MappingTree;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.SlashNamespaces;

/**
 * Tests that a namespace ending in "/#" is read as one ending in "/" where a
 * file uses it for terms, and that ordinary web links are left alone (issue
 * #377).
 */
public class SlashNamespacesTest {

	private static final String PREFIXES = "@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .\n"
			+ "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
			+ "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n" //
			+ "@prefix uml: <http://langdale.com.au/2005/UML#> .\n"
			+ "@prefix dcterms: <http://purl.org/dc/terms/> .\n" //
			+ "@prefix cim: <http://iec.ch/TC57/CIM100#> .\n" //
			+ "@prefix ext: <http://example.org/ext/#> .\n" //
			+ "@prefix web: <http://example.org/web/#> .\n";

	private static final String EXT = "http://example.org/ext/#";

	private static OntModel read(String statements) {
		OntModel model = ModelFactory.createMem();
		IO.read(model, new ByteArrayInputStream((PREFIXES + statements).getBytes(StandardCharsets.UTF_8)),
				"http://example.org/file#", Format.TURTLE.toFormat());
		return model;
	}

	private static void assertSame(String expected, OntModel actual) {
		assertTrue(read(expected).getGraph().isIsomorphicWith(actual.getGraph()),
				() -> "expected " + expected + " but was " + actual.getGraph());
	}

	private static void assertCorrected(String statements) {
		OntModel model = read(statements);
		assertEquals(Set.of(EXT), SlashNamespaces.correctTerms(model), statements);
		assertSame(statements.replaceAll("ext:(\\w[\\w.]*)", "<http://example.org/ext/$1>").replace("ext/#", "ext/"),
				model);
	}

	private static void assertUnchanged(String statements) {
		OntModel model = read(statements);
		assertEquals(Set.of(), SlashNamespaces.correctTerms(model), statements);
		assertSame(statements, model);
	}

	// ---------------------------------------------------------------------
	// Terms
	// ---------------------------------------------------------------------

	@ParameterizedTest
	@ValueSource(strings = { //
			"ext:A a owl:Class .", //
			"ext:A a rdf:Property .", //
			"ext:A a owl:Ontology .", //
			"ext:A a uml:Package .", //
			"cim:A ext:p cim:B .", // used as a property
			"cim:A rdfs:subClassOf ext:B .", //
			"ext:A rdfs:subClassOf cim:B .", //
			"cim:A.b rdfs:domain ext:B .", //
			"cim:A.b rdfs:range ext:B .", //
			"cim:A.b owl:inverseOf ext:B.a .", //
			"cim:A a ext:B .", //
			"cim:A uml:hasStereotype ext:s .", //
			"ext:A rdfs:isDefinedBy cim:Package_A .", //
			"cim:A rdfs:subClassOf [ a owl:Restriction ; owl:onProperty ext:A.b ; owl:allValuesFrom cim:B ] .", //
			"cim:A owl:unionOf ( cim:B ext:C ) .", //
			"cim:A owl:oneOf ( ext:A.b cim:A.c ) .", //
			"cim:Kind a owl:Class . ext:Kind.b a cim:Kind .", // a literal of an enumeration in the file
			"cim:A uml:cimdatatypeMapping \"http://example.org/ext/#Float\" .", //
			"<http://example.org/ext/#> a owl:Ontology ." })
	public void namespaceOfATermIsCorrected(String statements) {
		assertCorrected(statements);
	}

	@Test
	public void namespaceIsCorrectedThroughoutTheFile() {
		assertCorrected("ext:A a owl:Class ; rdfs:label \"A\" . cim:B rdfs:seeAlso ext:C .");
	}

	@Test
	public void eachNamespaceIsReportedOnce() {
		OntModel model = read("ext:A a owl:Class . ext:B a owl:Class . web:C a owl:Class . cim:D a owl:Class .");
		assertEquals(Set.of(EXT, "http://example.org/web/#"), SlashNamespaces.correctTerms(model));
		assertEquals(Set.of(), SlashNamespaces.correctTerms(model), "nothing is left to correct");
	}

	// ---------------------------------------------------------------------
	// Web links and other addresses
	// ---------------------------------------------------------------------

	/** The first statement is as DCMI publishes it in dcterms.ttl, the second as W3C does in dcat3.ttl. */
	@ParameterizedTest
	@ValueSource(strings = {
			"dcterms:Agent a owl:Class ; dcterms:hasVersion <http://dublincore.org/usage/terms/history/#Agent-001> .",
			"<http://www.w3.org/ns/dcat> a owl:Ontology ; dcterms:creator [ rdfs:seeAlso <https://jakub.kl\u00EDmek.com/#me> ] .",
			"web:page a dcterms:BibliographicResource .", // a typed web page
			"<http://host.org/#/onto> a owl:Ontology .", // the "#" does not end the namespace
			"cim:A a owl:Class ; rdfs:comment \"See http://example.org/web/#page\" ." })
	public void otherAddressesAreUnchanged(String statements) {
		assertUnchanged(statements);
	}

	@Test
	public void onlyThePrefixesOfCorrectedNamespacesChange() {
		OntModel model = read("ext:A a owl:Class ; rdfs:seeAlso web:page .");
		SlashNamespaces.correctTerms(model);
		assertEquals("http://example.org/ext/", model.getGraph().getPrefixMapping().getNsPrefixURI("ext"));
		assertEquals("http://example.org/web/#", model.getGraph().getPrefixMapping().getNsPrefixURI("web"));
		assertEquals("http://iec.ch/TC57/CIM100#", model.getGraph().getPrefixMapping().getNsPrefixURI("cim"));
	}

	// ---------------------------------------------------------------------
	// Mappings, as the Mapping Editor writes them
	// ---------------------------------------------------------------------

	@ParameterizedTest
	@ValueSource(strings = { "Superclass", "Equivalent", "Functional", "Datatype" })
	public void mappingToATermIsCorrected(String kind) {
		String subject = "http://example.org/ext/#Jumper", related = "http://iec.ch/TC57/CIM100#Jumper";
		OntModel model = mapping(kind, subject, related);
		assertEquals(Set.of(EXT), SlashNamespaces.correctTerms(model));
		assertTrue(
				mapping(kind, "http://example.org/ext/Jumper", related).getGraph().isIsomorphicWith(model.getGraph()));
	}

	private static OntModel mapping(String kind, String subject, String related) {
		MappingTree tree = new MappingTree();
		OntModel model = ModelFactory.createMem();
		tree.setOntModel(model);
		MappingTree.MappingNode node;
		switch (kind) {
		case "Superclass":
			node = tree.new SuperClassNode(model.createResource(subject), model.createResource(related));
			break;
		case "Equivalent":
			node = tree.new EquivNode(model.createResource(subject), model.createResource(related));
			break;
		case "Functional":
			node = tree.new FunctionalNode("Jumper.Jumper", model.createResource(subject),
					model.createResource(related));
			break;
		default:
			node = tree.new DatatypeNode("Jumper.kind", model.createResource(subject), model.createResource(related));
		}
		node.create();
		assertFalse(model.getGraph().isEmpty(), kind);
		assertTrue(model.getGraph().contains(Node.ANY, Node.ANY, Node.createURI(subject))
				|| model.getGraph().contains(Node.createURI(subject), Node.ANY, Node.ANY), kind);
		return model;
	}
}
