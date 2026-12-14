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
import java.time.Year;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.rdf.model.Model;
import com.hp.hpl.jena.rdf.model.ModelFactory;
import com.hp.hpl.jena.rdf.model.RDFNode;
import com.hp.hpl.jena.rdf.model.Resource;
import com.hp.hpl.jena.rdf.model.Statement;
import com.hp.hpl.jena.rdf.model.StmtIterator;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.cim.CIMS;
import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.xmi.UML;

/**
 * The simple OWL and legacy RDFS builders are written as CIMTool writes them
 * (issue #423): with an {@code xml:base}, so that their relative URIs do not
 * depend on where the file is read from, with an XML declaration and the
 * copyright text, and, for RDF/XML-ABBREV, with each package written once as a
 * top-level element. They also declare the prefixes of the schema's namespace
 * prefixes file (issue #424).
 */
@NoNetwork
class JavaRdfBuildersTest {

	private static final String FIRST_BASE = "http://first.example/output/file.rdf";
	private static final String SECOND_BASE = "http://second.example/elsewhere/file.rdf";
	private static final String UML_NS = "http://langdale.com.au/2005/UML#";
	private static final String DC_NS = "http://purl.org/dc/elements/1.1/";
	private static final String EXT_NS = "http://example.com/CIMUtilTest/ext#";
	private static final String OTHER_NS = "http://example.com/CIMUtilTest/other#";

	@ParameterizedTest
	@ValueSource(strings = { "simple-owl", "simple-flat-owl", "legacy-rdfs", "simple-owl-augmented",
			"simple-flat-owl-augmented", "legacy-rdfs-augmented" })
	void theOutputDeclaresItsBaseSoItsUrisDoNotDependOnWhereItIsRead(String builder, @TempDir Path output)
			throws Exception {
		String text = build(TestProjects.sample(), builder, output);
		Matcher base = Pattern.compile("xml:base=\"([^\"]+)\"").matcher(text);
		assertTrue(base.find(), "the output declares an xml:base");
		assertTrue(base.group(1).startsWith("http://"), "the xml:base is an absolute URI: " + base.group(1));

		Model first = read(text, FIRST_BASE);
		Model second = read(text, SECOND_BASE);
		assertFalse(first.isEmpty(), "the output has statements");
		assertTrue(first.isIsomorphicWith(second), "the same statements are read from either location");
		assertFalse(uris(first).stream().anyMatch(uri -> uri.startsWith("http://first.example/")),
				"no URI resolves against the location the file is read from");
	}

	@ParameterizedTest
	@ValueSource(strings = { "simple-owl", "simple-flat-owl", "legacy-rdfs" })
	void theOutputStartsWithAnXmlDeclarationAndCarriesTheCopyright(String builder, @TempDir Path withCopyright,
			@TempDir Path without) throws Exception {
		CLIProfileTransformer transformer = TestProjects.sample();
		transformer.setCopyrightMultiLine("Copyright ${year} Example Utility");
		String text = build(transformer, builder, withCopyright);
		assertTrue(text.startsWith("<?xml "), "the output starts with an XML declaration");
		assertTrue(text.contains("<!-- \nCopyright " + Year.now().getValue() + " Example Utility\n-->"),
				"the copyright is written with the year filled in");

		CLIProfileTransformer empty = TestProjects.sample();
		empty.loadEmptyCopyrightTemplates();
		String plain = build(empty, builder, without);
		assertTrue(plain.startsWith("<?xml "), "the output starts with an XML declaration");
		assertFalse(plain.contains("<!--"), "no copyright comment is written when the template is empty");
	}

	@ParameterizedTest
	@ValueSource(strings = { "simple-owl", "simple-owl-augmented" })
	void eachPackageIsWrittenOnceAsATopLevelElement(String builder, @TempDir Path output) throws Exception {
		String text = build(TestProjects.sample(), builder, output);
		Model model = read(text, FIRST_BASE);
		Resource packageType = model.createResource(UML.Package.getURI());
		int packages = model.listSubjectsWithProperty(RDF.type, packageType).toList().size();
		assertTrue(packages > 0, "the sample profile has packages");

		Matcher topLevel = Pattern.compile("(?m)^  <uml:Package rdf:(ID|about)=").matcher(text);
		int elements = 0;
		while (topLevel.find())
			elements++;
		assertEquals(packages, elements, "each package is a top-level uml:Package element");
	}

	/** The prefixes of the sample project's namespace prefixes file are declared (issue #424). */
	@ParameterizedTest
	@ValueSource(strings = { "simple-owl", "simple-flat-owl", "legacy-rdfs", "simple-owl-augmented",
			"simple-flat-owl-augmented", "legacy-rdfs-augmented" })
	void theSchemaPrefixesAreDeclared(String builder, @TempDir Path output) throws Exception {
		String text = build(TestProjects.sample(), builder, output);
		assertTrue(text.contains("xmlns:eu=\"" + TestProjects.CIM100_EUROPEAN + "\""), "eu is declared");
		assertTrue(text.contains("xmlns:nc=\"http://entsoe.eu/ns/nc#\""), "nc is declared");
		assertFalse(text.contains("xmlns=\""), "the empty prefix is not bound");
	}

