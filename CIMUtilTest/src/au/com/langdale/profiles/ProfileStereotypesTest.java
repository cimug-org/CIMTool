/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.xmi.UML;

/**
 * Tests for ProfileStereotypes, which determines which stereotypes a user can
 * set on an element of a profile (issue #458). The profile editor and the
 * reorganizers both use it, so each kind of element the editor can select is
 * checked against every stereotype CIMTool knows. The rules under test are
 * tabulated in the Javadoc of ProfileStereotypes.
 * 
 * The attributes and associations are those of the ProfileP1 profiles that
 * CIMTool 1.9.7, 2.3.1 and 2.4.0 saved, merged with the CGMES CIM17 schema
 * they were built against, so that each release's form of a property's range
 * is checked. An association, whether or not its range lists its classes in
 * an owl:unionOf, anonymous classes, attributes whose type is a compound or
 * enumeration, and clearing a stereotype set where it does not belong are
 * covered too (issue #462).
 */
public class ProfileStereotypesTest {

	private static final String NS = "http://example.com/profile#";
	private static final String EXTENSION = "http://example.com/extensions#Reviewed";
	private static final Set<String> NO_EXTENSIONS = Collections.emptySet();

	/** Settable on every kind of element, the root of the profile included. */
	private static final String[] COMMON = { "hideondiagrams" };

	/** The stereotypes of the schema's UML that the import acts on, which a profile never takes. */
	private static final com.hp.hpl.jena.graph.FrontsNode[] SCHEMA_ONLY = { UML.base, UML.union, UML.extendedBy,
			UML.extension };

	/**
	 * The second table in the Javadoc of ProfileStereotypes, row by row: for each
	 * user stereotype, whether it can be set on the root of the profile, a
	 * top-level class, enumeration and compound, an anonymous class beneath an
	 * association, the local anonymous enumeration beneath an attribute, an
	 * association, an attribute whose type is a primitive or an enumeration, and
	 * an attribute whose type is a compound.
	 */
	private static final String[][] TABLE = {
			{ "concrete",          ".Y......." },
			{ "description",       ".Y......." },
			{ "xsdattributegroup", ".Y......." },
			{ "codelist",          "..Y..Y..." },
			{ "byreference",       "......Y.." },
			{ "preserve",          "......Y.." },
			{ "xsdattribute",      ".......Y." },
			{ "xsdelement",        ".......Y." },
			{ "hideondiagrams",    "YYYYYYYYY" } };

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

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void anAssociationTakesByReferenceAndPreserve(String release) throws Exception {
		// (issue #462)
		OntModel profile = profileP1(release);
		assertEquals(names(COMMON, "byreference", "preserve"),
				editable(TestProjects.range(profile, "EndDevice", "EndDevice.EndDeviceInfo")));
	}

