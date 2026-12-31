/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimutil.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hp.hpl.jena.vocabulary.OWL;

import au.com.langdale.cimutil.test.ProfileEditorSteps.Box;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Field;
import au.com.langdale.inference.LOG;
import au.com.langdale.inference.RepairFunctors;
import au.com.langdale.inference.RepairFunctors.RepairAction;
import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.profiles.ProfileModel;
import au.com.langdale.profiles.cl.CLIBuilderPreferences;
import au.com.langdale.profiles.cl.CLIProfileTransformer;
import au.com.langdale.validation.ProfileValidator;
import au.com.langdale.validation.RepairMan;

/**
 * Removes a class from a profile while associations and attributes refer to it
 * (issue #495). Only that class goes from them.
 *
 * <p>
 * The target of each profile is named here or at the test. The tests for an RDFS
 * profile use {@code CGMES-DiagramLayout.owl}, a real CGMES profile from
 * cimug-org/CGMES-CIM17 (commit ad91068, Apache License 2.0), unchanged. Some of
 * its associations are stored in the direct form: the type of the association is
 * a subclass of the class, and has no list. No test uses a choice, a local class
 * or a second profile class with an RDFS profile.
 * </p>
 *
 * <p>
 * The tests for an XSD profile use {@code StepsXSD.owl}, which is made up,
 * because the test helper and the real editor are compared on its small schema.
 * Its classes are from IEC 61968 Part 9.
 * </p>
 *
 * <p>
 * Four profiles have the damage that CIMTool 2.3.1 did. They were made with the
 * code of 2.3.1, and are in {@code test-resources/remove-class}:
 * </p>
 * <ul>
 * <li><b>EmptyFirst</b> (XSD), from {@code StepsXSD.owl}: ComFunction,
 * ConnectDisconnectFunction and SimpleEndDeviceFunction were added, and ticked in
 * this order for EndDeviceFunctions. Then SimpleEndDeviceFunction was removed from
 * the profile.</li>
 * <li><b>EmptyMiddle</b> (XSD): the same, but ConnectDisconnectFunction was
 * removed.</li>
 * <li><b>EmptyBeforeLocal</b> (XSD), from {@code StepsXSD.owl}:
 * ConnectDisconnectFunction and SimpleEndDeviceFunction were added. For
 * EndDeviceFunctions, a local ComFunction with its attribute amrAddress was
 * created, and the two named classes were added one after the other. Then
 * SimpleEndDeviceFunction was removed from the profile.</li>
 * <li><b>EmptyOnly</b> (RDFS), from {@code CGMES-DiagramLayout.owl}: the inverse
 * 'At least one' was ticked for VisibleObjects of VisibilityLayer. Then
 * DiagramObject was removed from the profile.</li>
 * </ul>
 */
class RemoveClassTest {

	private static final String CIM = ProfileEditorSequences.CIM;
	private static final String XSD = ProfileEditorSequences.XSD;
	private static final String DIAGRAM_LAYOUT = "CGMES-DiagramLayout.owl";
	private static final String[] FUNCTIONS = { "EndDevice", "EndDeviceFunctions" };
	private static final String[] VISIBLE_OBJECTS = { "VisibilityLayer", "VisibleObjects" };
	private static final String EMPTY = "(empty)";

	@TempDir
	static Path folder;

	private static OntModel schema;

	@BeforeAll
	static void readTheSchema() throws Exception {
		schema = TestProjects.stepsSchema(folder.resolve("steps"), CIM);
	}

	// Lists of classes, XSD

	@Test
	void theLastOfThreeClasses() throws Exception {
		ProfileEditorSteps editor = withThreeFunctions();
		editor.selectRoot().remove("ComFunction");
		assertList(editor, FUNCTIONS, "SimpleEndDeviceFunction", "ConnectDisconnectFunction");
	}

