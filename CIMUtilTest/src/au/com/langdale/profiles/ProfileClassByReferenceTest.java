/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.graph.FrontsNode;
import com.hp.hpl.jena.vocabulary.OWL;

import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.xmi.UML;

/**
 * Tests that the 'Add/Remove' tab's option to set the selected associations
 * by reference applies the byreference stereotype to associations only, and
 * not to attributes whose type is an enumeration or compound (issue #462).
 *
 * The schema has a class 'Owner' with an attribute of the compound 'Address',
 * an attribute of the enumeration 'Kind', and an association to 'Target'. Each
 * is added the way the tab's two add buttons add it: on its own, or together
 * with the class it refers to.
 */
public class ProfileClassByReferenceTest {

	private static final String SCHEMA = "http://example.com/schema#";

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	public void anAttributeWhoseTypeIsACompoundIsNotSetByReference(boolean withClass) {
		assertFalse(addByReference("Owner.address", withClass).hasProperty(UML.hasStereotype, UML.byreference));
	}

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	public void anAttributeWhoseTypeIsAnEnumerationIsNotSetByReference(boolean withClass) {
		assertFalse(addByReference("Owner.kind", withClass).hasProperty(UML.hasStereotype, UML.byreference));
	}

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	public void anAssociationIsSetByReference(boolean withClass) {
		assertTrue(addByReference("Owner.Target", withClass).hasProperty(UML.hasStereotype, UML.byreference));
	}

	/**
	 * Adds a property of 'Owner' to a profile with the by-reference option
	 * checked, and returns its range in the profile.
	 */
	private static OntResource addByReference(String property, boolean withClass) {
		OntModel schema = ModelFactory.createMem();
		OntResource owner = schemaClass(schema, "Owner");
		property(schema, "Owner.address", owner, schemaClass(schema, "Address", UML.compound), UML.attribute);
		property(schema, "Owner.kind", owner, schemaClass(schema, "Kind", UML.enumeration), UML.attribute);
		property(schema, "Owner.Target", owner, schemaClass(schema, "Target"), UML.aggregateOf);

		OntModel profile = ModelFactory.createMem();
		profile.createIndividual("http://example.com/profile", profile.createResource(OWL.Ontology.getURI()));
		OntModel full = Composition.merge(profile, schema);
		Refactory refactory = new Refactory(profile, full);
		ProfileClass profileClass = new ProfileClass(
				refactory.createProfileClass(full.createResource(SCHEMA + "Owner"), false), refactory.getNamespace());
		SelectionOptions options = new SelectionOptions(SelectionOption.ByReference);
		OntResource prop = full.createResource(SCHEMA + property);
		profileClass.createAllValuesFrom(prop, options);
		if (withClass)
			refactory.createDefaultRange(profileClass, prop, options);

		for (ResIterator it = profile.listSubjectsWithProperty(OWL.onProperty, profile.createResource(SCHEMA + property)); it
				.hasNext();) {
			OntResource range = it.nextResource().getResource(OWL.allValuesFrom);
			if (range != null)
				return range;
		}
		throw new AssertionError("the profile restricts the range of " + property);
	}

	private static OntResource schemaClass(OntModel schema, String name, FrontsNode... stereotypes) {
		OntResource clss = schema.createClass(SCHEMA + name);
		clss.addLabel(name, null);
		for (FrontsNode stereotype : stereotypes)
			clss.addProperty(UML.hasStereotype, stereotype);
		return clss;
	}

	/** A single-valued property, with the stereotype a schema import records for it. */
	private static void property(OntModel schema, String name, OntResource domain, OntResource range,
			FrontsNode stereotype) {
		OntResource prop = schema.createObjectProperty(SCHEMA + name);
		prop.addLabel(name.substring(name.indexOf('.') + 1), null);
		prop.addDomain(domain);
		prop.addRange(range);
		prop.convertToFunctionalProperty();
		prop.addProperty(UML.hasStereotype, stereotype);
	}
}
