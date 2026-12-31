/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimutil.test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.hp.hpl.jena.graph.FrontsNode;
import com.hp.hpl.jena.vocabulary.OWL;

import au.com.langdale.jena.JenaTreeModelBase.ModelNode;
import au.com.langdale.jena.ModelWriter;
import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.jena.UMLTreeModel;
import au.com.langdale.jena.UMLTreeModel.ClassNode;
import au.com.langdale.jena.UMLTreeModel.CompoundClassNode;
import au.com.langdale.jena.UMLTreeModel.DatatypeNode;
import au.com.langdale.jena.UMLTreeModel.EnumClassNode;
import au.com.langdale.jena.UMLTreeModel.ExtensionNode;
import au.com.langdale.jena.UMLTreeModel.IndividualNode;
import au.com.langdale.jena.UMLTreeModel.PackageNode;
import au.com.langdale.jena.UMLTreeModel.PropertyNode;
import au.com.langdale.jena.UMLTreeModel.SubClassNode;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.profiles.HierarchyModel;
import au.com.langdale.profiles.ProfileClass;
import au.com.langdale.profiles.ProfileModel;
import au.com.langdale.profiles.ProfileModel.CatalogNode;
import au.com.langdale.profiles.ProfileModel.EnvelopeNode;
import au.com.langdale.profiles.ProfileModel.GeneralTypeNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode.ElementNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode.EnumValueNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode.SuperTypeNode;
import au.com.langdale.profiles.ProfileModel.SortedNode;
import au.com.langdale.profiles.ProfileModel.TypeNode;
import au.com.langdale.profiles.ProfileStereotypes;
import au.com.langdale.profiles.SelectionOption;
import au.com.langdale.profiles.SelectionOptions;
import au.com.langdale.xmi.NamespacePrefixes;
import au.com.langdale.xmi.UML;

/**
 * Edits a profile as a user does in the Profile Editor (issue #494).
 *
 * <p>
 * A test selects an item in the Outline and then does the steps the editor's
 * tabs offer for it. Each step passes the objects and options that the tab
 * passes, and does what the tab's controls do. A step the editor does not
 * offer fails the test with a {@link Refused} error, which names the step and
 * the reason, and leaves the profile as it was.
 * </p>
 *
 * <pre>
 * ProfileEditorSteps editor = new ProfileEditorSteps(profile, schema);
 * editor.selectRoot().add(CIM + "EndDevice", Option.CONCRETE);
 * editor.select("EndDevice").add(CIM + "EndDevice.kind", Option.REQUIRED);
 * editor.select("EndDevice", "kind").addLocalClass(CIM + "EndDeviceKind");
 * editor.select("EndDevice", "kind", "EndDeviceKind").remove("sensor");
 * editor.save();
 * </pre>
 *
 * <p>
 * <b>RDFS, or XSD and JSON Schema.</b> A profile is designed for one target,
 * and the two ways of profiling are never mixed. A test names the target of
 * its profile. An RDFS profile has one profile class for each schema class,
 * one class for each association, no local class, and inherited members only
 * on the superclass. Choices, local classes, several profile classes for one
 * schema class and inherited members on a class are for XSD and JSON Schema
 * profiles. The helper does not refuse choices, local classes or several
 * profile classes in an RDFS profile, because the editor does not. It does not
 * cover inherited members on a class, for any target.
 * </p>
 *
 * <p>
 * <b>What the editor keeps.</b> The editor keeps the Outline's tree from one
 * step to the next, and with it a record of which profile class belongs to
 * which schema class. The helper keeps the same tree. Removing a class does
 * not correct that record. Saving does, and so does showing the Restriction tab
 * for a class, association or attribute.
 * Until then, the editor can link to a class that has been removed. A test must
 * not store such a profile as an expected result.
 * </p>
 *
 * <p>
 * <b>Refused until #463 is fixed</b>, because the editor would lose part of the
 * profile: a change on the Restriction tab where a class has no checkbox, such
 * as a local class; the inverse cardinality of an association that has no
 * stored list of classes; and removing the class that such an inverse
 * cardinality makes appear. So is 'n' in 'Min', for which the editor stores a
 * wrong number.
 * </p>
 *
 * <p>
 * <b>Not covered:</b> the Documentation and Profile Summary tabs, 'Show
 * superclass members' and 'Show subclass members', 'Search Schema', the options
 * for schema cardinality and source-side associations, adding 100 or more items
 * at once, text that a field does not accept, message envelopes, a class that
 * the schema does not have, a profile with reported problems, opening a profile
 * with another schema, and loading the profile again because a schema, the
 * settings or a repair changed it. Until #463 is fixed, this also goes for a
 * class that the Restriction tab lists more than once, such as the superclass
 * of two classes in 'Select Super Class', because the editor can leave it
 * ticked when it is cleared.
 * </p>
 *
 * <p>
 * The rules of the lists and controls are in the plug-in, which these tests
 * cannot use, so they are repeated here. {@code ProfileEditorScreenTest} in
 * CIMToolTest does the same steps in the real editor and compares with the same
 * stored results, so a difference in one of those steps makes one of the two
 * tests fail. A change to the Profile Editor includes a review of this class.
 * </p>
 */
