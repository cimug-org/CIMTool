/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.project;

import java.util.Arrays;

import au.com.langdale.profiles.SchemaMerger;
import au.com.langdale.profiles.SchemaMerger.Problem;
import au.com.langdale.profiles.SchemaMerger.ProblemType;
import au.com.langdale.profiles.SchemaMerger.SchemaFile;
import junit.framework.TestCase;

/**
 * Tests for the remedy text of the base CIM schema markers
 * ({@link SchemaMergeMarkers#message}): each names the control or file that
 * resolves the problem (issue #391). The test is in the markers' package
 * because the method is private to it. It needs no workspace.
 */
public class SchemaMergeMarkersTest extends TestCase {

	private static final String CIM = "http://iec.ch/TC57/CIM100#";
	private static final String EU = "http://iec.ch/TC57/CIM100-European#";
	private static final String LABEL = "\"" + SchemaMerger.BASE_SCHEMA_PROPERTY_LABEL + "\"";

	private static SchemaFile file(String name, String namespace, boolean flagged) {
		return new SchemaFile(name, null, namespace, flagged);
	}

	private static String message(ProblemType type, SchemaFile... files) {
		for (Problem problem : SchemaMerger.selectBase(Arrays.asList(files)).getProblems())
			if (problem.getType() == type)
				return SchemaMergeMarkers.message(problem);
		fail("no " + type + " problem");
		return null;
	}

	public void testAnIgnoredFlagIsUntickedOnTheFilesPage() {
		String message = message(ProblemType.IGNORED_BASE_FLAG, file("A.eap", CIM, false), file("B.xmi", EU, true));
		assertTrue(message,
				message.contains("Untick " + LABEL + " on the file's Properties page, or use Quick Fix on this problem."));
	}

	public void testAFlagOnAMappingFileIsRemovedFromTheSettingsFile() {
		String message = message(ProblemType.IGNORED_MAPPING_BASE_FLAG, file("A.xmi", CIM, false),
				file("Mappings.mapping-owl", null, true));
		assertTrue(message, message.contains("Use Quick Fix on this problem, or remove tool:canonical_schema"));
		assertTrue(message, message.contains(".cimtool-settings"));
		assertFalse("a mapping file has no schema Properties page", message.contains("Properties page"));
	}

	public void testSeveralFlagsAreUntickedOnAllButOne() {
		String message = message(ProblemType.MULTIPLE_BASE_SCHEMAS, file("A.xmi", CIM, true), file("B.xmi", EU, true));
		assertTrue(message, message.contains(
				"Untick " + LABEL + " on the Properties page of all but one of them, or use Quick Fix on this problem."));
	}

	public void testNoBaseIsTickedOnTheBase() {
		String message = message(ProblemType.NO_BASE_SCHEMA, file("A.xmi", "http://example.com/a#", false),
				file("B.xmi", EU, false));
		assertTrue(message, message.contains("Tick " + LABEL
				+ " on the Properties page of the schema file that is the base, or use Quick Fix on this problem."));
	}

	public void testOnlyMappingFilesHaveNoQuickFix() {
		String message = message(ProblemType.NO_BASE_SCHEMA, file("Mappings.mapping-owl", null, false));
		assertTrue(message, message.contains("on the Properties page of the schema file that is the base."));
		assertFalse(message, message.contains("Quick Fix"));
	}
}
