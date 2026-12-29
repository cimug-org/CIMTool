package au.com.langdale.cimtoole.test.ui;

import java.util.function.Predicate;

import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.ui.IWorkbenchWizard;

import au.com.langdale.cimtoole.test.WorkbenchTest;
import au.com.langdale.cimtoole.wizards.ImportModel;
import au.com.langdale.ui.builder.Assembly;

public class ModelWizards extends WorkbenchTest {

	/** The background job in which the Import Model wizard imports, found by its name. */
	private static final Predicate<Job> IMPORT = job -> job.getName().equals("Importing model " + MODEL_NAME);

	/** The import can first have to wait for a build of the project, whose schema is large. */
	private static final long IMPORT_TIMEOUT_MILLIS = 90000;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		setupSchema();
		setupProfile();
		reader = null;
	}

	public final void testCase1() throws Exception {
		final String TEST_CASE = "base_case.xml";
		testImportModel(new ImportModel(), TEST_CASE);
		workspace.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, monitor);
		assertTrue("model created", model.exists() );
		assertTrue("diagnostics created", getModelRelated("diagnostic").exists() );
		
		createReader();
		Deferred any = find(reader, pattern(ANY, ANY, ANY));
		Deferred bv1 = find(reader, pattern(MODEL_NS + "bv1", A, uri(SCHEMA_NS + "BaseVoltage")));
		reader.run();
		assertTrue("model acquired", any.getCount() > 1);
		assertTrue("test instance present", bv1.getCount() == 1);
	}
	
	protected void testImportModel(IWorkbenchWizard wizard, String sample) throws Exception {
		TestWizardDialog dialog = runWizard(wizard);
		pause();
		
		Assembly content = dialog.getContent();
		String path = getSmallCasesFolder() + sample;
		content.getText("source").setText(path);
		pause();
		
		content.getText("namespace").setText(MODEL_NS);
		pause();
		
		content.getCheckboxTableViewer("projects").setChecked(project, true);
		content.fireWidgetEvent();
		pause();
		
		content.getCheckboxTableViewer("profiles").setChecked(profile, true);
		content.fireWidgetEvent();
		pause();
		
		assertTrue(dialog.getCurrentPage().canFlipToNextPage());
		dialog.nextPressed();
		
		content = dialog.getContent();
		content.getText("filename").setText(MODEL_NAME);
		pause();
		
		assertTrue(wizard.canFinish());
		// The wizard imports in the background. All jobs are held back while Finish is
		// pressed, so that a renamed import job makes the test fail here and not only
		// now and then (issue #328).
		Job.getJobManager().suspend();
		try {
			dialog.finishPressed();
			assertEquals("the import job", 1, pendingJobs(IMPORT).size());
		} finally {
			Job.getJobManager().resume();
		}
		waitForJobs("the model to be imported", IMPORT, IMPORT_TIMEOUT_MILLIS);
	}

}
