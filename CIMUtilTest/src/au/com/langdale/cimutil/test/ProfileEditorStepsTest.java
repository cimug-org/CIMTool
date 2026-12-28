/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimutil.test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import au.com.langdale.cimutil.test.ProfileEditorSteps.Box;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Field;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Option;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Refused;
import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.profiles.ProfileModel;
import au.com.langdale.profiles.Refactory;
import au.com.langdale.profiles.cl.CLISchemaParser;
import au.com.langdale.profiles.cl.CLISettings;
import au.com.langdale.xmi.UML;

/**
 * Tests {@link ProfileEditorSteps}, the helper with which other tests edit
 * profiles (issue #494).
 *
 * <p>
 * It does every sequence of {@link ProfileEditorSequences} and compares each
 * step with the results stored in
 * {@code CIMToolTest/CIMToolTestFiles/ProfileEditorSteps/Results}.
 * {@code ProfileEditorScreenTest} in CIMToolTest does the same sequences in the
 * real Profile Editor and compares with the same results. When the editor is
 * changed on purpose, both have to pass with the new results.
 * </p>
 */
class ProfileEditorStepsTest {

	private static final String CIM = ProfileEditorSequences.CIM;
	private static final String FILES = "CIMToolTest/CIMToolTestFiles/ProfileEditorSteps";
	private static final String SCREEN_TEST_PACKAGE = "CIMToolTest/src/au/com/langdale/cimtoole/test";
	private static final String STEPS_TEST_PACKAGE = "CIMUtilTest/src/au/com/langdale/cimutil/test";
	private static final String MADE_WITH_A_FAULT = "HollowClass.owl";
	private static final String EXTENSION = "http://langdale.com.au/2005/UML#reviewed";

	private static Path files;
	private static OntModel schema;

	@BeforeAll
	static void readTheSchema(@TempDir Path project) throws Exception {
		files = TestProjects.repositoryRoot().resolve(FILES);
		Files.createDirectories(project.resolve("Schema"));
		Files.copy(files.resolve("Steps.xmi"), project.resolve("Schema/Steps.xmi"));
		Files.writeString(project.resolve(".cimtool-settings"),
				"@prefix project: <http://cimtoole.langdale.com.au/2009/project/> .\n"
						+ "@prefix tool: <http://cimtoole.langdale.com.au/2009/setting#> .\n\n"
						+ "project: tool:merge_shadow_extensions \"true\" ;\n"
						+ "        tool:self_heal_on_import \"true\" .\n\n"
						+ "<http://cimtoole.langdale.com.au/2009/project/Schema/Steps.xmi>\n"
						+ "        tool:schema_namespace \"" + CIM + "\" .\n",
				StandardCharsets.UTF_8);
		File folder = project.toFile();
		CLISettings settings = new CLISettings(folder);
		schema = new CLISchemaParser(settings, folder).parse(settings.getSchemaFiles().get(0));
	}

	private static ProfileEditorSteps open(String profile) throws IOException {
		return new ProfileEditorSteps(read(profile), schema);
	}

	private static OntModel read(String profile) throws IOException {
		try (InputStream in = Files.newInputStream(files.resolve(profile))) {
			return ProfileEditorSteps.read(in);
		}
	}

	// The sequences

	static Set<String> sequences() {
		return new StepsWithTheHelper().sequences().keySet();
	}

	@ParameterizedTest
	@MethodSource("sequences")
	void everyStepGivesTheStoredResult(String sequence) throws Exception {
		new StepsWithTheHelper().run(sequence);
	}

	@Test
	void everyStoredResultBelongsToASequence() throws IOException {
		Set<String> stored = new TreeSet<>();
		try (Stream<Path> results = Files.list(files.resolve("Results"))) {
			results.forEach(file -> stored.add(file.getFileName().toString().replace(".txt", "")));
		}
		assertEquals(new TreeSet<>(sequences()), stored);
	}

