/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;

/**
 * cimtool-cli reads OWL, N3 and schema mapping files in a project's
 * {@code Schema} folder, and merges them into the schema its profiles are built
 * against, as CIMTool does (issue #394).
 * <p>
 * The project is one created and built in CIMTool: the two XMI schema files of
 * {@code multi-schema-project}, a mapping file created with the New Mappings
 * wizard holding one Functional Property added in the Mapping Editor, and a
 * profile that uses that property, with CIMTool's {@code legacy-rdfs} output for
 * it. The {@code .cimtool-settings} written here is the one CIMTool wrote: it
 * has no entry for the mapping file.
 *
 * <pre>
 * &lt;temporary folder&gt;
 * ├── .builder-preferences
 * ├── .cimtool-settings
 * ├── Profiles
 * │   └── TestProfile.owl
 * └── Schema
 *     ├── Base.xmi
 *     ├── European.xmi
 *     └── European_Mappings.mapping-owl
 * </pre>
 */
@NoNetwork
class CLIMappingSchemaTest {

	private static final String RESOURCES = "/mapping-project/";
	private static final String MAPPING = "Schema/European_Mappings.mapping-owl";
	private static final String PROPERTY = "http://www.ucaiug.io/mapping#IdentifiedObject.BoundaryPoint";

	/** The .cimtool-settings of the project as CIMTool wrote it. */
	private static final String SETTINGS = "@prefix project:  <http://cimtoole.langdale.com.au/2009/project/> .\n"
			+ "@prefix tool:    <http://cimtoole.langdale.com.au/2009/setting#> .\n\n" //
			+ "project:\n" //
			+ "      tool:merge_shadow_extensions\n" //
			+ "              \"true\" ;\n" //
			+ "      tool:self_heal_on_import\n" //
			+ "              \"false\" .\n\n" //
			+ "<http://cimtoole.langdale.com.au/2009/project/Profiles/TestProfile.owl>\n"
			+ "      tool:profile_namespace\n" //
			+ "              \"http://www.ucaiug.org/TestProfile#\" .\n\n"
			+ "<http://cimtoole.langdale.com.au/2009/project/Schema/Base.xmi>\n" //
			+ "      tool:canonical_schema\n" //
			+ "              \"true\" ;\n" //
			+ "      tool:schema_namespace\n" //
			+ "              \"http://iec.ch/TC57/CIM100#\" .\n\n"
			+ "<http://cimtoole.langdale.com.au/2009/project/Schema/European.xmi>\n"
			+ "      tool:schema_namespace\n" //
			+ "              \"http://iec.ch/TC57/CIM100-European#\" .\n";

	@TempDir
	Path project;

	@TempDir
	Path output;

	private String errors;

	@BeforeEach
	void copyProject() throws IOException {
		TestProjects.copyResource("/multi-schema-project/Schema/Base.xmi", project.resolve("Schema/Base.xmi"));
		TestProjects.copyResource("/multi-schema-project/Schema/European.xmi", project.resolve("Schema/European.xmi"));
		TestProjects.copyResource(RESOURCES + MAPPING, project.resolve(MAPPING));
		TestProjects.copyResource(RESOURCES + "Profiles/TestProfile.owl", project.resolve("Profiles/TestProfile.owl"));
		Files.writeString(project.resolve(".cimtool-settings"), SETTINGS, StandardCharsets.UTF_8);
		Files.writeString(project.resolve(".builder-preferences"),
				"@prefix project: <http://cimtoole.langdale.com.au/2009/project/> .\n", StandardCharsets.UTF_8);
	}

	/** Runs the legacy-rdfs builder in project mode, keeping what the CLI writes to standard error. */
	private int run() {
		PrintStream original = System.err;
		ByteArrayOutputStream captured = new ByteArrayOutputStream();
		System.setErr(new PrintStream(captured, true, StandardCharsets.UTF_8));
		try {
			return CIMToolCLI.run(new String[] { "--project-dir", project.toString(), "--output", output.toString(),
					"--builder", "legacy-rdfs" });
		} finally {
			System.setErr(original);
			errors = captured.toString(StandardCharsets.UTF_8);
		}
	}

	private static OntModel read(InputStream in, String syntax) {
		OntModel model = ModelFactory.createMem();
		IO.read(model, in, "http://example.com/base#", syntax);
		return model;
	}

	private OntModel parse(String file) throws Exception {
		CLISettings settings = new CLISettings(project.toFile());
		return new CLISchemaParser(settings, project.toFile()).parse(project.resolve(file).toFile());
	}

	/** Writes the mapping file's statements in Turtle, as CIMTool writes a .mapping-ttl file. */
	private void writeMappingAsTurtle(String file) throws Exception {
		OntModel mapping = parse(MAPPING);
		try (OutputStream out = Files.newOutputStream(project.resolve(file))) {
			IO.write(mapping, out, "http://www.ucaiug.io/mapping#", Format.TURTLE.toFormat(), null);
		}
	}

	private static boolean declaresFunctionalProperty(OntModel model) {
		return model.getGraph().contains(Node.createURI(PROPERTY), RDF.type.asNode(), OWL.FunctionalProperty.asNode());
	}

	/** Asserts that the CLI's legacy-rdfs output is CIMTool's, statement for statement. */
	private void assertOutputIsCIMTools() throws IOException {
		OntModel expected;
		try (InputStream in = getClass().getResourceAsStream(RESOURCES + "Profiles/TestProfile.legacy-rdfs")) {
			expected = read(in, Format.RDF_XML.toFormat());
		}
		OntModel actual;
		try (InputStream in = Files.newInputStream(output.resolve("TestProfile.legacy-rdfs"))) {
			actual = read(in, Format.RDF_XML.toFormat());
		}
		assertTrue(actual.getGraph().isIsomorphicWith(expected.getGraph()),
				"the CLI's legacy-rdfs output has the statements of CIMTool's");
	}

	@Test
	void aMappingFileInRdfXmlIsRead() throws Exception {
		assertTrue(declaresFunctionalProperty(parse(MAPPING)));
	}

	@Test
	void aMappingFileInTurtleIsRead() throws Exception {
		writeMappingAsTurtle("Schema/European_Mappings.mapping-ttl");
		assertTrue(declaresFunctionalProperty(parse("Schema/European_Mappings.mapping-ttl")));
	}

	@Test
	void anOwlSchemaFileIsRead() throws Exception {
		Files.copy(project.resolve(MAPPING), project.resolve("Schema/Extensions.owl"));
		assertTrue(declaresFunctionalProperty(parse("Schema/Extensions.owl")));
	}

	@Test
	void anN3SchemaFileIsRead() throws Exception {
		writeMappingAsTurtle("Schema/Extensions.n3");
		assertTrue(declaresFunctionalProperty(parse("Schema/Extensions.n3")));
	}

	@Test
	void aProfileUsingAMappedPropertyIsBuiltAsCIMToolBuildsIt() throws Exception {
		assertEquals(CIMToolCLI.EXIT_SUCCESS, run(), errors);
		assertOutputIsCIMTools();
	}

	@Test
	void theSameProfileIsBuiltWhenTheMappingFileIsInTurtle() throws Exception {
		writeMappingAsTurtle("Schema/European_Mappings.mapping-ttl");
		Files.delete(project.resolve(MAPPING));
		assertEquals(CIMToolCLI.EXIT_SUCCESS, run(), errors);
		assertOutputIsCIMTools();
	}
}