public final class ProfileEditorSteps {

	/** The checkboxes below the lists of the Add/Remove tab. They apply to one add only. */
	public enum Option {
		/** Set selected classes to 'Concrete' when added to the profile. */
		CONCRETE(SelectionOption.Concrete),
		/** Set concrete classes as descriptors when added to the profile. Has no effect until #401. */
		DESCRIPTOR(SelectionOption.Descriptor),
		/** Set selected attributes/associations to required when added to the profile. */
		REQUIRED(SelectionOption.PropertyRequired),
		/** Set selected associations to 'By Reference' when added to the profile. */
		BY_REFERENCE(SelectionOption.ByReference);

		private final SelectionOption option;

		Option(SelectionOption option) {
			this.option = option;
		}
	}

	/** The checkboxes of the Restriction tab. */
	public enum Box {
		/** Make this class concrete. */
		CONCRETE("concrete"),
		/** Set concrete class as descriptor. */
		DESCRIPTOR("description"),
		/** By Reference. */
		BY_REFERENCE("reference"),
		/** At least one. */
		AT_LEAST_ONE("require"),
		/** At most one. */
		AT_MOST_ONE("single"),
		/** Unbounded. */
		UNBOUNDED("unbounded"),
		/** At least one, of the inverse. */
		INVERSE_AT_LEAST_ONE("inverse-require"),
		/** At most one, of the inverse. */
		INVERSE_AT_MOST_ONE("inverse-single"),
		/** Unbounded, of the inverse. */
		INVERSE_UNBOUNDED("inverse-unbounded");

		private final String control;

		Box(String control) {
			this.control = control;
		}

		/** The name of the control in the editor. */
		public String control() {
			return control;
		}
	}

	/** The number fields of the Restriction tab. */
	public enum Field {
		MINIMUM("minimum"), MAXIMUM("maximum"), INVERSE_MINIMUM("inverse-minimum"), INVERSE_MAXIMUM("inverse-maximum");

		private final String control;

		Field(String control) {
			this.control = control;
		}

		/** The name of the control in the editor. */
		public String control() {
			return control;
		}
	}

	/**
	 * A step that the Profile Editor does not offer, that has no effect there, or
	 * that is refused because the editor would damage the profile.
	 */
	public static final class Refused extends AssertionError {
		private static final long serialVersionUID = 1L;

		Refused(String message) {
			super(message);
		}
	}

	private static final int ASKS_FIRST = 100;
	private static final String LOCAL = "local:";
	private static final Set<Box> INVERSE_BOXES = EnumSet.of(Box.INVERSE_AT_LEAST_ONE, Box.INVERSE_AT_MOST_ONE,
			Box.INVERSE_UNBOUNDED);
	private static final Set<Field> INVERSE_FIELDS = EnumSet.of(Field.INVERSE_MINIMUM, Field.INVERSE_MAXIMUM);

	private final OntModel schema;
	private final Map<String, String> prefixes;
	private final Set<String> extensionStereotypes;
	private final ProfileModel outline = new ProfileModel();
	private OntModel profile;
	private Node selected;
	private boolean multipleProfiles;

	/** Opens a profile with its schema, as the editor does. */
	public ProfileEditorSteps(OntModel profile, OntModel schema) {
		this(profile, schema, Collections.<String, String>emptyMap(), Collections.<String>emptySet());
	}

	/**
	 * Opens a profile with its schema, as the editor does.
	 *
	 * @param prefixes             the project's namespace prefixes, written when
	 *                             the profile is saved
	 * @param extensionStereotypes the URIs of the stereotypes in the project's
	 *                             stereotype extensions file
	 */
	public ProfileEditorSteps(OntModel profile, OntModel schema, Map<String, String> prefixes,
			Set<String> extensionStereotypes) {
		this.schema = schema;
		this.prefixes = prefixes;
		this.extensionStereotypes = extensionStereotypes;
		load(profile);
		selected = outline.getRoot();
	}

