/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test.headless;

import java.io.InputStream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.jobs.Job;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.CopyBuildlet;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.ProjectTest;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.OntModel;
import au.com.langdale.profiles.SchemaMerger;

/**
 * Every file in a project's Schema folder that the merged schema includes,
 * mapping definitions among them, counts as a schema change for the builder.
 * Adding, changing or removing such a file rebuilds the profile artifacts and
 * refreshes the merged schema export, as a change to a primary schema file
 * does. The merged schema export itself never causes another rebuild, even
 * when it is written into the Schema folder. A build that starts before the
 * schema is merged again in the background still builds from the current
 * schema files.
 */
public class SchemaContributionTests extends ProjectTest {

	private static final String MAPPING = "TestMappings.mapping-ttl";
	private static final String MAPPING_NS = "http://example.com/mapping#";
	private static final String CHANGED_MAPPING_NS = "http://example.com/changed-mapping#";
	private static final String OTHER_NS = "http://example.com/not-a-schema-file#";
	private static final String MAPPING_ENVELOPE = "Mappings";
	private static final String MERGED_SCHEMA = "schema.merged-owl";

	private static final CopyBuildlet TTL = new CopyBuildlet(Format.TURTLE.toFormat(), "ttl");

	private IFolder schemaFolder;
	private IFile mapping;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		schemaFolder = Info.getSchemaFolder(project);
		mapping = schemaFolder.getFile(MAPPING);
	}

	public final void testMappingFilesContribute() {
		assertTrue("Turtle mapping", Info.contributesToSchema(schemaFolder.getFile("a.mapping-ttl")));
		assertTrue("RDF/XML mapping", Info.contributesToSchema(schemaFolder.getFile("a.mapping-owl")));
	}

	/**
	 * A file in a folder beneath the Schema folder does not contribute, whatever
	 * its extension (issue #394).
	 */
	public final void testFilesInSubfoldersOfSchemaDoNotContribute() {
		IFolder sub = schemaFolder.getFolder("sub");
		assertFalse("mapping in a subfolder", Info.contributesToSchema(sub.getFile("a.mapping-ttl")));
		assertFalse("XMI schema in a subfolder", Info.contributesToSchema(sub.getFile("a.xmi")));
		assertFalse("file in the import reports folder",
				Info.contributesToSchema(schemaFolder.getFolder(".import-reports").getFile("a.owl")));
	}

	public final void testPrimarySchemaFilesContribute() {
		assertTrue("XMI schema", Info.contributesToSchema(schemaFolder.getFile("a.xmi")));
		assertTrue("OWL schema", Info.contributesToSchema(schemaFolder.getFile("a.owl")));
		assertTrue("EA project", Info.contributesToSchema(schemaFolder.getFile("a.qea")));
	}

	/** An N3 file is a schema file, as the merge reads it (issue #394). */
	public final void testN3SchemaFilesContribute() {
		assertTrue("N3 schema", Info.contributesToSchema(schemaFolder.getFile("a.n3")));
	}

	/**
	 * A file in the Schema folder that is not a schema file does not contribute,
	 * even when CIMTool can parse it elsewhere, such as builder output or a repair
	 * or diagnostic file (issue #394).
	 */
	public final void testOtherFilesInSchemaDoNotContribute() {
		for (String name : new String[] { "a.simple-owl", "a.repair", "a.diagnostic", "a.namespaces", "a.annotation",
				".cimtool-settings", ".sparx-ea-style.puml" })
			assertFalse(name, Info.contributesToSchema(schemaFolder.getFile(name)));
	}

	public final void testFilesOutsideSchemaDoNotContribute() {
		assertFalse("profile", Info.contributesToSchema(profile));
		assertFalse("merged schema export at the project root",
				Info.contributesToSchema(project.getFile(MERGED_SCHEMA)));
		assertFalse("merged schema export in the Schema folder",
				Info.contributesToSchema(schemaFolder.getFile(MERGED_SCHEMA)));
		assertFalse("Schema folder", Info.contributesToSchema(schemaFolder));
		assertFalse("file that is not parsed", Info.contributesToSchema(schemaFolder.getFile("readme.txt")));
	}

	public final void testAddingMappingRebuildsArtifacts() throws CoreException {
		buildProject(MERGED_SCHEMA);
		Stamps before = new Stamps();
		createMapping(MAPPING_NS);
		build();
		before.assertRebuilt();
	}

	public final void testChangingMappingRebuildsArtifacts() throws CoreException {
		buildProject(MERGED_SCHEMA);
		createMapping(MAPPING_NS);
		build();
		Stamps before = new Stamps();
		createMapping(CHANGED_MAPPING_NS);
		build();
		before.assertRebuilt();
	}

	public final void testRemovingMappingRebuildsArtifacts() throws CoreException {
		buildProject(MERGED_SCHEMA);
		createMapping(MAPPING_NS);
		build();
		Stamps before = new Stamps();
		mapping.delete(true, monitor);
		build();
		before.assertRebuilt();
	}

	/**
	 * The merged schema includes a mapping file in the Schema folder but not an
	 * OWL file there whose extension is not a schema extension. Both are written
	 * by CIMTool's mapping writer, so they differ only in their extension
	 * (issue #394).
	 */
	public final void testOnlySchemaFilesAreMerged() throws Exception {
		setupSchema();
		workspace.run(Task.createMappings(schemaFolder.getFile("Other.simple-owl"), OTHER_NS, MAPPING_ENVELOPE),
				monitor);
		createMapping(MAPPING_NS);
		OntModel merged = CIMToolPlugin.getCache().getMergedOntologyWait(schemaFolder);
		assertTrue("mapping file merged", declaresOntology(merged, MAPPING_NS));
		assertFalse("other file not merged", declaresOntology(merged, OTHER_NS));
	}

	/**
	 * A build that starts before a mapping file just added is merged in the
	 * background writes the mapping into the merged schema export (issue #410).
	 */
	public final void testExportIncludesAMappingAddedJustBeforeTheBuild() throws CoreException {
		buildProject(MERGED_SCHEMA);
		Job.getJobManager().suspend();
		try {
			createMapping(MAPPING_NS);
			build();
		} finally {
			Job.getJobManager().resume();
		}
		assertTrue("mapping in the export", declaresOntology(export(), MAPPING_NS));
	}

	/**
	 * A build that starts before a mapping file just changed is parsed again in
	 * the background writes the changed mapping into the merged schema export
	 * (issue #410).
	 */
	public final void testExportReflectsAMappingChangedJustBeforeTheBuild() throws CoreException {
		buildProject(MERGED_SCHEMA);
		createMapping(MAPPING_NS);
		build();
		Job.getJobManager().suspend();
		try {
			createMapping(CHANGED_MAPPING_NS);
			build();
		} finally {
			Job.getJobManager().resume();
		}
		OntModel export = export();
		assertTrue("changed mapping in the export", declaresOntology(export, CHANGED_MAPPING_NS));
		assertFalse("previous mapping not in the export", declaresOntology(export, MAPPING_NS));
	}

	/**
	 * The schema that a profile is built against, read before a mapping file just
	 * added is merged in the background, includes the mapping file, and the
	 * choice of the base CIM schema is made on the current files (issue #410).
	 */
	public final void testProfilesAreBuiltAgainstTheCurrentSchema() throws CoreException {
		buildProject(MERGED_SCHEMA);
		Job.getJobManager().suspend();
		try {
			createMapping(MAPPING_NS);
			assertTrue("mapping in the profile's schema",
					declaresOntology(Task.getBackgroundModel(profile), MAPPING_NS));
			assertNotNull("base CIM schema chosen",
					CIMToolPlugin.getCache().getSchemaMergeWait(schemaFolder).getBase());
		} finally {
			Job.getJobManager().resume();
		}
	}

	/**
	 * A mapping file in a folder beneath the Schema folder is not merged, while
	 * one in the Schema folder itself is (issue #394).
	 */
	public final void testSchemaFilesInSubfoldersAreNotMerged() throws Exception {
		setupSchema();
		IFolder old = schemaFolder.getFolder("Old");
		old.create(true, true, monitor);
		workspace.run(Task.createMappings(old.getFile("Old.mapping-ttl"), OTHER_NS, MAPPING_ENVELOPE), monitor);
		createMapping(MAPPING_NS);
		OntModel merged = CIMToolPlugin.getCache().getMergedOntologyWait(schemaFolder);
		assertTrue("mapping file in the Schema folder merged", declaresOntology(merged, MAPPING_NS));
		assertFalse("mapping file in a subfolder not merged", declaresOntology(merged, OTHER_NS));
	}

	public final void testMergedOutputInSchemaFolderDoesNotRebuildAgain() throws CoreException {
		buildProject("Schema/" + MERGED_SCHEMA);
		assertTrue("merged schema written", schemaFolder.getFile(MERGED_SCHEMA).exists());
		build();
		long artifact = artifact().getModificationStamp();
		build();
		assertEquals("profile artifact left alone", artifact, artifact().getModificationStamp());
	}

	/**
	 * The merged schema export of a project with a mapping file takes the base CIM
	 * schema's ontology, not the mapping's, as its default namespace (issue #391).
	 */
	public final void testMergedSchemaExportWithAMappingHasTheBaseNamespace() throws Exception {
		buildProject(MERGED_SCHEMA);
		createMapping(MAPPING_NS);
		build();
		String base = CIMToolPlugin.getCache().getMergedOntologyWait(schemaFolder).getValidOntology().getURI();
		assertEquals(base + "#", defaultNamespace(project.getFile(MERGED_SCHEMA)));
		assertFalse("not the mapping's namespace", MAPPING_NS.equals(base + "#"));
	}

	/**
	 * A merged schema export, which declares the base's header and the mapping's,
	 * imported as the only schema file of a project, is accepted as its base CIM
	 * schema with no problem, and gives the same ontology (issue #391).
	 */
	public final void testMergedSchemaExportIsAcceptedAsABaseSchema() throws Exception {
		buildProject(MERGED_SCHEMA);
		createMapping(MAPPING_NS);
		build();
		String base = CIMToolPlugin.getCache().getMergedOntologyWait(schemaFolder).getValidOntology().getURI();
		java.io.File copy = java.io.File.createTempFile("merged", ".owl");
		copy.deleteOnExit();
		java.nio.file.Files.copy(project.getFile(MERGED_SCHEMA).getLocation().toFile().toPath(), copy.toPath(),
				java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		workspace.run(Task.removeSchema(schema), monitor);
		mapping.delete(true, monitor);
		IFile merged = schemaFolder.getFile("Merged.owl");
		workspace.run(Task.importSchema(merged, copy.getAbsolutePath(), base + "#", MERGE_SHADOW_EXTENSIONS,
				SELF_HEAL_ON_IMPORT), monitor);
		SchemaMerger.Result result = CIMToolPlugin.getCache().getSchemaMergeWait(schemaFolder);
		assertEquals(merged.getName(), result.getBase().getName());
		assertTrue(result.getProblems().toString(), result.getProblems().isEmpty());
		assertEquals(base, CIMToolPlugin.getCache().getMergedOntologyWait(schemaFolder).getValidOntology().getURI());
	}

	/**
	 * Imports the schema and a profile that has the Turtle builder enabled, sets
	 * the merged schema export, and runs a full build.
	 */
	private void buildProject(String mergedSchemaPath) throws CoreException {
		setupSchema();
		setupProfile();
		OntModel model = Task.getProfileModel(profile);
		TTL.setFlagged(model, true);
		workspace.run(Task.saveProfile(profile, model), monitor);
		Info.putProperty(project, Info.MERGED_SCHEMA_PATH, mergedSchemaPath);
		workspace.build(IncrementalProjectBuilder.FULL_BUILD, monitor);
		assertTrue("profile artifact built", artifact().exists());
		assertTrue("merged schema built", project.getFile(mergedSchemaPath).exists());
	}

	/**
	 * The default namespace the file's root element declares. Read from the XML,
	 * since a parsed model does not keep the file's namespace prefixes.
	 */
	private static String defaultNamespace(IFile file) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		try (InputStream in = file.getContents()) {
			return factory.newDocumentBuilder().parse(in).getDocumentElement().lookupNamespaceURI(null);
		}
	}

	/** Reads the merged schema export written by the build. */
	private OntModel export() throws CoreException {
		return Task.parse(project.getFile(MERGED_SCHEMA));
	}

	/** Returns true if the model declares the ontology named by the namespace. */
	private static boolean declaresOntology(OntModel model, String namespace) {
		String uri = namespace.substring(0, namespace.length() - 1);
		return model.getGraph().contains(Node.createURI(uri), RDF.type.asNode(), OWL.Ontology.asNode());
	}

	private void createMapping(String namespace) throws CoreException {
		workspace.run(Task.createMappings(mapping, namespace, MAPPING_ENVELOPE), monitor);
	}

	private void build() throws CoreException {
		workspace.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, monitor);
	}

	private IFile artifact() {
		return getRelated(TTL.getFileExt());
	}

	/**
	 * The modification stamps of the profile artifact and the merged schema
	 * export, taken before a change, to show that both were written again.
	 */
	private class Stamps {
		private final IFile merged = project.getFile(MERGED_SCHEMA);
		private final long artifactStamp = artifact().getModificationStamp();
		private final long mergedStamp = merged.getModificationStamp();

		void assertRebuilt() {
			assertTrue("profile artifact rebuilt", artifact().getModificationStamp() != artifactStamp);
			assertTrue("merged schema refreshed", merged.getModificationStamp() != mergedStamp);
		}
	}
}
