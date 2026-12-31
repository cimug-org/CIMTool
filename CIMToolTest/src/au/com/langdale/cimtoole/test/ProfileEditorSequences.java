/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.kena.OntModel;

/**
 * The sequences of editing steps that {@code ProfileEditorStepsTest} does with
 * the test helper and {@code ProfileEditorScreenTest} does in the real Profile
 * Editor (issue #494). A subclass does each step its own way. After every step
 * the profile, and what the editor shows, is compared with the stored result.
 *
 * <p>
 * Classes and properties are named as in the schema, {@code Steps.xmi}, and
 * items as the Outline shows them. Controls have the names they have in the
 * editor's code.
 * </p>
 *
 * <p>
 * No sequence has a step whose result is a known fault: a whole class is added
 * including members only when that creates no other class (#497), a class that
 * has been removed is not used again before the Outline forgets it, and nothing
 * is changed on the Restriction tab beside a local class (#463).
 * </p>
 *
 * <p>
 * This class is in CIMUtilTest and, but for its package, the same in
 * CIMToolTest, because neither project can use the other's classes.
 * {@code ProfileEditorStepsTest} fails when the two differ.
 * </p>
 */
public abstract class ProfileEditorSequences {

	/** The namespace of the schema. */
	public static final String CIM = "http://iec.ch/TC57/CIM100#";
	/** The starting profile for the XSD builders. */
	public static final String XSD = "StepsXSD.owl";
	/** The starting profile for the RDFS builders. */
	public static final String RDFS = "StepsRDFS.owl";

	private static final String[] FUNCTIONS = { "EndDevice", "EndDeviceFunctions" };
	private static final String[] KIND = { "EndDevice", "kind" };
	private static final String[] ADDRESS = { "EndDevice", "electronicAddress" };
	private static final String[] USAGE_POINT = { "EndDevice", "UsagePoint" };

	/** The boxes and fields of the Restriction tab, in the order in which they are written down. */
	public static final List<String> BOXES = Arrays.asList("concrete", "description", "reference", "require", "single",
			"unbounded", "inverse-require", "inverse-single", "inverse-unbounded");
	public static final List<String> FIELDS = Arrays.asList("minimum", "maximum", "inverse-minimum",
			"inverse-maximum");

	/** A sequence of steps. */
	public interface Sequence {
		void run() throws Exception;
	}

	private ProfileStepResults results;
	private String[] selected;

	// What a subclass does

	/** Opens a new copy of a starting profile. */
	protected abstract void open(String profile) throws Exception;

	/** The profile as it is now. */
	protected abstract OntModel profile();

	/** The top of the Outline. */
	protected abstract Node outline();

	/** Selects an item in the Outline. No name selects the profile itself. */
	protected abstract void select(String... path) throws Exception;

	/** What the list of the schema offers on the Add/Remove tab. */
	protected abstract List<Node> offered() throws Exception;

	/** Ticks the options, selects the items by their URIs and presses one of the buttons that add. */
	protected abstract void press(String button, List<String> options, List<String> uris) throws Exception;

	/** Selects the items by their names in the list of the profile and removes them. */
	protected abstract void delete(String... names) throws Exception;

	/** Ticks or clears 'Allow multiple profiles per class'. */
	protected abstract void allowMultipleProfiles(boolean allow) throws Exception;

	/** Shows the Restriction tab for the selected item and returns what it shows. */
	protected abstract List<String> restriction() throws Exception;

	/** Ticks or clears a checkbox of the Restriction tab. */
	protected abstract void check(String box, boolean state) throws Exception;

	/** Enters a number in a field of the Restriction tab. */
	protected abstract void number(String field, String number) throws Exception;

	/** Ticks or clears a class in one of the lists of the Restriction tab, 'bases' or 'assoc'. */
	protected abstract void choose(String list, String name, boolean state) throws Exception;

	/** Enters a name on the Description tab. */
	protected abstract void enterName(String name) throws Exception;