	/** Reads a stored profile in the syntax in which CIMTool stores one. */
	public static OntModel read(InputStream stored) {
		OntModel model = ModelFactory.createMem();
		IO.read(model, stored, "http://example.com/NoName", Format.RDF_XML_WITH_NODEIDS.toFormat());
		return model;
	}

	/** Names a local class in {@link #select} or {@link #remove}, where a named class has the same name. */
	public static String local(String name) {
		return LOCAL + name;
	}

	/** The profile as it is now. Saving replaces it. */
	public OntModel profile() {
		return profile;
	}

	/** The Outline's tree, which the editor keeps while the profile is open. */
	public ProfileModel outline() {
		return outline;
	}

	/** The item selected in the Outline. */
	public Node selected() {
		if (selected == null)
			throw new Refused("nothing is selected in the Outline: select an item after saving, or after adding with members");
		return selected;
	}

	// The Outline

	/** Selects the profile itself, at the top of the Outline. */
	public ProfileEditorSteps selectRoot() {
		selected = outline.getRoot();
		return this;
	}

	/**
	 * Selects an item in the Outline by the names on the way to it, without the
	 * cardinality that the Outline shows after a name.
	 */
	public ProfileEditorSteps select(String... path) {
		Node node = outline.getRoot();
		for (String name : path)
			node = byName(children(node), name, "select " + String.join(" > ", path) + " in the Outline");
		selected = node;
		return this;
	}

	// The Add/Remove tab

	/** 'Allow multiple profiles per class', which stays as it is until it is changed. */
	public ProfileEditorSteps allowMultipleProfiles(boolean allow) {
		if (!(selected() instanceof CatalogNode))
			throw refused("change 'Allow multiple profiles per class'", "it is shown for the profile itself only");
		multipleProfiles = allow;
		return this;
	}

	/** The items that the list of the schema offers for the selected item, with the items below them. */
	public List<Node> offered() {
		Predicate<Node> shown = offeredFilter();
		OntResource top = offeredTop();
		if (shown == null || top == null)
			return Collections.emptyList();
		Set<OntResource> taken = taken();
		UMLTreeModel tree = new UMLTreeModel();
		tree.setOntModel(schema);
		tree.setRootResource(top);
		boolean throughTop = !(selected() instanceof ElementNode);
		List<Node> result = new ArrayList<>();
		collectOffered(tree.getRoot(), node -> !taken.contains(node.getSubject()) && shown.test(node), throughTop,
				result);
		return result;
	}

	/** Add the selected items to the profile. */
	public ProfileEditorSteps add(String uri, Option... options) {
		return add(Collections.singletonList(uri), options);
	}

	/** Add the selected items to the profile, several at once, in the order in which the list shows them. */
	public ProfileEditorSteps add(List<String> uris, Option... options) {
		String step = "add " + uris;
		SelectionOptions selection = selection(step, options);
		SortedNode target = target(step);
		List<Collection<?>> arguments = new ArrayList<>();
		for (Node item : pick(step, uris))
			arguments.add(arguments(step, target, item));
		for (Collection<?> items : arguments)
			target.profileAddAll(items, selection);
		return this;
	}

	/**
	 * Add the selected classes to the profile including members. The Outline is
	 * drawn again from the top, so an item has to be selected again.
	 */
	public ProfileEditorSteps addWithMembers(String uri, Option... options) {
		String step = "add " + uri + " including members";
		SelectionOptions selection = selection(step, options);
		SortedNode target = target(step);
		List<Node> items = pick(step, Collections.singletonList(uri));
		for (Node item : items)
			target.profileAddAllDeep(arguments(step, target, item), selection);
		selected = null;
		return this;
	}

	/** Create a local, anonymous profile class. It is never concrete, even when that option is ticked. */
	public ProfileEditorSteps addLocalClass(String uri, Option... options) {
		String step = "create a local class of " + uri;
		if (!(selected() instanceof ElementNode) || ((ElementNode) selected()).isDatatype())
			throw refused(step, "the button is shown for an association, or an attribute whose type is a class, only");
		SelectionOptions selection = selection(step, options).cloneAndRemove(SelectionOption.Concrete);
		SortedNode target = target(step);
		for (Node item : pick(step, Collections.singletonList(uri)))
			target.profileAddAnon(item, selection);
		return this;
	}

	/** The items that the list of the profile shows for the selected item. */
	public List<Node> listed() {
		Node node = selected();
		OntResource subject = node.getSubject();
		ProfileModel tree = new ProfileModel();
		tree.setOntModel(profile);
		tree.setBackgroundModel(schema);
		OntResource parent = null;
		if (node instanceof ElementNode) {
			parent = node.getParent().getSubject();
			tree.setRootResource(parent);
		} else if (subject.isClass() || subject.hasRDFType(OWL.Ontology)) {
			tree.setRootResource(subject);
		} else {
			return Collections.emptyList();
		}
		List<Node> result = new ArrayList<>();
		collectListed(tree.getRoot(), subject, parent, result);
		return result;
	}

