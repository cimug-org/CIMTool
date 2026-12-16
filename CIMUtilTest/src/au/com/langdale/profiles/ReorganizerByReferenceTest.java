/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.UML;

/**
 * Tests the byreference stereotype in the profile that each of the three
 * Repair and Reorganize options writes (issue #462). With the option
 * 'Stereotype all associations as By Reference' checked, only associations are
 * set by reference. With it unchecked, an association keeps the byreference
 * stereotype it carries, and an attribute loses one that an earlier release
 * left on it, since byreference applies to associations only.
 * 
 * Each case runs on the ProfileP1 profiles that CIMTool 1.9.7, 2.3.1 and 2.4.0
 * saved, which carry byreference on the association 'EndDeviceInfo' and on
 * attributes whose types are an enumeration ('kind') and a compound
 * ('mainAddress' in the 1.9.7 profile, 'electronicAddress' in the others).
 */
public class ReorganizerByReferenceTest {

	private static OntModel schema;

	@BeforeAll
	static void loadSchema() throws Exception {
		schema = TestProjects.sampleSchema();
	}

	static Stream<Arguments> cases() {
		Stream.Builder<Arguments> cases = Stream.builder();
		for (String release : new String[] { "1.9.7", "2.3.1", "2.4.0" })
			for (String option : new String[] { "plain", "schema", "profile" })
				for (boolean byReference : new boolean[] { true, false })
					cases.add(Arguments.of(release, option, byReference));
		return cases.build();
	}

	@ParameterizedTest(name = "{0} {1} reorganize, by reference {2}")
	@MethodSource("cases")
	public void onlyAnAssociationIsByReferenceAfterAReorganize(String release, String option, boolean byReference)
			throws Exception {
		OntModel profile = TestProjects.profileP1(release);
		Reorganizer reorganizer = option.equals("plain") ? new Reorganizer(profile, schema, byReference)
				: option.equals("schema") ? new SchemaReorganizer(profile, schema, byReference)
						: new ProfileReorganizer(profile, schema, byReference);
		reorganizer.run();
		OntModel result = reorganizer.getResult();

		assertTrue(byReference(result, "EndDevice", "EndDevice.EndDeviceInfo"), "the association EndDeviceInfo");
		assertFalse(byReference(result, "EndDevice", "Asset.kind"), "the enumeration attribute kind");
		if (release.equals("1.9.7"))
			assertFalse(byReference(result, "Location", "Location.mainAddress"), "the compound attribute mainAddress");
		else
			assertFalse(byReference(result, "EndDevice", "Asset.electronicAddress"),
					"the compound attribute electronicAddress");
	}

	private static boolean byReference(OntModel profile, String owner, String property) {
		return TestProjects.range(profile, owner, property).hasProperty(UML.hasStereotype, UML.byreference);
	}
}
