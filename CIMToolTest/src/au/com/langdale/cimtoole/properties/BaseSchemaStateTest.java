/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.properties;

import java.util.Arrays;
import java.util.List;

import au.com.langdale.cimtoole.properties.BaseSchemaState.Action;
import au.com.langdale.cimtoole.properties.BaseSchemaState.Row;
import au.com.langdale.profiles.SchemaMerger.SchemaFile;
import junit.framework.TestCase;

/**
 * Tests for {@link BaseSchemaState}: the base CIM schema checkbox on a schema
 * file's Properties page (issue #391). Each test is one state of the checkbox:
 * whether it is ticked and editable, its hint, and what Apply does. The test is
 * in the page's package because the class is private to it. It needs no
 * workspace.
 */
public class BaseSchemaStateTest extends TestCase {

	private static final String CIM = "http://iec.ch/TC57/CIM100#";
	private static final String EU = "http://iec.ch/TC57/CIM100-European#";
	private static final String EXT = "http://example.com/ext#";

	private static SchemaFile file(String name, String namespace, boolean flagged) {
		return new SchemaFile(name, null, namespace, flagged);
	}

	private static BaseSchemaState decide(String fileName, SchemaFile... files) {
		List<SchemaFile> list = Arrays.asList(files);
		return BaseSchemaState.decide(list, fileName);
	}

	private static void assertCheckbox(BaseSchemaState state, Row row, boolean checked, boolean enabled) {
		assertEquals("row", row, state.getRow());
		assertEquals("checked", checked, state.isChecked());
		assertEquals("enabled", enabled, state.isEnabled());
	}

	public void testTheBaseIsTickedAndGreyed() {
		BaseSchemaState state = decide("A.xmi", file("A.xmi", CIM, true), file("B.xmi", EU, false));
		assertCheckbox(state, Row.BASE, true, false);
		assertEquals("This file is the project's base CIM schema. To change it, use another schema file's Properties.",
				state.getHint());
		assertEquals(Action.KEEP, state.getAction(true));
	}

	/**
	 * Several unflagged schema files have no base, whatever their namespaces: no
	 * namespace selects the base (Reference D-42).
	 */
	public void testSeveralUnflaggedFilesHaveNoBase() {
		BaseSchemaState state = decide("A.xmi", file("A.xmi", CIM, false), file("B.xmi", EU, false));
		assertCheckbox(state, Row.NO_BASE, false, true);
		assertNull(state.getBase());
	}

	public void testTheOnlySchemaFileIsTheBase() {
		BaseSchemaState state = decide("B.xmi", file("B.xmi", EXT, false));
		assertCheckbox(state, Row.ONLY_FILE, true, false);
		assertEquals("The only schema file of a project is its base CIM schema.", state.getHint());
	}

	public void testAMappingFileDoesNotCountAsASecondSchemaFile() {
		BaseSchemaState state = decide("B.xmi", file("B.xmi", EXT, false),
				file("Mappings.mapping-owl", null, false));
		assertCheckbox(state, Row.ONLY_FILE, true, false);
	}

	public void testAFileBesideAnEAProjectFileIsGreyed() {
		BaseSchemaState state = decide("B.xmi", file("A.eap", CIM, false), file("B.xmi", EU, false));
		assertCheckbox(state, Row.BESIDE_EA_FILE, false, false);
		assertEquals("The project's Enterprise Architect project file is always its base CIM schema.",
				state.getHint());
		assertEquals(Action.KEEP, state.getAction(true));
	}

	public void testAnotherBaseCanBeReplaced() {
		BaseSchemaState state = decide("B.xmi", file("A.xmi", CIM, true), file("B.xmi", EU, false));
		assertCheckbox(state, Row.ANOTHER_BASE, false, true);
		assertEquals("The project already has a base CIM schema; ticking this replaces it.", state.getHint());
		assertEquals(Action.MAKE_BASE, state.getAction(true));
		assertTrue("ticked: confirm replacing A", state.needsConfirmation(true));
		assertEquals(Action.KEEP, state.getAction(false));
		assertFalse(state.needsConfirmation(false));
		assertEquals("Make:\n   B.xmi\nthe project's base CIM schema in place of:\n   A.xmi\n\n"
				+ "The project's schema namespace will become the new file's namespace, "
				+ "and all profiles will be rebuilt.", state.getConfirmation());
	}

	public void testWithNoBaseAFileCanBecomeTheBase() {
		BaseSchemaState state = decide("B.xmi", file("A.xmi", EXT, false), file("B.xmi", EU, false));
		assertCheckbox(state, Row.NO_BASE, false, true);
		assertEquals("The project has no base CIM schema yet.", state.getHint());
		assertEquals(Action.MAKE_BASE, state.getAction(true));
		assertFalse("nothing to replace", state.needsConfirmation(true));
	}

	public void testTwoEAProjectFilesGreyEveryFile() {
		SchemaFile[] files = { file("A.eap", CIM, false), file("B.qea", CIM, false), file("C.xmi", EU, true) };
		for (String name : new String[] { "A.eap", "B.qea", "C.xmi" }) {
			BaseSchemaState state = decide(name, files);
			assertCheckbox(state, Row.TWO_EA_FILES, false, false);
			assertEquals("Remove all but one Enterprise Architect project file from the project.", state.getHint());
		}
	}

	public void testAStrayFlagBesideAnEAProjectFileCanBeCleared() {
		BaseSchemaState state = decide("B.xmi", file("A.eap", CIM, false), file("B.xmi", EU, true));
		assertCheckbox(state, Row.STRAY_FLAG_BESIDE_EA_FILE, true, true);
		assertEquals("This file is marked as the base CIM schema, but another file is the base; clear this.",
				state.getHint());
		assertEquals(Action.CLEAR_FLAG, state.getAction(false));
		assertFalse("no confirmation to clear a flag", state.needsConfirmation(false));
		assertEquals(Action.KEEP, state.getAction(true));
	}

	public void testOneOfSeveralFlagsCanBeCleared() {
		BaseSchemaState state = decide("B.xmi", file("A.xmi", CIM, true), file("B.xmi", EU, true));
		assertCheckbox(state, Row.STRAY_FLAG_AMONG_SEVERAL, true, true);
		assertEquals("Several files are marked as the base CIM schema; clear all but one.", state.getHint());
		assertEquals(Action.CLEAR_FLAG, state.getAction(false));
	}

	public void testAnUnflaggedFileBesideSeveralFlagsCanBecomeTheBase() {
		BaseSchemaState state = decide("C.xmi", file("A.xmi", CIM, true), file("B.xmi", EU, true),
				file("C.xmi", EXT, false));
		assertCheckbox(state, Row.NO_BASE, false, true);
		assertEquals(Action.MAKE_BASE, state.getAction(true));
	}
}