	/** Remove the selected items from the profile, named as the list shows them, without the cardinality. */
	public ProfileEditorSteps remove(String... names) {
		String step = "remove " + Arrays.toString(names);
		SortedNode target = target(step);
		List<Node> shown = listed();
		List<Node> items = new ArrayList<>();
		for (String name : names) {
			Node item = byName(shown, name, step);
			if (items.contains(item))
				throw refused(step, name + " can be selected only once");
			items.add(item);
		}
		for (Node item : items)
			if (selected() instanceof ElementNode && item.getSubject().equals(selected().getSubject()))
				throw refused(step, "the editor would delete the association itself (#463)");
		for (Node item : items)
			target.profileRemove(item);
		return this;
	}

	/** Removes every value of the selected enumeration except those named. */
	public ProfileEditorSteps removeAllValuesExcept(String... names) {
		Set<String> kept = new HashSet<>(Arrays.asList(names));
		List<String> others = new ArrayList<>();
		for (Node item : listed())
			if (item instanceof EnumValueNode && !kept.remove(item.getName()))
				others.add(item.getName());
		if (!kept.isEmpty())
			throw refused("keep the values " + Arrays.toString(names), "not in the list: " + kept);
		return remove(others.toArray(new String[0]));
	}

	private OntResource offeredTop() {
		Node node = selected();
		if (node instanceof NaturalNode) {
			OntResource base = ((NaturalNode) node).getBaseClass();
			return OWL.Thing.equals(base) ? null : inSchema(base);
		}
		if (node instanceof ElementNode)
			return inSchema(((ElementNode) node).getBaseProperty().getRange());
		if (node instanceof CatalogNode || node instanceof EnvelopeNode)
			return inSchema(UML.global_package);
		return null;
	}

	private OntResource inSchema(FrontsNode resource) {
		return resource == null ? null : schema.createResource(resource.asNode());
	}

	private Predicate<Node> offeredFilter() {
		Node node = selected();
		if (node instanceof NaturalNode)
			return item -> !(item.getParent() instanceof PropertyNode) && (item instanceof PropertyNode
					|| item instanceof DatatypeNode || item instanceof ExtensionNode || item instanceof IndividualNode);
		if (node instanceof ElementNode)
			return item -> item instanceof ClassNode || item instanceof EnumClassNode || item instanceof SubClassNode
					|| item instanceof CompoundClassNode;
		if (node instanceof CatalogNode || node instanceof EnvelopeNode)
			return item -> item instanceof ClassNode || item instanceof EnumClassNode
					|| item instanceof CompoundClassNode || item instanceof PackageNode;
		return null;
	}

	/** What the list of the schema leaves out: what the Outline shows below the selected item. */
	private Set<OntResource> taken() {
		Set<OntResource> taken = new HashSet<>();
		if (selected() instanceof CatalogNode && multipleProfiles)
			return taken;
		for (Node child : children(selected()))
			if (!(child instanceof SuperTypeNode))
				taken.add(((ModelNode) child).getBase());
		return taken;
	}

	private void collectOffered(Node node, Predicate<Node> shown, boolean throughTop, List<Node> result) {
		boolean show = shown.test(node);
		if (show)
			result.add(node);
		else if (!throughTop || node.getParent() != null)
			return;
		if (show && isLast(node))
			return;
		for (Node child : children(node))
			collectOffered(child, shown, throughTop, result);
	}

	/** Whether the list shows nothing below an item. */
	private boolean isLast(Node node) {
		if (selected() instanceof NaturalNode)
			return node instanceof PropertyNode || node instanceof IndividualNode || node instanceof DatatypeNode;
		if (selected() instanceof ElementNode)
			return node instanceof EnumClassNode;
		return node instanceof ClassNode;
	}

	private void collectListed(Node node, OntResource subject, OntResource parent, List<Node> result) {
		Node above = node.getParent();
		if (above != null && !(node instanceof SuperTypeNode) && subject.equals(above.getSubject())) {
			result.add(node);
		} else if (subject.equals(node.getSubject()) || node.getSubject() != null && node.getSubject().equals(parent)) {
			for (Node child : children(node))
				collectListed(child, subject, parent, result);
		}
	}

