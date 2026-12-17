/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test.headless;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;

import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.kena.OntModel;
import junit.framework.TestCase;

/**
 * {@link Task#parse(java.io.InputStream, String, String)} reads each RDF schema
 * file in the syntax that {@link au.com.langdale.profiles.SchemaFiles} gives
 * for its extension, which cimtool-cli uses too, and reads CIMTool's other RDF
 * files as before (issue #394).
 * <p>
 * The statements are those of a mapping file created with the New Mappings
 * wizard and holding one Functional Property added in the Mapping Editor. The
 * RDF/XML is the file as CIMTool wrote it; the Turtle holds the same statements.
 */
public class SchemaSyntaxTests extends TestCase {

	private static final String BASE = "http://www.ucaiug.io/mapping";

	private static final String PROPERTY = "http://www.ucaiug.io/mapping#IdentifiedObject.BoundaryPoint";

	private static final String RDF_XML = "<?xml version=\"1.0\"?>\n" //
			+ "<rdf:RDF\n" //
			+ "    xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"\n" //
			+ "    xmlns:dc=\"http://purl.org/dc/elements/1.1/\"\n" //
			+ "    xmlns:owl=\"http://www.w3.org/2002/07/owl#\"\n" //
			+ "    xmlns:msg=\"http://langdale.com.au/2005/Message#\"\n" //
			+ "    xmlns:uml=\"http://langdale.com.au/2005/UML#\"\n" //
			+ "    xmlns:rdfs=\"http://www.w3.org/2000/01/rdf-schema#\"\n" //
			+ "    xmlns=\"http://www.ucaiug.io/mapping#\"\n" //
			+ "    xmlns:xsd=\"http://www.w3.org/2001/XMLSchema#\"\n" //
			+ "  xml:base=\"http://www.ucaiug.io/mapping\" > \n" //
			+ "  <rdf:Description rdf:about=\"\">\n" //
			+ "    <rdf:type rdf:resource=\"http://www.w3.org/2002/07/owl#Ontology\"/>\n" //
			+ "    <rdfs:label>European_Mappings</rdfs:label>\n" //
			+ "  </rdf:Description>\n" //
			+ "  <rdf:Description rdf:about=\"#IdentifiedObject.BoundaryPoint\">\n" //
			+ "    <rdf:type rdf:resource=\"http://www.w3.org/2002/07/owl#FunctionalProperty\"/>\n" //
			+ "    <rdf:type rdf:resource=\"http://www.w3.org/2002/07/owl#ObjectProperty\"/>\n" //
			+ "    <rdfs:domain rdf:resource=\"http://iec.ch/TC57/CIM100#IdentifiedObject\"/>\n" //
			+ "    <rdfs:range rdf:resource=\"http://iec.ch/TC57/CIM100-European#BoundaryPoint\"/>\n" //
			+ "  </rdf:Description>\n" //
			+ "</rdf:RDF>\n";

	private static final String TURTLE = "@prefix rdf:  <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .\n" //
			+ "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n" //
			+ "@prefix owl:  <http://www.w3.org/2002/07/owl#> .\n" //
			+ "\n" //
			+ "<http://www.ucaiug.io/mapping>\n" //
			+ "      a       owl:Ontology ;\n" //
			+ "      rdfs:label \"European_Mappings\" .\n" //
			+ "\n" //
			+ "<http://www.ucaiug.io/mapping#IdentifiedObject.BoundaryPoint>\n" //
			+ "      a       owl:FunctionalProperty , owl:ObjectProperty ;\n" //
			+ "      rdfs:domain <http://iec.ch/TC57/CIM100#IdentifiedObject> ;\n" //
			+ "      rdfs:range <http://iec.ch/TC57/CIM100-European#BoundaryPoint> .\n";

	private static OntModel parse(String text, String extension) {
		return Task.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), extension, BASE);
	}

	private static void assertMapping(OntModel model) {
		assertTrue("functional property read", model.getGraph().contains(Node.createURI(PROPERTY),
				RDF.type.asNode(), OWL.FunctionalProperty.asNode()));
		assertTrue("ontology header read",
				model.getGraph().contains(Node.createURI(BASE), RDF.type.asNode(), OWL.Ontology.asNode()));
	}

	public void testMappingFileInRdfXml() {
		assertMapping(parse(RDF_XML, "mapping-owl"));
	}

	public void testMappingFileInTurtle() {
		assertMapping(parse(TURTLE, "mapping-ttl"));
	}

	public void testOwlSchemaFile() {
		assertMapping(parse(RDF_XML, "owl"));
	}

	public void testN3SchemaFile() {
		assertMapping(parse(TURTLE, "n3"));
	}

	public void testSettingsFileIsStillReadAsTurtle() {
		String settings = "@prefix project: <http://cimtoole.langdale.com.au/2009/project/> .\n"
				+ "@prefix tool:    <http://cimtoole.langdale.com.au/2009/setting#> .\n" //
				+ "project: tool:merge_shadow_extensions \"true\" .\n";
		OntModel model = Task.parse(new ByteArrayInputStream(settings.getBytes(StandardCharsets.UTF_8)),
				Info.SETTINGS_EXTENSION, "http://cimtoole.langdale.com.au/2009/project/");
		assertTrue("setting read",
				model.getGraph().contains(Node.createURI("http://cimtoole.langdale.com.au/2009/project/"),
						Node.createURI("http://cimtoole.langdale.com.au/2009/setting#merge_shadow_extensions"),
						Node.ANY));
	}
}
