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

import com.hp.hpl.jena.graph.FrontsNode;

import au.com.langdale.cim.CIMS;
import au.com.langdale.cimutil.test.ProfileEditorSteps;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.kena.ResourceFactory;
import au.com.langdale.xmi.UML;

/**
 * Tests for the stereotypes that the reorganizers and the simple OWL and legacy
 * RDFS generators give a profile class (issue #458).
 * 
 * A profile class keeps the stereotypes of its schema class and those a user
 * can set on it. The stereotypes of an attribute or association belong to that
 * property, and must not reach the profile class of the property's type.
 * 
 * The schema has a class 'Child', stereotyped UCA, whose parent 'Parent' is
 * stereotyped European; an enumeration 'Kind'; and a class 'Target' without
 * stereotypes. 'Child' has an attribute of type 'Kind', and 'Child' and its
 * sibling 'Plain' have stereotyped associations to 'Target'. The profile is an
 * RDFS profile, made with the steps of the profile editor. A stereotype that
 * the editor does not let a user set is put there directly, and the test says
 * which release left it.
 */
public class ReorganizerStereotypeTest {

	private static final String SCHEMA = "http://example.com/schema#";
	private static final String PROFILE = "http://example.com/profile#";
	private static final String EXTENSION = "http://example.com/extensions#Reviewed";

	/** Namespace stereotypes of the schema, which CIMTool itself does not define. */
	private static final FrontsNode EUROPEAN = ResourceFactory.createResource(UML.NS + "european");
	private static final FrontsNode UCA = ResourceFactory.createResource(UML.NS + "uca");

	// ------------------------------------------------------------------
	// Reorganizing a profile
	// ------------------------------------------------------------------

