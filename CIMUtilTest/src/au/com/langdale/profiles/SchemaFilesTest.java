/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Format;

/**
 * Tests for {@link SchemaFiles}, the rule shared by CIMTool and cimtool-cli for
 * which files under a project's {@code Schema} folder the merged schema
 * includes (issue #394).
 * <p>
 * The folder used by the listing tests reproduces the {@code Schema} folder of
 * a project created and built in CIMTool: two XMI schema files, a mapping file
 * created with the New Mappings wizard, the import reports CIMTool writes on
 * import, and the editor and diagram files it places beside them.
 *
 * <pre>
 * Schema
 * ├── .asciidoctorconfig.adoc
 * ├── .import-reports
 * │   ├── images
 * │   │   └── Rule084-UMLClass.png
 * │   ├── includes
 * │   │   ├── .sparx-ea-style.puml
 * │   │   └── class_rules.adoc
 * │   └── styles
 * │       └── cimtool-adoc.css
 * ├── .sparx-ea-style.puml
 * ├── Base.xmi
 * ├── European.xmi
 * └── European_Mappings.mapping-owl
 * </pre>
 */
class SchemaFilesTest {

	private static final List<String> NONE = Collections.emptyList();

	@TempDir
	Path project;

	/** Creates the Schema folder shown above and returns it. */
	private Path schemaFolder() throws IOException {
		Path schema = project.resolve("Schema");
		TestProjects.copyResource("/multi-schema-project/Schema/Base.xmi", schema.resolve("Base.xmi"));
		TestProjects.copyResource("/multi-schema-project/Schema/European.xmi", schema.resolve("European.xmi"));
		TestProjects.copyResource("/mapping-project/Schema/European_Mappings.mapping-owl",
				schema.resolve("European_Mappings.mapping-owl"));
		for (String other : new String[] { ".asciidoctorconfig.adoc", ".sparx-ea-style.puml",
				".import-reports/images/Rule084-UMLClass.png", ".import-reports/includes/.sparx-ea-style.puml",
				".import-reports/includes/class_rules.adoc", ".import-reports/styles/cimtool-adoc.css" }) {
			Path file = schema.resolve(other);
			Files.createDirectories(file.getParent());
			Files.createFile(file);
		}
		return schema;
	}

	private static List<String> relative(Path schema, List<File> files) {
		return files.stream().map(file -> schema.relativize(file.toPath()).toString().replace(File.separatorChar, '/'))
				.collect(Collectors.toList());
	}

	@Test
	void everySchemaExtensionIsASchemaFile() {
		for (String extension : SchemaFiles.EXTENSIONS)
			assertTrue(SchemaFiles.isSchemaFile("Schema." + extension, NONE), extension);
		assertEquals(Arrays.asList("xmi", "eap", "eapx", "qea", "qeax", "owl", "n3", "mapping-owl", "mapping-ttl"),
				SchemaFiles.EXTENSIONS);
	}

	@Test
	void extensionsAreComparedWithoutRegardToCase() {
		assertTrue(SchemaFiles.isSchemaFile("Base.XMI", NONE));
		assertTrue(SchemaFiles.isSchemaFile("Model.Qea", NONE));
		assertTrue(SchemaFiles.isSchemaFile("European_Mappings.Mapping-OWL", NONE));
	}

	@Test
	void filesTheMergeDoesNotIncludeAreNotSchemaFiles() {
		for (String name : new String[] { "schema.merged-owl", "Profile.simple-owl", "Profile.repair",
				"Instance.diagnostic", ".cimtool-settings", "Model.namespaces", "Model.namespace-prefixes",
				"Model.stereotype-extensions", "Base.annotation", ".sparx-ea-style.puml", ".asciidoctorconfig.adoc",
				"cimtool-adoc.css", "Rule084-UMLClass.png", "README", "Base.", "" })
			assertFalse(SchemaFiles.isSchemaFile(name, NONE), name);
	}

