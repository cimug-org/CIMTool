/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.graph.FrontsNode;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;
import com.hp.hpl.jena.vocabulary.RDFS;
import com.hp.hpl.jena.vocabulary.XSD;

import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.xmi.CIMInterpreterFactory;
import au.com.langdale.xmi.UML;
import au.com.langdale.xmi.XMI;

/**
 * Tests that shadow classes are merged on schema import when their namespace,
 * or the schema's, is a slash namespace, as they are in hash namespaces (issue
 * #377). Each model is shaped like the output of the EA parsers, with the
 * extension namespace given by a baseuri tagged value on the extension package.
 */
public class SlashShadowClassTest {

	private static final String CIM = "http://iec.ch/TC57/CIM100#";

	private OntModel raw;
	private int ids;

	// ---------------------------------------------------------------------
	// The raw model
	// ---------------------------------------------------------------------

	private OntResource element(String label, FrontsNode type, OntResource parent) {
		String id = "EAID_" + (++ids);
		OntResource r = raw.createIndividual(XMI.NS + id, type);
		r.addLabel(label, null);
		r.addProperty(UML.id, id);
		r.addProperty(RDFS.isDefinedBy, parent);
		return r;
	}

	private OntResource attribute(String label, OntResource owner) {
		OntResource r = element(label, RDF.Property, owner.getIsDefinedBy());
		r.addProperty(UML.hasStereotype, UML.attribute);
		r.addProperty(UML.schemaMin, 0);
		r.addProperty(UML.schemaMax, 1);
		r.addDomain(owner);
		r.addRange(XSD.xstring);
		return r;
	}

	private OntResource shadow(String label, OntResource pkg, OntResource shadowed) {
		OntResource r = element(label, OWL.Class, pkg);
		r.addProperty(UML.hasStereotype, UML.shadowextension);
		shadowed.addSuperClass(r);
		return r;
	}

	/**
	 * A Core package with IdentifiedObject, Line, Terminal and the enumeration
	 * Kind, and an extension package that shadows the first two and the
	 * enumeration.
	 */
	private void buildModel(String extension) {
		raw = ModelFactory.createMem();
		ids = 0;
		UML.loadOntology(raw);
		OntResource core = element("Core", UML.Package, raw.createResource(UML.global_package.asNode()));
		OntResource ext = element("Ext", UML.Package, raw.createResource(UML.global_package.asNode()));
		ext.addProperty(UML.baseuri, extension);

		// An implied shadow class: the same name in another namespace
		OntResource identified = element("IdentifiedObject", OWL.Class, core);
		OntResource implied = element("IdentifiedObject", OWL.Class, ext);
		identified.addSuperClass(implied);
		attribute("uuid", implied);

		// A «ShadowExtension» class, with an attribute and an association
		OntResource line = element("Line", OWL.Class, core);
		OntResource terminal = element("Terminal", OWL.Class, core);
		OntResource extLine = shadow("ExtLine", ext, line);
		attribute("colour", extLine);
		OntResource there = element("ExtraTerminals", OWL.ObjectProperty, ext);
		OntResource back = element("ExtraLine", OWL.ObjectProperty, ext);
		there.addDomain(extLine);
		there.addRange(terminal);
		back.addDomain(terminal);
		back.addRange(extLine);
		there.addInverseOf(back);
		back.addInverseOf(there);

		// A «ShadowExtension» enumeration with a literal
		OntResource kind = element("Kind", OWL.Class, core);
		kind.addProperty(UML.hasStereotype, UML.enumeration);
		OntResource extKind = shadow("ExtKind", ext, kind);
		extKind.addProperty(UML.hasStereotype, UML.enumeration);
		element("custom", extKind, ext);

		// An extension class that shadows nothing
		attribute("owner", element("Depot", OWL.Class, ext));
	}

	private OntModel interpret(String schema, boolean usePackageNames) {
		return CIMInterpreterFactory.create(new File("schema.qea"))
				.interpret(raw, schema, null, usePackageNames, true, false).getModel();
	}