	/** The classes that both test projects need are the same in both, but for the package. */
	@Test
	void theClassesHeldTwiceAreTheSame() throws IOException {
		Path root = TestProjects.repositoryRoot();
		for (String name : Arrays.asList("ProfileStepResults.java", "ProfileEditorSequences.java"))
			assertEquals(source(root.resolve(STEPS_TEST_PACKAGE).resolve(name)),
					source(root.resolve(SCREEN_TEST_PACKAGE).resolve(name)), name);
	}

	private static String source(Path file) throws IOException {
		return Files.readString(file).replace("\r", "").replaceFirst("(?m)^package .*;$", "");
	}

	/** Does the steps with {@link ProfileEditorSteps}. */
	private static final class StepsWithTheHelper extends ProfileEditorSequences {
		private ProfileEditorSteps editor;

		@Override
		protected void open(String profile) throws Exception {
			editor = ProfileEditorStepsTest.open(profile);
		}

		@Override
		protected OntModel profile() {
			return editor.profile();
		}

		@Override
		protected Node outline() {
			return editor.outline().getRoot();
		}

		@Override
		protected void select(String... path) {
			editor.select(path);
		}

		@Override
		protected List<Node> offered() {
			return editor.offered();
		}

		@Override
		protected void press(String button, List<String> options, List<String> uris) {
			ProfileModel tree = editor.outline();
			Refactory memory = tree.getRefactory();
			List<Option> chosen = new ArrayList<>();
			for (String option : options)
				chosen.add(option.equals("concrete") ? Option.CONCRETE
						: option.equals("required") ? Option.REQUIRED : Option.BY_REFERENCE);
			Option[] passed = chosen.toArray(new Option[0]);
			if (button.equals("to-left"))
				editor.add(uris, passed);
			else if (button.equals("anon-left"))
				editor.addLocalClass(uris.get(0));
			else
				editor.addWithMembers(uris.get(0), passed);
			assertSame(tree, editor.outline(), "the Outline keeps its tree");
			assertSame(memory, editor.outline().getRefactory(), "and what the tree remembers");
		}

		@Override
		protected void delete(String... names) {
			Refactory memory = editor.outline().getRefactory();
			editor.remove(names);
			assertSame(memory, editor.outline().getRefactory(), "the Outline keeps what it remembers");
		}

		@Override
		protected void allowMultipleProfiles(boolean allow) {
			editor.allowMultipleProfiles(allow);
		}

		@Override
		protected List<String> restriction() {
			editor.showRestriction();
			List<String> ticked = new ArrayList<>();
			List<String> numbers = new ArrayList<>();
			List<String> on = new ArrayList<>();
			List<String> choices = new ArrayList<>();
			for (String name : BOXES) {
				if (editor.isTicked(box(name)))
					ticked.add(name);
				if (editor.isOn(box(name)))
					on.add(name);
			}
			for (String name : FIELDS) {
				numbers.add(editor.text(field(name)));
				if (editor.isOn(field(name)))
					on.add(name);
			}
			for (Node choice : editor.choices())
				choices.add((editor.isChosen(choice) ? "[x] " : "[ ] ") + choice);
			return restrictionLines(ticked, numbers, on, choices);
		}

		@Override
		protected void check(String box, boolean state) {
			editor.tick(box(box), state);
		}

		@Override
		protected void number(String field, String number) {
			editor.enter(field(field), Integer.parseInt(number));
		}

		@Override
		protected void choose(String list, String name, boolean state) {
			if (list.equals("bases"))
				editor.superClass(name, state);
			else
				editor.associatedClass(name, state);
		}

		@Override
		protected void enterName(String name) {
			editor.rename(name);
		}

		@Override
		protected void enterComment(String text) {
			editor.comment(text);
		}

		@Override
		protected void setStereotype(String name, boolean state) {
			editor.stereotype(UML.NS + name, state);
		}

		@Override
		protected void store() {
			ProfileModel tree = editor.outline();
			Refactory memory = tree.getRefactory();
			OntModel edited = editor.profile();
			editor.save();
			assertSame(tree, editor.outline(), "the Outline keeps its tree");
			assertNotSame(memory, editor.outline().getRefactory(), "but forgets what it remembered");
			assertNotSame(edited, editor.profile(), "and shows the saved profile");
			// Anonymous elements can get another place in the file once, when they are read back.
			byte[] file = editor.save();
			assertArrayEquals(file, editor.save(), "from the second save on, the file is the same");
		}

