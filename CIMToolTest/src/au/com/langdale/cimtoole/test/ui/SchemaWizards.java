package au.com.langdale.cimtoole.test.ui;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Event;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.test.WorkbenchTest;
import au.com.langdale.cimtoole.wizards.ImportSchema;
import au.com.langdale.kena.OntModel;
import au.com.langdale.ui.builder.Assembly;

public class SchemaWizards extends WorkbenchTest {

	private static final String CIM17_SCHEMA = "iec61970cim17v38_iec61968cim13v13b_iec62325cim03v17a_CIM100.2.qea";

	/** The page's buttons that choose a namespace. */
	private static final String[] NAMESPACE_BUTTONS = { "cim16", "cim17", "cim18", "existing", "preset" };

	/**
	 * Imports a CIM 17 schema and chooses its namespace with the CIM 17 button, as a
	 * user does, and checks that the import saved that namespace. The page can open
	 * with another button selected, because Windows selects a radio button that gets
	 * the focus, so the test does not rely on the state the page opens in (issue
	 * #328).
	 */
	public final void testImportSchema() throws CoreException  {
		ImportSchema wizard = new ImportSchema();
		TestWizardDialog dialog = runWizard(wizard);
		pause();
		Assembly content = dialog.getContent();
		content.getText("source").setText(getSamplesFolder() + CIM17_SCHEMA);
		assertEquals("suggested file", CIM17_SCHEMA, content.getText("filename").getText());
		pause();
		content.getCheckboxTableViewer("projects").setChecked(project, true);
		content.fireWidgetEvent();
		pause();
		chooseNamespace(content, "cim17");
		pause();
		assertEquals("namespace of the chosen button", SCHEMA_CIM100_NS, content.getText("namespace").getText());
		assertTrue(wizard.canFinish());
		dialog.finishPressed();
		IFile imported = Info.getSchemaFolder(project).getFile(CIM17_SCHEMA);
		assertEquals("namespace saved for the schema", SCHEMA_CIM100_NS,
				CIMToolPlugin.getSettings().getSetting(imported, Info.SCHEMA_NAMESPACE));
		OntModel result = CIMToolPlugin.getCache().getMergedOntologyWait(Info.getSchemaFolder(project));
		long size = result.size();
		assertTrue("expected schema size", size > 10000);
	}

	/** Selects the button and sends the event that a click on it sends. */
	private static void chooseNamespace(Assembly content, String chosen) {
		for (String name : NAMESPACE_BUTTONS)
			content.getButton(name).setSelection(name.equals(chosen));
		Button button = content.getButton(chosen);
		button.notifyListeners(SWT.Selection, new Event());
	}
}
