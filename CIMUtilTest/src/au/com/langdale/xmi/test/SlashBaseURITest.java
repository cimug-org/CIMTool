/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.graph.Triple;

import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;
import au.com.langdale.profiles.cl.CLISchemaParser;
import au.com.langdale.profiles.cl.CLISettings;

/**
 * Tests that a {@code baseuri} tagged value ending in "/#" is read as one ending
 * in "/", in an XMI schema and in an EA project file (issue #377).
 */
public class SlashBaseURITest {

	private static final String CGMES_ZIP = "CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip";

	@TempDir
	Path project;

	private Set<String> uris(Path schema, boolean packageNames) throws Exception {
		CLISchemaParser parser = new CLISchemaParser(new CLISettings(project.toFile()), project.toFile());
		parser.setUsePackageNames(packageNames);
		OntModel model = parser.parse(schema.toFile());
		Set<String> uris = new TreeSet<>();
		for (Iterator<Triple> it = model.getGraph().find(Node.ANY, Node.ANY, Node.ANY); it.hasNext();) {
			Triple t = it.next();
			for (Node node : new Node[] { t.getSubject(), t.getPredicate(), t.getObject() })
				if (node.isURI())
					uris.add(node.getURI());
		}
		return uris;
	}

	private static void assertNoStrayHash(Set<String> uris) {
		assertEquals(Set.of(), uris.stream().filter(uri -> uri.contains("/#")).collect(Collectors.toSet()));
	}

	private Path schemaFile(String name) throws IOException {
		return Files.createDirectories(project.resolve("Schema")).resolve(name);
	}

	/** Copies an XMI export, replacing one of its namespaces. */
	private Path xmi(String name, String old, String replacement) throws IOException {
		Path target = schemaFile(name);
		try (InputStream in = getClass().getResourceAsStream("/namespace-rules/" + name)) {
			String text = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
			assertTrue(text.contains(old), old);
			Files.writeString(target, text.replace(old, replacement), StandardCharsets.ISO_8859_1);
		}
		return target;
	}

	// ---------------------------------------------------------------------
	// XMI
	// ---------------------------------------------------------------------

	/** The baseuri is on the exported package, the root of the file. */
	@ParameterizedTest(name = "Add package names: {0}")
	@ValueSource(booleans = { false, true })
	public void onTheRootOfAnXMISchema(boolean packageNames) throws Exception {
		Set<String> uris = uris(xmi("FlatExtensionExport.xmi", "http://example.org/flat#", "http://example.org/flat/#"),
				packageNames);
		for (String name : new String[] { "Widget", "Widget.size", "WidgetKind.big", "Widget.Gadgets" })
			assertTrue(uris.contains("http://example.org/flat/" + name), name);
		assertNoStrayHash(uris);
	}

	/** The baseuri is on packages, and on classes that the extensions shadow. */
	@Test
	public void onPackagesAndClassesOfAnXMISchema() throws Exception {
		Path schema = xmi("European_Extensions.xmi", "http://iec.ch/TC57/CIM100-European#", "http://example.org/eu/#");
		String text = Files.readString(schema, StandardCharsets.ISO_8859_1);
		Files.writeString(schema, text.replace(TestProjects.CIM100 + "<", "http://example.org/cim/#<"),
				StandardCharsets.ISO_8859_1);
		Set<String> uris = uris(schema, false);
		assertTrue(uris.contains("http://example.org/eu/BoundaryPoint"), "class in a tagged package");
		assertTrue(uris.contains("http://example.org/cim/IdentifiedObject"), "tagged class");
		assertNoStrayHash(uris);
	}

	// ---------------------------------------------------------------------
	// EA project files
	// ---------------------------------------------------------------------

	/** The CGMES schema with no .namespaces file, which would take precedence over the tags. */
	@ParameterizedTest(name = "Add package names: {0}")
	@ValueSource(booleans = { false, true })
	public void inAnEAProject(boolean packageNames) throws Exception {
		Path schema = schemaFile(TestProjects.CGMES_SCHEMA + ".qea");
		Path archive = TestProjects.repositoryRoot().resolve(CGMES_ZIP);
		assumeTrue(Files.isRegularFile(archive), "test files not found: " + CGMES_ZIP);
		try (ZipFile zip = new ZipFile(archive.toFile());
				InputStream in = zip.getInputStream(zip.getEntry(TestProjects.CGMES_SCHEMA + ".qea"))) {
			Files.copy(in, schema);
		}
		try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + schema.toAbsolutePath())) {
			int pkg = id(db, "select o.Object_ID from t_object o join t_package p on o.ea_guid = p.ea_guid "
					+ "where p.Name = 'Wires' and o.Object_Type = 'Package'");
			int attribute = id(db, "select a.ID from t_attribute a join t_object o on a.Object_ID = o.Object_ID "
					+ "where o.Name = 'IdentifiedObject' and a.Name = 'mRID'");
			int association = id(db, "select c.Connector_ID from t_connector c join t_object s "
					+ "on c.Start_Object_ID = s.Object_ID join t_object e on c.End_Object_ID = e.Object_ID "
					+ "where 'Terminal' in (s.Name, e.Name) and 'ConductingEquipment' in (s.Name, e.Name) "
					+ "and c.Connector_Type in ('Association', 'Aggregation')");
			tag(db, "t_objectproperties (Object_ID, Property, Value, ea_guid)", pkg, "http://example.org/wires/#");
			tag(db, "t_attributetag (ElementID, Property, VALUE, ea_guid)", attribute, "http://example.org/attr/#");
			tag(db, "t_connectortag (ElementID, Property, VALUE, ea_guid)", association, "http://example.org/assoc/#");
		}

		Set<String> uris = uris(schema, packageNames);

		assertTrue(uris.contains("http://example.org/wires/ACLineSegment"), "class in a tagged package");
		assertTrue(uris.contains("http://example.org/attr/IdentifiedObject.mRID"), "tagged attribute");
		assertTrue(uris.contains("http://example.org/assoc/Terminal.ConductingEquipment"), "tagged association");
		assertFalse(uris.stream().anyMatch(uri -> uri.matches("http://example\\.org/(wires|attr|assoc)/#.*")));
	}

	private static int id(Connection db, String query) throws Exception {
		try (Statement statement = db.createStatement(); ResultSet result = statement.executeQuery(query)) {
			assertTrue(result.next(), query);
			return result.getInt(1);
		}
	}

	private static void tag(Connection db, String table, int owner, String namespace) throws Exception {
		try (PreparedStatement insert = db.prepareStatement("insert into " + table + " values (?, 'baseuri', ?, ?)")) {
			insert.setInt(1, owner);
			insert.setString(2, namespace);
			insert.setString(3, "{SlashBaseURITest-" + owner + "}");
			insert.executeUpdate();
		}
	}
}