	/**
	 * A prefix is added only when neither the prefix nor its namespace is
	 * already bound, so the standard bindings are never replaced (issue #424).
	 */
	@ParameterizedTest
	@ValueSource(strings = { "simple-owl", "simple-flat-owl", "legacy-rdfs" })
	void aPrefixIsAddedOnlyWhenNeitherItNorItsNamespaceIsBound(String builder, @TempDir Path output)
			throws Exception {
		CLIProfileTransformer transformer = TestProjects.sample();
		Map<String, String> prefixes = new LinkedHashMap<>();
		prefixes.put("uml", OTHER_NS);
		prefixes.put("dc2", DC_NS);
		prefixes.put("ext", EXT_NS);
		transformer.setNamespacePrefixes(prefixes);
		String text = build(transformer, builder, output);
		assertTrue(text.contains("xmlns:uml=\"" + UML_NS + "\""), "uml keeps its standard binding");
		assertFalse(text.contains(OTHER_NS), "the other namespace is not declared");
		assertFalse(text.contains("xmlns:dc2="), "a namespace already bound is not bound again");
		assertTrue(text.contains("xmlns:ext=\"" + EXT_NS + "\""), "an unbound prefix is added");
	}

	/** Binding the prefixes changes no statement in the output (issue #424). */
	@ParameterizedTest
	@ValueSource(strings = { "simple-owl", "simple-flat-owl", "legacy-rdfs", "simple-owl-augmented",
			"simple-flat-owl-augmented", "legacy-rdfs-augmented" })
	void thePrefixesChangeNoStatement(String builder, @TempDir Path withPrefixes, @TempDir Path without)
			throws Exception {
		String text = build(TestProjects.sample(), builder, withPrefixes);
		CLIProfileTransformer transformer = TestProjects.sample();
		transformer.setNamespacePrefixes(Collections.emptyMap());
		String plain = build(transformer, builder, without);
		assertFalse(plain.contains("xmlns:eu="), "without the file's prefixes, eu is not declared");
		assertTrue(read(text, FIRST_BASE).isIsomorphicWith(read(plain, FIRST_BASE)),
				"the same statements are written with and without the prefixes");
	}

	/**
	 * The stereotypes of attributes and associations are written on those
	 * properties only, never on the classes that are their types (issue #458).
	 */
	@ParameterizedTest
	@ValueSource(strings = { "simple-owl", "simple-flat-owl", "legacy-rdfs", "simple-owl-augmented",
			"simple-flat-owl-augmented", "legacy-rdfs-augmented" })
	void noClassCarriesTheStereotypeOfAnAttributeOrAssociation(String builder, @TempDir Path output)
			throws Exception {
		Model model = read(build(TestProjects.sample(), builder, output), FIRST_BASE);
		Set<String> classes = new TreeSet<>();
		for (Resource type : new Resource[] { OWL.Class, RDFS.Class })
			for (Resource clss : model.listSubjectsWithProperty(RDF.type, type).toList())
				if (clss.isURIResource())
					classes.add(clss.getURI());
		assertFalse(classes.isEmpty(), "the output has classes");

		Set<String> found = new TreeSet<>();
		for (String stereotype : new String[] { UML.attribute.getURI(), UML.aggregateOf.getURI(),
				UML.ofAggregate.getURI(), UML.compositeOf.getURI(), UML.ofComposite.getURI() })
			for (String property : new String[] { UML.hasStereotype.getURI(), CIMS.stereotype.getURI() })
				for (Resource subject : model
						.listSubjectsWithProperty(model.createProperty(property), model.createResource(stereotype))
						.toList())
					if (subject.isURIResource() && classes.contains(subject.getURI()))
						found.add(subject.getURI() + " " + stereotype);
		assertEquals(Collections.emptySet(), found, "classes carrying the stereotype of a property");
	}

	private static Model read(String text, String base) {
		Model model = ModelFactory.createDefaultModel();
		model.read(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), base, "RDF/XML");
		return model;
	}

	private static Set<String> uris(Model model) {
		Set<String> uris = new TreeSet<>();
		for (StmtIterator it = model.listStatements(); it.hasNext();) {
			Statement statement = it.next();
			add(uris, statement.getSubject());
			uris.add(statement.getPredicate().getURI());
			add(uris, statement.getObject());
		}
		return uris;
	}

	private static void add(Set<String> uris, RDFNode node) {
		if (node.isURIResource())
			uris.add(((Resource) node).getURI());
	}

	private static String build(CLIProfileTransformer transformer, String builder, Path output) throws Exception {
		transformer.setBuilder(builder);
		transformer.setOutputDirectory(output.toFile());
		transformer.transform();
		return Files.readString(transformer.getOutputFile().toPath(), StandardCharsets.UTF_8);
	}
}
