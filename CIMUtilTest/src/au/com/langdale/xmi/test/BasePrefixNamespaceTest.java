/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.hp.hpl.jena.graph.FrontsNode;
import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.profiles.cl.CLISchemaParser;
import au.com.langdale.profiles.cl.CLISettings;
import au.com.langdale.xmi.ExtensionsTranslator;
import au.com.langdale.xmi.LegacyTranslator;
import au.com.langdale.xmi.ResourceNamespaceResolver;
import au.com.langdale.xmi.StereotypedNamespaces;
import au.com.langdale.xmi.Translator;
import au.com.langdale.xmi.UML;
import au.com.langdale.xmi.XMI;

/**
 * Tests that a slash namespace declared with {@code uml:uriHasPrefix}, or given
 * by an ontology header, is used as it is when a schema is translated, and that
 * an address with neither ending still gets a "#" (issues #377 and #380).
 */
public class BasePrefixNamespaceTest {

	private static final String CIM = "http://iec.ch/TC57/CIM100#";

	private OntModel raw;

	private OntResource element(String label, FrontsNode type) {
		OntResource r = raw.createIndividual(XMI.NS + "EAID_" + label, type);
		r.addLabel(label, null);
		r.addIsDefinedBy(raw.createResource(UML.global_package.asNode()));
		return r;
	}

	private static boolean defines(OntModel model, String uri) {
		return model.getGraph().contains(Node.createURI(uri), Node.ANY, Node.ANY);
	}

	// ---------------------------------------------------------------------
	// An XMI schema: a baseprefix tag and an annotation file that declares it
	// ---------------------------------------------------------------------

	@ParameterizedTest
	@CsvSource({ "http://purl.org/dc/terms/, http://purl.org/dc/terms/", //
			"http://example.org/ns#, http://example.org/ns#", //
			"http://example.org/ns, http://example.org/ns#" })
	public void prefixInAnXMISchema(String declared, String namespace, @TempDir Path project) throws Exception {
		Path schema = Files.createDirectories(project.resolve("Schema")).resolve("Flat.xmi");
		Files.writeString(schema, withBasePrefix(), StandardCharsets.UTF_8);
		Files.writeString(schema.resolveSibling("Flat.annotation"),
				"@prefix uml: <" + UML.NS + "> .\n<" + declared + "> uml:uriHasPrefix \"dct\" .\n");

		OntModel model = new CLISchemaParser(new CLISettings(project.toFile()), project.toFile())
				.parse(schema.toFile());

		assertTrue(defines(model, namespace + "Gadget"), namespace + "Gadget");
	}

	/** The flat export, with a baseprefix tag of 'dct' on its class Gadget. */
	private String withBasePrefix() throws IOException {
		String text;
		try (InputStream in = getClass().getResourceAsStream("/namespace-rules/FlatExtensionExport.xmi")) {
			text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		String definition = "<UML:TagDefinition xmi.id=\"EAID_TD_BASEURI\"";
		assertTrue(text.contains(definition));
		text = text.replace(definition,
				"<UML:TagDefinition xmi.id=\"EAID_TD_BASEPREFIX\" name=\"baseprefix\" isSpecification=\"false\" tagType=\"String\"/>"
						+ definition);
		String gadget = text.replaceFirst("(?s).*(<UML:Class name=\"Gadget\"[^>]*/>).*", "$1");
		assertTrue(gadget.length() < 400, "class Gadget");
		return text.replace(gadget, gadget.replace("/>", ">") + "<UML:ModelElement.taggedValue>"
				+ "<UML:TaggedValue xmi.id=\"EAID_TV_PREFIX\" isSpecification=\"false\">"
				+ "<UML:TaggedValue.dataValue>dct</UML:TaggedValue.dataValue><UML:TaggedValue.type>"
				+ "<UML:TagDefinition xmi.idref=\"EAID_TD_BASEPREFIX\"/></UML:TaggedValue.type></UML:TaggedValue>"
				+ "</UML:ModelElement.taggedValue></UML:Class>");
	}

	// ---------------------------------------------------------------------
	// The translation of EA project files. No such file can declare a prefix, so
	// the model is built here.
	// ---------------------------------------------------------------------

	@ParameterizedTest
	@CsvSource({ "http://purl.org/dc/terms/, http://purl.org/dc/terms/", //
			"http://example.org/ns#, http://example.org/ns#", //
			"http://example.org/ns, http://example.org/ns#" })
	public void prefixInTheTranslationOfAnEAProject(String declared, String namespace) {
		raw = ModelFactory.createMem();
		OntResource jumper = element("Jumper", OWL.Class);
		jumper.addProperty(UML.baseprefix, "dct");
		raw.createResource(declared).addProperty(UML.uriHasPrefix, "dct");

		assertEquals(namespace, new ResourceNamespaceResolver(raw, new StereotypedNamespaces(), CIM, false)
				.findBaseURI(jumper));
		Translator translator = new Translator(raw, new StereotypedNamespaces(), CIM, false);
		translator.run();
		assertTrue(defines(translator.getModel(), namespace + "Jumper"), namespace + "Jumper");
	}

	// ---------------------------------------------------------------------
	// The default namespace of a model that already has an ontology header
	// ---------------------------------------------------------------------

	@ParameterizedTest
	@CsvSource({ "http://example.org/x/, http://example.org/x/", "http://example.org/x, http://example.org/x#" })
	public void headerGivesTheDefaultNamespace(String header, String namespace) {
		raw = ModelFactory.createMem();
		raw.createIndividual(header, OWL.Ontology);
		OntResource jumper = element("Jumper", OWL.Class);

		assertEquals(namespace, new ResourceNamespaceResolver(raw, new StereotypedNamespaces(), CIM, false)
				.findBaseURI(jumper));
		Translator translator = new Translator(raw, new StereotypedNamespaces(), CIM, false);
		translator.run();
		assertTrue(defines(translator.getModel(), namespace + "Jumper"), "Translator");

		raw = ModelFactory.createMem();
		raw.createIndividual(header, OWL.Ontology);
		raw.createIndividual(XMI.NS + "EAID_1", OWL.Class).addLabel("Jumper", null);
		LegacyTranslator legacy = new LegacyTranslator(raw, CIM, false);
		legacy.run();
		assertTrue(defines(legacy.getModel(), namespace + "Jumper"), "LegacyTranslator");
	}

	/** An association end in the default namespace takes the namespace of the other end. */
	@Test
	public void headerGivesTheDefaultNamespaceOfMergedExtensions() {
		OntModel model = ModelFactory.createMem();
		model.createIndividual("http://example.org/x/", OWL.Ontology);
		OntResource line = model.createIndividual("http://example.org/x/Line", OWL.Class);
		line.addLabel("Line", null);
		OntResource end = model.createIndividual("http://example.org/x/Line.Depot", OWL.ObjectProperty);
		end.addLabel("Depot", null);
		end.addProperty(RDFS.domain, line);
		OntResource other = model.createIndividual("http://example.org/ext/Depot.Line", OWL.ObjectProperty);
		other.addInverseOf(end);

		ExtensionsTranslator translator = new ExtensionsTranslator(model, CIM);
		translator.run();

		assertTrue(defines(translator.getModel(), "http://example.org/ext/Line.Depot"));
	}
}
