/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import au.com.langdale.cimutil.test.ProfileEditorSteps;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Option;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.xmi.UML;

/**
 * Tests that the options to set properties by reference apply the byreference
 * stereotype to associations only, and never to attributes, whatever their
 * type (issue #462).
 * 
 * The 'Add/Remove' tab's option is checked in RDFS profiles made here, on the
 * CGMES CIM17 schema's 'Asset', with its compound attribute
 * 'electronicAddress' and its enumeration attribute 'kind', and on the
 * association 'EndDeviceInfo' of 'EndDevice', each added with the tab's two add
 * buttons: on its own, or together with the class it refers to. The Repair and
 * Reorganize wizard's option is checked on the ProfileP1 profiles that CIMTool
 * 1.9.7, 2.3.1 and 2.4.0 saved.
 */
public class ProfileClassByReferenceTest {

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	public void anAttributeWhoseTypeIsACompoundIsNotSetByReference(boolean withClass) throws Exception {
		assertFalse(addByReference("Asset.electronicAddress", withClass).hasProperty(UML.hasStereotype, UML.byreference));
	}

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	public void anAttributeWhoseTypeIsAnEnumerationIsNotSetByReference(boolean withClass) throws Exception {
		assertFalse(addByReference("Asset.kind", withClass).hasProperty(UML.hasStereotype, UML.byreference));
	}

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	public void anAssociationIsSetByReference(boolean withClass) throws Exception {
		assertTrue(addByReference("EndDevice.EndDeviceInfo", withClass).hasProperty(UML.hasStereotype, UML.byreference));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void theRepairAndReorganizeOptionSetsOnlyAssociationsByReference(String release) throws Exception {
		OntModel profile = TestProjects.profileP1(release);
		OntModel full = Composition.merge(profile, TestProjects.sampleSchema());
		new Refactory(profile, full).setByReference();

		assertTrue(byReference(full, "EndDevice", "EndDevice.EndDeviceInfo"), "the association EndDeviceInfo");
		assertFalse(byReference(full, "EndDevice", "Asset.kind"), "the enumeration attribute kind");
		if (release.equals("1.9.7"))
			assertFalse(byReference(full, "Location", "Location.mainAddress"), "the compound attribute mainAddress");
		else {
			assertFalse(byReference(full, "EndDevice", "Asset.electronicAddress"), "the compound attribute electronicAddress");
			assertFalse(byReference(full, "ElectronicAddress", "ElectronicAddress.email1"), "the primitive attribute email1");
		}
	}

	/**
	 * Adds a property to a profile with the by-reference option ticked, and
	 * returns its range in the profile.
	 */
	private static OntResource addByReference(String property, boolean withClass) throws Exception {
		String owner = property.substring(0, property.indexOf('.'));
		ProfileEditorSteps editor = new ProfileEditorSteps(TestProjects.emptyProfile("http://example.com/profile#"),
				TestProjects.sampleSchema());
		editor.add(TestProjects.CIM100 + owner).select(owner);
		if (withClass)
			editor.addWithMembers(TestProjects.CIM100 + property, Option.BY_REFERENCE);
		else
			editor.add(TestProjects.CIM100 + property, Option.BY_REFERENCE);
		return TestProjects.range(editor.profile(), owner, property);
	}

	private static boolean byReference(OntModel profile, String owner, String property) {
		return TestProjects.range(profile, owner, property).hasProperty(UML.hasStereotype, UML.byreference);
	}
}
