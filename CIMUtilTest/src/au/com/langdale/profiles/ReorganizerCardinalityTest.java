/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.XSD;

import au.com.langdale.cimutil.test.ProfileEditorSteps;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Field;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.profiles.ProfileClass.PropertyInfo;
import au.com.langdale.xmi.UML;

/**
 * Tests for the cardinalities that the three reorganizers write (issue #459).
 *
 * {@link SchemaReorganizer} resets the minimum and maximum cardinality of
 * every attribute and association to those of the schema.
 * {@link ProfileReorganizer} keeps them as the profile defines them.
 * {@link Reorganizer} keeps only whether a property is required and whether
 * it is single-valued.
 *
 * Each test builds a schema with one class, 'Owner', whose properties refer to
 * a second class, 'Target', and an RDFS profile of 'Owner' in which the
 * cardinality of each property differs from the schema. The schema cardinality
 * is recorded the way a schema import records it: as the annotations
 * {@code UML.schemaMin} and {@code UML.schemaMax}, with the property marked as
 * functional when its upper bound is 1.
 */
public class ReorganizerCardinalityTest {

	private static final String SCHEMA = "http://example.com/schema#";
	private static final String PROFILE = "http://example.com/profile#";
	private static final int UNBOUNDED = Integer.MAX_VALUE;
	private static final Integer NONE = null;

	// ------------------------------------------------------------------
	// The schema option
	// ------------------------------------------------------------------

	@Test
	public void schemaOptionResetsTheMinimumOfARequiredAssociation() {
		Fixture f = new Fixture();
		f.association("Target", 0, 1, 1, 1);
		assertEquals("0..1", f.after(f.schemaOption(), "Target"));
	}

	@Test
	public void schemaOptionGivesAnOptionalAssociationTheMinimumOfTheSchema() {
		Fixture f = new Fixture();
		f.association("Target", 1, 1, 0, 1);
		assertEquals("1..1", f.after(f.schemaOption(), "Target"));
	}

	@Test
	public void schemaOptionReplacesASpecificCardinalityOfAnAssociation() {
		Fixture f = new Fixture();
		f.association("Targets", 0, UNBOUNDED, 2, 5);
		assertEquals("0..*", f.after(f.schemaOption(), "Targets"));
	}

	@Test
	public void schemaOptionReplacesAMaximumOfOneWhenTheSchemaAllowsMore() {
		Fixture f = new Fixture();
		f.association("Targets", 1, UNBOUNDED, 0, 1);
		assertEquals("1..*", f.after(f.schemaOption(), "Targets"));
	}

	@Test
	public void schemaOptionAppliesAFiniteCardinalityOfTheSchemaToAnAssociation() {
		Fixture f = new Fixture();
		f.association("Targets", 2, 4, 0, UNBOUNDED);
		assertEquals("2..4", f.after(f.schemaOption(), "Targets"));
	}

	@Test
	public void schemaOptionResetsTheMinimumOfARequiredAttribute() {
		Fixture f = new Fixture();
		f.attribute("name", 0, 1, 1, 1);
		assertEquals("0..1", f.after(f.schemaOption(), "name"));
	}

	@Test
	public void schemaOptionGivesAnOptionalAttributeTheMinimumOfTheSchema() {
		Fixture f = new Fixture();
		f.attribute("name", 1, 1, 0, 1);
		assertEquals("1..1", f.after(f.schemaOption(), "name"));
	}

	@Test
	public void schemaOptionReplacesASpecificCardinalityOfAnAttributeWithSeveralValues() {
		Fixture f = new Fixture();
		f.attribute("names", 0, UNBOUNDED, 2, 5);
		assertEquals("0..*", f.after(f.schemaOption(), "names"));
	}

	@Test
	public void schemaOptionAppliesAFiniteCardinalityOfTheSchemaToAnAttribute() {
		Fixture f = new Fixture();
		f.attribute("names", 1, 3, 0, UNBOUNDED);
		assertEquals("1..3", f.after(f.schemaOption(), "names"));
	}

	@Test
	public void schemaOptionHandlesAllPropertiesOfAClassTogether() {
		Fixture f = new Fixture();
		f.association("A", 0, 1, 1, 1);
		f.association("B", 1, 1, 0, 1);
		f.association("C", 0, UNBOUNDED, 2, 5);
		f.association("D", 1, UNBOUNDED, 0, 1);
		f.attribute("e", 0, 1, 1, 1);
		f.attribute("f", 1, 1, 0, 1);
		OntModel result = f.schemaOption();
		assertEquals("0..1", f.after(result, "A"));
		assertEquals("1..1", f.after(result, "B"));
		assertEquals("0..*", f.after(result, "C"));
		assertEquals("1..*", f.after(result, "D"));
		assertEquals("0..1", f.after(result, "e"));
		assertEquals("1..1", f.after(result, "f"));
	}

