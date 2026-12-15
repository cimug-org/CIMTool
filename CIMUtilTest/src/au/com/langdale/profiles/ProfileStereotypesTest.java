/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.xmi.UML;

/**
 * Tests for ProfileStereotypes, which determines which stereotypes a user can
 * set on an element of a profile (issue #458). The profile editor and the
 * reorganizers both use it, so each kind of element the editor can select is
 * checked against every stereotype CIMTool knows. An association whose range
 * has no owl:unionOf, anonymous classes, attributes whose range lacks the
 * attribute stereotype, attributes whose type is a compound, and clearing a
 * stereotype set where it does not belong are covered too (issue #462).
 */
public class ProfileStereotypesTest {

	private static final String NS = "http://example.com/profile#";
	private static final String EXTENSION = "http://example.com/extensions#Reviewed";
	private static final Set<String> NO_EXTENSIONS = Collections.emptySet();

	/** Settable on every kind of element except the root of the profile. */
	private static final String[] COMMON = { "base", "extendedby", "extension", "hideondiagrams", "preserve", "union",
			"xsdelement" };

	private final OntModel model = ModelFactory.createMem();

	@Test
	public void theRootOfTheProfile() {
		OntResource root = model.createIndividual("http://example.com/profile", model.createResource(OWL.Ontology.getURI()));
		assertEquals(names("hideondiagrams"), editable(root));
	}

	@Test
	public void aTopLevelClass() {
		assertEquals(names(COMMON, "concrete", "description", "xsdattributegroup"), editable(model.createClass(NS + "Class")));
	}

	@Test
	public void aTopLevelEnumeration() {
		assertEquals(names(COMMON, "codelist"), editable(stereotyped(model.createClass(NS + "Kind"), UML.enumeration)));
	}

	@Test
	public void aTopLevelCompound() {
		assertEquals(names(COMMON), editable(stereotyped(model.createClass(NS + "Compound"), UML.compound)));
	}

	@Test
	public void anAssociation() {
		OntResource association = model.createClass();
		association.addProperty(OWL.unionOf, model.createResource(NS + "members"));
		assertEquals(names(COMMON, "byreference"), editable(association));
	}

	@Test
	public void anAssociationWithoutAUnion() {
		// an anonymous class that is the target of an owl:allValuesFrom restriction,
		// with no owl:unionOf, as an association added on its own or rewritten by a
		// reorganize has (issue #462)
		OntResource association = model.createClass();
		association.addSuperClass(model.createClass(NS + "Target"));
		restrictTo(association);
		assertEquals(names(COMMON, "byreference"), editable(association));
	}

	@Test
	public void anAssociationAddedOnItsOwnIsAnAssociation() {
		// added to a profile class without the classes it refers to, as the
		// 'Add/Remove' tab's single-arrow button does (issue #462)
		String schema = "http://example.com/schema#";
		OntModel base = ModelFactory.createMem();
		OntResource owner = base.createClass(schema + "Owner");
		OntResource target = base.createClass(schema + "Target");
		OntResource prop = base.createObjectProperty(schema + "Owner.Target");
		prop.addDomain(owner);
		prop.addRange(target);
		prop.convertToFunctionalProperty();
		model.createIndividual("http://example.com/profile", model.createResource(OWL.Ontology.getURI()));
		OntModel full = Composition.merge(model, base);
		Refactory refactory = new Refactory(model, full);
		ProfileClass profile = new ProfileClass(refactory.createProfileClass(full.createResource(schema + "Owner"), false),
				refactory.getNamespace());
		OntResource range = profile.createAllValuesFrom(full.createResource(schema + "Owner.Target"),
				new SelectionOptions());
		assertFalse(range.hasProperty(OWL.unionOf), "the range has no owl:unionOf");
		assertEquals(names(COMMON, "byreference"), editable(range));
	}

	@Test
	public void aNamedClassThatIsTheTargetOfARestrictionIsStillATopLevelClass() {
		// (issue #462)
		OntResource clss = model.createClass(NS + "Class");
		restrictTo(clss);
		assertEquals(names(COMMON, "concrete", "description", "xsdattributegroup"), editable(clss));
	}

	@Test
	public void anAnonymousClassBeneathAnAssociation() {
		// created with 'Create a local, anonymous profile class'; never concrete (issue #462)
		OntResource anonymous = model.createClass();
		anonymous.addSuperClass(model.createClass(NS + "Target"));
		assertEquals(names(COMMON), editable(anonymous));
	}

