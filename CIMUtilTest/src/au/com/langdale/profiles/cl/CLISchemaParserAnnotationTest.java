/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hp.hpl.jena.graph.Node;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.SlashNamespaces;
import au.com.langdale.xmi.UML;

/**
 * The CLI reads an annotation file for an XMI schema only.
 *
 * <ul>
 * <li>An annotation file beside an XMI schema, with the same base name, is
 * applied when the schema is parsed. The test annotation names its package with
 * the relative package prefix of the example annotation file, so it also
 * confirms that the prefix resolves against the schema namespace.</li>
 * <li>An annotation file beside an Enterprise Architect project file is
 * ignored. The test annotation names a package with no namespace of its own,
 * and the schema is parsed without its {@code .namespaces} file, which would
 * otherwise take precedence, so the annotation would take effect if the file
 * were read.</li>
 * <li>A namespace ending in "/#" in an annotation file is read as one ending in
 * "/", as it is in the schema itself (issue #377).</li>
 * </ul>
 */
@NoNetwork
class CLISchemaParserAnnotationTest {

	private static final String ANNOTATED_NS = "http://example.com/annotated#";

	private static final String XMI_ZIP = "CIMToolTest/CIMToolTestFiles/CIMToolTestFiles.zip";
	private static final String CGMES_ZIP = "CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip";

	private static final String XMI_SCHEMA = "cim11v09combined";
	private static final String XMI_NS = "http://iec.ch/TC57/2007/CIM-schema-cim12#";

	private static String annotation(String packageName) {
		return "@prefix uml: <http://langdale.com.au/2005/UML#> .\n" //
				+ "@prefix package: <#Package_> .\n\n" //
				+ "package:" + packageName + " uml:baseuri \"" + ANNOTATED_NS + "\" .\n";
	}

	private static String settings(String schemaFile, String namespace) {
		return "@prefix project: <http://cimtoole.langdale.com.au/2009/project/> .\n"
				+ "@prefix tool: <http://cimtoole.langdale.com.au/2009/setting#> .\n\n"
				+ "project: tool:merge_shadow_extensions \"true\" ;\n"
				+ "        tool:self_heal_on_import \"true\" .\n\n"
				+ "<http://cimtoole.langdale.com.au/2009/project/Schema/" + schemaFile + ">\n"
				+ "        tool:schema_namespace \"" + namespace + "\" .\n";
	}

	private static Path extract(String zip, String name, Path folder) throws IOException {
		Path archivePath = TestProjects.repositoryRoot().resolve(zip);
		assumeTrue(Files.isRegularFile(archivePath), "test files not found: " + zip);
		try (ZipFile archive = new ZipFile(archivePath.toFile())) {
			ZipEntry entry = archive.getEntry(name);
			assumeTrue(entry != null, name + " not found in " + zip);
			try (InputStream in = archive.getInputStream(entry)) {
				Path target = folder.resolve(name);
				Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
				return target;
			}
		}
	}

	private static OntModel parse(Path project, Path schema) throws Exception {
		CLISettings settings = new CLISettings(project.toFile());
		return new CLISchemaParser(settings, project.toFile()).parse(schema.toFile());
	}

	private static boolean defines(OntModel model, String uri) {
		return model.getGraph().contains(Node.createURI(uri), Node.ANY, Node.ANY);
	}

	@Test
	void annotationAppliedToXMISchema(@TempDir Path project) throws Exception {
		Path schemaFolder = Files.createDirectories(project.resolve("Schema"));
		Path schema = extract(XMI_ZIP, XMI_SCHEMA + ".xmi", schemaFolder);
		Files.writeString(schemaFolder.resolve(XMI_SCHEMA + ".annotation"), annotation("Wires"), StandardCharsets.UTF_8);
		Files.writeString(project.resolve(CLISettings.SETTINGS_FILENAME), settings(XMI_SCHEMA + ".xmi", XMI_NS),
				StandardCharsets.UTF_8);

		OntModel model = parse(project, schema);

		assertTrue(defines(model, ANNOTATED_NS + "ACLineSegment"), "class of the annotated package");
		assertFalse(defines(model, XMI_NS + "ACLineSegment"), "class of the annotated package in the schema namespace");
		assertTrue(defines(model, XMI_NS + "IdentifiedObject"), "class of another package");
	}