	@Test
	void extraExtensionsAreSchemaFiles() {
		List<String> ecore = Arrays.asList("ecore", "ecore-registry");
		assertFalse(SchemaFiles.isSchemaFile("Model.ecore", NONE));
		assertTrue(SchemaFiles.isSchemaFile("Model.ecore", ecore));
		assertTrue(SchemaFiles.isSchemaFile("Model.ECORE-REGISTRY", ecore));
	}

	@Test
	void listsTheSchemaFilesOfAProjectInNameOrder() throws IOException {
		Path schema = schemaFolder();
		assertEquals(Arrays.asList("Base.xmi", "European.xmi", "European_Mappings.mapping-owl"),
				relative(schema, SchemaFiles.list(schema.toFile(), NONE)));
	}

	@Test
	void listsSchemaFilesInSubfoldersByNameNotByFolder() throws IOException {
		Path schema = schemaFolder();
		TestProjects.copyResource("/mapping-project/Schema/European_Mappings.mapping-owl",
				schema.resolve("Mappings/Additional_Mappings.mapping-owl"));
		assertEquals(
				Arrays.asList("Mappings/Additional_Mappings.mapping-owl", "Base.xmi", "European.xmi",
						"European_Mappings.mapping-owl"),
				relative(schema, SchemaFiles.list(schema.toFile(), NONE)));
	}

	@Test
	void filesWithTheSameNameAreOrderedByTheirPath() throws IOException {
		Path schema = schemaFolder();
		TestProjects.copyResource("/mapping-project/Schema/European_Mappings.mapping-owl",
				schema.resolve("B/Shared.mapping-owl"));
		TestProjects.copyResource("/mapping-project/Schema/European_Mappings.mapping-owl",
				schema.resolve("A/Shared.mapping-owl"));
		List<String> listed = relative(schema, SchemaFiles.list(schema.toFile(), NONE));
		assertEquals(Arrays.asList("A/Shared.mapping-owl", "B/Shared.mapping-owl"), listed.subList(3, 5));
	}

	@Test
	void listsExtraExtensions() throws IOException {
		Path schema = schemaFolder();
		Files.createFile(schema.resolve("Model.ecore"));
		assertFalse(relative(schema, SchemaFiles.list(schema.toFile(), NONE)).contains("Model.ecore"));
		assertTrue(relative(schema, SchemaFiles.list(schema.toFile(), Arrays.asList("ecore"))).contains("Model.ecore"));
	}

	@Test
	void aMissingSchemaFolderHasNoSchemaFiles() throws IOException {
		assertTrue(SchemaFiles.list(project.resolve("Schema").toFile(), NONE).isEmpty());
	}

	/** Mapping files are recognized by their extension, ignoring case (issue #391). */
	@Test
	void mappingFilesAreRecognized() {
		assertTrue(SchemaFiles.isMappingFile("European_Mappings.mapping-owl"));
		assertTrue(SchemaFiles.isMappingFile("TestMappings.mapping-ttl"));
		assertTrue(SchemaFiles.isMappingFile("Mappings.MAPPING-OWL"));
		for (String name : new String[] { "Base.xmi", "Model.qea", "Schema.owl", "Schema.n3", "mapping-owl", null })
			assertFalse(SchemaFiles.isMappingFile(name), name);
	}

	@Test
	void rdfSchemaFilesAreReadInTheSyntaxOfTheirExtension() {
		assertEquals(Format.RDF_XML_WITH_NODEIDS.toFormat(), SchemaFiles.syntax("owl"));
		assertEquals(Format.N3.toFormat(), SchemaFiles.syntax("n3"));
		assertEquals(Format.RDF_XML.toFormat(), SchemaFiles.syntax("mapping-owl"));
		assertEquals(Format.TURTLE.toFormat(), SchemaFiles.syntax("mapping-ttl"));
		assertEquals(Format.TURTLE.toFormat(), SchemaFiles.syntax("Mapping-TTL"));
	}

	@Test
	void otherFilesHaveNoSchemaSyntax() {
		for (String extension : new String[] { "xmi", "eap", "eapx", "qea", "qeax", "ecore", "ecore-registry",
				"merged-owl", "simple-owl", "repair", "cimtool-settings" })
			assertNull(SchemaFiles.syntax(extension), extension);
		assertNull(SchemaFiles.syntax(null));
	}
}