	@Test
	public void anAnonymousEnumerationBeneathAnAttribute() {
		// a local enumeration restricting the literals of an attribute takes the
		// codelist stereotype, like any enumeration (issue #462)
		OntResource anonymous = stereotyped(model.createClass(), UML.enumeration);
		anonymous.addSuperClass(model.createClass(NS + "Kind"));
		assertEquals(names(COMMON, "codelist"), editable(anonymous));
	}

	@Test
	public void anAttributeWithoutTheAttributeStereotypeIsStillAnAttribute() {
		// a range added by an earlier release carries the enumeration or compound
		// stereotype but not the attribute stereotype; in either form it gets the
		// same answer as the range of an attribute that carries it (issue #462)
		for (com.hp.hpl.jena.graph.FrontsNode type : new com.hp.hpl.jena.graph.FrontsNode[] { UML.enumeration,
				UML.compound }) {
			OntResource current = stereotyped(stereotyped(model.createClass(), UML.attribute), type);
			restrictTo(current);

			OntResource union = stereotyped(model.createClass(), type);
			union.addProperty(OWL.unionOf, model.createResource(NS + "members"));
			restrictTo(union);
			assertEquals(editable(current), editable(union), type.asNode().getLocalName() + " in the union form");

			OntResource reorganized = stereotyped(model.createClass(), type);
			restrictTo(reorganized);
			assertEquals(editable(current), editable(reorganized), type.asNode().getLocalName() + " without a union");
		}
	}

	@Test
	public void anEnumerationAttributeWithoutTheAttributeStereotypeTakesXsdAttribute() {
		// (issue #462)
		OntResource range = stereotyped(model.createClass(), UML.enumeration);
		range.addProperty(OWL.unionOf, model.createResource(NS + "members"));
		restrictTo(range);
		assertEquals(names(COMMON, "xsdattribute"), editable(range));
	}

	@Test
	public void anAttributeWhoseTypeIsAPrimitiveThatIsTheTargetOfARestriction() {
		// (issue #462)
		OntResource datatype = model.createIndividual(RDFS.Datatype);
		restrictTo(datatype);
		assertEquals(names(COMMON, "xsdattribute"), editable(datatype));
	}

	@Test
	public void aStereotypeSetWhereItDoesNotBelongCanBeCleared() {
		// (issue #462)
		OntResource anonymous = stereotyped(model.createClass(), UML.concrete);
		assertEquals(names(COMMON, "concrete"), editable(anonymous));

		OntResource reorganized = stereotyped(model.createClass(), UML.description);
		restrictTo(reorganized);
		assertEquals(names(COMMON, "byreference", "description"), editable(reorganized));

		OntResource union = stereotyped(model.createClass(), UML.xsdattributegroup);
		union.addProperty(OWL.unionOf, model.createResource(NS + "members"));
		assertEquals(names(COMMON, "byreference", "xsdattributegroup"), editable(union));

		OntResource enumeration = stereotyped(
				stereotyped(stereotyped(model.createClass(), UML.attribute), UML.enumeration), UML.codelist);
		assertEquals(names(COMMON, "codelist", "xsdattribute"), editable(enumeration));

		OntResource compound = stereotyped(stereotyped(stereotyped(model.createClass(), UML.attribute), UML.compound),
				UML.byreference);
		assertEquals(names(COMMON, "byreference"), editable(compound));
	}

	@Test
	public void aStereotypeThatCannotBeSetCannotBeClearedEither() {
		// (issue #462)
		OntResource attribute = stereotyped(stereotyped(model.createClass(), UML.attribute), UML.enumeration);
		assertFalse(ProfileStereotypes.isEditable(attribute, UML.enumeration.getURI(), NO_EXTENSIONS));
		OntResource clss = model.createClass(NS + "Class");
		clss.addProperty(UML.hasStereotype, model.createResource(UML.NS + "european"));
		assertFalse(ProfileStereotypes.isEditable(clss, UML.NS + "european", NO_EXTENSIONS));
	}

	@Test
	public void anAttributeWhoseTypeIsAPrimitive() {
		assertEquals(names(COMMON, "xsdattribute"), editable(model.createIndividual(RDFS.Datatype)));
	}

	@Test
	public void anAttributeWhoseTypeIsAClass() {
		OntResource attribute = stereotyped(model.createClass(), UML.attribute);
		assertEquals(names(COMMON, "byreference", "codelist", "xsdattribute"), editable(attribute));
	}

