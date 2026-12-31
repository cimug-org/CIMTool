/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test.ui;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.viewers.CheckboxTreeViewer;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TreePath;
import org.eclipse.jface.viewers.TreeSelection;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.ui.IPageLayout;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.views.contentoutline.IContentOutlinePage;

import au.com.langdale.cimtoole.editors.ModelOutliner;
import au.com.langdale.cimtoole.editors.ProfileEditor;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.ProfileEditorSequences;
import au.com.langdale.cimtoole.test.ProfileStepResults;
import au.com.langdale.cimtoole.test.WorkbenchTest;
import au.com.langdale.jena.TreeModelBase.Empty;
import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.kena.OntModel;
import au.com.langdale.ui.builder.Assembly;
import au.com.langdale.ui.builder.FurnishedEditor;

/**
 * Edits small profiles in the real Profile Editor: selects in the real Outline
 * and lists, presses the real buttons, ticks the real checkboxes, types in the
 * real fields, and saves (issue #494).
 *
 * <p>
 * It does every sequence of {@link ProfileEditorSequences} and compares each
 * step with the results stored in
 * {@code CIMToolTestFiles/ProfileEditorSteps/Results}.
 * {@code ProfileEditorStepsTest} in CIMUtilTest does the same sequences with the
 * helper that other tests edit profiles with, and compares with the same
 * results. The other tests here show that the editor does not offer, or ignores,
 * most of the steps that the helper refuses. The steps refused because of #463
 * are not done here, because the editor would damage the profile.
 * </p>
 */
public class ProfileEditorScreenTest extends WorkbenchTest {

	private static final long TIMEOUT_MILLIS = 30000;
	private static final String RESOURCES = SAMPLES_FOLDER + "/ProfileEditorSteps/";
	private static final String SCHEMA_FILE = "Steps.xmi";
	private static final String ADD_REMOVE = "Add/Remove";
	private static final String RESTRICTION = "Restriction";
	private static final String DESCRIPTION = "Description";
	private static final String STEREOTYPES = "Stereotypes";
	private static final String NOT_MODIFIABLE = "[Not Modifiable]";

	private final StepsInTheEditor steps = new StepsInTheEditor();
	private IWorkbenchPage page;
	private ProfileEditor editor;

	@Override
	protected String getSchemaForTesting() {
		return SCHEMA_FILE;
	}

	@Override
	protected String getSchemaNSForTesting() {
		return SCHEMA_CIM100_NS;
	}

	@Override
	protected String getProfileForTesting() {
		return "ScreenTest.owl";
	}

