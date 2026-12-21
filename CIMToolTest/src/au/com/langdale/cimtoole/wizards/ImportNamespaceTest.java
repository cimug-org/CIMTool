/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.wizards;

import junit.framework.TestCase;

/**
 * Tests for {@link ImportNamespace}: the Namespace URI field of the schema
 * import wizard (issue #391). The test is in the wizard's package because the
 * class is private to it. It needs no workspace.
 */
public class ImportNamespaceTest extends TestCase {

	private static final String CIM = "http://iec.ch/TC57/CIM100#";
	private static final String EU = "http://iec.ch/TC57/CIM100-European#";
	private static final String TYPED = "http://example.com/ext#";

	public void testAReimportTakesTheFilesOwnNamespace() {
		assertEquals(CIM, ImportNamespace.afterTargetChange(CIM, "", ""));
	}

	public void testAReimportOfAFileWithoutANamespaceStartsEmpty() {
		assertEquals("", ImportNamespace.afterTargetChange(null, "", ""));
	}

	public void testANewFileStartsEmpty() {
		assertEquals("", ImportNamespace.afterTargetChange(null, "", ""));
	}

	public void testAValueTheUserTypedIsKept() {
		assertNull(ImportNamespace.afterTargetChange(CIM, TYPED, ""));
		assertNull(ImportNamespace.afterTargetChange(null, TYPED, CIM));
	}

	public void testAFilledValueIsClearedForANewFile() {
		assertEquals("", ImportNamespace.afterTargetChange(null, CIM, CIM));
	}

	public void testAFilledValueIsReplacedForAnotherReimport() {
		assertEquals(EU, ImportNamespace.afterTargetChange(EU, CIM, CIM));
	}

	public void testAnEmptyFieldAsksForANamespace() {
		assertEquals(ImportNamespace.PROMPT, ImportNamespace.validate(""));
	}

	public void testANamespaceIsAccepted() {
		assertNull(ImportNamespace.validate(CIM));
	}

	public void testAMalformedNamespaceIsRejected() {
		assertNotNull(ImportNamespace.validate("CIM100"));
		assertFalse(ImportNamespace.PROMPT.equals(ImportNamespace.validate("CIM100")));
	}
}