	private List<Node> pick(String step, List<String> uris) {
		List<Node> offered = offered();
		List<Node> picked = new ArrayList<>();
		if (new HashSet<>(uris).size() < uris.size())
			throw refused(step, "an item can be selected only once");
		for (String uri : uris) {
			Node found = null;
			for (Node node : offered)
				if (found == null && uri.equals(node.getSubject().getURI()))
					found = node;
			if (found == null)
				throw refused(step, "the list does not offer " + uri + ", only " + offered);
			picked.add(found);
		}
		// The editor adds the selected items from the top of the list to the bottom.
		picked.sort(Comparator.comparingInt(offered::indexOf));
		return picked;
	}

	private Collection<?> arguments(String step, SortedNode target, Node item) {
		Collection<?> arguments = target.profileExpandArgs(item);
		if (arguments.size() >= ASKS_FIRST)
			throw refused(step, "the editor asks first when " + ASKS_FIRST + " or more items are added");
		return arguments;
	}

	private SelectionOptions selection(String step, Option... options) {
		List<Option> chosen = Arrays.asList(options);
		if (chosen.contains(Option.DESCRIPTOR) && !chosen.contains(Option.CONCRETE))
			throw refused(step, "the option for descriptors is off unless the one for 'Concrete' is ticked");
		SelectionOption[] passed = new SelectionOption[chosen.size()];
		for (int ix = 0; ix < passed.length; ix++)
			passed[ix] = chosen.get(ix).option;
		return new SelectionOptions(SelectionOption.encodeOptions(passed));
	}

	// The Description tab

	/** Enters a name for the selected item. */
	public ProfileEditorSteps rename(String name) {
		String step = "rename to '" + name + "'";
		SortedNode target = target(step);
		if (target instanceof EnumValueNode)
			throw refused(step, "the old name of an enumeration value comes back");
		target.setName(name.trim());
		return this;
	}

	/** Enters a description for the selected item, and leaves the field. */
	public ProfileEditorSteps comment(String text) {
		String step = "describe as '" + text + "'";
		SortedNode target = target(step);
		if (target instanceof EnumValueNode)
			throw refused(step, "the description of an enumeration value cannot be edited");
		target.setComment(text);
		return this;
	}

	// The Stereotypes tab

	/** Ticks or clears a stereotype. */
	public ProfileEditorSteps stereotype(String uri, boolean state) {
		String step = (state ? "tick" : "clear") + " the stereotype " + uri;
		SortedNode target = target(step);
		OntResource subject = target.getSubject();
		OntResource stereotype = outline.getOntModel().createResource(uri);
		if (!stereotype.hasRDFType(UML.Stereotype))
			throw refused(step, "the schema does not have it");
		if (!ProfileStereotypes.isEditable(subject, uri, extensionStereotypes))
			throw refused(step, "it is not modifiable for this item");
		if (subject.hasProperty(UML.hasStereotype, stereotype) == state)
			throw refused(step, "it already is");
		if (state)
			subject.addProperty(UML.hasStereotype, stereotype);
		else
			subject.removeProperty(UML.hasStereotype, stereotype);
		target.changed();
		return this;
	}

	// The Restriction tab

	/**
	 * Shows the Restriction tab. For a class, association or attribute, this also
	 * corrects what the Outline's tree remembers.
	 */
	public ProfileEditorSteps showRestriction() {
		new Restriction();
		return this;
	}

	/** Whether a checkbox of the Restriction tab is ticked. */
	public boolean isTicked(Box box) {
		return new Restriction().ticked.contains(box);
	}

	/** Whether a checkbox of the Restriction tab can be changed. */
	public boolean isOn(Box box) {
		return new Restriction().boxesOn.contains(box);
	}

	/** Whether a number field of the Restriction tab can be changed. */
	public boolean isOn(Field field) {
		return new Restriction().fieldsOn.contains(field);
	}

	/** The text of a number field of the Restriction tab. */
	public String text(Field field) {
		return new Restriction().text(field);
	}

	/** The classes that the list of the Restriction tab shows: superclasses, or associated classes. */
	public List<Node> choices() {
		return new Restriction().choices;
	}

	/** Whether a class is ticked in the list of the Restriction tab. */
	public boolean isChosen(Node choice) {
		return new Restriction().related.contains(choice.getSubject());
	}

	/** Ticks or clears a checkbox of the Restriction tab. */
	public ProfileEditorSteps tick(Box box, boolean state) {
		String step = (state ? "tick " : "clear ") + box;
		Restriction tab = new Restriction();
		tab.checkOffered(step, tab.boxesOn.contains(box), true, INVERSE_BOXES.contains(box));
		if (tab.ticked.contains(box) == state)
			throw refused(step, "it already is");
		if (state)
			tab.ticked.add(box);
		else
			tab.ticked.remove(box);
		tab.apply();
		if (new Restriction().ticked.contains(box) != state)
			throw new Refused(step + " had no effect");
		return this;
	}