	@Test
	public void schemaOptionReadsANegativeMaximumOfTheSchemaAsUnbounded() {
		Fixture f = new Fixture();
		f.association("Targets", 0, -1, 0, 3);
		f.attribute("names", 0, -1, 1, 3);
		OntModel result = f.schemaOption();
		assertEquals("0..*", f.after(result, "Targets"));
		assertEquals("0..*", f.after(result, "names"));
		assertEquals(List.of(), f.maximumsWritten(result, "Targets"), "no maximum is written for an unbounded association");
		assertEquals(List.of(), f.maximumsWritten(result, "names"), "no maximum is written for an unbounded attribute");
	}

	@Test
	public void schemaOptionWritesAMaximumOfOneForAnAssociationButNotForAnAttribute() {
		Fixture f = new Fixture();
		f.association("Target", 0, 1, 1, 1);
		f.attribute("name", 1, 1, 0, 1);
		OntModel result = f.schemaOption();
		assertEquals(List.of(1), f.maximumsWritten(result, "Target"));
		assertEquals(List.of(), f.maximumsWritten(result, "name"));
		assertEquals("0..1", f.after(result, "Target"));
		assertEquals("1..1", f.after(result, "name"), "the maximum of 1 is read from the functional schema property");
	}

	@Test
	public void schemaOptionWritesAFiniteMaximumAboveOne() {
		Fixture f = new Fixture();
		f.association("Targets", 2, 4, 0, UNBOUNDED);
		f.attribute("names", 1, 3, 0, UNBOUNDED);
		OntModel result = f.schemaOption();
		assertEquals(List.of(4), f.maximumsWritten(result, "Targets"));
		assertEquals(List.of(3), f.maximumsWritten(result, "names"));
	}

	// ------------------------------------------------------------------
	// The schema option, where the schema records no cardinality
	// ------------------------------------------------------------------

	@Test
	public void schemaOptionKeepsTheProfileCardinalityOfAnAssociationWithoutSchemaCardinality() {
		Fixture f = new Fixture();
		f.association("Targets", NONE, NONE, false, 2, 5);
		assertEquals("2..5", f.after(f.schemaOption(), "Targets"));
	}

	@Test
	public void schemaOptionKeepsTheProfileCardinalityOfAnAttributeWithoutSchemaCardinality() {
		Fixture f = new Fixture();
		f.attribute("names", NONE, NONE, false, 1, 3);
		assertEquals("1..3", f.after(f.schemaOption(), "names"));
	}

	@Test
	public void schemaOptionTakesTheMaximumOfAFunctionalPropertyWithoutSchemaCardinality() {
		Fixture f = new Fixture();
		f.association("Target", NONE, NONE, true, 1, 1);
		f.attribute("name", NONE, NONE, true, 1, 1);
		OntModel result = f.schemaOption();
		assertEquals("1..1", f.after(result, "Target"), "the minimum is kept from the profile");
		assertEquals("1..1", f.after(result, "name"), "the minimum is kept from the profile");
	}

	@Test
	public void schemaOptionUsesTheAnnotationThatIsPresentWhenTheOtherIsMissing() {
		Fixture f = new Fixture();
		f.association("OnlyMin", 1, NONE, false, 0, 3);
		f.association("OnlyMax", NONE, UNBOUNDED, false, 2, 5);
		f.attribute("onlyMin", 0, NONE, false, 2, 5);
		f.attribute("onlyMax", NONE, 4, false, 1, 2);
		OntModel result = f.schemaOption();
		assertEquals("1..3", f.after(result, "OnlyMin"), "schema minimum, profile maximum");
		assertEquals("2..*", f.after(result, "OnlyMax"), "profile minimum, schema maximum");
		assertEquals("0..5", f.after(result, "onlyMin"), "schema minimum, profile maximum");
		assertEquals("1..4", f.after(result, "onlyMax"), "profile minimum, schema maximum");
	}

	@Test
	public void schemaOptionNeverWritesAMinimumAboveTheMaximum() {
		Fixture f = new Fixture();
		// the profile minimum of 3 is kept, the schema maximum of 2 is applied
		f.association("Targets", NONE, 2, false, 3, 5);
		assertEquals("2..2", f.after(f.schemaOption(), "Targets"));
	}