	/** Enters a description on the Description tab and leaves the field. */
	protected abstract void enterComment(String text) throws Exception;

	/** Ticks or clears a stereotype on the Stereotypes tab. */
	protected abstract void setStereotype(String name, boolean state) throws Exception;

	/** Saves the profile, and waits until the editor has loaded the saved one. */
	protected abstract void store() throws Exception;

	/** Reads the text of a stored result. */
	protected abstract String stored(String name) throws Exception;

	// The sequences

	/** All sequences by their names, which are the names of the stored results. */
	public final Map<String, Sequence> sequences() {
		Map<String, Sequence> all = new LinkedHashMap<>();
		all.put("X1-Adding", this::adding);
		all.put("X2-LocalClasses", this::localClasses);
		all.put("X3-LocalInsideLocal", this::localInsideLocal);
		all.put("X4-Enumerations", this::enumerations);
		all.put("X5-SeveralProfileClasses", this::severalProfileClasses);
		all.put("X6-Removing", this::removing);
		all.put("X7-RestrictionOfProperties", this::restrictionOfProperties);
		all.put("X8-Description", this::description);
		all.put("X9-Stereotypes", this::stereotypes);
		all.put("X10-RestrictionOfAClass", this::restrictionOfAClass);
		all.put("X11-AttributesWithAClass", this::attributesWithAClass);
		all.put("X12-RemovingAssociatedClasses", this::removingAssociatedClasses);
		all.put("R1-RestrictionOfAClass", this::restrictionOfAClassForRDFS);
		all.put("R2-InverseCardinality", this::inverseCardinality);
		all.put("R3-IncludingMembers", this::includingMembers);
		all.put("R4-Stereotypes", this::stereotypesForRDFS);
		all.put("R5-MemoryAfterSaving", this::memoryAfterSaving);
		all.put("R6-MemoryAfterTheRestrictionTab", this::memoryAfterTheRestrictionTab);
		all.put("R7-RemovingAnAssociatedClass", this::removingAnAssociatedClass);
		return all;
	}

	/** Does a sequence, saves, and compares the whole profile. */
	public final void run(String name) throws Exception {
		run(name, stored(name));
	}

	/** Does a sequence and returns the text of its result. Without a stored result it makes a new one. */
	public final String run(String name, String stored) throws Exception {
		results = new ProfileStepResults(name, stored);
		open(name.startsWith("X") ? XSD : RDFS);
		results.start(profile());
		at();
		sequences().get(name).run();
		save();
		results.end(profile());
		return results.text();
	}

	private void adding() throws Exception {
		add("IdentifiedObject");
		addWith("concrete", "Meter", "UsagePoint", "SimpleEndDeviceFunction");
		at("EndDevice");
		addWith("required", "EndDevice.kind");
		addWith("by-reference", "EndDevice.UsagePoint");
		add("EndDevice.electronicAddress");
		at(FUNCTIONS);
		add("SimpleEndDeviceFunction");
		// The Outline shows the classes this creates only after saving, which is a fault.
		addUnseen("ComFunction", "ConnectDisconnectFunction");
	}

	private void localClasses() throws Exception {
		add("SimpleEndDeviceFunction");
		at(FUNCTIONS);
		addLocal("ComFunction");
		// The editor leaves the option out for a local class.
		addLocalWith("concrete", "ConnectDisconnectFunction");
		at("EndDevice", "EndDeviceFunctions", "ComFunction");
		add("ComFunction.amrAddress");
		at(FUNCTIONS);
		add("SimpleEndDeviceFunction");
		remove("ConnectDisconnectFunction");
	}

	private void localInsideLocal() throws Exception {
		at(FUNCTIONS);
		addLocal("EndDeviceFunction");
		at("EndDevice", "EndDeviceFunctions", "EndDeviceFunction");
		add("EndDeviceFunction.EndDevice");
		at("EndDevice", "EndDeviceFunctions", "EndDeviceFunction", "EndDevice");
		addLocal("Meter");
		at("EndDevice", "EndDeviceFunctions", "EndDeviceFunction", "EndDevice", "Meter");
		add("Meter.formNumber");
		superClass("EndDevice", true);
		superClass("EndDevice", false);
	}