	/** Places the small files these tests need, in place of the large archives. */
	@Override
	protected void setUpTestData() {
		new File(getSamplesFolder()).mkdirs();
		for (String name : new String[] { SCHEMA_FILE, ProfileEditorSequences.XSD, ProfileEditorSequences.RDFS })
			try (InputStream in = resource(name)) {
				Files.copy(in, new File(getSamplesFolder() + name).toPath(), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
	}

	private static InputStream resource(String name) {
		InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(RESOURCES + name);
		assertNotNull("test resource " + name, in);
		return in;
	}

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		setupSchema();
	}

	/** Closes the editor without saving, so that no dialog can stop the run. */
	@Override
	protected void tearDown() throws Exception {
		if (editor != null)
			page.closeEditor(editor, false);
		react();
		super.tearDown();
	}

	// The sequences, one test each

	public final void testX1Adding() throws Exception {
		steps.run("X1-Adding");
	}

	public final void testX2LocalClasses() throws Exception {
		steps.run("X2-LocalClasses");
	}

	public final void testX3LocalInsideLocal() throws Exception {
		steps.run("X3-LocalInsideLocal");
	}

	public final void testX4Enumerations() throws Exception {
		steps.run("X4-Enumerations");
	}

	public final void testX5SeveralProfileClasses() throws Exception {
		steps.run("X5-SeveralProfileClasses");
	}

	public final void testX6Removing() throws Exception {
		steps.run("X6-Removing");
	}

	public final void testX7RestrictionOfProperties() throws Exception {
		steps.run("X7-RestrictionOfProperties");
	}

	public final void testX8Description() throws Exception {
		steps.run("X8-Description");
	}

	public final void testX9Stereotypes() throws Exception {
		steps.run("X9-Stereotypes");
	}

	public final void testX10RestrictionOfAClass() throws Exception {
		steps.run("X10-RestrictionOfAClass");
	}

	public final void testX11AttributesWithAClass() throws Exception {
		steps.run("X11-AttributesWithAClass");
	}

	public final void testX12RemovingAssociatedClasses() throws Exception {
		steps.run("X12-RemovingAssociatedClasses");
	}

	public final void testR1RestrictionOfAClass() throws Exception {
		steps.run("R1-RestrictionOfAClass");
	}

	public final void testR2InverseCardinality() throws Exception {
		steps.run("R2-InverseCardinality");
	}

	public final void testR3IncludingMembers() throws Exception {
		steps.run("R3-IncludingMembers");
	}

	public final void testR4Stereotypes() throws Exception {
		steps.run("R4-Stereotypes");
	}

	public final void testR5MemoryAfterSaving() throws Exception {
		steps.run("R5-MemoryAfterSaving");
	}

	public final void testR6MemoryAfterTheRestrictionTab() throws Exception {
		steps.run("R6-MemoryAfterTheRestrictionTab");
	}

	public final void testR7RemovingAnAssociatedClass() throws Exception {
		steps.run("R7-RemovingAnAssociatedClass");
	}

	/** A sequence without a test of its own would go unnoticed. */
	public final void testEverySequenceHasATest() {
		Set<String> tests = new HashSet<>();
		for (java.lang.reflect.Method method : getClass().getMethods())
			tests.add(method.getName());
		for (String name : steps.sequences().keySet())
			assertTrue(name, tests.contains("test" + name.replace("-", "")));
	}

	// The controls behind the steps that the helper refuses

	/** With nothing selected, nothing can be added or removed. What the profile has is not offered again. */
	public final void testTheListLeavesOutWhatTheProfileHas() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select();
		assertFalse("offered", isOffered("EndDevice"));
		assertTrue("offered", isOffered("Meter"));
		for (String button : new String[] { "to-left", "all-left", "to-right" })
			assertFalse(button, content().getButton(button).isEnabled());
		steps.select("EndDevice");
		assertFalse("offered", isOffered("Meter.formNumber"));
		assertFalse("the button for a local class is shown", content().getButton("anon-left").isVisible());
		steps.select("EndDevice", "EndDeviceFunctions");
		assertFalse("offered", isOffered("UsagePoint"));
		assertTrue("the button for a local class is shown", content().getButton("anon-left").isVisible());
	}