	// ------------------------------------------------------------------
	// The profile option
	// ------------------------------------------------------------------

	@Test
	public void profileOptionKeepsASpecificCardinalityOfAnAttributeWithSeveralValues() {
		Fixture f = new Fixture();
		f.attribute("names", 0, UNBOUNDED, 2, 5);
		assertEquals("2..5", f.after(f.profileOption(), "names"));
	}

	@Test
	public void profileOptionKeepsAMaximumOnAnOptionalAttributeWithSeveralValues() {
		Fixture f = new Fixture();
		f.attribute("names", 0, UNBOUNDED, 0, 3);
		assertEquals("0..3", f.after(f.profileOption(), "names"));
	}

	@Test
	public void profileOptionKeepsAMinimumAboveOneOnAnUnboundedAttribute() {
		Fixture f = new Fixture();
		f.attribute("names", 0, UNBOUNDED, 3, UNBOUNDED);
		assertEquals("3..*", f.after(f.profileOption(), "names"));
	}

	@Test
	public void profileOptionKeepsSingleValuedAttributesAndWritesNoMaximumForThem() {
		Fixture f = new Fixture();
		f.attribute("required", 0, 1, 1, 1);
		f.attribute("optional", 0, 1, 0, 1);
		OntModel result = f.profileOption();
		assertEquals("1..1", f.after(result, "required"));
		assertEquals("0..1", f.after(result, "optional"));
		assertEquals(List.of(), f.maximumsWritten(result, "required"));
		assertEquals(List.of(), f.maximumsWritten(result, "optional"));
	}

	@Test
	public void profileOptionWritesAMaximumOfOneThatNarrowsAnAttribute() {
		Fixture f = new Fixture();
		f.attribute("names", 0, UNBOUNDED, 0, 1);
		OntModel result = f.profileOption();
		assertEquals("0..1", f.after(result, "names"));
		assertEquals(List.of(1), f.maximumsWritten(result, "names"));
	}

	@Test
	public void profileOptionKeepsTheCardinalityOfAssociations() {
		Fixture f = new Fixture();
		f.association("Several", 0, UNBOUNDED, 2, 5);
		f.association("AtMostOne", 0, UNBOUNDED, 0, 1);
		f.association("Single", 0, 1, 1, 1);
		OntModel result = f.profileOption();
		assertEquals("2..5", f.after(result, "Several"));
		assertEquals("0..1", f.after(result, "AtMostOne"));
		assertEquals("1..1", f.after(result, "Single"));
	}

	@Test
	public void profileOptionIgnoresTheCardinalityOfTheSchema() {
		Fixture f = new Fixture();
		f.association("Target", 1, 1, 0, 1);
		f.attribute("name", 1, 1, 0, 1);
		f.attribute("names", 1, 3, 0, UNBOUNDED);
		OntModel result = f.profileOption();
		assertEquals("0..1", f.after(result, "Target"));
		assertEquals("0..1", f.after(result, "name"));
		assertEquals("0..*", f.after(result, "names"));
	}

	// ------------------------------------------------------------------
	// The plain option
	// ------------------------------------------------------------------

	@Test
	public void plainOptionKeepsOnlyRequiredAndSingleValued() {
		Fixture f = new Fixture();
		f.association("Several", 0, UNBOUNDED, 2, 5);
		f.association("UpToThree", 0, UNBOUNDED, 0, 3);
		f.association("AtMostOne", 1, UNBOUNDED, 0, 1);
		f.association("Single", 0, 1, 1, 1);
		f.attribute("names", 0, UNBOUNDED, 2, 5);
		f.attribute("upToThree", 0, UNBOUNDED, 0, 3);
		f.attribute("required", 0, 1, 1, 1);
		f.attribute("optional", 1, 1, 0, 1);
		OntModel result = f.plainOption();
		assertEquals("1..*", f.after(result, "Several"));
		assertEquals("0..*", f.after(result, "UpToThree"));
		assertEquals("0..1", f.after(result, "AtMostOne"));
		assertEquals("1..1", f.after(result, "Single"));
		assertEquals("1..*", f.after(result, "names"));
		assertEquals("0..*", f.after(result, "upToThree"));
		assertEquals("1..1", f.after(result, "required"));
		assertEquals("0..1", f.after(result, "optional"));
	}

	// ------------------------------------------------------------------
	// What every option leaves alone
	// ------------------------------------------------------------------