	/** Parses the flat XMI export with the given annotation statements and schema namespace. */
	private static OntModel parseFlat(Path project, String flat, String namespace, String statements)
			throws Exception {
		Path schema = Files.createDirectories(project.resolve("Schema")).resolve("Flat.xmi");
		try (InputStream in = CLISchemaParserAnnotationTest.class
				.getResourceAsStream("/namespace-rules/FlatExtensionExport.xmi")) {
			Files.writeString(schema, new String(in.readAllBytes(), StandardCharsets.UTF_8)
					.replace("http://example.org/flat#", flat), StandardCharsets.UTF_8);
		}
		Files.writeString(schema.resolveSibling("Flat.annotation"),
				"@prefix uml: <http://langdale.com.au/2005/UML#> .\n"
						+ "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n" + statements,
				StandardCharsets.UTF_8);
		Files.writeString(project.resolve(CLISettings.SETTINGS_FILENAME), settings("Flat.xmi", namespace),
				StandardCharsets.UTF_8);
		return parse(project, schema);
	}

	private static boolean mentionsStrayHash(OntModel model) {
		return model.getGraph().toString().contains("example.org/flat/#");
	}

	/**
	 * A namespace ending in "/#" is read as one ending in "/" in the schema and in
	 * its annotation file alike, so a statement about a term still finds it (issue
	 * #377).
	 */
	@Test
	void statementAboutATermWithAStrayHash(@TempDir Path project) throws Exception {
		OntModel model = parseFlat(project, "http://example.org/flat/#", XMI_NS,
				"<http://example.org/flat/#Widget> rdfs:comment \"annotated\" .\n");
		assertEquals("annotated", model.createResource("http://example.org/flat/Widget").getComment());
		assertTrue(model.createResource("http://example.org/flat/Widget").isClass());
		assertFalse(mentionsStrayHash(model));
	}

	@Test
	void termWithAStrayHashUsedOnlyAsAnObject(@TempDir Path project) throws Exception {
		OntModel model = parseFlat(project, "http://example.org/flat/#", XMI_NS,
				"<" + XMI_NS + "New> rdfs:subClassOf <http://example.org/flat/#Widget> .\n");
		assertTrue(model.createResource(XMI_NS + "New")
				.hasSuperClass(model.createResource("http://example.org/flat/Widget")));
		assertFalse(mentionsStrayHash(model));
	}

	/**
	 * The relative package prefix of the example annotation file gives an address
	 * with "/#" when the schema namespace ends in "/". It is corrected, so that the
	 * statement finds its package, and not reported, because the file is right.
	 */
	@Test
	void relativePackagePrefixInASlashNamespace() {
		String schema = "http://example.org/s/";
		OntModel annotations = ModelFactory.createMem();
		IO.read(annotations,
				new ByteArrayInputStream(annotation("Core").getBytes(StandardCharsets.UTF_8)), schema,
				Format.TURTLE.toFormat());
		assertEquals(Set.of(), SlashNamespaces.correctAnnotations(annotations, schema));
		assertEquals(ANNOTATED_NS, annotations.createResource(schema + "Package_Core").getString(UML.baseuri));
	}

	@Test
	void strayHashIsReportedForABaseuriAndADeclaredPrefix() {
		String schema = "http://example.org/s/";
		OntModel annotations = ModelFactory.createMem();
		IO.read(annotations, new ByteArrayInputStream(("@prefix uml: <http://langdale.com.au/2005/UML#> .\n"
				+ "<#Package_Core> uml:baseuri \"http://example.org/s/#\" .\n"
				+ "<http://purl.org/dc/terms/#> uml:uriHasPrefix \"dct\" .\n").getBytes(StandardCharsets.UTF_8)), schema,
				Format.TURTLE.toFormat());
		assertEquals(Set.of("http://example.org/s/#", "http://purl.org/dc/terms/#"),
				SlashNamespaces.correctAnnotations(annotations, schema));
		assertEquals(schema, annotations.createResource(schema + "Package_Core").getString(UML.baseuri));
		assertEquals("dct", annotations.createResource("http://purl.org/dc/terms/").getString(UML.uriHasPrefix));
	}

	@Test
	void annotationBesideEAProjectIgnored(@TempDir Path project) throws Exception {
		Path schemaFolder = Files.createDirectories(project.resolve("Schema"));
		String base = TestProjects.CGMES_SCHEMA;
		Path schema = extract(CGMES_ZIP, base + ".qea", schemaFolder);
		Files.writeString(schemaFolder.resolve(base + ".annotation"), annotation("Core"), StandardCharsets.UTF_8);
		Files.writeString(project.resolve(CLISettings.SETTINGS_FILENAME), settings(base + ".qea", TestProjects.CIM100),
				StandardCharsets.UTF_8);

		OntModel model = parse(project, schema);

		assertTrue(defines(model, TestProjects.CIM100 + "IdentifiedObject"), "class of the package named in the annotation");
		assertFalse(defines(model, ANNOTATED_NS + "IdentifiedObject"), "annotation applied");
	}
}
