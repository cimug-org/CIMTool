/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test.headless;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.QualifiedName;
import org.eclipse.jface.preference.IPreferenceStore;

import com.hp.hpl.jena.graph.Node;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.project.GlobalPreferencesExporter;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Settings;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.WorkspaceTest;
import au.com.langdale.kena.OntModel;

/**
 * A namespace ending in "/#" is read as one ending in "/" (issue #377): in a
 * project's settings, in the workspace preferences, in the preferences exported
 * to a project, and in the OWL and mapping files of the Schema folder. Reading a
 * setting or preference never changes what is stored.
 */
public class SlashNamespaceSettingsTests extends WorkspaceTest {

	private static final String STRAY = "http://example.com/slash/#";
	private static final String SLASH = "http://example.com/slash/";
	private static final String HASH = "http://example.com/hash#";

	private static final QualifiedName[] SETTINGS = { Info.SCHEMA_NAMESPACE, Info.PROFILE_NAMESPACE,
			Info.INSTANCE_NAMESPACE };
	private static final QualifiedName[] PREFERENCES = { Info.SCHEMA_NAMESPACE, Info.PROFILE_NAMESPACE,
			Info.INSTANCE_NAMESPACE, Info.MAPPING_NAMESPACE };

	private IPreferenceStore store;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		workspace.run(Task.createProject(project, null), monitor);
		store = CIMToolPlugin.getDefault().getPreferenceStore();
	}

	@Override
	protected void tearDown() throws Exception {
		for (QualifiedName preference : PREFERENCES)
			store.setToDefault(preference.getLocalName());
		super.tearDown();
	}

	public final void testSettings() throws Exception {
		Settings settings = CIMToolPlugin.getSettings();
		IFile file = Info.getSchemaFolder(project).getFile("Test.xmi");
		for (QualifiedName setting : SETTINGS) {
			settings.putSetting(file, setting, STRAY);
			assertEquals(setting.getLocalName(), SLASH, settings.getSetting(file, setting));
			settings.putSetting(file, setting, HASH);
			assertEquals(setting.getLocalName(), HASH, settings.getSetting(file, setting));
		}
	}

	public final void testPreferences() throws Exception {
		for (QualifiedName preference : PREFERENCES) {
			store.setValue(preference.getLocalName(), STRAY);
			assertEquals(preference.getLocalName(), SLASH, Info.getPreference(preference));
			assertEquals("stored value unchanged", STRAY, store.getString(preference.getLocalName()));
			store.setValue(preference.getLocalName(), HASH);
			assertEquals(preference.getLocalName(), HASH, Info.getPreference(preference));
		}
	}

	public final void testPreferencesExportedToAProject() throws Exception {
		for (QualifiedName preference : PREFERENCES)
			store.setValue(preference.getLocalName(), STRAY);

		GlobalPreferencesExporter.exportGlobalPreferencesToAllOpenProjects();
		assertExported("written when CIMTool starts");

		workspace.run(Task.saveGlobalBuilderPreferences(project), monitor);
		assertExported("written when preferences are saved");
	}

	private void assertExported(String message) throws Exception {
		try (InputStream in = Info.getGlobalPreferences(project).getContents(true)) {
			String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			assertTrue(message, content.contains("\"" + SLASH + "\""));
			assertFalse(message, content.contains(STRAY));
		}
	}

	public final void testOWLSchemaFile() throws Exception {
		OntModel model = parse("Widgets.owl", "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"\n"
				+ "    xmlns:owl=\"http://www.w3.org/2002/07/owl#\">\n" //
				+ "  <owl:Class rdf:about=\"" + STRAY + "Widget\"/>\n</rdf:RDF>\n");
		assertTrue("class in the slash namespace", model.createResource(SLASH + "Widget").isClass());
		assertFalse("class in the old namespace", mentions(model, STRAY + "Widget"));
	}

	/** A "Superclass" mapping holds no more than this one statement. */
	public final void testMappingFile() throws Exception {
		OntModel model = parse("Test.mapping-ttl", "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n" //
				+ "<" + STRAY + "Widget> rdfs:subClassOf <" + HASH + "Thing> .\n");
		assertTrue("class in the slash namespace", mentions(model, SLASH + "Widget"));
		assertFalse("class in the old namespace", mentions(model, STRAY + "Widget"));
	}

	private OntModel parse(String name, String content) throws Exception {
		IFile file = Info.getSchemaFolder(project).getFile(name);
		file.create(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)), true, monitor);
		return Task.parse(file);
	}

	private static boolean mentions(OntModel model, String uri) {
		return model.getGraph().contains(Node.createURI(uri), Node.ANY, Node.ANY);
	}
}