	@Test
	public void aNamedClassWithAStrayAttributeStereotypeIsStillATopLevelClass() {
		// an earlier reorganize left the attribute stereotype on some named classes (issue #462)
		OntResource enumeration = stereotyped(stereotyped(model.createClass(NS + "Kind"), UML.enumeration),
				UML.attribute);
		assertEquals(names(COMMON, "codelist"), editable(enumeration));
		OntResource clss = stereotyped(model.createClass(NS + "Class"), UML.attribute);
		assertEquals(names(COMMON, "concrete", "description", "xsdattributegroup"), editable(clss));
	}

	@Test
	public void anAttributeWhoseTypeIsACompound() {
		// a compound is embedded in full, is not an enumeration, and cannot be held
		// by an XML Schema attribute (issue #462)
		OntResource attribute = stereotyped(stereotyped(model.createClass(), UML.attribute), UML.compound);
		assertEquals(names(COMMON), editable(attribute));
	}

	@Test
	public void anAttributeWhoseTypeIsAnEnumeration() {
		// an XML Schema attribute can hold an enumeration; the codelist stereotype
		// is set on the enumeration (issue #462)
		OntResource attribute = stereotyped(stereotyped(model.createClass(), UML.attribute), UML.enumeration);
		assertEquals(names(COMMON, "xsdattribute"), editable(attribute));
	}

	@Test
	public void aStereotypeCIMToolDoesNotKnowIsNotEditable() {
		// for example a namespace stereotype of the schema, such as European
		assertFalse(ProfileStereotypes.isEditable(model.createClass(NS + "Class"), UML.NS + "european", NO_EXTENSIONS));
	}

	@Test
	public void aStereotypeOfTheProjectsExtensionsFileIsEditableOnEveryElement() {
		Set<String> extensions = Collections.singleton(EXTENSION);
		assertTrue(ProfileStereotypes.isEditable(model.createClass(NS + "Class"), EXTENSION, extensions));
		assertTrue(ProfileStereotypes.isEditable(model.createIndividual(RDFS.Datatype), EXTENSION, extensions));
		assertTrue(ProfileStereotypes.isEditable(null, EXTENSION, extensions));
		assertTrue(ProfileStereotypes.isEditableOnNamedClass(true, false, EXTENSION, extensions));
		assertFalse(ProfileStereotypes.isEditable(model.createClass(NS + "Class"), EXTENSION, NO_EXTENSIONS));
	}

	@Test
	public void nothingIsEditableWithoutAnElement() {
		for (String name : UML.stereotypes.keySet())
			assertFalse(ProfileStereotypes.isEditable(null, UML.stereotypes.get(name).getURI(), NO_EXTENSIONS), name);
	}

	@Test
	public void aNamedClassDescribedByItsKindGivesTheSameAnswerAsTheClassItself() {
		for (boolean enumeration : new boolean[] { false, true })
			for (boolean compound : new boolean[] { false, true }) {
				OntResource clss = model.createClass(NS + "Named" + enumeration + compound);
				if (enumeration)
					stereotyped(clss, UML.enumeration);
				if (compound)
					stereotyped(clss, UML.compound);
				for (String name : UML.stereotypes.keySet()) {
					String uri = UML.stereotypes.get(name).getURI();
					assertEquals(ProfileStereotypes.isEditable(clss, uri, NO_EXTENSIONS),
							ProfileStereotypes.isEditableOnNamedClass(enumeration, compound, uri, NO_EXTENSIONS),
							name + ", enumeration " + enumeration + ", compound " + compound);
				}
			}
	}

	/** The known stereotypes, by the names they are registered under, that a user can set on an element. */
	private Set<String> editable(OntResource subject) {
		Set<String> result = new TreeSet<String>();
		for (String name : UML.stereotypes.keySet())
			if (ProfileStereotypes.isEditable(subject, UML.stereotypes.get(name).getURI(), NO_EXTENSIONS))
				result.add(name);
		return result;
	}

	/** Make an element the target of an owl:allValuesFrom restriction, as the range of a property. */
	private void restrictTo(OntResource range) {
		model.createAllValuesFromRestriction(null, model.createObjectProperty(NS + "Owner.property"), range);
	}

	private static OntResource stereotyped(OntResource subject, com.hp.hpl.jena.graph.FrontsNode stereotype) {
		subject.addProperty(UML.hasStereotype, stereotype);
		return subject;
	}

	private static Set<String> names(String... names) {
		return new TreeSet<String>(Arrays.asList(names));
	}

	private static Set<String> names(String[] common, String... more) {
		Set<String> result = names(common);
		result.addAll(Arrays.asList(more));
		return result;
	}
}