	/** Once the class of an association is one of its classes, the list offers none of its subclasses. */
	public final void testNothingBelowAClassAlreadyAddedIsOffered() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select("EndDevice", "EndDeviceFunctions");
		addLocal("EndDeviceFunction");
		assertEquals(Collections.emptyList(), steps.offered());
	}

	/** 'Allow multiple profiles per class' counts for the profile itself only. */
	public final void testMultipleProfilesAreForTheProfileItself() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select();
		steps.allowMultipleProfiles(true);
		assertTrue("offered", isOffered("EndDevice"));
		steps.select("EndDevice");
		assertFalse("offered", isOffered("EndDevice.isVirtual"));
		assertFalse("the option is shown", content().getButton("duplicates").isVisible());
	}

	/** The list of the profile leaves out superclasses, so one cannot be removed there. */
	public final void testASuperclassIsNotInTheListOfTheProfile() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select();
		add("Meter");
		steps.select("Meter");
		show(ADD_REMOVE);
		assertEquals(Collections.emptyList(), paths(content().getTreeViewer("left")));
	}

	public final void testARemovedValueOfAnEnumerationIsOfferedAgain() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select();
		add("EndDeviceKind");
		steps.select("EndDeviceKind");
		assertEquals("[]", steps.offered().toString());
		steps.delete("sensor");
		assertEquals("[sensor]", steps.offered().toString());
		add("EndDeviceKind.sensor");
		assertEquals("[]", steps.offered().toString());
		assertEquals(3, paths(content().getTreeViewer("left")).size());
	}

	/** Several items are added in the order of the list, not in the order of selecting them. */
	public final void testSeveralItemsAreAddedInTheOrderOfTheList() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select("EndDevice", "EndDeviceFunctions");
		add("SimpleEndDeviceFunction", "ComFunction");
		assertTrue(ProfileStepResults.lines(editor.getProfileModel()).contains("EndDevice / cim:EndDevice."
				+ "EndDeviceFunctions  owl:unionOf [SimpleEndDeviceFunction, ComFunction]"));
	}

	public final void testADescriptorIsConcrete() throws Exception {
		steps.open(ProfileEditorSequences.RDFS);
		steps.select();
		show(ADD_REMOVE);
		assertFalse("the option", content().getButton("description").isEnabled());
		tick("concrete", true);
		assertTrue("the option", content().getButton("description").isEnabled());
		steps.select("IdentifiedObject");
		show(RESTRICTION);
		assertOff("description");
	}

	public final void testAMaximumTheSchemaFixesIsOff() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select("EndDevice", "isVirtual");
		show(RESTRICTION);
		assertOff("maximum", "single", "unbounded");
		steps.select("EndDevice", "EndDeviceFunctions");
		assertOff("inverse-maximum", "inverse-single", "inverse-unbounded");
	}

	/** A minimum above the maximum is not taken, and the old number comes back. */
	public final void testAMinimumAboveTheMaximumIsNotTaken() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select("EndDevice", "EndDeviceFunctions");
		show(RESTRICTION);
		steps.number("maximum", "3");
		assertNothingChanges(() -> steps.number("minimum", "4"));
		assertEquals("0", content().getText("minimum").getText());
		steps.number("minimum", "2");
		assertNothingChanges(() -> steps.number("maximum", "1"));
		assertNothingChanges(() -> tick("single", true));
	}

	public final void testByReferenceIsOffForAnAttribute() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select("EndDevice", "isVirtual");
		show(RESTRICTION);
		assertOff("reference");
		steps.select("EndDevice");
		add("EndDevice.kind");
		steps.select("EndDevice", "kind");
		show(RESTRICTION);
		assertOff("reference");
	}

	public final void testTheRestrictionTabHasNothingForTheProfileOrAnEnumeration() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select();
		add("EndDeviceKind", "ElectronicAddress");
		show(RESTRICTION);
		for (String[] path : new String[][] { {}, { "EndDeviceKind" }, { "ElectronicAddress" } }) {
			steps.select(path);
			for (String name : new String[] { "concrete", "description", "reference", "require", "minimum" })
				assertFalse(name + " is shown", control(name).isVisible());
		}
	}

	public final void testALocalClassIsNeverConcrete() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select("EndDevice", "EndDeviceFunctions");
		addLocal("ComFunction");
		steps.select("EndDevice", "EndDeviceFunctions", "ComFunction");
		show(RESTRICTION);
		assertOff("concrete", "description", "require", "single", "unbounded", "minimum", "maximum");
	}

	/** The controls are on for a named class that is shown inside another item, and do nothing. */
	public final void testAClassShownInsideAnotherItemIsNotRestrictedThere() throws Exception {
		steps.open(ProfileEditorSequences.RDFS);
		steps.select();
		add("Meter");
		for (String[] path : new String[][] { { "Meter", "EndDevice" }, { "EndDevice", "UsagePoint", "UsagePoint" } }) {
			steps.select(path);
			show(RESTRICTION);
			assertNothingChanges(() -> tick("concrete", false));
			assertNothingChanges(() -> tick("description", true));
			assertNothingChanges(() -> steps.number("minimum", "1"));
		}
	}

	/** A stereotype that does not fit the item says so, and its tick goes back. */
	public final void testAStereotypeThatDoesNotFitIsNotSet() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select("EndDevice");
		for (String name : new String[] { "codelist", "enumeration" }) {
			show(STEREOTYPES);
			assertTrue(stereotype(name).getText(), stereotype(name).getText().endsWith(NOT_MODIFIABLE));
			assertNothingChanges(() -> steps.setStereotype(name, true));
			assertFalse(name + " is ticked", stereotype(name).getChecked());
		}
	}

	public final void testAnEnumerationValueCannotBeDescribed() throws Exception {
		steps.open(ProfileEditorSequences.XSD);
		steps.select();
		add("EndDeviceKind");
		steps.select("EndDeviceKind", "relay");
		show(DESCRIPTION);
		assertNothingChanges(() -> steps.enterName("switch"));
		assertEquals("the old name comes back", "relay", content().getText("name").getText());
		assertFalse("the description can be edited", content().getText("notes").getEditable());
	}

	private interface Step {
		void run() throws Exception;
	}

	private void assertNothingChanges(Step step) throws Exception {
		List<String> before = ProfileStepResults.lines(editor.getProfileModel());
		step.run();
		assertEquals(before, ProfileStepResults.lines(editor.getProfileModel()));
	}

	private void assertOff(String... names) {
		for (String name : names) {
			assertTrue(name + " is shown", control(name).isVisible());
			assertFalse(name + " is on", control(name).isEnabled());
		}
	}

	private boolean isOffered(String name) throws Exception {
		for (Node node : steps.offered())
			if ((ProfileEditorSequences.CIM + name).equals(node.getSubject().getURI()))
				return true;
		return false;
	}

	private void add(String... names) throws Exception {
		List<String> uris = new ArrayList<>();
		for (String name : names)
			uris.add(ProfileEditorSequences.CIM + name);
		steps.press("to-left", Collections.<String>emptyList(), uris);
	}

	private void addLocal(String name) throws Exception {
		steps.press("anon-left", Collections.<String>emptyList(),
				Collections.singletonList(ProfileEditorSequences.CIM + name));
	}

	/** Does the steps with the controls of the editor. */
	private final class StepsInTheEditor extends ProfileEditorSequences {

		@Override
		protected void open(String name) throws Exception {
			setupProfile(getSamplesFolder() + name);
			waitForSettingsSaves();
			// A new workspace may open on a welcome page, which would cover the views.
			workbench.getIntroManager().closeIntro(workbench.getIntroManager().getIntro());
			page = workbench.getActiveWorkbenchWindow().getActivePage();
			page.showView(IPageLayout.ID_OUTLINE);
			editor = (ProfileEditor) IDE.openEditor(page, profile);
			waitFor("the profile and schema to load", editor::isLoaded);
			waitFor("the Outline", () -> getOutline().getControl() != null);
			waitForReloads();
			waitFor("the profile in the Outline", () -> !editor.getTree().getRoot().getChildren().isEmpty());
		}

		@Override
		protected OntModel profile() {
			return editor.getProfileModel();
		}

		@Override
		protected Node outline() {
			return editor.getTree().getRoot();
		}

		@Override
		protected void select(String... path) throws Exception {
			TreePath found = TreePath.EMPTY.createChildPath(outline());
			for (String name : path)
				found = child(getOutline().getTreeViewer(), found, name);
			ProfileEditorScreenTest.select(getOutline().getTreeViewer(), found);
			pause();
			assertSame("selected", found.getLastSegment(), editor.getNode());
		}

		@Override
		protected List<Node> offered() throws Exception {
			show(ADD_REMOVE);
			List<Node> nodes = new ArrayList<>();
			for (TreePath path : paths(content().getTreeViewer("right")))
				nodes.add((Node) path.getLastSegment());
			return nodes;
		}

		@Override
		protected void press(String button, List<String> options, List<String> uris) throws Exception {
			show(ADD_REMOVE);
			for (String option : options)
				tick(option, true);
			TreeViewer offered = content().getTreeViewer("right");
			List<TreePath> chosen = new ArrayList<>();
			for (String uri : uris) {
				int before = chosen.size();
				for (TreePath path : paths(offered))
					if (chosen.size() == before && uri.equals(((Node) path.getLastSegment()).getSubject().getURI()))
						chosen.add(path);
				assertEquals("offered: " + uri, before + 1, chosen.size());
			}
			ProfileEditorScreenTest.select(offered, chosen.toArray(new TreePath[0]));
			pressButton(button);
			for (String option : options)
				assertFalse(option + " applies to one add only", content().getButton(option).getSelection());
		}

		@Override
		protected void delete(String... names) throws Exception {
			show(ADD_REMOVE);
			TreeViewer listed = content().getTreeViewer("left");
			List<TreePath> chosen = new ArrayList<>();
			for (String name : names)
				chosen.add(child(listed, null, name));
			ProfileEditorScreenTest.select(listed, chosen.toArray(new TreePath[0]));
			pressButton("to-right");
		}

		@Override
		protected void allowMultipleProfiles(boolean allow) throws Exception {
			show(ADD_REMOVE);
			tick("duplicates", allow);
		}

		@Override
		protected List<String> restriction() throws Exception {
			show(RESTRICTION);
			List<String> ticked = new ArrayList<>();
			List<String> numbers = new ArrayList<>();
			List<String> on = new ArrayList<>();
			List<String> choices = new ArrayList<>();
			for (String name : BOXES) {
				Button box = content().getButton(name);
				if (box.isVisible() && box.getSelection())
					ticked.add(name);
				if (box.isVisible() && box.isEnabled())
					on.add(name);
			}
			for (String name : FIELDS) {
				Text field = content().getText(name);
				numbers.add(field.isVisible() ? field.getText() : "");
				if (field.isVisible() && field.isEnabled())
					on.add(name);
			}
			for (String name : new String[] { "bases", "assoc" }) {
				CheckboxTreeViewer list = content().getCheckboxTreeViewer(name);
				if (list.getTree().isVisible())
					for (TreeItem item : items(list.getTree().getItems()))
						choices.add((item.getChecked() ? "[x] " : "[ ] ") + item.getText());
			}
			return restrictionLines(ticked, numbers, on, choices);
		}

		@Override
		protected void check(String box, boolean state) {
			tick(box, state);
		}

		/** Replaces the whole text at once, as pasting does. */
		@Override
		protected void number(String field, String number) {
			Text text = content().getText(field);
			assertUsable(field, text);
			text.setText(number);
			pause();
		}

		@Override
		protected void choose(String list, String name, boolean state) {
			CheckboxTreeViewer viewer = content().getCheckboxTreeViewer(list);
			assertUsable(list, viewer.getTree());
			for (TreeItem item : items(viewer.getTree().getItems()))
				if (item.getText().equals(name)) {
					item.setChecked(state);
					notifyCheck(viewer.getTree(), item);
					return;
				}
			fail(name + " is not in the list " + list);
		}

		@Override
		protected void enterName(String name) throws Exception {
			show(DESCRIPTION);
			Text field = content().getText("name");
			assertUsable("name", field);
			field.setText(name);
			pause();
		}

		/** Types a description, and leaves the field, which is when the editor stores it. */
		@Override
		protected void enterComment(String text) throws Exception {
			show(DESCRIPTION);
			Text field = content().getText("notes");
			assertUsable("notes", field);
			assertTrue("the description can be edited", field.getEditable());
			field.setText(text);
			field.notifyListeners(SWT.KeyUp, new Event());
			field.notifyListeners(SWT.FocusOut, new Event());
			pause();
		}

		@Override
		protected void setStereotype(String name, boolean state) throws Exception {
			show(STEREOTYPES);
			TableItem item = stereotype(name);
			assertUsable(name, item.getParent());
			item.setChecked(state);
			notifyCheck(item.getParent(), item);
		}

		@Override
		protected void store() throws Exception {
			assertTrue("there are changes to save", editor.isDirty());
			Node before = outline();
			OntModel edited = profile();
			page.saveEditor(editor, false);
			assertFalse("saved", editor.isDirty());
			// A schema or settings event can load the old file first, so the wait is
			// for the profile as it was edited.
			List<String> lines = ProfileStepResults.lines(edited);
			waitFor("the saved profile to be loaded into the editor", () -> outline() != before && profile() != edited
					&& ProfileStepResults.lines(profile()).equals(lines));
			waitForReloads();
			assertEquals("the file", lines, ProfileStepResults.lines(Task.parse(profile)));
		}

		@Override
		protected String stored(String name) throws Exception {
			try (InputStream in = resource("Results/" + name + ".txt")) {
				return new String(in.readAllBytes(), StandardCharsets.UTF_8);
			}
		}
	}

	// The editor and its controls

	private ModelOutliner getOutline() {
		return (ModelOutliner) editor.getAdapter(IContentOutlinePage.class);
	}

	private void show(String tab) throws Exception {
		editor.setActivePageByName(tab);
		waitFor("the tab " + tab, () -> content() != null && content().getForm().isVisible());
	}

	/** The controls of the tab in use. The editor does not expose them. */
	private Assembly content() {
		try {
			Field field = FurnishedEditor.class.getDeclaredField("content");
			field.setAccessible(true);
			return (Assembly) field.get(editor.getSelectedPage());
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private Control control(String name) {
		return content().getControl(name);
	}

	/** A user can use only a control that is shown and on. */
	private static void assertUsable(String name, Control control) {
		assertTrue(name + " is shown", control.isVisible());
		assertTrue(name + " is on", control.isEnabled());
	}

	private void pressButton(String name) {
		Button button = content().getButton(name);
		assertUsable(name, button);
		button.notifyListeners(SWT.Selection, new Event());
		pause();
	}

	private void tick(String name, boolean state) {
		Button box = content().getButton(name);
		assertUsable(name, box);
		assertEquals(name + " before", !state, box.getSelection());
		box.setSelection(state);
		box.notifyListeners(SWT.Selection, new Event());
		pause();
	}

	private void notifyCheck(Control list, org.eclipse.swt.widgets.Item item) {
		Event event = new Event();
		event.item = item;
		event.detail = SWT.CHECK;
		list.notifyListeners(SWT.Selection, event);
		pause();
	}

	private TableItem stereotype(String name) {
		for (TableItem item : ((TableViewer) content().getViewer("stereos")).getTable().getItems())
			if (item.getText().replace(NOT_MODIFIABLE, "").trim().equalsIgnoreCase(name))
				return item;
		throw new AssertionError("no stereotype " + name);
	}

	private static List<TreeItem> items(TreeItem[] items) {
		List<TreeItem> result = new ArrayList<>();
		for (TreeItem item : items)
			if (item.getData() != null && !(item.getData() instanceof Empty)) {
				result.add(item);
				result.addAll(items(item.getItems()));
			}
		return result;
	}

	private static void select(TreeViewer viewer, TreePath... paths) {
		viewer.setSelection(new TreeSelection(paths), true);
	}

	/** Every item that a list shows, or can show when its items are opened. */
	private static List<TreePath> paths(TreeViewer viewer) {
		List<TreePath> result = new ArrayList<>();
		ITreeContentProvider provider = (ITreeContentProvider) viewer.getContentProvider();
		for (Object top : provider.getElements(viewer.getInput()))
			collect(provider, TreePath.EMPTY.createChildPath(top), result);
		return result;
	}

	private static void collect(ITreeContentProvider provider, TreePath path, List<TreePath> result) {
		Object last = path.getLastSegment();
		if (last instanceof Empty)
			return;
		result.add(path);
		if (provider.hasChildren(last))
			for (Object child : provider.getChildren(last))
				collect(provider, path.createChildPath(child), result);
	}

	/** Finds an item by its name, below another item or, without one, at the top of a list. */
	private static TreePath child(TreeViewer viewer, TreePath above, String name) {
		ITreeContentProvider provider = (ITreeContentProvider) viewer.getContentProvider();
		Object[] items = above == null ? provider.getElements(viewer.getInput())
				: provider.getChildren(above.getLastSegment());
		for (Object item : items)
			if (name.equals(((Node) item).getName()))
				return (above == null ? TreePath.EMPTY : above).createChildPath(item);
		throw new AssertionError(name + " is not shown");
	}

	/**
	 * A build, or a job in which the model cache reads a file, can load the
	 * profile again, which would replace the item that is selected.
	 */
	private void waitForReloads() throws Exception {
		waitFor("the builds and the model cache", () -> {
			for (Job job : Job.getJobManager().find(null))
				if (job.belongsTo(ResourcesPlugin.FAMILY_AUTO_BUILD) || job.belongsTo(ResourcesPlugin.FAMILY_MANUAL_BUILD)
						|| job.getName().startsWith("Parsing "))
					return false;
			return true;
		});
		// What the last job has reported is handled too.
		react();
	}

	/** Handles the events of the user interface until the condition holds, or fails the test. */
	private void waitFor(String what, BooleanSupplier condition) throws Exception {
		long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
		react();
		while (!condition.getAsBoolean()) {
			if (System.currentTimeMillis() > deadline)
				fail("timed out waiting for " + what);
			Thread.sleep(20);
			react();
		}
	}
}