	@Test
	void theOnlyClass() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(CIM + "ComFunction").select(FUNCTIONS).associatedClass("ComFunction", true);
		editor.selectRoot().remove("ComFunction");
		assertList(editor, FUNCTIONS);
	}

	@Test
	void twoClassesOfOneListInOneStep() throws Exception {
		ProfileEditorSteps editor = withThreeFunctions();
		editor.selectRoot().remove("SimpleEndDeviceFunction", "ConnectDisconnectFunction");
		assertList(editor, FUNCTIONS, "ComFunction");
	}

	@Test
	void oneOfTwoProfileClassesOfAnEnumerationAttribute() throws Exception {
		assertTheOtherStays("kind", "EndDeviceKind");
	}

	@Test
	void oneOfTwoProfileClassesOfACompoundAttribute() throws Exception {
		assertTheOtherStays("electronicAddress", "ElectronicAddress");
	}

	private static void assertTheOtherStays(String attribute, String type) throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.allowMultipleProfiles(true).add(CIM + type).add(CIM + type);
		editor.select("EndDevice").add(CIM + "EndDevice." + attribute);
		editor.select("EndDevice", attribute).associatedClass(type, true).associatedClass(type + "1", true);
		editor.selectRoot().remove(type + "1");
		assertList(editor, new String[] { "EndDevice", attribute }, type);
	}

	@Test
	void aClassThatTwoAssociationsReferTo() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(Arrays.asList(CIM + "Meter", CIM + "UsagePoint"));
		editor.select("UsagePoint").add(CIM + "UsagePoint.EndDevices");
		editor.select("UsagePoint", "EndDevices").associatedClass("EndDevice", true).associatedClass("Meter", true);
		editor.select("EndDeviceFunction").add(CIM + "EndDeviceFunction.EndDevice");
		editor.select("EndDeviceFunction", "EndDevice").associatedClass("Meter", true).associatedClass("EndDevice", true);
		assertEquals(Arrays.asList("Meter", "EndDevice"), list(editor, "UsagePoint", "EndDevices"));
		assertEquals(Arrays.asList("EndDevice", "Meter"), list(editor, "EndDeviceFunction", "EndDevice"));

		editor.selectRoot().remove("Meter");

		assertEquals(Arrays.asList("EndDevice"), list(editor, "EndDeviceFunction", "EndDevice"));
		assertList(editor, new String[] { "UsagePoint", "EndDevices" }, "EndDevice");
		assertEquals(Arrays.asList("EndDevice"), list(editor, "EndDeviceFunction", "EndDevice"), "after saving");
	}

	@Test
	void aClassBesideALocalClass() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(CIM + "SimpleEndDeviceFunction");
		editor.select(FUNCTIONS).addLocalClass(CIM + "ComFunction");
		editor.select("EndDevice", "EndDeviceFunctions", "ComFunction").add(CIM + "ComFunction.amrAddress");
		editor.select(FUNCTIONS).add(CIM + "SimpleEndDeviceFunction");
		editor.selectRoot().remove("SimpleEndDeviceFunction");
		assertList(editor, FUNCTIONS, "local ComFunction");
		assertEquals(Arrays.asList("amrAddress"), names(editor, "EndDevice", "EndDeviceFunctions", "ComFunction"));
	}

	@Test
	void aClassInAnAssociationInsideALocalClass() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(CIM + "Meter").select(FUNCTIONS).addLocalClass(CIM + "EndDeviceFunction");
		editor.select("EndDevice", "EndDeviceFunctions", "EndDeviceFunction").add(CIM + "EndDeviceFunction.EndDevice");
		String[] inside = { "EndDevice", "EndDeviceFunctions", "EndDeviceFunction", "EndDevice" };
		editor.select(inside).associatedClass("EndDevice", true).associatedClass("Meter", true);
		editor.selectRoot().remove("Meter");
		assertList(editor, inside, "EndDevice");
	}

	@Test
	void aClassTogetherWithTheClassThatRefersToIt() throws Exception {
		for (String[] order : new String[][] { { "Meter", "EndDeviceFunction" }, { "EndDeviceFunction", "Meter" } }) {
			ProfileEditorSteps editor = open(XSD);
			editor.add(CIM + "Meter").select("EndDeviceFunction").add(CIM + "EndDeviceFunction.EndDevice");
			editor.select("EndDeviceFunction", "EndDevice").associatedClass("EndDevice", true).associatedClass("Meter",
					true);
			editor.selectRoot().remove(order);
			for (int saved = 0; saved < 2; saved++) {
				assertEquals(Collections.emptyList(), unattached(editor.profile()), Arrays.toString(order));
				assertEquals(ProfileStepResults.lines(open(XSD).selectRoot().remove("EndDeviceFunction").profile()),
						ProfileStepResults.lines(editor.profile()), "nothing is left of either");
				editor.save();
			}
		}
	}

	@Test
	void aClassAndItsSubclassInOneList() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(CIM + "IdentifiedObject").add(Arrays.asList(CIM + "Meter", CIM + "UsagePoint"));
		editor.select("UsagePoint").add(CIM + "UsagePoint.EndDevices");
		editor.select("UsagePoint", "EndDevices").associatedClass("Meter", true).associatedClass("EndDevice", true);
		editor.selectRoot().remove("EndDevice");
		assertList(editor, new String[] { "UsagePoint", "EndDevices" }, "Meter");
		assertTrue(ProfileStepResults.lines(editor.profile()).contains("Meter  superclass IdentifiedObject"));
	}

	/** The type of an association gets no superclass in place of the removed class. A local class does. */
	@Test
	void aLocalClassThatHasTheRemovedClassAsItsSuperclass() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(CIM + "IdentifiedObject").add(CIM + "Meter");
		editor.select("EndDeviceFunction").add(CIM + "EndDeviceFunction.EndDevice");
		String[] association = { "EndDeviceFunction", "EndDevice" };
		editor.select(association).addLocalClass(CIM + "Meter");
		editor.select("EndDeviceFunction", "EndDevice", "Meter").superClass("EndDevice", true);
		editor.selectRoot().remove("EndDevice");
		assertList(editor, association, "local Meter");
		assertEquals(Arrays.asList("IdentifiedObject"), names(editor, "EndDeviceFunction", "EndDevice", "Meter"));
	}

	@Test
	void theSchemaHasTheRemainingChoice() throws Exception {
		ProfileEditorSteps editor = withThreeFunctions();
		editor.selectRoot().remove("SimpleEndDeviceFunction");
		assertList(editor, FUNCTIONS, "ConnectDisconnectFunction", "ComFunction");
		String xsd = generate(editor.save(), schema, "xsd");
		Matcher choice = Pattern.compile("<xs:choice.*?</xs:choice>", Pattern.DOTALL).matcher(xsd);
		assertTrue(choice.find(), xsd);
		assertTrue(choice.group().contains("m:ComFunction\""), choice.group());
		assertTrue(choice.group().contains("m:ConnectDisconnectFunction\""), choice.group());
		assertFalse(xsd.contains("SimpleEndDeviceFunction"), xsd);
	}

	// Associations of an RDFS profile

	/** The association keeps no class, and does not refer to IdentifiedObject, the superclass, instead. */
	@Test
	void theClassOfAnAssociationInTheDirectForm() throws Exception {
		OntModel cgmes = TestProjects.sampleSchema();
		ProfileEditorSteps editor = open(DIAGRAM_LAYOUT, cgmes);
		String[] association = { "DiagramObject", "Diagram" };
		assertEquals(Arrays.asList("Diagram"), names(editor, association));

		editor.selectRoot().remove("Diagram");

		for (int saved = 0; saved < 2; saved++) {
			assertEquals(Collections.emptyList(), names(editor, association));
			assertEquals(Collections.emptyList(), unattached(editor.profile()));
			assertEquals(0, problems(editor.profile(), cgmes).size());
			editor.save();
		}
		assertEquals("Diagram", rdfsProperty(editor, cgmes, "DiagramObject.Diagram", "rdfs:range"));
	}

	/**
	 * DiagramObject is the class of an association in the direct form, and has a subclass in the profile. The
	 * subclass gets its superclass, the association does not. Which of the two is handled first depends on the names
	 * of the anonymous nodes in the file. They have no meaning, so the test gives them 20 different sets of names.
	 */
	@Test
	void aClassWithASubclassAndAnAssociationInTheDirectForm() throws Exception {
		OntModel cgmes = TestProjects.sampleSchema();
		String stored;
		try (InputStream in = RemoveClassTest.class.getResourceAsStream("/remove-class/" + DIAGRAM_LAYOUT)) {
			stored = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		for (int ix = 0; ix < 20; ix++) {
			String renamed = stored.replace("rdf:nodeID=\"", "rdf:nodeID=\"N" + ix);
			ProfileEditorSteps editor = new ProfileEditorSteps(
					ProfileEditorSteps.read(new ByteArrayInputStream(renamed.getBytes(StandardCharsets.UTF_8))), cgmes);
			editor.selectRoot().remove("DiagramObject");
			assertEquals(Collections.emptyList(), names(editor, "DiagramObjectPoint", "DiagramObject"));
			assertTrue(ProfileStepResults.lines(editor.profile())
					.contains("TextDiagramObject  superclass IdentifiedObject"));
			assertEquals(Collections.emptyList(), unattached(editor.profile()));
		}
	}

	@Test
	void theOnlyClassOfAnAssociationWithAnInverseCardinality() throws Exception {
		OntModel cgmes = TestProjects.sampleSchema();
		ProfileEditorSteps editor = open(DIAGRAM_LAYOUT, cgmes);
		editor.select(VISIBLE_OBJECTS).tick(Box.INVERSE_AT_LEAST_ONE, true);
		editor.selectRoot().remove("DiagramObject");
		assertList(editor, VISIBLE_OBJECTS);
		assertEquals(Collections.emptyList(), names(editor, "DiagramObjectPoint", "DiagramObject"), "in the direct form");
		assertInverseIsWritten(editor, cgmes);
	}

	private static void assertInverseIsWritten(ProfileEditorSteps editor, OntModel cgmes) throws Exception {
		assertEquals("1", editor.select(VISIBLE_OBJECTS).text(Field.INVERSE_MINIMUM));
		assertEquals("Yes", rdfsProperty(editor, cgmes, "VisibilityLayer.VisibleObjects", "cims:AssociationUsed"));
		assertEquals("No", rdfsProperty(editor, cgmes, "DiagramObject.VisibilityLayers", "cims:AssociationUsed"));
		assertEquals("M:1..n", rdfsProperty(editor, cgmes, "DiagramObject.VisibilityLayers", "cims:multiplicity"));
	}

	// Profiles that CIMTool 2.3.1 has damaged. The target is XSD, except where a test says RDFS.

	@Test
	void theClassesBehindAnEmptyFirstEntryAreShown() throws Exception {
		ProfileEditorSteps editor = open("EmptyFirst-2.3.1.owl");
		assertEquals(Arrays.asList(EMPTY, "ConnectDisconnectFunction", "ComFunction"), list(editor, FUNCTIONS));
		assertEquals(Arrays.asList("ComFunction", "ConnectDisconnectFunction"), names(editor, FUNCTIONS));
	}

	@Test
	void aClassTickedWithAnEmptyFirstEntryIsAddedToTheOthers() throws Exception {
		ProfileEditorSteps editor = open("EmptyFirst-2.3.1.owl");
		editor.select(FUNCTIONS).associatedClass("EndDeviceFunction", true);
		assertEquals(Arrays.asList("ComFunction", "ConnectDisconnectFunction", "EndDeviceFunction"),
				names(editor, FUNCTIONS));
		assertEquals(Collections.emptyList(), unattached(editor.profile()));
	}

	@Test
	void aClassRemovedWithAnEmptyFirstEntryLeavesTheOther() throws Exception {
		ProfileEditorSteps editor = open("EmptyFirst-2.3.1.owl");
		editor.selectRoot().remove("ConnectDisconnectFunction");
		assertList(editor, FUNCTIONS, EMPTY, "ComFunction");
	}

	@Test
	void theClassesAroundAnEmptyEntryAreShown() throws Exception {
		ProfileEditorSteps editor = open("EmptyMiddle-2.3.1.owl");
		assertEquals(Arrays.asList("SimpleEndDeviceFunction", EMPTY, "ComFunction"), list(editor, FUNCTIONS));
		assertEquals(Arrays.asList("ComFunction", "SimpleEndDeviceFunction"), names(editor, FUNCTIONS));
	}

	@Test
	void aClassRemovedBeforeAnEmptyEntryLeavesTheOther() throws Exception {
		ProfileEditorSteps editor = open("EmptyMiddle-2.3.1.owl");
		editor.selectRoot().remove("SimpleEndDeviceFunction");
		assertList(editor, FUNCTIONS, EMPTY, "ComFunction");
	}

	@Test
	void aClassClearedBeforeAnEmptyEntryLeavesTheOther() throws Exception {
		ProfileEditorSteps editor = open("EmptyMiddle-2.3.1.owl");
		editor.select(FUNCTIONS).associatedClass("SimpleEndDeviceFunction", false);
		assertEquals(Arrays.asList("ComFunction"), names(editor, FUNCTIONS));
		assertEquals(Collections.emptyList(), unattached(editor.profile()));
	}

	@Test
	void openingAndSavingADamagedProfileChangesNoStatement() throws Exception {
		for (String file : Arrays.asList("EmptyFirst-2.3.1.owl", "EmptyMiddle-2.3.1.owl", "EmptyBeforeLocal-2.3.1.owl")) {
			ProfileEditorSteps editor = open(file);
			List<String> before = ProfileStepResults.lines(editor.profile());
			editor.save();
			assertEquals(before, ProfileStepResults.lines(editor.profile()), file);
		}
	}

	@Test
	void aLocalClassBehindAnEmptyFirstEntryIsShownWithItsContents() throws Exception {
		ProfileEditorSteps editor = open("EmptyBeforeLocal-2.3.1.owl");
		assertEquals(Arrays.asList(EMPTY, "ConnectDisconnectFunction", "local ComFunction"), list(editor, FUNCTIONS));
		assertEquals(Arrays.asList("ComFunction", "ConnectDisconnectFunction"), names(editor, FUNCTIONS));
		assertEquals(Arrays.asList("amrAddress"), names(editor, "EndDevice", "EndDeviceFunctions", "ComFunction"));

		editor.selectRoot().remove("ConnectDisconnectFunction");

		assertList(editor, FUNCTIONS, EMPTY, "local ComFunction");
		assertEquals(Arrays.asList("amrAddress"), names(editor, "EndDevice", "EndDeviceFunctions", "ComFunction"));
	}

	/** The target of this profile is RDFS. */
	@Test
	void anAssociationThatLostItsOnlyClassShowsNoFalseClass() throws Exception {
		OntModel cgmes = TestProjects.sampleSchema();
		ProfileEditorSteps editor = open("EmptyOnly-2.3.1.owl", cgmes);
		assertEquals(Arrays.asList(EMPTY), list(editor, VISIBLE_OBJECTS));
		assertEquals(Collections.emptyList(), names(editor, VISIBLE_OBJECTS));
		assertInverseIsWritten(editor, cgmes);
	}

	// The Profile Repair Editor, XSD. The schema without the class is made up, and stands for an update that drops it.

	@Test
	void aClassTheSchemaNoLongerHasIsRepairedAway() throws Exception {
		ProfileEditorSteps editor = withThreeFunctions();
		editor.save();
		assertRepaired(editor.profile(), "SimpleEndDeviceFunction", "ConnectDisconnectFunction", "ComFunction");
	}

	@Test
	void theOnlyClassOfAnAssociationIsRepairedAway() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(CIM + "ComFunction").select(FUNCTIONS).associatedClass("ComFunction", true);
		editor.save();
		assertRepaired(editor.profile(), "ComFunction");
	}

	private static void assertRepaired(OntModel profile, String dropped, String... remaining) throws Exception {
		OntModel updated = Composition.copy(schema);
		updated.createResource(CIM + dropped).remove();

		RepairMan repairs = new RepairMan();
		OntModel log = check(profile, updated);
		for (ResIterator it = log.listIndividuals(log.createResource(REMOVE)); it.hasNext();) {
			RepairAction action = RepairFunctors.getAction(it.nextResource());
			if (action.getDescription().equals("remove all references to http://example.com/StepsXSD#" + dropped))
				repairs.addAction(action);
		}
		assertEquals(1, repairs.size(), "the repair that removes the class is offered");
		OntModel repaired = repairs.apply(profile);

		ProfileModel outline = new ProfileModel();
		outline.setOntModel(repaired);
		outline.setBackgroundModel(updated);
		assertEquals(Arrays.asList(remaining), list(item(outline.getRoot(), FUNCTIONS).getSubject()));
		assertEquals(Collections.emptyList(), unattached(repaired));
		assertEquals(0, problems(repaired, updated).size());
	}

	private static final String REMOVE = "http://langdale.com.au/2009/Repair#remove";

	// Helpers

	private static ProfileEditorSteps open(String file) throws Exception {
		return open(file, schema);
	}

	private static ProfileEditorSteps open(String file, OntModel schema) throws IOException {
		try (InputStream in = file.equals(XSD)
				? Files.newInputStream(TestProjects.repositoryRoot().resolve(TestProjects.STEPS_FILES).resolve(XSD))
				: RemoveClassTest.class.getResourceAsStream("/remove-class/" + file)) {
			return new ProfileEditorSteps(ProfileEditorSteps.read(in), schema);
		}
	}

	/** EndDeviceFunctions with three classes. The one ticked last is the first in the stored list. */
	private static ProfileEditorSteps withThreeFunctions() throws Exception {
		ProfileEditorSteps editor = open(XSD);
		editor.add(Arrays.asList(CIM + "ComFunction", CIM + "ConnectDisconnectFunction",
				CIM + "SimpleEndDeviceFunction"));
		editor.select(FUNCTIONS).associatedClass("ComFunction", true).associatedClass("ConnectDisconnectFunction", true)
				.associatedClass("SimpleEndDeviceFunction", true);
		return editor;
	}

	/**
	 * The stored list has these classes, empty entries of an earlier release included, and no other entry. The
	 * Outline shows the classes, nothing is left unattached, and saving changes none of this.
	 */
	private static void assertList(ProfileEditorSteps editor, String[] association, String... classes) {
		assertEquals(Arrays.asList(classes), list(editor, association));
		int empty = Collections.frequency(Arrays.asList(classes), EMPTY);
		assertEquals(classes.length - empty, names(editor, association).size(), "shown in the Outline");
		assertEquals(Collections.emptyList(), unattached(editor.profile()));
		editor.save();
		assertEquals(Arrays.asList(classes), list(editor, association), "after saving");
		assertEquals(Collections.emptyList(), unattached(editor.profile()), "after saving");
	}

	/** The stored list of an association or attribute, entry by entry. */
	private static List<String> list(ProfileEditorSteps editor, String... association) {
		return list(editor.select(association).selected().getSubject());
	}

	private static List<String> list(OntResource type) {
		List<String> entries = new ArrayList<>();
		OntResource entry = type.getResource(OWL.unionOf);
		assertTrue(entry != null, "a list is stored");
		for (; !entry.isEmpty(); entry = entry.getRest()) {
			OntResource clss = entry.getFirstResource();
			entries.add(clss == null ? EMPTY : clss.isAnon() ? "local " + clss.getLabel() : clss.getLocalName());
		}
		return entries;
	}

	/** The names that the Outline shows below an item. */
	private static List<String> names(ProfileEditorSteps editor, String... path) {
		List<String> names = new ArrayList<>();
		for (Object child : item(editor.outline().getRoot(), path).getChildren())
			names.add(((Node) child).getName());
		return names;
	}

	private static Node item(Node top, String... path) {
		Node item = top;
		for (String name : path) {
			Node found = null;
			for (Object child : item.getChildren())
				if (((Node) child).getName().equals(name))
					found = (Node) child;
			assertTrue(found != null, name + " is shown in " + item.getChildren());
			item = found;
		}
		return item;
	}

	private static List<String> unattached(OntModel profile) {
		List<String> lines = new ArrayList<>();
		for (String line : ProfileStepResults.lines(profile))
			if (line.contains("(not attached)"))
				lines.add(line);
		return lines;
	}

	private static OntModel check(OntModel profile, OntModel schema) throws Exception {
		ProfileValidator validator = new ProfileValidator(profile, Composition.copy(schema));
		validator.run();
		return validator.getLog();
	}

	private static List<String> problems(OntModel profile, OntModel schema) throws Exception {
		List<String> problems = new ArrayList<>();
		for (ResIterator it = check(profile, schema).listIndividuals(LOG.Problem); it.hasNext();)
			problems.add(it.nextResource().toString());
		return problems;
	}

	private static String generate(byte[] profile, OntModel schema, String builder) throws Exception {
		Path project = Files.createTempDirectory(folder, "project");
		Path file = Files.createDirectories(project.resolve("Profiles")).resolve("Profile.owl");
		Files.write(file, profile);
		CLIProfileTransformer transformer = new CLIProfileTransformer(new CLIBuilderPreferences(project.toFile()));
		transformer.setProfile(file.toFile());
		transformer.addSchema(schema);
		transformer.setBuilder(builder);
		transformer.setOutputDirectory(Files.createDirectories(project.resolve("output")).toFile());
		transformer.transform();
		return new String(Files.readAllBytes(transformer.getOutputFile().toPath()), StandardCharsets.UTF_8);
	}

	/** One value of an association in the rdfs-2020 output, which describes the association once. */
	private static String rdfsProperty(ProfileEditorSteps editor, OntModel schema, String association, String property)
			throws Exception {
		String rdfs = generate(editor.save(), schema, "rdfs-2020");
		Matcher description = Pattern.compile(
				"<rdf:Description rdf:about=\"[^\"]*#" + Pattern.quote(association) + "\">.*?</rdf:Description>",
				Pattern.DOTALL).matcher(rdfs);
		assertTrue(description.find(), association + " is written");
		Matcher value = Pattern.compile("<" + property + "(?: rdf:resource=\"[^\"]*#([^\"]*)\"/>|[^>]*>([^<]*)<)")
				.matcher(description.group());
		assertTrue(value.find(), description.group());
		assertFalse(description.find(), association + " is written once");
		return value.group(1) != null ? value.group(1) : value.group(2);
	}
}
