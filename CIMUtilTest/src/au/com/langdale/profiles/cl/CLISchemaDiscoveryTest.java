/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hp.hpl.jena.graph.Node;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;
import au.com.langdale.preferences.GlobalPreferences;

/**
 * cimtool-cli finds a project's schema files in its {@code Schema} folder, as
 * CIMTool does, rather than in the entries of {@code .cimtool-settings}, and
 * reads each file with the namespace CIMTool would use: its own entry in
 * {@code .cimtool-settings}, otherwise the project's Schema Namespace
 * preference (issue #394).
 *
 * <pre>
 * &lt;temporary folder&gt;
 * ├── .builder-preferences
 * ├── .cimtool-settings                 ← written by each test
 * ├── Profiles
 * │   └── MultiSchemaProfile.owl
 * └── Schema
 *     ├── Base.xmi
 *     └── Extensions
 *         └── European.xmi              ← in a subfolder
 * </pre>
 */
@NoNetwork
class CLISchemaDiscoveryTest {

	private static final String RESOURCES = "/multi-schema-project/";
	private static final String CIM = "http://iec.ch/TC57/CIM100#";
	private static final String EUROPEAN = "http://iec.ch/TC57/CIM100-European#";
	private static final String EUROPEAN_FILE = "Schema/Extensions/European.xmi";

	@TempDir
	Path project;

	@TempDir
	Path output;

	private String errors;

	@BeforeEach
	void copyProject() throws IOException {
		TestProjects.copyResource(RESOURCES + "Schema/Base.xmi", project.resolve("Schema/Base.xmi"));
		TestProjects.copyResource(RESOURCES + "Schema/European.xmi", project.resolve(EUROPEAN_FILE));
		TestProjects.copyResource(RESOURCES + "Profiles/MultiSchemaProfile.owl",
				project.resolve("Profiles/MultiSchemaProfile.owl"));
		Files.writeString(project.resolve(".builder-preferences"),
				"@prefix project: <http://cimtoole.langdale.com.au/2009/project/> .\n", StandardCharsets.UTF_8);
	}

	/** Writes .cimtool-settings with an entry for each given file: its path, its namespace and its base flag. */
	private void settings(String... entries) throws IOException {
		StringBuilder text = new StringBuilder("@prefix tool: <http://cimtoole.langdale.com.au/2009/setting#> .\n\n");
		for (int ix = 0; ix < entries.length; ix += 3)
			text.append("<http://cimtoole.langdale.com.au/2009/project/").append(entries[ix]).append(">\n")
					.append("      tool:schema_namespace  \"").append(entries[ix + 1]).append("\"")
					.append(Boolean.parseBoolean(entries[ix + 2]) ? " ;\n      tool:canonical_schema  \"true\"" : "")
					.append(" .\n\n");
		Files.writeString(project.resolve(".cimtool-settings"), text.toString(), StandardCharsets.UTF_8);
	}

	/** Writes .cimtool-global-preferences with the Schema Namespace preference. */
	private void schemaNamespacePreference(String namespace) throws IOException {
		Files.writeString(project.resolve(".cimtool-global-preferences"),
				"@prefix prefs:   <http://cimtoole.langdale.com.au/2009/builder-prefs#> .\n\n"
						+ "<http://cimtoole.langdale.com.au/2009/global-prefs#>\n" + "      prefs:schema_namespace  \""
						+ namespace + "\" .\n",
				StandardCharsets.UTF_8);
	}

	/** Runs the xml builder in project mode, keeping what the CLI writes to standard error. */
	private int run() {
		PrintStream original = System.err;
		ByteArrayOutputStream captured = new ByteArrayOutputStream();
		System.setErr(new PrintStream(captured, true, StandardCharsets.UTF_8));
		try {
			return CIMToolCLI.run(new String[] { "--project-dir", project.toString(), "--output", output.toString(),
					"--builder", "xml" });
		} finally {
			System.setErr(original);
			errors = captured.toString(StandardCharsets.UTF_8);
		}
	}

	private List<String> schemaFiles() throws IOException {
		return new CLISettings(project.toFile()).getSchemaFiles().stream()
				.map(file -> project.relativize(file.toPath()).toString().replace(File.separatorChar, '/'))
				.collect(Collectors.toList());
	}

	/** Reads the European schema file as the CLI reads it. */
	private OntModel europeanSchema() throws Exception {
		CLISettings settings = new CLISettings(project.toFile());
		return new CLISchemaParser(settings, project.toFile()).parse(project.resolve(EUROPEAN_FILE).toFile());
	}

	private static boolean defines(OntModel model, String uri) {
		return model.getGraph().contains(Node.createURI(uri), Node.ANY, Node.ANY);
	}

	@Test
	void schemaFilesAreFoundInTheSchemaFolderNotInTheSettings() throws IOException {
		// Base.xmi has an entry, the file in the subfolder has none, and Old.xmi has
		// an entry but no file
		settings("Schema/Base.xmi", CIM, "true", "Schema/Old.xmi", CIM, "false");
		assertEquals(Arrays.asList("Schema/Base.xmi", EUROPEAN_FILE), schemaFiles());
	}

	@Test
	void aSchemaFileInASubfolderIsReadWithItsOwnNamespace() throws Exception {
		settings("Schema/Base.xmi", CIM, "true", EUROPEAN_FILE, EUROPEAN, "false");
		assertTrue(defines(europeanSchema(), EUROPEAN + "BoundaryPoint"), "BoundaryPoint is in its file's namespace");
		assertEquals(CIMToolCLI.EXIT_SUCCESS, run(), errors);
	}

	@Test
	void aSchemaFileWithoutAnEntryIsReadWithTheSchemaNamespaceDefault() throws Exception {
		settings("Schema/Base.xmi", CIM, "true");
		String preferenceDefault = CLIGlobalPreferenceDefaults.getDefault(GlobalPreferences.PREF_SCHEMA_NAMESPACE);
		assertTrue(defines(europeanSchema(), preferenceDefault + "BoundaryPoint"),
				"BoundaryPoint is in the default of the Schema Namespace preference, " + preferenceDefault);
	}

	@Test
	void aSchemaFileWithoutAnEntryIsReadWithTheSchemaNamespacePreference() throws Exception {
		settings("Schema/Base.xmi", CIM, "true");
		schemaNamespacePreference("http://example.com/preferred#");
		assertTrue(defines(europeanSchema(), "http://example.com/preferred#BoundaryPoint"),
				"BoundaryPoint is in the project's Schema Namespace preference");
	}

	@Test
	void aProjectWithNoSchemaFilesStopsTheRun() throws IOException {
		Files.delete(project.resolve("Schema/Base.xmi"));
		Files.delete(project.resolve(EUROPEAN_FILE));
		settings("Schema/Base.xmi", CIM, "true");
		assertEquals(CIMToolCLI.EXIT_INVALID_ARGS, run());
		assertTrue(errors.contains("Error: No schema files found in the project's Schema folder"), errors);
	}
}
