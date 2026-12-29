/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hp.hpl.jena.graph.FrontsNode;

import au.com.langdale.cimutil.test.ProfileEditorSteps;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Option;
import au.com.langdale.cimutil.test.ProfileStepResults;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.UML;

/**
 * Tests that 'Repair and remap profile to schema' keeps the stereotypes set in an
 * XSD profile, each on the element it was set on (issue #494).
 *
 * <p>
 * An XSD profile is made with the steps of the profile editor, against a small
 * schema with the CIM 16 namespace, and remapped to the same schema with the
 * CIM 17 namespace (CIM100). The profile has the stereotypes that are used only
 * in XSD and JSON Schema profiles, which the Reorganise options are not for.
 * </p>
 */
class RemapperStereotypeTest {

	private static final String CIM16 = "http://iec.ch/TC57/2013/CIM-schema-cim16#";
	private static final String CIM100 = TestProjects.CIM100;

	@Test
	void theStereotypesOfAnXsdProfileStayOnTheirElements(@TempDir Path before, @TempDir Path after) throws Exception {
		ProfileEditorSteps editor = new ProfileEditorSteps(TestProjects.emptyProfile("http://example.com/Remapped#"),
				TestProjects.stepsSchema(before, CIM16));
		editor.add(Arrays.asList(CIM16 + "EndDevice", CIM16 + "EndDeviceFunction"), Option.CONCRETE);
		editor.add(CIM16 + "EndDeviceKind");
		set(editor.select("EndDevice"), UML.xsdattributegroup, UML.hideOnDiagrams);
		set(editor.select("EndDeviceKind"), UML.codelist, UML.hideOnDiagrams);

		editor.select("EndDevice").add(Arrays.asList(CIM16 + "EndDevice.isVirtual", CIM16 + "EndDevice.kind",
				CIM16 + "EndDevice.EndDeviceFunctions"));
		set(editor.select("EndDevice", "isVirtual"), UML.xsdattribute);
		set(editor.select("EndDevice", "kind"), UML.xmlelement);
		editor.select("EndDevice", "kind").addLocalClass(CIM16 + "EndDeviceKind");
		set(editor.select("EndDevice", "kind", "EndDeviceKind"), UML.codelist);
		editor.select("EndDevice", "EndDeviceFunctions").add(CIM16 + "EndDeviceFunction");
		set(editor, UML.preserve, UML.byreference);
		editor.save();

		OntModel profile = editor.profile();
		new Remapper(profile, TestProjects.stepsSchema(after, CIM100)).run();

		assertEquals(Arrays.asList(
				"EndDevice  stereotype uml:concrete",
				"EndDevice  stereotype uml:hideondiagrams",
				"EndDevice  stereotype uml:xsdattributegroup",
				"EndDevice / cim:EndDevice.EndDeviceFunctions  stereotype uml:byreference",
				"EndDevice / cim:EndDevice.EndDeviceFunctions  stereotype uml:preserve",
				"EndDevice / cim:EndDevice.isVirtual  stereotype uml:attribute",
				"EndDevice / cim:EndDevice.isVirtual  stereotype uml:xsdattribute",
				"EndDevice / cim:EndDevice.kind  stereotype uml:attribute",
				"EndDevice / cim:EndDevice.kind  stereotype uml:enumeration",
				"EndDevice / cim:EndDevice.kind  stereotype uml:xsdelement",
				"EndDevice / cim:EndDevice.kind / local cim:EndDeviceKind  stereotype uml:codelist",
				"EndDevice / cim:EndDevice.kind / local cim:EndDeviceKind  stereotype uml:enumeration",
				"EndDeviceFunction  stereotype uml:concrete",
				"EndDeviceKind  stereotype uml:codelist",
				"EndDeviceKind  stereotype uml:enumeration",
				"EndDeviceKind  stereotype uml:hideondiagrams"),
				stereotypes(profile));
		assertTrue(ProfileStepResults.lines(profile).contains("EndDevice  schema class cim:EndDevice"),
				"the profile refers to the schema with the CIM 17 namespace");
	}

	private static void set(ProfileEditorSteps editor, FrontsNode... stereotypes) {
		for (FrontsNode stereotype : stereotypes)
			editor.stereotype(stereotype.asNode().getURI(), true);
	}

	/** Each stereotype in the profile, with the element that has it. */
	private static List<String> stereotypes(OntModel profile) {
		return ProfileStepResults.lines(profile).stream().filter(line -> line.contains("  stereotype "))
				.collect(Collectors.toList());
	}
}