	/** Enters a number in a field of the Restriction tab. {@link Integer#MAX_VALUE} stands for 'n'. */
	public ProfileEditorSteps enter(Field field, int number) {
		String step = "enter " + ProfileModel.cardString(number) + " in " + field;
		Restriction tab = new Restriction();
		tab.checkOffered(step, tab.fieldsOn.contains(field), true, INVERSE_FIELDS.contains(field));
		boolean minimum = field == Field.MINIMUM || field == Field.INVERSE_MINIMUM;
		if (number < 0 || minimum && number == Integer.MAX_VALUE)
			throw refused(step, "it is not a number the field is for");
		if (number == tab.number(field))
			throw refused(step, "it already is");
		int other = tab.number(field == Field.MINIMUM ? Field.MAXIMUM
				: field == Field.MAXIMUM ? Field.MINIMUM
						: field == Field.INVERSE_MINIMUM ? Field.INVERSE_MAXIMUM : Field.INVERSE_MINIMUM);
		if (minimum ? number > other : number < other)
			throw refused(step, "the minimum would be above the maximum, and the old number comes back");
		tab.enter(field, number);
		tab.apply();
		return this;
	}

	/**
	 * Ticks a class in 'Select Super Class', which clears the one ticked before,
	 * or clears it.
	 */
	public ProfileEditorSteps superClass(String name, boolean state) {
		if (!(selected() instanceof NaturalNode))
			throw refused((state ? "tick" : "clear") + " the superclass " + name, "the list is for a class");
		return choose("the superclass " + name, name, state);
	}

	/** Ticks or clears a class in 'Select Associated Class or Classes'. */
	public ProfileEditorSteps associatedClass(String name, boolean state) {
		if (!(selected() instanceof ElementNode))
			throw refused((state ? "tick" : "clear") + " the associated class " + name,
					"the list is for an association or attribute");
		return choose("the associated class " + name, name, state);
	}

	private ProfileEditorSteps choose(String what, String name, boolean state) {
		String step = (state ? "tick " : "clear ") + what;
		Restriction tab = new Restriction();
		tab.checkOffered(step, true, false, false);
		OntResource choice = byName(tab.choices, name, step).getSubject();
		if (tab.related.contains(choice) == state)
			throw refused(step, "it already is");
		Set<OntResource> ticked = new HashSet<>(tab.related);
		if (state && selected() instanceof NaturalNode)
			ticked.clear();
		if (state)
			ticked.add(choice);
		else
			ticked.remove(choice);
		tab.relate(ticked);
		tab.apply();
		return this;
	}

	/**
	 * What the Restriction tab shows for the selected item. Making one is showing
	 * the tab. {@link #apply} then writes back everything the tab shows, as the
	 * editor does at every change.
	 */
	private final class Restriction {
		private final Node node = selected();
		private final ElementNode property = node instanceof ElementNode ? (ElementNode) node : null;
		private final NaturalNode clss = node instanceof NaturalNode ? (NaturalNode) node : null;
		private final boolean shown;
		private final List<Node> choices = new ArrayList<>();
		private final Set<OntResource> related = new HashSet<>();
		private final Set<Box> ticked = EnumSet.noneOf(Box.class);
		private final Set<Box> boxesOn = EnumSet.noneOf(Box.class);
		private final Set<Field> fieldsOn = EnumSet.noneOf(Field.class);
		private int min, max = Integer.MAX_VALUE, inverseMin = -1, inverseMax = -1;

		Restriction() {
			if (property != null) {
				fill(property.getBaseClass(), true);
				for (Object member : property.getProfile().getUnionMembers())
					related.add(((ProfileClass) member).getSubject());
				shown = true;
				set(Box.BY_REFERENCE, property.isReference(),
						!property.isDatatype() && ProfileStereotypes.isEditable(property.getSubject(),
								UML.byreference.getURI(), Collections.<String>emptySet()));
				cardinality(property.getMinCardinality(), property.getMaxCardinality(), property.isMinVariable(),
						property.isMaxVariable());
				if (property.hasInverse())
					inverseCardinality();
			} else if (clss != null) {
				fill(clss.getBaseClass(), false);
				for (Iterator<?> it = clss.getProfile().getSuperClasses(); it.hasNext();)
					related.add((OntResource) it.next());
				shown = clss instanceof GeneralTypeNode && !clss.isEnumerated() && !clss.isCompound();
				if (shown) {
					GeneralTypeNode type = (GeneralTypeNode) clss;
					boolean concrete = type.hasStereotype(UML.concrete);
					set(Box.CONCRETE, concrete, type.getSubject().isURIResource());
					set(Box.DESCRIPTOR, type.hasStereotype(UML.description), concrete);
					cardinality(type.getMinCardinality(), type.getMaxCardinality(), type.isMinVariable(),
							type.isMaxVariable());
				}
			} else {
				shown = false;
			}
		}

