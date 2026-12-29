package au.com.langdale.cimtoole.test.headless;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.ui.IMarkerResolution;
import org.eclipse.jface.preference.IPreferenceStore;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.XSDBuildlet;
import au.com.langdale.cimtoole.project.BaseSchemaMarkerResolutions;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.SchemaMergeMarkers;
import au.com.langdale.cimtoole.project.Settings;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.ProjectTest;
import au.com.langdale.cimtoole.test.WorkspaceTest;
import au.com.langdale.kena.OntModel;
import au.com.langdale.profiles.SchemaMerger;

/**
 * Tests for the base CIM schema of a project with more than one schema file
 * (issue #391): the merged schema is built around the base, a problem choosing
 * the base is shown as markers on the schema files, and the project's profiles
 * are not built until it is resolved.
 * <p>
 * The project has two small XMI schemas, neither flagged: {@code Base.xmi}, whose
 * namespace is also the Schema Namespace preference, and {@code European.xmi}, an
 * extension. No namespace selects the base (Reference D-42), so until a file is
 * flagged the project has no base.
 */
public class BaseSchemaTests extends WorkspaceTest {

	private static final String RESOURCES = "CIMToolTestFiles/BaseSchema/";
	private static final String BASE_NS = "http://iec.ch/TC57/CIM100#";
	private static final String EUROPEAN_NS = "http://iec.ch/TC57/CIM100-European#";
	private static final long TIMEOUT_MILLIS = 30000;
	private static final SchemaMerger.ProblemType MULTIPLE = SchemaMerger.ProblemType.MULTIPLE_BASE_SCHEMAS;

	private static final XSDBuildlet xsdBuildlet = new XSDBuildlet("xsd", "xsd");