	private static void assertDomain(OntModel model, String property, String domain) {
		OntResource actual = model.createResource(property).getResource(RDFS.domain);
		assertEquals(domain, actual == null ? null : actual.getURI(), "domain of " + property);
	}

	private static void assertMerged(OntModel model, String core, String extension) {
		assertDomain(model, extension + "IdentifiedObject.uuid", core + "IdentifiedObject");
		assertDomain(model, extension + "Line.colour", core + "Line");
		assertDomain(model, extension + "Line.ExtraTerminals", core + "Line");
		assertDomain(model, extension + "Terminal.ExtraLine", core + "Terminal");
		assertEquals(core + "Line",
				model.createResource(extension + "Terminal.ExtraLine").getResource(RDFS.range).getURI());
		assertTrue(model.createResource(extension + "Kind.custom").hasProperty(RDF.type,
				model.createResource(core + "Kind")), "literal of the enumeration");
		assertDomain(model, extension + "Depot.owner", extension + "Depot");
		for (String shadow : new String[] { "IdentifiedObject", "ExtLine", "ExtKind" })
			assertFalse(model.createResource(extension + shadow).hasProperty(RDF.type), shadow);
		assertTrue(model.createResource(extension + "Depot").isClass());
	}

	// ---------------------------------------------------------------------
	// Merging
	// ---------------------------------------------------------------------

	@ParameterizedTest
	@CsvSource({ //
			"http://iec.ch/TC57/CIM100#, http://example.org/ext#", // hash namespaces, as before
			"http://iec.ch/TC57/CIM100#, http://example.org/ext/", //
			"http://example.org/cim/, http://other.org/ext/", //
			"http://example.org/cim/, http://example.org/cim/ext/", // beneath the schema namespace
			"http://example.org/cim/, http://example.org/cim/ext#" })
	public void shadowClassesAreMerged(String schema, String extension) {
		buildModel(extension);
		assertMerged(interpret(schema, false), schema, extension);
	}

	@ParameterizedTest
	@ValueSource(strings = { "http://other.org/ext/", "http://example.org/cim/ext/" })
	public void shadowClassesOfASlashSchemaAreMergedWithPackageNames(String extension) {
		buildModel(extension);
		assertMerged(interpret("http://example.org/cim/", true), "http://example.org/cim/Global/Core/", extension);
	}

	// ---------------------------------------------------------------------
	// Properties that an annotation file declares without their class name
	// ---------------------------------------------------------------------

	private static OntModel annotation(String schema, String statements) {
		String text = "@prefix rdfs: <" + RDFS.getURI() + "> .\n" //
				+ "@prefix owl: <" + OWL.NS + "> .\n" //
				+ "@prefix uml: <" + UML.NS + "> .\n" //
				+ "<" + schema + "Foo> a owl:Class ; rdfs:label \"Foo\" .\n" //
				+ "<" + schema + "bar> rdfs:label \"bar\" ; rdfs:domain <" + schema + "Foo> ; " + statements + " .\n";
		OntModel model = ModelFactory.createMem();
		IO.read(model, new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), schema,
				Format.TURTLE.toFormat());
		return model;
	}

	@ParameterizedTest
	@ValueSource(strings = { CIM, "http://example.org/cim/" })
	public void propertyWithoutAClassNameKeepsItsAddress(String schema) {
		buildModel("http://example.org/ext/");
		OntModel model = CIMInterpreterFactory.create(new File("schema.ecore"))
				.interpret(raw, schema, annotation(schema, "a owl:ObjectProperty"), false, true, false).getModel();
		assertDomain(model, schema + "bar", schema + "Foo");
	}

	@ParameterizedTest
	@ValueSource(strings = { CIM, "http://example.org/cim/" })
	public void attributeWithoutAClassNameOrRangeIsImported(String schema) {
		buildModel("http://example.org/ext/");
		OntModel model = CIMInterpreterFactory.create(new File("schema.ecore"))
				.interpret(raw, schema, annotation(schema, "uml:hasStereotype uml:attribute"), false, false, false)
				.getModel();
		assertNull(model.createResource(schema + "bar").getResource(RDFS.range));
	}
}
