/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.vocabulary.OWL;

import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.xmi.UML;

/**
 * Tests that the options to set properties by reference apply the byreference
 * stereotype to associations only, and never to attributes, whatever their
 * type (issue #462).
 * 
 * The 'Add/Remove' tab's option is checked on the CGMES CIM17 schema's
 * 'EndDevice', with its compound attribute 'electronicAddress', its enumeration
 * attribute 'kind' and its association 'EndDeviceInfo', each added the way the
 * tab's two add buttons add it: on its own, or together with the class it
 * refers to. The Repair and Reorganize wizard's option is checked on the
 * ProfileP1 profiles that CIMTool 1.9.7, 2.3.1 and 2.4.0 saved.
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
	 * Adds a property of 'EndDevice' to a profile with the by-reference option
	 * checked, and returns its range in the profile.
	 */
	private static OntResource addByReference(String property, boolean withClass) throws Exception {
		OntModel profile = ModelFactory.createMem();
		profile.createIndividual("http://example.com/profile", profile.createResource(OWL.Ontology.getURI()));
		OntModel full = Composition.merge(profile, TestProjects.sampleSchema());
		Refactory refactory = new Refactory(profile, full);
		ProfileClass profileClass = new ProfileClass(
				refactory.createProfileClass(full.createResource(TestProjects.CIM100 + "EndDevice"), false),
				refactory.getNamespace());
		SelectionOptions options = new SelectionOptions(SelectionOption.ByReference);
		OntResource prop = full.createResource(TestProjects.CIM100 + property);
		profileClass.createAllValuesFrom(prop, options);
		if (withClass)
			refactory.createDefaultRange(profileClass, prop, options);
		for (ResIterator it = profile.listSubjectsWithProperty(OWL.onProperty,
				profile.createResource(TestProjects.CIM100 + property)); it.hasNext();) {
			OntResource range = it.nextResource().getResource(OWL.allValuesFrom);
			if (range != null)
				return range;
		}
		throw new AssertionError("the profile restricts the range of " + property);
	}

	private static boolean byReference(OntModel profile, String owner, String property) {
		return TestProjects.range(profile, owner, property).hasProperty(UML.hasStereotype, UML.byreference);
	}
}