		private void fill(OntResource base, boolean subClasses) {
			HierarchyModel tree = new HierarchyModel(subClasses);
			tree.setRefactory(outline.getRefactory());
			tree.setRootResource(base);
			collectChoices(tree.getRoot(), new HashSet<OntResource>());
		}

		private void collectChoices(Node above, Set<OntResource> path) {
			for (Node child : children(above)) {
				choices.add(child);
				if (path.add(child.getSubject())) {
					collectChoices(child, path);
					path.remove(child.getSubject());
				}
			}
		}

		private void set(Box box, boolean state, boolean on) {
			if (state)
				ticked.add(box);
			if (on)
				boxesOn.add(box);
		}

		private void cardinality(int minimum, int maximum, boolean minimumOn, boolean maximumOn) {
			min = minimum;
			max = maximum;
			set(Box.AT_LEAST_ONE, min > 0, minimumOn);
			set(Box.AT_MOST_ONE, max == 1, maximumOn);
			set(Box.UNBOUNDED, max == Integer.MAX_VALUE, maximumOn);
			if (minimumOn)
				fieldsOn.add(Field.MINIMUM);
			if (maximumOn)
				fieldsOn.add(Field.MAXIMUM);
		}

		private void inverseCardinality() {
			inverseMin = property.getInverseMinCardinality();
			inverseMax = property.getInverseMaxCardinality();
			set(Box.INVERSE_AT_LEAST_ONE, inverseMin > 0, property.isInverseMinVariable());
			set(Box.INVERSE_AT_MOST_ONE, inverseMax == 1, property.isInverseMaxVariable());
			set(Box.INVERSE_UNBOUNDED, inverseMax == Integer.MAX_VALUE, property.isInverseMaxVariable());
			if (property.isInverseMinVariable())
				fieldsOn.add(Field.INVERSE_MINIMUM);
			if (property.isInverseMaxVariable())
				fieldsOn.add(Field.INVERSE_MAXIMUM);
		}

		int number(Field field) {
			switch (field) {
			case MINIMUM:
				return min;
			case MAXIMUM:
				return max;
			case INVERSE_MINIMUM:
				return inverseMin;
			default:
				return inverseMax;
			}
		}

		void enter(Field field, int number) {
			switch (field) {
			case MINIMUM:
				min = number;
				break;
			case MAXIMUM:
				max = number;
				break;
			case INVERSE_MINIMUM:
				inverseMin = number;
				break;
			default:
				inverseMax = number;
			}
		}

		String text(Field field) {
			boolean inverse = INVERSE_FIELDS.contains(field);
			return !shown || inverse && (property == null || !property.hasInverse()) ? ""
					: ProfileModel.cardString(number(field));
		}

		/** Refuses what the tab does not offer, what has no effect, and what #463 would lose. */
		void checkOffered(String step, boolean on, boolean topClassOnly, boolean inverse) {
			if (!shown)
				throw refused(step, "the tab shows nothing to restrict for it");
			if (!on)
				throw refused(step, "the control is off");
			if (clss != null && topClassOnly && !(clss instanceof TypeNode))
				throw refused(step, "it has no effect on a class that is not at the top of the Outline");
			Set<OntResource> boxes = new HashSet<>();
			for (Node choice : choices)
				boxes.add(choice.getSubject());
			if (!boxes.containsAll(related))
				throw refused(step, "the editor would remove a class that has no checkbox, such as a local class (#463)");
			if (inverse) {
				OntResource list = property.getSubject().getResource(OWL.unionOf);
				if (list == null || !list.isList())
					throw refused(step, "the editor would lose it, because the association has no list of classes (#463)");
			}
		}

		/** Compares the ticked classes with the profile, and removes and adds the difference. */
		void relate(Set<OntResource> ticks) {
			for (OntResource old : related)
				if (!ticks.contains(old)) {
					if (property != null)
						property.getProfile().removeUnionMember(old);
					else
						clss.getProfile().removeSuperClass(old);
				}
			for (OntResource added : ticks)
				if (!related.contains(added)) {
					if (property != null)
						property.getProfile().addUnionMember(added);
					else if (!clss.getSubject().equals(added))
						clss.getProfile().addSuperClass(added);
				}
		}