		@Override
		protected String stored(String name) throws Exception {
			return Files.readString(files.resolve("Results").resolve(name + ".txt"));
		}

		private static Box box(String control) {
			for (Box box : Box.values())
				if (box.control().equals(control))
					return box;
			throw new IllegalArgumentException(control);
		}

		private static Field field(String control) {
			for (Field field : Field.values())
				if (field.control().equals(control))
					return field;
			throw new IllegalArgumentException(control);
		}
	}

	// What the helper refuses

	private interface Step {
		void run();
	}

	/** The step is refused with a message that names it, and the profile stays as it was. */
	private static void assertRefused(ProfileEditorSteps editor, String step, String reason, Step refused) {
		List<String> before = ProfileStepResults.lines(editor.profile());
		String message = assertThrows(Refused.class, refused::run).getMessage();
		assertTrue(message.contains(step), message);
		assertTrue(message.contains(reason), message);
		assertEquals(before, ProfileStepResults.lines(editor.profile()), "the profile after: " + step);
	}

	@Test
	void aClassTheListDoesNotOfferIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		assertRefused(editor, "add", "does not offer", () -> editor.add(CIM + "EndDevice"));
		assertRefused(editor, "add", "does not offer", () -> editor.addWithMembers(CIM + "EndDevice"));
		editor.select("EndDevice", "EndDeviceFunctions");
		assertRefused(editor, "add", "does not offer", () -> editor.add(CIM + "UsagePoint"));
		assertRefused(editor, "local class", "does not offer", () -> editor.addLocalClass(CIM + "UsagePoint"));
		editor.select("EndDevice");
		assertRefused(editor, "add", "does not offer", () -> editor.add(CIM + "Meter.formNumber"));
		assertRefused(editor, "local class", "for an association", () -> editor.addLocalClass(CIM + "Meter"));
	}

	/** Once the class of an association is one of its classes, the list offers none of its subclasses. */
	@Test
	void nothingBelowAClassAlreadyAddedIsOffered() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "EndDeviceFunctions").addLocalClass(CIM + "EndDeviceFunction");
		assertEquals(Collections.emptyList(), editor.offered());
		assertRefused(editor, "add", "does not offer", () -> editor.add(CIM + "ComFunction"));
	}

	@Test
	void aDescriptorThatIsNotConcreteIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.RDFS);
		assertRefused(editor, "add", "off", () -> editor.add(CIM + "Meter", Option.DESCRIPTOR));
		editor.select("IdentifiedObject");
		assertFalse(editor.isOn(Box.DESCRIPTOR));
		assertRefused(editor, "DESCRIPTOR", "off", () -> editor.tick(Box.DESCRIPTOR, true));
	}

	@Test
	void aMaximumTheSchemaFixesIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "isVirtual");
		assertRefused(editor, "MAXIMUM", "off", () -> editor.enter(Field.MAXIMUM, 2));
		assertRefused(editor, "AT_MOST_ONE", "off", () -> editor.tick(Box.AT_MOST_ONE, false));
		assertRefused(editor, "UNBOUNDED", "off", () -> editor.tick(Box.UNBOUNDED, true));
		editor.select("EndDevice", "EndDeviceFunctions");
		assertRefused(editor, "INVERSE_MAXIMUM", "off", () -> editor.enter(Field.INVERSE_MAXIMUM, 2));
		assertRefused(editor, "INVERSE_AT_MOST_ONE", "off", () -> editor.tick(Box.INVERSE_AT_MOST_ONE, false));
		assertRefused(editor, "INVERSE_UNBOUNDED", "off", () -> editor.tick(Box.INVERSE_UNBOUNDED, true));
	}

	@Test
	void aNumberTheFieldDoesNotTakeIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "EndDeviceFunctions").enter(Field.MAXIMUM, 3);
		assertRefused(editor, "MINIMUM", "above the maximum", () -> editor.enter(Field.MINIMUM, 4));
		assertRefused(editor, "MINIMUM", "not a number", () -> editor.enter(Field.MINIMUM, Integer.MAX_VALUE));
		assertRefused(editor, "MAXIMUM", "not a number", () -> editor.enter(Field.MAXIMUM, -1));
		assertRefused(editor, "MAXIMUM", "already", () -> editor.enter(Field.MAXIMUM, 3));
		editor.enter(Field.MINIMUM, 2);
		assertRefused(editor, "MAXIMUM", "above the maximum", () -> editor.enter(Field.MAXIMUM, 1));

		ProfileEditorSteps inverse = open(ProfileEditorSequences.RDFS);
		inverse.select("EndDevice", "UsagePoint").enter(Field.INVERSE_MAXIMUM, 4).enter(Field.INVERSE_MINIMUM, 2);
		assertRefused(inverse, "INVERSE_MINIMUM", "above the maximum", () -> inverse.enter(Field.INVERSE_MINIMUM, 5));
		assertRefused(inverse, "INVERSE_MAXIMUM", "above the maximum", () -> inverse.enter(Field.INVERSE_MAXIMUM, 1));
	}

	@Test
	void aTickThatChangesNothingIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "EndDeviceFunctions").enter(Field.MINIMUM, 2);
		assertRefused(editor, "AT_MOST_ONE", "no effect", () -> editor.tick(Box.AT_MOST_ONE, true));
		assertRefused(editor, "UNBOUNDED", "no effect", () -> editor.tick(Box.UNBOUNDED, false));
		assertRefused(editor, "AT_LEAST_ONE", "already", () -> editor.tick(Box.AT_LEAST_ONE, true));
		assertRefused(editor, "EndDeviceFunction", "already",
				() -> editor.associatedClass("EndDeviceFunction", false));
	}

	/** Each list of classes is shown for one kind of item. */
	@Test
	void aClassIsTickedOnlyInTheListThatIsShown() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.RDFS);
		editor.select("EndDevice");
		assertRefused(editor, "UsagePoint", "for an association", () -> editor.associatedClass("UsagePoint", true));
		editor.select("EndDevice", "UsagePoint");
		assertRefused(editor, "IdentifiedObject", "for a class", () -> editor.superClass("IdentifiedObject", true));
	}

	/** 'Allow multiple profiles per class' is shown, and counts, for the profile itself only. */
	@Test
	void multipleProfilesAreForTheProfileItself() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.allowMultipleProfiles(true).select("EndDevice");
		assertRefused(editor, "add", "does not offer", () -> editor.add(CIM + "EndDevice.isVirtual"));
		assertRefused(editor, "Allow multiple", "profile itself", () -> editor.allowMultipleProfiles(false));
	}

	@Test
	void multipleProfilesStayAllowedAfterSaving() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.allowMultipleProfiles(true).add(CIM + "EndDevice").save();
		editor.selectRoot().add(CIM + "EndDevice");
		assertEquals("[EndDevice, EndDevice1, EndDevice2, EndDeviceFunction]", editor.listed().toString());
	}

	@Test
	void anItemIsSelectedOnlyOnce() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		assertRefused(editor, "add", "only once",
				() -> editor.add(Arrays.asList(CIM + "UsagePoint", CIM + "UsagePoint")));
		assertRefused(editor, "remove", "only once", () -> editor.remove("EndDevice", "EndDevice"));
	}

	/** The list of the profile leaves out superclasses, so one cannot be removed there. */
	@Test
	void aSuperclassIsNotRemovedFromTheList() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.add(CIM + "Meter").select("Meter");
		assertRefused(editor, "remove", "not shown", () -> editor.remove("EndDevice"));
	}

	@Test
	void byReferenceIsRefusedForAnAttribute() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "isVirtual");
		assertRefused(editor, "BY_REFERENCE", "off", () -> editor.tick(Box.BY_REFERENCE, true));
		editor.select("EndDevice").add(CIM + "EndDevice.kind").select("EndDevice", "kind");
		assertRefused(editor, "BY_REFERENCE", "off", () -> editor.tick(Box.BY_REFERENCE, true));
	}

	@Test
	void theRestrictionTabHasNothingForTheProfileOrAnEnumeration() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		assertRefused(editor, "CONCRETE", "nothing to restrict", () -> editor.tick(Box.CONCRETE, true));
		assertEquals("", editor.text(Field.MINIMUM), "no number is shown for the profile itself");
		editor.add(Arrays.asList(CIM + "EndDeviceKind", CIM + "ElectronicAddress"));
		for (String name : Arrays.asList("EndDeviceKind", "ElectronicAddress")) {
			editor.select(name);
			assertRefused(editor, "CONCRETE", "nothing to restrict", () -> editor.tick(Box.CONCRETE, true));
			assertRefused(editor, "MINIMUM", "nothing to restrict", () -> editor.enter(Field.MINIMUM, 1));
		}
	}

	@Test
	void aLocalClassIsNeverConcrete() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "EndDeviceFunctions").addLocalClass(CIM + "ComFunction");
		editor.select("EndDevice", "EndDeviceFunctions", "ComFunction");
		assertRefused(editor, "CONCRETE", "off", () -> editor.tick(Box.CONCRETE, true));
		assertRefused(editor, "DESCRIPTOR", "off", () -> editor.tick(Box.DESCRIPTOR, true));
		assertRefused(editor, "MINIMUM", "off", () -> editor.enter(Field.MINIMUM, 1));
	}

	/** The controls are on for a named class that is shown inside another item, and do nothing. */
	@Test
	void aClassShownInsideAnotherItemIsNotRestrictedThere() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.RDFS);
		editor.add(CIM + "Meter");
		for (String[] path : new String[][] { { "Meter", "EndDevice" }, { "EndDevice", "UsagePoint", "UsagePoint" } }) {
			editor.select(path);
			assertTrue(editor.isOn(Box.CONCRETE) && editor.isOn(Box.DESCRIPTOR) && editor.isOn(Field.MINIMUM));
			assertRefused(editor, "CONCRETE", "no effect", () -> editor.tick(Box.CONCRETE, false));
			assertRefused(editor, "DESCRIPTOR", "no effect", () -> editor.tick(Box.DESCRIPTOR, true));
			assertRefused(editor, "MINIMUM", "no effect", () -> editor.enter(Field.MINIMUM, 1));
		}
	}

	@Test
	void aStereotypeThatDoesNotFitIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice");
		assertRefused(editor, "codelist", "not modifiable", () -> editor.stereotype(UML.codelist.getURI(), true));
		assertRefused(editor, "enumeration", "not modifiable", () -> editor.stereotype(UML.enumeration.getURI(), true));
		assertRefused(editor, "concrete", "already", () -> editor.stereotype(UML.concrete.getURI(), true));
		assertRefused(editor, "reviewed", "schema does not have it", () -> editor.stereotype(EXTENSION, true));
	}

	@Test
	void anEnumerationValueCannotBeDescribed() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.add(CIM + "EndDeviceKind").select("EndDeviceKind", "relay");
		assertRefused(editor, "rename", "comes back", () -> editor.rename("switch"));
		assertRefused(editor, "describe", "cannot be edited", () -> editor.comment("A relay."));
	}

	/** Refused until #463 is fixed, because the editor would remove the local class. */
	@Test
	void aRestrictionBesideALocalClassIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.add(CIM + "SimpleEndDeviceFunction");
		editor.select("EndDevice", "EndDeviceFunctions").addLocalClass(CIM + "ComFunction");
		assertRefused(editor, "AT_LEAST_ONE", "#463", () -> editor.tick(Box.AT_LEAST_ONE, true));
		assertRefused(editor, "MAXIMUM", "#463", () -> editor.enter(Field.MAXIMUM, 3));
		assertRefused(editor, "SimpleEndDeviceFunction", "#463",
				() -> editor.associatedClass("SimpleEndDeviceFunction", true));
	}

	/** Refused until #463 is fixed, because the editor would lose the number. */
	@Test
	void anInverseCardinalityWithoutAListOfClassesIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "EndDeviceFunctions");
		assertRefused(editor, "INVERSE_AT_LEAST_ONE", "#463", () -> editor.tick(Box.INVERSE_AT_LEAST_ONE, true));
		assertRefused(editor, "INVERSE_MINIMUM", "#463", () -> editor.enter(Field.INVERSE_MINIMUM, 1));
	}

	/**
	 * Refused until #463 is fixed. The profile was made in the editor by ticking
	 * the inverse 'At least one' of an association without a class, which makes a
	 * class appear that is not there. Removing it would delete the association.
	 */
	@Test
	void theClassThatAnInverseCardinalityMakesAppearIsNotTouched() throws IOException {
		ProfileEditorSteps editor = open(MADE_WITH_A_FAULT);
		editor.select("EndDevice", "EndDeviceFunctions");
		assertEquals(1, editor.listed().size());
		assertRefused(editor, "remove", "#463", () -> editor.remove(editor.listed().get(0).getName()));
		assertRefused(editor, "AT_LEAST_ONE", "#463", () -> editor.tick(Box.AT_LEAST_ONE, true));
	}

	@Test
	void anItemIsSelectedAgainAfterSaving() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice").save();
		assertRefused(editor, "nothing is selected", "after saving", () -> editor.comment("Lost."));
	}

	/** The editor draws the whole Outline again. */
	@Test
	void anItemIsSelectedAgainAfterAddingWithMembers() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.addWithMembers(CIM + "Meter");
		assertRefused(editor, "nothing is selected", "with members", () -> editor.add(CIM + "UsagePoint"));
	}

	@Test
	void aProfileWithoutAHeaderIsRefused() throws IOException {
		String text = Files.readString(files.resolve(ProfileEditorSequences.XSD)).replace("owl#Ontology", "owl#Thing");
		OntModel profile = ProfileEditorSteps.read(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
		String message = assertThrows(Refused.class, () -> new ProfileEditorSteps(profile, schema)).getMessage();
		assertTrue(message.contains("header"), message);
	}

	// What no sequence has

	/** A stereotype of the project's extensions file can be set on any item, if the project has it. */
	@Test
	void aStereotypeOfTheExtensionsFileIsSetAndCleared() throws Exception {
		OntModel extended = au.com.langdale.kena.Composition.copy(schema);
		OntResource stereotype = extended.createResource(EXTENSION);
		stereotype.addRDFType(UML.Stereotype);
		stereotype.addLabel("Reviewed", null);
		ProfileEditorSteps editor = new ProfileEditorSteps(read(ProfileEditorSequences.XSD), extended,
				Collections.<String, String>emptyMap(), Collections.singleton(EXTENSION));
		List<String> before = ProfileStepResults.lines(editor.profile());
		editor.select("EndDevice").stereotype(EXTENSION, true);
		assertTrue(ProfileStepResults.lines(editor.profile()).contains("EndDevice  stereotype uml:reviewed"));
		editor.stereotype(EXTENSION, false);
		assertEquals(before, ProfileStepResults.lines(editor.profile()));

		ProfileEditorSteps without = new ProfileEditorSteps(read(ProfileEditorSequences.XSD), extended);
		without.select("EndDevice");
		assertRefused(without, "reviewed", "not modifiable", () -> without.stereotype(EXTENSION, true));
	}

	@Test
	void theValuesOfAnEnumerationAreRestrictedByRemovingTheOthers() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.add(CIM + "EndDeviceKind").select("EndDeviceKind").removeAllValuesExcept("relay");
		assertEquals("[relay]", editor.listed().toString());
		assertRefused(editor, "keep", "not in the list", () -> editor.removeAllValuesExcept("meter"));
	}

	@Test
	void aRemovedValueOfAnEnumerationIsOfferedAgain() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.add(CIM + "EndDeviceKind").select("EndDeviceKind");
		assertEquals("[]", editor.offered().toString());
		editor.remove("sensor");
		assertEquals("[sensor]", editor.offered().toString());
		editor.add(CIM + "EndDeviceKind.sensor");
		assertEquals("[meter, relay, sensor]", editor.listed().toString());
	}

	/** The editor adds selected items in the order of its list, not in the order of selecting them. */
	@Test
	void severalItemsAreAddedInTheOrderOfTheList() throws IOException {
		List<List<String>> results = new ArrayList<>();
		for (List<String> uris : Arrays.asList(Arrays.asList(CIM + "ComFunction", CIM + "SimpleEndDeviceFunction"),
				Arrays.asList(CIM + "SimpleEndDeviceFunction", CIM + "ComFunction"))) {
			ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
			editor.select("EndDevice", "EndDeviceFunctions").add(uris);
			results.add(ProfileStepResults.lines(editor.profile()));
		}
		assertEquals(results.get(0), results.get(1));

		// Not the order of the names: a class is above its subclasses in the list.
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice", "EndDeviceFunctions")
				.add(Arrays.asList(CIM + "ComFunction", CIM + "EndDeviceFunction"));
		// The class added last comes first among the alternatives.
		String alternatives = "owl:unionOf [ComFunction, EndDeviceFunction]";
		assertTrue(ProfileStepResults.lines(editor.profile()).stream().anyMatch(line -> line.endsWith(alternatives)),
				() -> alternatives + " is not in " + ProfileStepResults.lines(editor.profile()));
	}

	/** Showing the Restriction tab is enough for the Outline to forget a class that has been removed. */
	@Test
	void showingTheRestrictionTabCorrectsTheMemory() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.RDFS);
		editor.add(CIM + "ElectronicAddress").remove("ElectronicAddress");
		editor.select("EndDevice").showRestriction().addWithMembers(CIM + "EndDevice.electronicAddress");
		assertTrue(ProfileStepResults.lines(editor.profile()).contains("ElectronicAddress  rdf:type owl:Class"));
	}

	/** The editor drops the spaces around a name, and keeps those of a description. */
	@Test
	void onlyANameIsTrimmed() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		editor.select("EndDevice").rename(" Device ").comment(" A device. ");
		assertEquals("Device", editor.selected().getName());
		assertEquals(" A device. ", editor.selected().getSubject().getComment());
	}

	@Test
	void aLocalClassIsToldFromANamedOneWithTheSameName() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		String[] functions = { "EndDevice", "EndDeviceFunctions" };
		editor.allowMultipleProfiles(true).add(CIM + "ComFunction");
		editor.select(functions).addLocalClass(CIM + "ComFunction");
		editor.select("EndDevice", "EndDeviceFunctions", ProfileEditorSteps.local("ComFunction"));
		assertTrue(editor.selected().getSubject().isAnon());
		editor.select("ComFunction");
		assertFalse(editor.selected().getSubject().isAnon());
		assertRefused(editor, "select", "not shown", () -> editor.select(ProfileEditorSteps.local("ComFunction")));
	}

	@Test
	void aNameThatStandsForTwoItemsIsRefused() throws IOException {
		ProfileEditorSteps editor = open(ProfileEditorSequences.XSD);
		String[] functions = { "EndDevice", "EndDeviceFunctions" };
		editor.select(functions).addLocalClass(CIM + "ComFunction");
		editor.select("EndDevice", "EndDeviceFunctions", "ComFunction").rename("SimpleEndDeviceFunction");
		editor.select(functions).add(CIM + "SimpleEndDeviceFunction");
		assertRefused(editor, "select", "stands for 2 items",
				() -> editor.select("EndDevice", "EndDeviceFunctions", "SimpleEndDeviceFunction"));
		editor.select("EndDevice", "EndDeviceFunctions", ProfileEditorSteps.local("SimpleEndDeviceFunction"));
		assertTrue(editor.selected().getSubject().isAnon());
	}

	/** The namespace prefixes of the project are written into the file, as the editor writes them. */
	@Test
	void savingWritesThePrefixesOfTheProject() throws IOException {
		ProfileEditorSteps editor = new ProfileEditorSteps(read(ProfileEditorSequences.XSD), schema,
				Collections.singletonMap("cim", CIM), Collections.<String>emptySet());
		String file = new String(editor.save(), StandardCharsets.UTF_8);
		assertTrue(file.contains("xmlns:cim=\"" + CIM + "\""), file);
		assertTrue(file.contains("xmlns=\"http://example.com/StepsXSD#\""), file);
	}
}