	@Test
	public void theStereotypesOfPropertiesDoNotReachTheClassesOfTheirTypes() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			OntModel result = f.reorganize(option);
			assertEquals(names("enumeration", "european"), f.stereotypes(result, "Kind"), option + ": Kind");
			assertEquals(names(), f.stereotypes(result, "Target"), option + ": Target");
		}
	}

	@Test
	public void thePropertiesKeepTheirOwnStereotypes() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			OntModel result = f.reorganize(option);
			assertTrue(f.rangeStereotypes(result, "Child", "Child.kind").contains("attribute"), option + ": Child.kind");
			assertTrue(f.rangeStereotypes(result, "Child", "Child.Target").contains("aggregateOf"), option + ": Child.Target");
			assertTrue(f.rangeStereotypes(result, "Child", "Child.Other").contains("european"), option + ": Child.Other");
			assertTrue(f.rangeStereotypes(result, "Plain", "Plain.Target").contains("ofAggregate"), option + ": Plain.Target");
		}
	}

	@Test
	public void aClassKeepsTheStereotypesOfItsSchemaClassAndNotThoseOfItsParent() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			OntModel result = f.reorganize(option);
			assertEquals(names("uca"), f.stereotypes(result, "Child"), option + ": Child");
			assertEquals(names(), f.stereotypes(result, "Plain"), option + ": Plain");
		}
	}

	@Test
	public void aClassKeepsTheStereotypesAUserCanSetOnIt() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			f.set("Child", UML.concrete, UML.description, UML.hideOnDiagrams);
			f.set("Plain", UML.concrete, UML.hideOnDiagrams);
			f.set("Kind", UML.hideOnDiagrams);
			OntModel result = f.reorganize(option);
			assertEquals(names("uca", "concrete", "description", "hideondiagrams"), f.stereotypes(result, "Child"), option + ": Child");
			assertEquals(names("concrete", "hideondiagrams"), f.stereotypes(result, "Plain"), option + ": Plain");
			assertEquals(names("enumeration", "european", "hideondiagrams"), f.stereotypes(result, "Kind"),
					option + ": Kind");
		}
	}

	@Test
	public void reorganizingRemovesPropertyStereotypesAnEarlierReorganizeLeftOnClasses() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			// left by the Reorganise options of 2.3.1 (issue #458)
			f.leave("Kind", UML.attribute);
			f.leave("Target", UML.aggregateOf, UML.ofAggregate, EUROPEAN);
			f.set("Child", UML.concrete);
			OntModel result = f.reorganize(option);
			assertEquals(names("enumeration", "european"), f.stereotypes(result, "Kind"), option + ": Kind");
			assertEquals(names(), f.stereotypes(result, "Target"), option + ": Target");
			assertEquals(names("uca", "concrete"), f.stereotypes(result, "Child"), option + ": Child");
		}
	}

	@Test
	public void reorganizingRemovesAStereotypeWhosePropertyIsNoLongerInTheProfile() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			// left by the Reorganise options of 2.3.1 (issue #458), from properties
			// that the schema no longer has
			f.leave("Target", UML.compositeOf);
			f.leave("Plain", UML.ofComposite, UCA);
			OntModel result = f.reorganize(option);
			assertEquals(names(), f.stereotypes(result, "Target"), option + ": Target");
			assertEquals(names(), f.stereotypes(result, "Plain"), option + ": Plain");
		}
	}

	@Test
	public void aStereotypeUsableOnlyOnAnotherKindOfElementIsRemoved() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			// left by the Reorganise options of 2.3.1 (issue #458), from an association
			// that the schema no longer has
			f.leave("Child", UML.byreference);
			// could be set before 1.12.0, which gave the Stereotypes tab its rules
			f.leave("Kind", UML.concrete);
			OntModel result = f.reorganize(option);
			assertEquals(names("uca"), f.stereotypes(result, "Child"), option + ": Child");
			assertEquals(names("enumeration", "european"), f.stereotypes(result, "Kind"), option + ": Kind");
		}
	}

	@Test
	public void aStereotypeOfTheProjectsExtensionsFileIsKeptWhenTheReorganizerIsToldOfIt() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			f.set("Child", ResourceFactory.createResource(EXTENSION));
			f.set("Kind", ResourceFactory.createResource(EXTENSION));

			OntModel told = f.reorganize(option, f.profile, Collections.singleton(EXTENSION));
			assertEquals(names("uca", "Reviewed"), f.stereotypes(told, "Child"), option + ": Child, told");
			assertEquals(names("enumeration", "european", "Reviewed"), f.stereotypes(told, "Kind"), option + ": Kind, told");

			OntModel notTold = f.reorganize(option);
			assertEquals(names("uca"), f.stereotypes(notTold, "Child"), option + ": Child, not told");
			assertEquals(names("enumeration", "european"), f.stereotypes(notTold, "Kind"), option + ": Kind, not told");
		}
	}

	@Test
	public void reorganizingTheResultAgainChangesNothing() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			f.set("Child", UML.concrete, UML.description);
			// left by the Reorganise options of 2.3.1 (issue #458)
			f.leave("Kind", UML.attribute);
			String[] classes = { "Child", "Plain", "Kind", "Target" };
			OntModel once = f.reorganize(option);
			List<Set<String>> first = new ArrayList<Set<String>>();
			for (String name : classes)
				first.add(f.stereotypes(once, name));
			Set<String> firstRange = f.rangeStereotypes(once, "Child", "Child.kind");

			OntModel twice = f.reorganize(option, once, Collections.<String>emptySet());
			for (int ix = 0; ix < classes.length; ix++)
				assertEquals(first.get(ix), f.stereotypes(twice, classes[ix]), option + ": " + classes[ix]);
			assertEquals(firstRange, f.rangeStereotypes(twice, "Child", "Child.kind"), option + ": Child.kind");
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.9.7", "2.3.1", "2.4.0" })
	public void anAssociationIsStillAnAssociationToTheProfileEditorAfterAReorganize(String release) throws Exception {
		// a reorganize rewrites the range of an association without the owl:unionOf
		// the 'Add/Remove' tab gives it; the profile editor, which sees the profile
		// together with its schema, must still recognize the association and the
		// enumeration attribute in ProfileP1 as each release saved it (issue #462)
		OntModel schema = TestProjects.sampleSchema();
		for (Option option : Option.values()) {
			OntModel full = Composition.merge(reorganized(option, TestProjects.profileP1(release), schema), schema);
			String when = release + ", " + option;
			assertAssociation(TestProjects.range(full, "EndDevice", "EndDevice.EndDeviceInfo"), when);
			assertNotByReference(TestProjects.range(full, "EndDevice", "Asset.kind"), when);
		}
	}

	private static void assertAssociation(OntResource range, String when) {
		Set<String> none = Collections.<String>emptySet();
		assertTrue(ProfileStereotypes.isEditable(range, UML.byreference.getURI(), none), when + ": ByReference");
		for (FrontsNode stereotype : new FrontsNode[] { UML.concrete, UML.description, UML.xsdattributegroup })
			assertFalse(ProfileStereotypes.isEditable(range, stereotype.asNode().getURI(), none),
					when + ": " + stereotype.asNode().getLocalName());
	}

	/**
	 * ByReference cannot be set on an attribute, and is editable only where it is
	 * already set, so that it can be cleared. A reorganize merges the profile
	 * classes of a schema class, so 'kind' can carry it from 'EndDevice1'.
	 */
	private static void assertNotByReference(OntResource range, String when) {
		Set<String> none = Collections.<String>emptySet();
		assertEquals(range.hasProperty(UML.hasStereotype, UML.byreference),
				ProfileStereotypes.isEditable(range, UML.byreference.getURI(), none), when + ": ByReference");
		assertTrue(ProfileStereotypes.isEditable(range, UML.xsdattribute.getURI(), none), when + ": XSDattribute");
	}

	/** A profile reorganized against a schema with one of the reorganize options. */
	private static OntModel reorganized(Option option, OntModel source, OntModel schema) {
		Reorganizer reorganizer;
		switch (option) {
		case SCHEMA:
			reorganizer = new SchemaReorganizer(source, schema, false);
			break;
		case PROFILE:
			reorganizer = new ProfileReorganizer(source, schema, false);
			break;
		default:
			reorganizer = new Reorganizer(source, schema, false);
		}
		reorganizer.run();
		return reorganizer.getResult();
	}

	// ------------------------------------------------------------------
	// The simple OWL and legacy RDFS generators
	// ------------------------------------------------------------------

	@Test
	public void theLegacyRdfsGeneratorWritesNoPropertyStereotypesOnClasses() {
		Fixture f = new Fixture();
		RDFSGenerator generator = new RDFSGenerator(f.profile, f.schema, true, false);
		generator.run();
		OntModel result = generator.getResult();
		assertEquals(names("enumeration", "european"), written(result, SCHEMA + "Kind", CIMS.stereotype), "Kind");
		assertEquals(names(), written(result, SCHEMA + "Target", CIMS.stereotype), "Target");
		assertEquals(names("uca"), written(result, SCHEMA + "Child", CIMS.stereotype), "Child");
		assertTrue(written(result, SCHEMA + "Child.kind", CIMS.stereotype).contains("attribute"), "Child.kind");
	}

	@Test
	public void theSimpleOwlGeneratorWritesNoPropertyStereotypesOnClasses() {
		Fixture f = new Fixture();
		OWLGenerator generator = new OWLGenerator(f.profile, f.schema, true, false);
		generator.run();
		OntModel result = generator.getResult();
		assertEquals(names("enumeration", "european"), written(result, SCHEMA + "Kind", UML.hasStereotype), "Kind");
		assertEquals(names(), written(result, SCHEMA + "Target", UML.hasStereotype), "Target");
		assertEquals(names("uca"), written(result, SCHEMA + "Child", UML.hasStereotype), "Child");
		assertTrue(written(result, SCHEMA + "Child.kind", UML.hasStereotype).contains("attribute"), "Child.kind");
	}

	// ------------------------------------------------------------------
	// The fixture
	// ------------------------------------------------------------------

	private enum Option {
		PLAIN, PROFILE, SCHEMA
	}

	private static final class Fixture {
		final OntModel schema = ModelFactory.createMem();
		final OntModel profile;
		private final ProfileEditorSteps editor;

		Fixture() {
			OntResource parent = schemaClass("Parent", EUROPEAN);
			OntResource child = schemaClass("Child", UCA);
			child.addSuperClass(parent);
			OntResource plain = schemaClass("Plain");
			plain.addSuperClass(parent);
			OntResource kind = schemaClass("Kind", UML.enumeration, EUROPEAN);
			OntResource target = schemaClass("Target");
			property("Child.kind", child, kind, UML.attribute);
			property("Child.Target", child, target, UML.aggregateOf);
			property("Child.Other", child, target, EUROPEAN);
			property("Plain.Target", plain, target, UML.ofAggregate);

			// an import declares the stereotypes that CIMTool defines, and the import of an
			// Enterprise Architect project file those of the extensions file
			for (FrontsNode stereotype : UML.stereotypes.values())
				schema.createIndividual(stereotype.asNode().getURI(), UML.Stereotype);
			schema.createIndividual(EXTENSION, UML.Stereotype);

			editor = new ProfileEditorSteps(TestProjects.emptyProfile(PROFILE), schema,
					Collections.<String, String>emptyMap(), Collections.singleton(EXTENSION));
			// 'Kind' and 'Target' first: added with 'Child', each would be stored as its own superclass (issue #497)
			editor.add(Arrays.asList(SCHEMA + "Kind", SCHEMA + "Target"));
			editor.addWithMembers(SCHEMA + "Child").selectRoot().addWithMembers(SCHEMA + "Plain");
			profile = editor.profile();

			assertEquals(names("enumeration", "european"), stereotypes(profile, "Kind"), "the fixture profile starts without stray stereotypes on Kind");
			assertEquals(names(), stereotypes(profile, "Target"), "the fixture profile starts without stray stereotypes on Target");
		}

		private OntResource schemaClass(String name, FrontsNode... stereotypes) {
			OntResource clss = schema.createClass(SCHEMA + name);
			clss.addLabel(name, null);
			for (FrontsNode stereotype : stereotypes)
				clss.addProperty(UML.hasStereotype, stereotype);
			return clss;
		}

		/** A single-valued property, with the annotations a schema import records. */
		private void property(String name, OntResource domain, OntResource range, FrontsNode stereotype) {
			OntResource prop = schema.createObjectProperty(SCHEMA + name);
			prop.addLabel(name.substring(name.indexOf('.') + 1), null);
			prop.addDomain(domain);
			prop.addRange(range);
			prop.convertToFunctionalProperty();
			prop.addProperty(UML.schemaMin, 0);
			prop.addProperty(UML.schemaMax, 1);
			prop.addProperty(UML.hasStereotype, stereotype);
		}

		/** Ticks stereotypes for a class of the profile on the 'Stereotypes' tab. */
		void set(String name, FrontsNode... stereotypes) {
			editor.select(name);
			for (FrontsNode stereotype : stereotypes)
				editor.stereotype(stereotype.asNode().getURI(), true);
		}

		/** Puts stereotypes on a class of the profile that the editor does not let a user set there. */
		void leave(String name, FrontsNode... stereotypes) {
			OntResource clss = profile.createResource(PROFILE + name);
			assertTrue(clss.isClass(), "the fixture profile contains the class " + name);
			for (FrontsNode stereotype : stereotypes)
				clss.addProperty(UML.hasStereotype, stereotype);
		}

		OntModel reorganize(Option option) {
			return reorganize(option, profile, Collections.<String>emptySet());
		}

		OntModel reorganize(Option option, OntModel source, Set<String> extensions) {
			Reorganizer reorganizer;
			switch (option) {
			case SCHEMA:
				reorganizer = new SchemaReorganizer(source, schema, false);
				break;
			case PROFILE:
				reorganizer = new ProfileReorganizer(source, schema, false);
				break;
			default:
				reorganizer = new Reorganizer(source, schema, false);
			}
			reorganizer.setStereotypeExtensions(extensions);
			reorganizer.run();
			return reorganizer.getResult();
		}

		/** The stereotypes on a named class of a profile. */
		Set<String> stereotypes(OntModel model, String name) {
			OntResource clss = model.createResource(PROFILE + name);
			assertTrue(clss.isClass(), "the profile contains the class " + name);
			return written(model, PROFILE + name, UML.hasStereotype);
		}

		/** The stereotypes on the anonymous class that stands for a property within a profile class. */
		Set<String> rangeStereotypes(OntModel result, String owner, String property) {
			OntModel merged = Composition.merge(result, schema);
			ProfileClass profileClass = new ProfileClass(merged.createResource(PROFILE + owner), PROFILE);
			OntResource range = profileClass.getPropertyInfo(merged.createResource(SCHEMA + property)).getRange();
			Set<String> found = new TreeSet<String>();
			for (ResIterator it = range.listProperties(UML.hasStereotype); it.hasNext();)
				found.add(localName(it.nextResource().getURI()));
			return found;
		}
	}

	private static Set<String> written(OntModel model, String uri, FrontsNode property) {
		Set<String> found = new TreeSet<String>();
		for (ResIterator it = model.createResource(uri).listProperties(property); it.hasNext();)
			found.add(localName(it.nextResource().getURI()));
		return found;
	}

	private static String localName(String uri) {
		return uri.substring(uri.indexOf('#') + 1);
	}

	private static Set<String> names(String... names) {
		return new TreeSet<String>(Arrays.asList(names));
	}
}