		void apply() {
			if (property != null) {
				property.setReference(ticked.contains(Box.BY_REFERENCE));
				int newMax = maximum(property.getMaxCardinality(), max, Box.AT_MOST_ONE, Box.UNBOUNDED);
				int newMin = minimum(property.getMinCardinality(), min, Box.AT_LEAST_ONE);
				property.setMaxCardinality(newMax);
				property.setMinCardinality(newMin);
				if (property.hasInverse()) {
					newMax = maximum(property.getInverseMaxCardinality(), inverseMax, Box.INVERSE_AT_MOST_ONE,
							Box.INVERSE_UNBOUNDED);
					newMin = minimum(property.getInverseMinCardinality(), inverseMin, Box.INVERSE_AT_LEAST_ONE);
					property.setInverseMaxCardinality(newMax);
					property.setInverseMinCardinality(newMin);
				}
			} else if (clss instanceof TypeNode) {
				TypeNode type = (TypeNode) clss;
				boolean concrete = ticked.contains(Box.CONCRETE);
				if (!concrete) {
					type.setMinCardinality(0);
					type.setMaxCardinality(Integer.MAX_VALUE);
				}
				type.setStereotype(UML.description, concrete && ticked.contains(Box.DESCRIPTOR));
				type.setStereotype(UML.concrete, concrete);
				if (concrete) {
					int newMax = maximum(type.getMaxCardinality(), max, Box.AT_MOST_ONE, Box.UNBOUNDED);
					int newMin = minimum(type.getMinCardinality(), min, Box.AT_LEAST_ONE);
					type.setMaxCardinality(newMax);
					type.setMinCardinality(newMin);
				}
			}
			node.structureChanged();
		}

		/** A number typed in the field counts first, then 'At most one', then 'Unbounded'. */
		private int maximum(int old, int typed, Box single, Box unbounded) {
			if (typed != old)
				return typed;
			if (ticked.contains(single)) {
				if (old != 1)
					return 1;
			} else if (old == 1) {
				return Integer.MAX_VALUE;
			}
			if (ticked.contains(unbounded))
				return Integer.MAX_VALUE;
			return old == Integer.MAX_VALUE ? 1 : old;
		}

		private int minimum(int old, int typed, Box require) {
			if (typed != old)
				return typed;
			if (!ticked.contains(require))
				return 0;
			return old == 0 ? 1 : old;
		}
	}

	// Saving

	/**
	 * Saves the profile and loads the saved profile into the Outline's tree, as
	 * the editor does. An item has to be selected again, because the items from
	 * before belong to the old profile.
	 *
	 * @return the file as it is saved
	 */
	public byte[] save() {
		NamespacePrefixes.addToModel(profile, prefixes);
		OntResource header = profile.getValidOntology();
		String namespace = header.getURI() + "#";
		profile.setNsPrefix("", namespace);
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		ModelWriter.write(profile, namespace, true, Format.RDF_XML_WITH_NODEIDS.toFormat(), file, null);
		load(read(new ByteArrayInputStream(file.toByteArray())));
		selected = null;
		return file.toByteArray();
	}

	private void load(OntModel model) {
		if (model.getValidOntology() == null)
			throw new Refused("open a profile without a valid header: the editor completes one, this helper does not");
		profile = model;
		outline.setOntModel(profile);
		outline.setBackgroundModel(schema);
	}

	// Common

	private SortedNode target(String step) {
		if (!(selected() instanceof SortedNode))
			throw refused(step, "the profile is not loaded");
		return (SortedNode) selected();
	}

	private Refused refused(String step, String reason) {
		return new Refused("This step is refused. Selected: "
				+ (selected == null ? "nothing" : selected) + ". Step: " + step + ". Reason: " + reason);
	}

	private static List<Node> children(Node node) {
		List<Node> result = new ArrayList<>();
		for (Object child : node.getChildren())
			result.add((Node) child);
		return result;
	}

	/** Finds an item by its name. A name that stands for several items is refused. */
	private Node byName(List<Node> items, String name, String step) {
		boolean local = name.startsWith(LOCAL);
		String wanted = local ? name.substring(LOCAL.length()) : name;
		Set<OntResource> subjects = new HashSet<>();
		Node found = null;
		for (Node item : items) {
			if (!wanted.equals(item.getName()) || local && !item.getSubject().isAnon())
				continue;
			found = item;
			subjects.add(item.getSubject());
		}
		if (found == null)
			throw refused(step, name + " is not shown, only " + items);
		if (subjects.size() > 1)
			throw refused(step, name + " stands for " + subjects.size() + " items: name a local class with local()");
		return found;
	}

}
