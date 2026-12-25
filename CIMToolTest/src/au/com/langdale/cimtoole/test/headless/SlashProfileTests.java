/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test.headless;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.eclipse.core.resources.IFile;

import com.hp.hpl.jena.graph.Node;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.WorkspaceTest;
import au.com.langdale.kena.OntModel;
import au.com.langdale.validation.ProfileValidator;

/**
 * A profile that refers to a schema term by the address it had when its
 * namespace ended in "/#" is read as referring to the term the schema now has,
 * and the new address is stored when the profile is saved. A new profile declares
 * the schema's namespace as it is, whether it ends in "/" or "#" (issue #377).
 */
public class SlashProfileTests extends WorkspaceTest {

	private static final String RDF_START = "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"\n"
			+ "    xmlns:rdfs=\"http://www.w3.org/2000/01/rdf-schema#\"\n"
			+ "    xmlns:owl=\"http://www.w3.org/2002/07/owl#\">\n";

	private static final String SCHEMA = RDF_START //
			+ "  <owl:Ontology rdf:about=\"http://example.com/slash/\"/>\n"
			+ "  <owl:Class rdf:about=\"http://example.com/slash/Widget\"><rdfs:label>Widget</rdfs:label></owl:Class>\n"
			+ "  <owl:DatatypeProperty rdf:about=\"http://example.com/slash/Widget.size\">\n"
			+ "    <rdfs:label>size</rdfs:label>\n"
			+ "    <rdfs:domain rdf:resource=\"http://example.com/slash/Widget\"/>\n"
			+ "    <rdfs:range rdf:resource=\"http://www.w3.org/2001/XMLSchema#string\"/>\n"
			+ "  </owl:DatatypeProperty>\n</rdf:RDF>\n";

	private static final String HEADER = "  <owl:Ontology rdf:about=\"http://example.com/Profile\">\n"
			+ "    <rdfs:label>Profile</rdfs:label>\n"
			+ "    <owl:imports rdf:resource=\"http://example.com/slash\"/>\n  </owl:Ontology>\n";

	private static final String CLASS = "  <owl:Class rdf:about=\"http://example.com/Profile#Widget\">\n"
			+ "    <rdfs:label>Widget</rdfs:label>\n"
			+ "    <rdfs:subClassOf rdf:resource=\"http://example.com/slash/#Widget\"/>\n"
			+ "    <rdfs:subClassOf><owl:Restriction>\n"
			+ "      <owl:onProperty rdf:resource=\"http://example.com/slash/#Widget.size\"/>\n"
			+ "      <owl:minCardinality rdf:datatype=\"http://www.w3.org/2001/XMLSchema#int\">1</owl:minCardinality>\n"
			+ "    </owl:Restriction></rdfs:subClassOf>\n  </owl:Class>\n";

	private static final String PROFILE = RDF_START + HEADER + CLASS + "</rdf:RDF>\n";

	private IFile profile;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		workspace.run(Task.createProject(project, null), monitor);
		create(Info.getSchemaFolder(project).getFile("Schema.owl"), SCHEMA);
		profile = Info.getProfilesFolder(project).getFile("Profile.owl");
	}

	public final void testProfileModel() throws Exception {
		create(profile, PROFILE);

		assertCorrected(Task.getProfileModel(profile));

		OntModel cached = CIMToolPlugin.getCache().getOntologyWait(profile);
		assertTrue("the cached model is unchanged", mentions(cached, "http://example.com/slash/#Widget"));
		assertEquals("the file is unchanged", PROFILE, read(profile));
	}

	/** A profile with no header is given one, and is corrected as well. */
	public final void testProfileModelWithoutAHeader() throws Exception {
		create(profile, RDF_START + CLASS + "</rdf:RDF>\n");
		OntModel model = Task.getProfileModel(profile);
		assertNotNull("header", model.getValidOntology());
		assertCorrected(model);
	}

	public final void testSave() throws Exception {
		create(profile, PROFILE);
		workspace.run(Task.saveProfile(profile, Task.getProfileModel(profile)), monitor);
		assertStoredCorrected();
	}

	public final void testImport() throws Exception {
		File external = File.createTempFile("SlashProfile", ".owl");
		try {
			Files.write(external.toPath(), PROFILE.getBytes(StandardCharsets.UTF_8));
			workspace.run(Task.importProfile(profile, external.getAbsolutePath()), monitor);
		} finally {
			external.delete();
		}
		assertStoredCorrected();
	}

	public final void testConsistencyCheck() throws Exception {
		create(profile, PROFILE);
		assertTrue("the old addresses are errors",
				hasErrors(CIMToolPlugin.getCache().getOntologyWait(profile)));
		assertFalse("the profile as it is read has none", hasErrors(Task.getProfileModel(profile)));
	}

	public final void testNewProfileForASlashSchema() throws Exception {
		assertDeclaredInANewProfile("http://example.com/slash/");
	}

	public final void testNewProfileForAHashSchema() throws Exception {
		String content = SCHEMA.replace("<owl:Ontology rdf:about=\"http://example.com/slash/\"/>",
				"<owl:Ontology rdf:about=\"http://example.com/hash\"/>")
				.replace("http://example.com/slash/", "http://example.com/hash#");
		Info.getSchemaFolder(project).getFile("Schema.owl")
				.setContents(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)), true, false, monitor);
		assertDeclaredInANewProfile("http://example.com/hash#");
	}

	// ---------------------------------------------------------------------

	/** The prefix is read from the file, because a model parsed from it does not hold it. */
	private void assertDeclaredInANewProfile(String namespace) throws Exception {
		workspace.run(Task.createProfile(profile, "http://example.com/Profile#", "Profile"), monitor);
		String owl = read(profile);
		assertTrue(owl, owl.contains("xmlns:cim=\"" + namespace + "\""));
	}

	private boolean hasErrors(OntModel model) throws Exception {
		ProfileValidator validator = new ProfileValidator(model, Task.getBackgroundModel(profile));
		validator.run();
		return validator.hasErrors();
	}

	private static void assertCorrected(OntModel model) {
		assertTrue("class", mentions(model, "http://example.com/slash/Widget"));
		assertTrue("attribute", mentions(model, "http://example.com/slash/Widget.size"));
		assertTrue("import", mentions(model, "http://example.com/slash/"));
		assertFalse("old class", mentions(model, "http://example.com/slash/#Widget"));
		assertFalse("old attribute", mentions(model, "http://example.com/slash/#Widget.size"));
		assertFalse("old import", mentions(model, "http://example.com/slash"));
	}

	private void assertStoredCorrected() throws Exception {
		assertCorrected(Task.parse(profile));
		assertFalse("no address in the old form", read(profile).contains("/#"));
	}

	private void create(IFile file, String content) throws Exception {
		file.create(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)), true, monitor);
	}

	private static String read(IFile file) throws Exception {
		try (InputStream in = file.getContents(true)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** Tests whether a statement has this address as its object. */
	private static boolean mentions(OntModel model, String uri) {
		return model.getGraph().contains(Node.ANY, Node.ANY, Node.createURI(uri));
	}
}