	@Test
	public void everyOptionWritesTheSameMaximumsForSingleValuedPropertiesAsBefore() {
		// an association with a maximum of 1 has always had an explicit maximum,
		// and an attribute limited to one value by its schema property never has
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			f.association("Target", 0, 1, 0, 1);
			f.attribute("name", 0, 1, 0, 1);
			OntModel result = f.run(option, false);
			assertEquals(List.of(1), f.maximumsWritten(result, "Target"), option + ": Target");
			assertEquals(List.of(), f.maximumsWritten(result, "name"), option + ": name");
			assertEquals("0..1", f.after(result, "Target"), option + ": Target");
			assertEquals("0..1", f.after(result, "name"), option + ": name");
		}
	}

	@Test
	public void everyOptionKeepsTheRangeOfAnAssociation() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			f.association("Target", 0, 1, 1, 1);
			f.association("Targets", 0, UNBOUNDED, 2, 5);
			OntModel result = f.run(option, false);
			assertTrue(f.rangeIsTargetProfile(result, "Target"), option + ": Target");
			assertTrue(f.rangeIsTargetProfile(result, "Targets"), option + ": Targets");
		}
	}

	@Test
	public void everyOptionMarksAssociationsByReferenceOnlyWhenAsked() {
		for (Option option : Option.values()) {
			Fixture with = new Fixture();
			with.association("Targets", 0, UNBOUNDED, 2, 5);
			with.attribute("names", 0, UNBOUNDED, 2, 5);
			OntModel marked = with.run(option, true);
			assertTrue(with.isByReference(marked, "Targets"), option + ": association, by reference requested");
			assertFalse(with.isByReference(marked, "names"), option + ": attribute, by reference requested");

			Fixture without = new Fixture();
			without.association("Targets", 0, UNBOUNDED, 2, 5);
			OntModel unmarked = without.run(option, false);
			assertFalse(without.isByReference(unmarked, "Targets"), option + ": association, by reference not requested");
		}
	}

	@Test
	public void reorganizingTheResultAgainChangesNothing() {
		for (Option option : Option.values()) {
			Fixture f = new Fixture();
			f.association("A", 0, 1, 1, 1);
			f.association("B", 1, UNBOUNDED, 0, 1);
			f.association("C", 2, 4, 0, UNBOUNDED);
			f.attribute("d", 0, 1, 1, 1);
			f.attribute("e", 0, UNBOUNDED, 2, 5);
			f.attribute("g", NONE, NONE, false, 1, 3);
			OntModel once = f.run(option, false);
			OntModel twice = f.run(option, false, once);
			for (String name : new String[] { "A", "B", "C", "d", "e", "g" })
				assertEquals(f.after(once, name), f.after(twice, name), option + ": " + name);
		}
	}

	// ------------------------------------------------------------------
	// The fixture
	// ------------------------------------------------------------------

	private enum Option {
		PLAIN, PROFILE, SCHEMA
	}

	/**
	 * A schema of two classes, to which each test adds the properties it needs,
	 * and a profile of the first class, made with the steps of the profile editor
	 * once the schema is complete.
	 */
	private static final class Fixture {
		private final OntModel schema = ModelFactory.createMem();
		private final List<Consumer<ProfileEditorSteps>> steps = new ArrayList<>();
		private OntModel profile;

		Fixture() {
			schema.createClass(SCHEMA + "Owner").addLabel("Owner", null);
			schema.createClass(SCHEMA + "Target").addLabel("Target", null);
		}

		/** An association whose schema property is functional when its upper bound is 1. */
		void association(String name, Integer schemaMin, Integer schemaMax, int profileMin, int profileMax) {
			association(name, schemaMin, schemaMax, schemaMax != null && schemaMax.intValue() == 1, profileMin, profileMax);
		}

		void association(String name, Integer schemaMin, Integer schemaMax, boolean functional, int profileMin, int profileMax) {
			OntResource prop = schema.createObjectProperty(SCHEMA + "Owner." + name);
			prop.addRange(schema.createResource(SCHEMA + "Target"));
			add(prop, name, schemaMin, schemaMax, functional, profileMin, profileMax);
		}

		/** An attribute whose schema property is functional when its upper bound is 1. */
		void attribute(String name, Integer schemaMin, Integer schemaMax, int profileMin, int profileMax) {
			attribute(name, schemaMin, schemaMax, schemaMax != null && schemaMax.intValue() == 1, profileMin, profileMax);
		}

		void attribute(String name, Integer schemaMin, Integer schemaMax, boolean functional, int profileMin, int profileMax) {
			OntResource prop = schema.createDatatypeProperty(SCHEMA + "Owner." + name);
			prop.addRange(schema.createResource(XSD.xstring.getURI()));
			add(prop, name, schemaMin, schemaMax, functional, profileMin, profileMax);
		}

		private void add(OntResource prop, String name, Integer schemaMin, Integer schemaMax, boolean functional, int profileMin, int profileMax) {
			prop.addLabel(name, null);
			prop.addDomain(schema.createResource(SCHEMA + "Owner"));
			if (functional)
				prop.convertToFunctionalProperty();
			if (schemaMin != null)
				prop.addProperty(UML.schemaMin, schemaMin.intValue());
			if (schemaMax != null)
				prop.addProperty(UML.schemaMax, schemaMax.intValue());
			steps.add(editor -> addToProfile(editor, name, prop.isObjectProperty(), profileMin, profileMax));
		}

		/** The profile, which is made the first time it is needed. */
		private OntModel profile() {
			if (profile == null) {
				ProfileEditorSteps editor = new ProfileEditorSteps(TestProjects.emptyProfile(PROFILE), schema);
				editor.add(SCHEMA + "Owner");
				for (Consumer<ProfileEditorSteps> step : steps)
					step.accept(editor);
				profile = editor.profile();
			}
			return profile;
		}

		/** Adds a property, with the class it refers to, and enters its limits in the 'Restriction' tab. */
		private static void addToProfile(ProfileEditorSteps editor, String name, boolean association, int min, int max) {
			editor.select("Owner").add(SCHEMA + "Owner." + name).select("Owner", name);
			if (association)
				editor.add(SCHEMA + "Target");
			enter(editor, Field.MAXIMUM, max == UNBOUNDED ? "n" : String.valueOf(max), max);
			enter(editor, Field.MINIMUM, String.valueOf(min), min);
			assertEquals(List.of(String.valueOf(min), max == UNBOUNDED ? "n" : String.valueOf(max)),
					List.of(editor.text(Field.MINIMUM), editor.text(Field.MAXIMUM)),
					"the profile has the intended cardinality for " + name);
		}

		private static void enter(ProfileEditorSteps editor, Field field, String text, int number) {
			if (!editor.text(field).equals(text))
				editor.enter(field, number);
		}

		OntModel plainOption() {
			return run(Option.PLAIN, false);
		}

		OntModel profileOption() {
			return run(Option.PROFILE, false);
		}

		OntModel schemaOption() {
			return run(Option.SCHEMA, false);
		}

		OntModel run(Option option, boolean useRefs) {
			return run(option, useRefs, profile());
		}

		OntModel run(Option option, boolean useRefs, OntModel source) {
			Reorganizer reorganizer;
			switch (option) {
			case SCHEMA:
				reorganizer = new SchemaReorganizer(source, schema, useRefs);
				break;
			case PROFILE:
				reorganizer = new ProfileReorganizer(source, schema, useRefs);
				break;
			default:
				reorganizer = new Reorganizer(source, schema, useRefs);
			}
			reorganizer.run();
			return reorganizer.getResult();
		}

		/** The cardinality of a property of 'Owner' in a reorganized profile, as "min..max". */
		String after(OntModel result, String name) {
			PropertyInfo info = info(result, name);
			return text(info.getMinCardinality(), info.getMaxCardinality());
		}

		/** The values of the maximum cardinality restrictions written for a property. */
		List<Integer> maximumsWritten(OntModel result, String name) {
			List<Integer> found = new ArrayList<>();
			ResIterator it = result.listSubjectsWithProperty(OWL.onProperty, result.createResource(SCHEMA + "Owner." + name));
			while (it.hasNext()) {
				OntResource restriction = it.nextResource();
				if (restriction.hasProperty(OWL.maxCardinality))
					found.add(Integer.valueOf(restriction.getMaxCardinality()));
			}
			return found;
		}

		boolean rangeIsTargetProfile(OntModel result, String name) {
			OntModel merged = Composition.merge(result, schema);
			return info(result, name).getRange().hasSuperClass(merged.createResource(PROFILE + "Target"));
		}

		boolean isByReference(OntModel result, String name) {
			return info(result, name).getRange().hasProperty(UML.hasStereotype, UML.byreference);
		}

		private PropertyInfo info(OntModel result, String name) {
			OntModel merged = Composition.merge(result, schema);
			OntResource owner = merged.createResource(PROFILE + "Owner");
			assertTrue(owner.isClass(), "the reorganized profile contains the class Owner");
			return new ProfileClass(owner, PROFILE).getPropertyInfo(merged.createResource(SCHEMA + "Owner." + name));
		}

		private static String text(int min, int max) {
			return min + ".." + (max == UNBOUNDED ? "*" : String.valueOf(max));
		}
	}
}