	@Test
	public void anAssociationAddedOnItsOwnIsAnAssociation() throws Exception {
		// added to a profile class without the class it refers to, as the
		// 'Add/Remove' tab's single-arrow button does, its range has no
		// owl:unionOf (issue #462)
		OntModel profile = ModelFactory.createMem();
		profile.createIndividual("http://example.com/profile", profile.createResource(OWL.Ontology.getURI()));
		OntModel full = Composition.merge(profile, TestProjects.sampleSchema());
		Refactory refactory = new Refactory(profile, full);
		ProfileClass endDevice = new ProfileClass(
				refactory.createProfileClass(full.createResource(TestProjects.CIM100 + "EndDevice"), false),
				refactory.getNamespace());
		OntResource range = endDevice.createAllValuesFrom(full.createResource(TestProjects.CIM100 + "EndDevice.EndDeviceInfo"),
				new SelectionOptions());
		assertFalse(range.hasProperty(OWL.unionOf), "the range has no owl:unionOf");
		assertEquals(names(COMMON, "byreference", "preserve"), editable(range));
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

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void anAttributeWhoseTypeIsAnEnumeration(String release) throws Exception {
		// an XML Schema attribute can hold an enumeration; the codelist stereotype
		// is set on the enumeration, and an attribute is never by reference. The
		// range written by each release, with or without the attribute and
		// enumeration stereotypes, gets the same answer (issue #462)
		OntModel profile = profileP1(release);
		assertEquals(names(COMMON, "xsdattribute", "xsdelement"), editable(TestProjects.range(profile, "EndDevice", "Asset.kind")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void anAttributeWhoseTypeIsACompound(String release) throws Exception {
		// a compound is embedded in full, is not an enumeration, and cannot be held
		// by an XML Schema attribute (issue #462)
		OntModel profile = profileP1(release);
		assertEquals(names(COMMON), editable(compoundRange(profile, release, "")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "2.3.1", "2.4.0" })
	public void anAttributeWhoseTypeIsAPrimitive(String release) throws Exception {
		OntModel profile = profileP1(release);
		assertEquals(names(COMMON, "xsdattribute", "xsdelement"),
				editable(TestProjects.range(profile, "ElectronicAddress", "ElectronicAddress.email1")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void byReferenceAlreadySetOnAnAttributeCanBeCleared(String release) throws Exception {
		// earlier releases let the byreference stereotype be set on an attribute;
		// where it is set it stays editable, so that it can be cleared (issue #462)
		OntModel profile = profileP1(release);
		assertEquals(names(COMMON, "byreference", "xsdattribute", "xsdelement"),
				editable(TestProjects.range(profile, "EndDevice1", "Asset.kind")));
		assertEquals(names(COMMON, "byreference"), editable(compoundRange(profile, release, "1")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "2.3.1", "2.4.0" })
	public void aStereotypeThatCannotBeSetCannotBeClearedEither(String release) throws Exception {
		// (issue #462)
		OntResource kind = TestProjects.range(profileP1(release), "EndDevice", "Asset.kind");
		assertTrue(kind.hasProperty(UML.hasStereotype, UML.enumeration), "the range carries the enumeration stereotype");
		assertFalse(ProfileStereotypes.isEditable(kind, UML.enumeration.getURI(), NO_EXTENSIONS));
		assertFalse(ProfileStereotypes.isEditable(kind, UML.attribute.getURI(), NO_EXTENSIONS));
	}

	@Test
	public void theRangeDecidesWhereTheSchemaDoesNotHaveTheProperty() throws Exception {
		// when the schema a profile was built against no longer has one of its
		// properties, the range of that property in the profile decides (issue #462)
		OntModel schema = Composition.copy(TestProjects.sampleSchema());
		schema.createResource(TestProjects.CIM100 + "Asset.kind").remove();
		OntModel profile = Composition.merge(TestProjects.profileP1("2.4.0"), schema);
		OntResource kind = TestProjects.range(profile, "EndDevice", "Asset.kind");
		assertFalse(kind.getSubject(OWL.allValuesFrom).getResource(OWL.onProperty).isObjectProperty(),
				"the schema does not have Asset.kind");
		assertEquals(names(COMMON, "xsdattribute", "xsdelement"), editable(kind));
		assertEquals(names(COMMON, "byreference", "preserve"),
				editable(TestProjects.range(profile, "EndDevice", "EndDevice.EndDeviceInfo")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void theStereotypesTheSchemaImportActsOnCannotBeSetOrCleared(String release) throws Exception {
		// base, union, extendedby and extension describe the schema's UML and have
		// no meaning in a profile; one already set, as earlier releases allowed,
		// cannot be cleared either, like any stereotype of the schema (issue #462)
		OntModel profile = profileP1(release);
		OntResource kind = TestProjects.range(profile, "EndDevice", "Asset.kind");
		OntResource endDevice = kind.getSubject(OWL.allValuesFrom).getSubject(RDFS.subClassOf);
		OntResource[] elements = { endDevice, kind,
				TestProjects.range(profile, "EndDevice", "EndDevice.EndDeviceInfo"), compoundRange(profile, release, "") };
		for (OntResource element : elements)
			for (com.hp.hpl.jena.graph.FrontsNode stereotype : SCHEMA_ONLY) {
				String uri = stereotype.asNode().getURI();
				assertFalse(ProfileStereotypes.isEditable(element, uri, NO_EXTENSIONS), uri + " on " + element);
				element.addProperty(UML.hasStereotype, stereotype);
				assertFalse(ProfileStereotypes.isEditable(element, uri, NO_EXTENSIONS), uri + " already set on " + element);
			}
	}

	@Test
	public void theTablesInTheJavadocOfProfileStereotypesHold() throws Exception {
		// each element of the second table is one of ProfileP1 as 2.4.0 saved it, or
		// an anonymous class as the profile editor creates it (issue #462)
		OntModel profile = profileP1("2.4.0");
		String ns = "http://www.ucaiug.org/ProfileP1#";
		OntResource anonymous = model.createClass();
		anonymous.addSuperClass(model.createClass(NS + "Target"));
		OntResource local = stereotyped(model.createClass(), UML.enumeration);
		local.addSuperClass(model.createClass(NS + "Kind"));
		OntResource[][] columns = { { profile.createResource("http://www.ucaiug.org/ProfileP1") },
				{ profile.createResource(ns + "EndDevice") }, { profile.createResource(ns + "AssetKind") },
				{ profile.createResource(ns + "ElectronicAddress") }, { anonymous }, { local },
				{ TestProjects.range(profile, "EndDevice", "EndDevice.EndDeviceInfo") },
				{ TestProjects.range(profile, "EndDevice", "Asset.kind"),
						TestProjects.range(profile, "ElectronicAddress", "ElectronicAddress.email1") },
				{ TestProjects.range(profile, "EndDevice", "Asset.electronicAddress") } };

		Set<String> users = new TreeSet<String>();
		for (String[] row : TABLE) {
			users.add(row[0]);
			for (int column = 0; column < columns.length; column++)
				for (OntResource element : columns[column])
					assertEquals(row[1].charAt(column) == 'Y',
							ProfileStereotypes.isEditable(element, UML.stereotypes.get(row[0]).getURI(), NO_EXTENSIONS),
							row[0] + " in column " + (column + 1) + " of the table");
		}

		// the first table: no other stereotype is settable anywhere, so one cannot
		// become settable without a row in the second table
		List<String> others = new ArrayList<String>();
		for (String name : UML.stereotypes.keySet())
			if (!users.contains(name))
				others.add(UML.stereotypes.get(name).getURI());
		others.addAll(Arrays.asList(UML.shadowextension.getURI(), UML.mixin.getURI(), UML.legacyCIMExtension.getURI(),
				UML.NS + "european"));
		for (String uri : others)
			for (OntResource[] column : columns)
				for (OntResource element : column)
					assertFalse(ProfileStereotypes.isEditable(element, uri, NO_EXTENSIONS), uri + " on " + element);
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
		// a class, an enumeration or a compound; never both an enumeration and a compound
		for (boolean enumeration : new boolean[] { false, true })
			for (boolean compound : new boolean[] { false, true }) {
				if (enumeration && compound)
					continue;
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

	/** ProfileP1 as the given release saved it, merged with the schema it was built against. */
	private static OntModel profileP1(String release) throws Exception {
		return Composition.merge(TestProjects.profileP1(release), TestProjects.sampleSchema());
	}

	/**
	 * The range of the compound attribute of ProfileP1's 'EndDevice' or
	 * 'EndDevice1': 'electronicAddress', or in the 1.9.7 profile 'mainAddress'
	 * of 'Location' or 'Location1'.
	 */
	private static OntResource compoundRange(OntModel profile, String release, String copy) {
		if (release.equals("1.9.7"))
			return TestProjects.range(profile, "Location" + copy, "Location.mainAddress");
		return TestProjects.range(profile, "EndDevice" + copy, "Asset.electronicAddress");
	}

	/** The known stereotypes, by the names they are registered under, that a user can set on an element. */
	private Set<String> editable(OntResource subject) {
		Set<String> result = new TreeSet<String>();
		for (String name : UML.stereotypes.keySet())
			if (ProfileStereotypes.isEditable(subject, UML.stereotypes.get(name).getURI(), NO_EXTENSIONS))
				result.add(name);
		return result;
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