	private void enumerations() throws Exception {
		add("EndDeviceKind");
		at("EndDeviceKind");
		remove("sensor");
		at("EndDevice");
		add("EndDevice.kind");
		at(KIND);
		addLocal("EndDeviceKind");
		at("EndDevice", "kind", "EndDeviceKind");
		remove("relay");
		remove("sensor");
	}

	private void severalProfileClasses() throws Exception {
		add("ComFunction");
		allowMultipleProfiles(true);
		add("ComFunction");
		at(FUNCTIONS);
		associatedClass("ComFunction1", true);
		associatedClass("ComFunction", true);
		associatedClass("ComFunction1", false);
		at();
		add("IdentifiedObject");
		add("IdentifiedObject");
		at("EndDevice");
		superClass("IdentifiedObject1", true);
		superClass("IdentifiedObject1", false);
	}

	private void removing() throws Exception {
		add("IdentifiedObject");
		add("Meter", "SimpleEndDeviceFunction");
		at(FUNCTIONS);
		addLocal("ComFunction");
		add("SimpleEndDeviceFunction");
		remove("SimpleEndDeviceFunction");
		at("EndDevice");
		remove("isVirtual");
		remove("EndDeviceFunctions");
		at();
		remove("EndDevice");
	}

	private void restrictionOfProperties() throws Exception {
		add("ComFunction", "SimpleEndDeviceFunction");
		at(FUNCTIONS);
		associatedClass("ComFunction", true);
		tick("require", true);
		enter("maximum", "3");
		enter("minimum", "2");
		tick("require", false);
		tick("unbounded", true);
		tick("single", true);
		tick("single", false);
		tick("unbounded", false);
		tick("reference", true);
		tick("reference", false);
		associatedClass("SimpleEndDeviceFunction", true);
		associatedClass("ComFunction", false);
		at("EndDevice", "isVirtual");
		tick("require", true);
	}

	private void description() throws Exception {
		at(FUNCTIONS);
		addLocal("ComFunction");
		at("EndDevice");
		rename("Device");
		comment("A device.");
		at("Device", "isVirtual");
		rename("virtual");
		comment("Virtual or not.");
		at("Device", "EndDeviceFunctions");
		rename("Functions");
		at("Device", "Functions", "ComFunction");
		rename("Communication");
		comment("Local.");
	}

	private void stereotypes() throws Exception {
		add("EndDeviceKind");
		at("EndDevice");
		add("EndDevice.kind");
		at(KIND);
		addLocal("EndDeviceKind");
		at("EndDevice", "isVirtual");
		stereotype("xsdattribute", true);
		stereotype("xsdattribute", false);
		at("EndDevice", "kind", "EndDeviceKind");
		stereotype("codelist", true);
		stereotype("codelist", false);
		at("EndDeviceKind");
		stereotype("codelist", true);
		at(FUNCTIONS);
		stereotype("preserve", true);
		stereotype("preserve", false);
		at("EndDevice");
		stereotype("xsdattributegroup", true);
		stereotype("xsdattributegroup", false);
		stereotype("hideondiagrams", true);
	}

	private void restrictionOfAClass() throws Exception {
		at("EndDevice");
		tick("require", true);
		enter("maximum", "5");
		enter("minimum", "2");
		tick("require", false);
		tick("single", true);
		tick("single", false);
		tick("unbounded", false);
		tick("unbounded", true);
		enter("minimum", "1");
		enter("maximum", "4");
		tick("concrete", false);
		tick("concrete", true);
	}