	private IPreferenceStore store;
	private IFolder schemaFolder;
	private IFile base;
	private IFile european;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		store = CIMToolPlugin.getDefault().getPreferenceStore();
		store.setValue(Info.SCHEMA_NAMESPACE.getLocalName(), BASE_NS);
		workspace.run(Task.createProject(project, null), monitor);
		schemaFolder = Info.getSchemaFolder(project);
		base = importSchema("Base.xmi", BASE_NS);
		european = importSchema("European.xmi", EUROPEAN_NS);
		// The settings first load during the first import, when Base.xmi is the only
		// schema file, so the base CIM schema migration flags it. Every test starts
		// from an older two-file project with no flag, so the flag is removed.
		CIMToolPlugin.getSettings().removeSetting(base, Info.CANONICAL_SCHEMA);
		waitForMarkerJobs();
	}

	@Override
	protected void tearDown() throws Exception {
		store.setToDefault(Info.SCHEMA_NAMESPACE.getLocalName());
		super.tearDown();
	}

	/**
	 * Without a flag, two schema files have no base, even though one has the
	 * Schema Namespace preference, and the project's schema namespace is that
	 * preference, the default used when nothing else is provided (issue #391).
	 */
	public final void testWithoutAFlagThereIsNoBase() throws Exception {
		SchemaMerger.Result result = merge();
		assertNull("no base CIM schema", result.getBase());
		assertTrue(result.hasErrors());
		assertEquals(BASE_NS, Info.getSchemaNamespace(project));
		waitFor("markers on both files", () -> isMarked(base) && isMarked(european));
	}

	/**
	 * Changing the Schema Namespace preference changes no project's base and
	 * adds or removes no marker: a workspace preference never decides a
	 * per-project fact (issue #391, Reference D-42).
	 */
	public final void testChangingTheSchemaNamespacePreferenceChangesNoBase() throws Exception {
		waitFor("markers on both files", () -> isMarked(base) && isMarked(european));
		store.setValue(Info.SCHEMA_NAMESPACE.getLocalName(), EUROPEAN_NS);
		waitForMarkerJobs();
		assertNull("still no base", merge().getBase());
		// That merge is the first one, and writes the markers again
		waitForMarkerJobs();
		assertTrue("markers stay", isMarked(base) && isMarked(european));

		flag(base, true);
		waitFor("the flagged file to be the base", () -> base.getName().equals(baseName()));
		store.setValue(Info.SCHEMA_NAMESPACE.getLocalName(), "http://www.ucaiug.org/CIM-generic#");
		waitForMarkerJobs();
		assertEquals("the base stays", base.getName(), baseName());
		assertFalse("no markers", isMarked(base) || isMarked(european));
	}

	public final void testFlagChoosesTheBase() throws Exception {
		flag(european, true);
		waitFor("the flagged file to become the base", () -> european.getName().equals(baseName()));
		assertEquals(EUROPEAN_NS, Info.getSchemaNamespace(project));
	}

	public final void testTwoFlagsAreMarkedAsErrors() throws Exception {
		flag(base, true);
		flag(european, true);
		waitFor("the two-flag markers on both files",
				() -> hasProblem(base, MULTIPLE) && hasProblem(european, MULTIPLE));
		IMarker marker = markers(base)[0];
		assertEquals(IMarker.SEVERITY_ERROR, marker.getAttribute(IMarker.SEVERITY, -1));
		assertEquals(SchemaMerger.ProblemType.MULTIPLE_BASE_SCHEMAS.name(),
				marker.getAttribute(SchemaMergeMarkers.PROBLEM_TYPE, ""));
		assertTrue("marker states the action",
				marker.getAttribute(IMarker.MESSAGE, "").contains(SchemaMerger.BASE_SCHEMA_PROPERTY_LABEL));
		assertNull("no base", merge().getBase());
	}

	public final void testMarkersClearWhenResolved() throws Exception {
		flag(base, true);
		flag(european, true);
		waitFor("the two-flag markers on both files",
				() -> hasProblem(base, MULTIPLE) && hasProblem(european, MULTIPLE));
		flag(european, false);
		waitFor("markers removed", () -> !isMarked(base) && !isMarked(european));
		assertEquals(base.getName(), baseName());
	}

	public final void testProfileIsNotBuiltWithoutABase() throws Exception {
		IFile xsd = importProfileWithXSDBuilder();

		flag(base, true);
		flag(european, true);
		waitFor("the merge to fail", () -> hasErrors());
		workspace.build(IncrementalProjectBuilder.FULL_BUILD, monitor);
		assertFalse("profile not built without a base CIM schema", xsd.exists());

		flag(european, false);
		waitFor("the merge to succeed", () -> !hasErrors());
		workspace.build(IncrementalProjectBuilder.FULL_BUILD, monitor);
		assertTrue("profile built once the base CIM schema is resolved", xsd.exists());
	}

	/**
	 * A build that starts straight after a settings change, before the settings
	 * file is saved and the schema is merged again in the background, builds from
	 * the changed settings: no profile while two files are flagged as the base,
	 * and the profile once one flag is cleared (issue #410).
	 */
	public final void testBuildFollowsASettingsChangeMadeJustBeforeIt() throws Exception {
		IFile xsd = importProfileWithXSDBuilder();
		Job.getJobManager().suspend();
		try {
			flag(base, true);
			flag(european, true);
			workspace.build(IncrementalProjectBuilder.FULL_BUILD, monitor);
			assertFalse("profile not built without a base CIM schema", xsd.exists());

			flag(european, false);
			workspace.build(IncrementalProjectBuilder.FULL_BUILD, monitor);
			assertTrue("profile built once the base CIM schema is resolved", xsd.exists());
		} finally {
			Job.getJobManager().resume();
		}
	}

	public final void testSetBaseSchemaMovesTheFlag() throws Exception {
		flag(base, true);
		workspace.run(Task.setBaseSchema(european), monitor);
		assertTrue("new base flagged", isFlagged(european));
		assertFalse("previous base unflagged", isFlagged(base));
		waitFor("the new base to be chosen", () -> european.getName().equals(baseName()));
	}

	public final void testSetBaseSchemaClearsStrayFlags() throws Exception {
		flag(base, true);
		flag(european, true);
		workspace.run(Task.setBaseSchema(base), monitor);
		assertTrue(isFlagged(base));
		assertFalse("the second flag is removed", isFlagged(european));
		waitFor("the markers to clear", () -> !isMarked(base) && !isMarked(european));
	}

	public final void testImportAndSetBaseInOneOperation() throws Exception {
		IFile extension = schemaFolder.getFile("Extension.xmi");
		workspace.run(Task.chain(
				Task.importSchema(extension, copy("European.xmi").getAbsolutePath(), "http://example.com/ext#",
						ProjectTest.MERGE_SHADOW_EXTENSIONS, ProjectTest.SELF_HEAL_ON_IMPORT),
				Task.setBaseSchema(extension)), monitor);
		assertTrue("imported file flagged", isFlagged(extension));
		waitFor("the imported file to be the base", () -> extension.getName().equals(baseName()));
	}

	public final void testRemoveSchemaRemovesCompanionFiles() throws Exception {
		IFile namespaces = schemaFolder.getFile("Base.namespaces");
		IFile annotation = schemaFolder.getFile("Base.annotation");
		namespaces.create(new java.io.ByteArrayInputStream(new byte[0]), true, monitor);
		annotation.create(new java.io.ByteArrayInputStream(new byte[0]), true, monitor);
		IFile otherNamespaces = schemaFolder.getFile("European.namespaces");
		otherNamespaces.create(new java.io.ByteArrayInputStream(new byte[0]), true, monitor);

		workspace.run(Task.removeSchema(base), monitor);
		assertFalse("schema removed", base.exists());
		assertFalse("companion removed", namespaces.exists());
		assertFalse("companion removed", annotation.exists());
		assertTrue("another file's companion kept", otherNamespaces.exists());
		assertNull("settings removed with the file",
				CIMToolPlugin.getSettings().getSetting(base, Info.SCHEMA_NAMESPACE));
		waitFor("the remaining file to be the base", () -> european.getName().equals(baseName()));
	}

	/**
	 * The schema files counted when the base is chosen before parsing are those
	 * the merge includes: a mapping file is counted, in the merge's order, a
	 * schema file in a subfolder of the Schema folder is not, and the choice
	 * agrees with the merge (issue #394).
	 */
	public final void testChoiceBeforeParsingCountsTheFilesTheMergeIncludes() throws Exception {
		flag(base, true);
		IFolder extensions = schemaFolder.getFolder("Extensions");
		extensions.create(true, true, monitor);
		IFile extra = extensions.getFile("Extra.xmi");
		try (InputStream in = new FileInputStream(copy("European.xmi"))) {
			extra.create(in, true, monitor);
		}
		workspace.run(Task.createMappings(schemaFolder.getFile("European_Mappings.mapping-owl"),
				"http://www.ucaiug.io/mapping#", "European_Mappings"), monitor);

		List<String> names = new ArrayList<String>();
		for (SchemaMerger.SchemaFile file : Info.getSchemaFiles(project))
			names.add(file.getName());
		assertEquals(Arrays.asList("Base.xmi", "European.xmi", "European_Mappings.mapping-owl"), names);
		assertEquals("chosen before parsing", base.getName(), Info.selectBaseSchema(project).getBase().getName());
		assertEquals("chosen by the merge", base.getName(), merge().getBase().getName());
	}

	/**
	 * A mapping file is never a candidate for the base CIM schema, so a schema
	 * file whose namespace is not the Schema Namespace preference is still the
	 * project's only schema file, and so its base, both before parsing and in the
	 * merge (issue #391).
	 */
	public final void testMappingFileIsNotACandidateForTheBase() throws Exception {
		workspace.run(Task.removeSchema(base), monitor);
		waitFor("the remaining file to be the base", () -> european.getName().equals(baseName()));
		workspace.run(Task.createMappings(schemaFolder.getFile("European_Mappings.mapping-owl"),
				"http://www.ucaiug.io/mapping#", "European_Mappings"), monitor);
		assertEquals("chosen before parsing", european.getName(),
				Info.selectBaseSchema(project).getBase().getName());
		waitFor("the merge to include the mapping file and keep the base",
				() -> european.getName().equals(baseName()) && !hasErrors());
		assertEquals("no markers", 0, markers(european).length);
	}

	/**
	 * A schema file in a subfolder of the Schema folder is not merged, so a flag
	 * on it does not compete with the base (issue #394).
	 */
	public final void testAFlaggedFileInASubfolderIsNotMerged() throws Exception {
		IFolder old = schemaFolder.getFolder("Old");
		old.create(true, true, monitor);
		IFile extra = old.getFile("Extra.xmi");
		try (InputStream in = new FileInputStream(copy("European.xmi"))) {
			extra.create(in, true, monitor);
		}
		flag(base, true);
		flag(extra, true);
		SchemaMerger.Result result = merge();
		assertFalse("no problem choosing the base", result.hasErrors());
		assertEquals("base CIM schema", base.getName(), result.getBase().getName());
	}

	/**
	 * A base chosen without a flag, here the project's only schema file, gets its
	 * flag written (issue #391).
	 */
	public final void testWriteBaseSchemaFlagFlagsAnUnflaggedBase() throws Exception {
		workspace.run(Task.removeSchema(european), monitor);
		assertFalse(isFlagged(base));
		assertEquals("the flag written", base, Info.writeBaseSchemaFlag(project));
		assertTrue("base flagged", isFlagged(base));
		waitFor("the flagged file to stay the base", () -> base.getName().equals(baseName()));
	}

	/** Nothing is written when the base is already flagged (issue #391). */
	public final void testWriteBaseSchemaFlagLeavesAFlaggedBase() throws Exception {
		flag(european, true);
		assertNull("nothing written", Info.writeBaseSchemaFlag(project));
		assertTrue(isFlagged(european));
		assertFalse("the other file not flagged", isFlagged(base));
	}

	/** Nothing is written when there is no base (issue #391). */
	public final void testWriteBaseSchemaFlagWritesNothingWithoutABase() throws Exception {
		flag(base, true);
		flag(european, true);
		assertNull("no base, nothing written", Info.writeBaseSchemaFlag(project));
		assertTrue(isFlagged(base));
		assertTrue(isFlagged(european));
	}

	/**
	 * Unticking one of several flags on its Properties page removes that flag
	 * alone, and the remaining flag makes its file the base (issue #391).
	 */
	public final void testClearingOneOfTwoFlagsLeavesTheOther() throws Exception {
		flag(base, true);
		flag(european, true);
		waitFor("the two-flag markers on both files",
				() -> hasProblem(base, MULTIPLE) && hasProblem(european, MULTIPLE));
		CIMToolPlugin.getSettings().removeSetting(european, Info.CANONICAL_SCHEMA);
		assertNull("the flag is removed", CIMToolPlugin.getSettings().getSetting(european, Info.CANONICAL_SCHEMA));
		assertTrue("the other flag stays", isFlagged(base));
		waitFor("markers removed", () -> !isMarked(base) && !isMarked(european));
		assertEquals(base.getName(), baseName());
	}

	/**
	 * When a project's settings load with no file flagged and one schema file, that
	 * file gets its flag, which is saved (issue #391).
	 */
	public final void testLoadingSettingsFlagsTheOnlySchemaFile() throws Exception {
		workspace.run(Task.removeSchema(european), monitor);
		assertFalse(isFlagged(base));
		reloadSettings();
		assertTrue("the only schema file flagged on load", isFlagged(base));
		waitForSettingsSaves();
		assertEquals("one flag saved", 1, countFlagsSaved());
	}

	/**
	 * An older project with several schema files and no flag has no base, so
	 * loading its settings flags nothing and its marker stays until the user
	 * chooses the base (issue #391).
	 */
	public final void testLoadingSettingsFlagsNothingWithSeveralFiles() throws Exception {
		reloadSettings();
		assertFalse(isFlagged(base));
		assertFalse(isFlagged(european));
		waitForSettingsSaves();
		assertEquals("no flag saved", 0, countFlagsSaved());
		waitFor("the no-base markers on both files", () -> isMarked(base) && isMarked(european));
	}

	/** Two flags are left for the user to resolve on load (issue #391). */
	public final void testLoadingSettingsLeavesTwoFlags() throws Exception {
		flag(base, true);
		flag(european, true);
		reloadSettings();
		assertTrue(isFlagged(base));
		assertTrue(isFlagged(european));
	}

	/** A flagged file stays the only flag on load (issue #391). */
	public final void testLoadingSettingsLeavesAFlaggedBase() throws Exception {
		flag(european, true);
		reloadSettings();
		assertTrue(isFlagged(european));
		assertFalse(isFlagged(base));
	}

	/**
	 * Without a flag, the Quick Fix on a schema file's marker makes that file the
	 * base, and the markers clear (issue #391).
	 */
	public final void testQuickFixMakesAFileTheBase() throws Exception {
		waitFor("markers on both files", () -> isMarked(base) && isMarked(european));
		IMarkerResolution[] fixes = quickFixes(european);
		assertEquals(1, fixes.length);
		assertEquals("Make European.xmi the base CIM schema", fixes[0].getLabel());
		fixes[0].run(markers(european)[0]);
		assertTrue(isFlagged(european));
		assertFalse(isFlagged(base));
		waitFor("the markers to clear", () -> !isMarked(base) && !isMarked(european));
		assertEquals(european.getName(), baseName());
	}

	/**
	 * With two flags, the Quick Fix on one file's marker makes it the only base,
	 * and the markers clear (issue #391).
	 */
	public final void testQuickFixMakesAFileTheOnlyBase() throws Exception {
		flag(base, true);
		flag(european, true);
		waitFor("the two-flag markers on both files",
				() -> hasProblem(base, MULTIPLE) && hasProblem(european, MULTIPLE));
		IMarkerResolution[] fixes = quickFixes(base);
		assertEquals(1, fixes.length);
		assertEquals("Make Base.xmi the only base CIM schema", fixes[0].getLabel());
		fixes[0].run(markers(base)[0]);
		assertTrue(isFlagged(base));
		assertFalse(isFlagged(european));
		waitFor("the markers to clear", () -> !isMarked(base) && !isMarked(european));
	}

	/**
	 * A file without a namespace of its own is not offered the Quick Fix that makes
	 * it the base, since the project would have no namespace (issue #391).
	 */
	public final void testNoQuickFixMakesAFileWithoutANamespaceTheBase() throws Exception {
		CIMToolPlugin.getSettings().removeSetting(european, Info.SCHEMA_NAMESPACE);
		waitFor("markers on both files", () -> isMarked(base) && isMarked(european));
		assertEquals("no fix on the file without a namespace", 0, quickFixes(european).length);
		assertEquals("a fix on the file with one", 1, quickFixes(base).length);
	}

	/**
	 * The Quick Fix on a flagged schema mapping file clears its flag, which no
	 * Properties page can do, and its marker clears (issue #391).
	 */
	public final void testQuickFixClearsAFlagOnAMappingFile() throws Exception {
		flag(base, true);
		IFile mappings = schemaFolder.getFile("European_Mappings.mapping-owl");
		workspace.run(Task.createMappings(mappings, "http://www.ucaiug.io/mapping#", "European_Mappings"), monitor);
		flag(mappings, true);
		waitFor("a marker on the mapping file", () -> isMarked(mappings));
		IMarkerResolution[] fixes = quickFixes(mappings);
		assertEquals(1, fixes.length);
		assertEquals("Clear the base CIM schema flag on European_Mappings.mapping-owl", fixes[0].getLabel());
		fixes[0].run(markers(mappings)[0]);
		assertFalse(isFlagged(mappings));
		waitFor("the marker to clear", () -> !isMarked(mappings));
	}

	/**
	 * A project holding only schema mapping files has no base, and no Quick Fix
	 * makes a mapping file the base (issue #391).
	 */
	public final void testNoQuickFixMakesAMappingFileTheBase() throws Exception {
		workspace.run(Task.removeSchema(base), monitor);
		workspace.run(Task.removeSchema(european), monitor);
		IFile mappings = schemaFolder.getFile("European_Mappings.mapping-owl");
		workspace.run(Task.createMappings(mappings, "http://www.ucaiug.io/mapping#", "European_Mappings"), monitor);
		waitFor("the no-base marker on the mapping file", () -> isMarked(mappings));
		assertEquals(0, quickFixes(mappings).length);
	}

	/**
	 * The jobs that save the settings and merge the schema again are found by
	 * their names, so this test fails when one of them is renamed and the waits of
	 * these tests would no longer see it (issue #328).
	 */
	public final void testTheWaitSeesAPendingMerge() throws Exception {
		merge();
		waitForMarkerJobs();
		List<String> pending;
		Job.getJobManager().suspend();
		try {
			flag(base, true);
			pending = pendingJobs(BaseSchemaTests::canChangeMarkers);
		} finally {
			Job.getJobManager().resume();
		}
		assertTrue("the settings save is seen: " + pending, pending.contains("Saving CIMTool settings"));
		assertTrue("the merge is seen: " + pending, pending.contains("Parsing Schema"));
	}

	/** The Quick Fixes offered on the file's base CIM schema marker. */
	private IMarkerResolution[] quickFixes(IFile file) throws CoreException {
		IMarker[] markers = markers(file);
		assertEquals("one marker on " + file.getName(), 1, markers.length);
		return new BaseSchemaMarkerResolutions().getResolutions(markers[0]);
	}

	/**
	 * Waits for the project's settings to be saved and drops them from the
	 * session, so that the next read loads .cimtool-settings again.
	 */
	private void reloadSettings() throws Exception {
		waitForSettingsSaves();
		project.setSessionProperty(Settings.SETTINGS, null);
	}

	/** The number of base CIM schema flags in the saved .cimtool-settings file. */
	private int countFlagsSaved() throws Exception {
		IFile settings = Info.getSettings(project);
		settings.refreshLocal(IResource.DEPTH_ZERO, monitor);
		String text;
		try (InputStream in = settings.getContents()) {
			text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		}
		return text.split(Info.CANONICAL_SCHEMA.getLocalName(), -1).length - 1;
	}

	private boolean isFlagged(IFile file) {
		return Info.isFlaggedAsBaseSchema(file);
	}

	private IFile importSchema(String name, String namespace) throws Exception {
		IFile file = schemaFolder.getFile(name);
		workspace.run(Task.importSchema(file, copy(name).getAbsolutePath(), namespace, ProjectTest.MERGE_SHADOW_EXTENSIONS,
				ProjectTest.SELF_HEAL_ON_IMPORT), monitor);
		return file;
	}

	private File copy(String name) throws Exception {
		File file = new File(System.getProperty("java.io.tmpdir"), "BaseSchemaTests-" + name);
		try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(RESOURCES + name)) {
			assertNotNull("test resource " + name, in);
			Files.copy(in, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		file.deleteOnExit();
		return file;
	}

	/**
	 * Imports the profile with the XSD builder enabled, and returns the file the
	 * builder writes.
	 */
	private IFile importProfileWithXSDBuilder() throws Exception {
		IFile profile = Info.getProfilesFolder(project).getFile("MultiSchemaProfile.owl");
		workspace.run(Task.importProfile(profile, copy("MultiSchemaProfile.owl").getAbsolutePath()), monitor);
		OntModel model = Task.getProfileModel(profile);
		xsdBuildlet.setFlagged(model, true);
		workspace.run(Task.saveProfile(profile, model), monitor);
		return Info.getRelated(profile, "xsd");
	}

	private void flag(IFile file, boolean value) {
		CIMToolPlugin.getSettings().putSetting(file, Info.CANONICAL_SCHEMA, Boolean.toString(value));
	}

	private SchemaMerger.Result merge() throws CoreException {
		return CIMToolPlugin.getCache().getSchemaMergeWait(schemaFolder);
	}

	private String baseName() {
		try {
			SchemaMerger.SchemaFile file = merge().getBase();
			return file == null ? null : file.getName();
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}
	}

	private boolean hasErrors() {
		try {
			return merge().hasErrors();
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}
	}

	private IMarker[] markers(IFile file) throws CoreException {
		return file.findMarkers(SchemaMergeMarkers.MARKER_TYPE, false, IResource.DEPTH_ZERO);
	}

	private boolean isMarked(IFile file) {
		try {
			return markers(file).length > 0;
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Whether the file has a marker for the given problem. A wait after a settings
	 * change checks the problem type, since every test starts with the no-base
	 * markers already on both files (issue #391).
	 */
	private boolean hasProblem(IFile file, SchemaMerger.ProblemType problem) {
		try {
			for (IMarker marker : markers(file))
				if (problem.name().equals(marker.getAttribute(SchemaMergeMarkers.PROBLEM_TYPE, "")))
					return true;
			return false;
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Waits until the condition holds and no job is left that can still change the
	 * markers. A settings change starts a chain of jobs, and the last one deletes
	 * the markers and writes them again, so a condition that holds while a job is
	 * pending may not hold a moment later. The jobs are looked at again after the
	 * condition, since looking at the condition can itself merge the schema (issue
	 * #328).
	 */
	private void waitFor(String what, BooleanSupplier condition) throws Exception {
		long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
		while (true) {
			waitForJobs(what, BaseSchemaTests::canChangeMarkers, deadline - System.currentTimeMillis());
			boolean holds = condition.getAsBoolean();
			List<String> pending = pendingJobs(BaseSchemaTests::canChangeMarkers);
			if (holds && pending.isEmpty())
				return;
			if (System.currentTimeMillis() > deadline)
				fail("timed out waiting for " + what
						+ (pending.isEmpty() ? "" : ", with these jobs pending: " + pending));
			Thread.sleep(100);
		}
	}

	/** Waits until no job is left that can change the markers. */
	private static void waitForMarkerJobs() throws InterruptedException {
		waitForJobs("the markers to be up to date", BaseSchemaTests::canChangeMarkers, TIMEOUT_MILLIS);
	}

	/**
	 * Whether the job writes the markers, or can lead to a job that does: a save of
	 * the settings, a merge of the schema, a build, and the jobs after which Eclipse
	 * sends a change notice that it held back. Only two of them have a job family,
	 * so the others are found by name.
	 */
	private static boolean canChangeMarkers(Job job) {
		String name = job.getName();
		return job.belongsTo(SchemaMergeMarkers.JOB_FAMILY)
				|| job.belongsTo(ResourcesPlugin.FAMILY_AUTO_BUILD)
				|| Arrays.asList(SETTINGS_SAVE_JOBS).contains(name)
				|| name.startsWith("Parsing ")
				|| name.equals("Updating workspace") // Eclipse's own, which sends a held-back change notice
				|| name.equals("Refreshing global preferences for open CIMTool projects")
				|| name.startsWith("Export global preferences to ");
	}
}
