/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test.headless;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.ProjectTest;

/**
 * The namespace entered when a schema file is imported is recorded for the file
 * as it is stored in the project's Schema folder (issue #467).
 *
 * <ul>
 * <li>A file whose name contains spaces is stored with underscores in their
 * place, and the namespace is recorded under that stored name, not under the
 * name chosen in the wizard.</li>
 * <li>The stored file then reads its schema in that namespace, not in the
 * workspace default.</li>
 * <li>A file whose name has no spaces is recorded as before.</li>
 * </ul>
 */
public class SchemaImportNamespaceTests extends ProjectTest {

	/** A namespace that differs from the workspace default schema namespace. */
	private static final String STORED_NS = "http://example.com/stored#";

	private static final String NAME_WITH_SPACES = "cim 11 combined.xmi";
	private static final String STORED_NAME = "cim_11_combined.xmi";
	private static final String NAME_WITHOUT_SPACES = "cim11combined.xmi";

	/** A folder of source files to import, outside the workspace. */
	private Path source;
	private IFolder schemaFolder;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		source = Paths.get(getSamplesFolder(), "schema-import-namespace");
		Files.createDirectories(source);
		schemaFolder = Info.getSchemaFolder(project);
	}

	/** Imports a copy of the sample XMI schema, named as given, with the given namespace. */
	private void importSchema(String name, String namespace) throws Exception {
		Path xmi = Files.copy(Paths.get(getSamplesFolder(), SAMPLE_SCHEMA_XMI), source.resolve(name),
				StandardCopyOption.REPLACE_EXISTING);
		Task.importSchema(schemaFolder.getFile(name), xmi.toString(), namespace, MERGE_SHADOW_EXTENSIONS,
				SELF_HEAL_ON_IMPORT).run(monitor);
	}

	private static String recordedNamespace(IFile file) {
		return CIMToolPlugin.getSettings().getSetting(file, Info.SCHEMA_NAMESPACE);
	}

	public final void testNamespaceRecordedForStoredName() throws Exception {
		importSchema(NAME_WITH_SPACES, STORED_NS);

		IFile stored = schemaFolder.getFile(STORED_NAME);
		assertTrue("schema file stored with underscores", stored.exists());
		assertEquals("namespace recorded for the stored file", STORED_NS, recordedNamespace(stored));
		assertNull("namespace recorded under the name with spaces",
				recordedNamespace(schemaFolder.getFile(NAME_WITH_SPACES)));
	}

	public final void testStoredFileReadsInRecordedNamespace() throws Exception {
		assertFalse("test namespace differs from the workspace default",
				STORED_NS.equals(Info.getPreference(Info.SCHEMA_NAMESPACE)));

		importSchema(NAME_WITH_SPACES, STORED_NS);

		assertEquals("namespace the stored file is read in", STORED_NS,
				Info.getSchemaNamespace(schemaFolder.getFile(STORED_NAME)));
	}

	public final void testNamespaceRecordedForNameWithoutSpaces() throws Exception {
		importSchema(NAME_WITHOUT_SPACES, STORED_NS);

		IFile stored = schemaFolder.getFile(NAME_WITHOUT_SPACES);
		assertTrue("schema file stored under its own name", stored.exists());
		assertEquals("namespace recorded for the file", STORED_NS, recordedNamespace(stored));
	}
}