	private void attributesWithAClass() throws Exception {
		add("EndDeviceKind", "ElectronicAddress");
		at("EndDevice");
		add("EndDevice.kind", "EndDevice.electronicAddress");
		at(KIND);
		add("EndDeviceKind");
		associatedClass("EndDeviceKind", false);
		associatedClass("EndDeviceKind", true);
		tick("require", true);
		at(ADDRESS);
		associatedClass("ElectronicAddress", true);
		associatedClass("ElectronicAddress", false);
		tick("require", true);
		addLocal("ElectronicAddress");
		at("EndDevice", "electronicAddress", "ElectronicAddress");
		add("ElectronicAddress.email1");
	}

	/** Removes the class in the middle of a list, the first one, and the last two together (issue #495). */
	private void removingAssociatedClasses() throws Exception {
		add("ComFunction", "ConnectDisconnectFunction", "SimpleEndDeviceFunction");
		at(FUNCTIONS);
		associatedClass("EndDeviceFunction", true);
		associatedClass("ComFunction", true);
		associatedClass("ConnectDisconnectFunction", true);
		associatedClass("SimpleEndDeviceFunction", true);
		at();
		remove("ConnectDisconnectFunction");
		remove("SimpleEndDeviceFunction");
		remove("ComFunction", "EndDeviceFunction");
	}

	private void restrictionOfAClassForRDFS() throws Exception {
		at("EndDevice");
		tick("description", true);
		tick("description", false);
		tick("description", true);
		superClass("IdentifiedObject", false);
		superClass("IdentifiedObject", true);
		tick("concrete", false);
		tick("concrete", true);
	}

	private void inverseCardinality() throws Exception {
		at(USAGE_POINT);
		tick("inverse-require", true);
		enter("inverse-maximum", "4");
		enter("inverse-minimum", "2");
		tick("require", true);
		tick("inverse-require", false);
		tick("inverse-single", true);
		tick("inverse-single", false);
		tick("inverse-unbounded", false);
		tick("inverse-unbounded", true);
		enter("inverse-minimum", "1");
	}

	private void includingMembers() throws Exception {
		addWithMembers("Meter");
		at("EndDevice");
		addWithMembers("EndDevice.electronicAddress");
		at("UsagePoint");
		addWithMembers("UsagePoint.EndDevices");
	}

	private void stereotypesForRDFS() throws Exception {
		at("EndDevice");
		stereotype("description", true);
		stereotype("description", false);
		stereotype("concrete", false);
		stereotype("concrete", true);
		at(USAGE_POINT);
		stereotype("byreference", true);
		stereotype("byreference", false);
	}

	private void memoryAfterSaving() throws Exception {
		add("ElectronicAddress");
		remove("ElectronicAddress");
		save();
		at("EndDevice");
		addWithMembers("EndDevice.electronicAddress");
	}

	/** Removes the only class of an association that has an inverse cardinality (issue #495). */
	private void removingAnAssociatedClass() throws Exception {
		at(USAGE_POINT);
		tick("inverse-require", true);
		at();
		remove("UsagePoint");
		at(USAGE_POINT);
		List<String> shown = new ArrayList<>(restriction());
		shown.addAll(outlineLine());
		results.unchanged("[EndDevice > UsagePoint] show the Restriction tab", profile(), shown);
	}

	private void memoryAfterTheRestrictionTab() throws Exception {
		add("ElectronicAddress");
		remove("ElectronicAddress");
		at("EndDevice");
		List<String> shown = new ArrayList<>(restriction());
		shown.addAll(outlineLine());
		results.unchanged("[EndDevice] show the Restriction tab", profile(), shown);
		addWithMembers("EndDevice.electronicAddress");
	}

	// One step each

	private void at(String... path) throws Exception {
		selected = path.clone();
		select(path);
	}

	private void add(String... names) throws Exception {
		addItems("to-left", "add", "", names);
	}

	private void addWith(String option, String... names) throws Exception {
		addItems("to-left", "add", option, names);
	}

	private void addLocal(String name) throws Exception {
		addLocalWith("", name);
	}

	private void addLocalWith(String option, String name) throws Exception {
		addItems("anon-left", "add the local class", option, name);
	}

	private void addWithMembers(String name) throws Exception {
		addItems("all-left", "add including members", "", name);
	}

