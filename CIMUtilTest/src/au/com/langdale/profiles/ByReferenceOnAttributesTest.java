/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;

import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.profiles.ProfileClass.PropertyInfo;
import au.com.langdale.profiles.ProfileModel.NaturalNode.ElementNode;
import au.com.langdale.profiles.ProfileModel.ReferenceNode;
import au.com.langdale.profiles.ProfileUtility.PropertySpec;

/**
 * Tests that the byreference stereotype, where it is left on an attribute, does
 * not make the attribute a reference (issue #462). It must neither give the
 * attribute the reference icon in the profile editor's outline, nor reach the
 * legacy RDFS output, while an association that carries it is still a
 * reference in both.
 * 
 * The ProfileP1 profiles that CIMTool 1.9.7, 2.3.1 and 2.4.0 saved carry
 * byreference on the association 'EndDeviceInfo' and on attributes whose types
 * are an enumeration ('kind') and a compound ('mainAddress' in the 1.9.7
 * profile, 'electronicAddress' in the others), as those releases left it.
 */
public class ByReferenceOnAttributesTest {

	/** The only association in ProfileP1. */
	private static final String ASSOCIATION = TestProjects.CIM100 + "EndDevice.EndDeviceInfo";

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void onlyAnAssociationCarryingByReferenceShowsTheReferenceIcon(String release) throws Exception {
		ProfileModel tree = new ProfileModel();
		tree.setOntModel(TestProjects.profileP1(release));
		tree.setBackgroundModel(TestProjects.sampleSchema());

		Map<String, Boolean> icons = new TreeMap<>();
		for (Object type : tree.getRoot().getChildren())
			for (Object child : ((Node) type).getChildren())
				if (child instanceof ElementNode && ((ElementNode) child).isReference())
					icons.put(((ElementNode) child).getBaseProperty().getURI(),
							((ElementNode) child).getIconClass() == ReferenceNode.class);

		assertCarriedOnAttributesAndAnAssociation(icons);
		icons.forEach((property, reference) -> assertEquals(property.equals(ASSOCIATION), reference, property));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void onlyAnAssociationCarryingByReferenceIsAReferenceInTheLegacyRdfs(String release) throws Exception {
		OntModel profile = TestProjects.profileP1(release);
		OntModel full = Composition.merge(profile, TestProjects.sampleSchema());
		String namespace = profile.getValidOntology().getURI() + "#";

		Map<String, Boolean> specs = new TreeMap<>();
		for (ResIterator it = profile.listSubjectsWithProperty(RDF.type, OWL.Class); it.hasNext();) {
			OntResource clss = it.nextResource();
			if (clss.isAnon() || !clss.getURI().startsWith(namespace))
				continue;
			ProfileClass profileClass = new ProfileClass(full.createResource(clss.asNode()), namespace);
			for (Iterator<?> props = profileClass.getProperties(); props.hasNext();) {
				PropertyInfo info = profileClass.getPropertyInfo((OntResource) props.next());
				ProfileClass range = info.getProperty().isDatatypeProperty() ? null : info.createProfileClass();
				if (range != null && range.isReference())
					specs.put(info.getProperty().getURI(), new PropertySpec(info, range).reference);
			}
		}

		assertCarriedOnAttributesAndAnAssociation(specs);
		specs.forEach((property, reference) -> assertEquals(property.equals(ASSOCIATION), reference, property));
	}

	/**
	 * Guards against a test that passes because it found nothing: the fixture must
	 * carry byreference on the association and on at least one attribute.
	 */
	private static void assertCarriedOnAttributesAndAnAssociation(Map<String, Boolean> carriers) {
		assertTrue(carriers.containsKey(ASSOCIATION), "byreference on the association, found " + carriers.keySet());
		assertTrue(carriers.size() > 1, "byreference on an attribute, found " + carriers.keySet());
	}
}