	private void addUnseen(String... names) throws Exception {
		List<String> shown = offers();
		press("to-left", new ArrayList<>(), uris(names));
		done("add " + String.join(", ", names), shown);
	}

	private void addItems(String button, String what, String option, String... names) throws Exception {
		List<String> shown = offers();
		press(button, option.isEmpty() ? new ArrayList<>() : Arrays.asList(option), uris(names));
		shown.addAll(outlineLine());
		done(what + " " + String.join(", ", names) + (option.isEmpty() ? "" : " [" + option + "]"), shown);
	}

	private void remove(String... names) throws Exception {
		delete(names);
		done("remove " + String.join(", ", names), outlineLine());
	}

	private void tick(String box, boolean state) throws Exception {
		restriction();
		check(box, state);
		restricted((state ? "tick " : "clear ") + box);
	}

	private void enter(String field, String number) throws Exception {
		restriction();
		number(field, number);
		restricted("enter " + number + " in " + field);
	}

	private void superClass(String name, boolean state) throws Exception {
		restriction();
		choose("bases", name, state);
		restricted((state ? "tick" : "clear") + " the superclass " + name);
	}

	private void associatedClass(String name, boolean state) throws Exception {
		restriction();
		choose("assoc", name, state);
		restricted((state ? "tick" : "clear") + " the associated class " + name);
	}

	private void restricted(String what) throws Exception {
		List<String> shown = new ArrayList<>(restriction());
		shown.addAll(outlineLine());
		done(what, shown);
	}

	private void rename(String name) throws Exception {
		enterName(name);
		done("rename to " + name, outlineLine());
		selected[selected.length - 1] = name;
	}

	private void comment(String text) throws Exception {
		enterComment(text);
		done("describe as " + text, outlineLine());
	}

	private void stereotype(String name, boolean state) throws Exception {
		setStereotype(name, state);
		done((state ? "tick" : "clear") + " the stereotype " + name, outlineLine());
	}

	private void save() throws Exception {
		store();
		results.unchanged("save", profile(), outlineLine());
		at();
	}

	private void done(String what, List<String> shown) {
		results.step("[" + (selected.length == 0 ? "the profile" : String.join(" > ", selected)) + "] " + what,
				profile(), shown);
	}

	private static List<String> uris(String... names) {
		List<String> uris = new ArrayList<>();
		for (String name : names)
			uris.add(CIM + name);
		return uris;
	}

	// What the editor shows, in words

	private List<String> offers() throws Exception {
		List<String> names = new ArrayList<>();
		for (Node node : offered())
			if (node.getSubject().isURIResource() && node.getSubject().getURI().startsWith(CIM)
					&& !node.toString().startsWith("Package: "))
				names.add(node.toString());
		return new ArrayList<>(Arrays.asList("offered " + names));
	}

	private List<String> outlineLine() {
		List<String> tops = new ArrayList<>();
		for (Object child : outline().getChildren())
			tops.add(text((Node) child));
		return new ArrayList<>(Arrays.asList("outline " + String.join("; ", tops)));
	}

	/** An item and what is below it. Below a named class that is shown inside another item, nothing is repeated. */
	private static String text(Node node) {
		if (node.isPruned() && !node.getSubject().isAnon())
			return node.toString();
		List<String> below = new ArrayList<>();
		for (Object child : node.getChildren())
			below.add(text((Node) child));
		return node + (below.isEmpty() ? "" : " (" + String.join(", ", below) + ")");
	}

	/**
	 * The lines for the Restriction tab.
	 *
	 * @param ticked  the boxes that are ticked
	 * @param numbers the texts of the fields
	 * @param on      the boxes and fields that can be changed
	 * @param choices the classes in the list, ticked ones marked
	 */
	protected static List<String> restrictionLines(List<String> ticked, List<String> numbers, List<String> on,
			List<String> choices) {
		return Arrays.asList("ticked " + ticked + ", numbers " + numbers, "can be changed " + on, "classes " + choices);
	}
}
