package au.com.langdale.cimtoole.wizards;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IWorkspaceRunnable;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;

import au.com.langdale.cimtoole.project.Task;

/**
 * Completes a schema import with the project's base CIM schema (issue #391):
 * asks the user to confirm a change of base, and adds to the import the steps
 * that set the base and, if the user chose, remove the previous base.
 */
final class BaseSchemaFinish {

	/** The change-of-base dialog's buttons, in the order shown. */
	static final int REMOVE_IT = 0, KEEP_IT = 1, CANCEL = 2;

	private BaseSchemaFinish() {
	}

	/**
	 * Returns the import followed by the base CIM schema steps, or null if the
	 * user cancelled the change of base.
	 *
	 * @param importJob the job that imports the schema file
	 * @param page      the wizard page holding the target file and the checkbox
	 * @param shell     the shell for the confirmation
	 */
	static IWorkspaceRunnable chain(IWorkspaceRunnable importJob, SchemaWizardPage page, Shell shell) {
		BaseSchemaChoice choice = page.getBaseSchemaChoice();
		IFile target = page.getStoredFile();
		if (choice == null || target == null)
			return importJob;

		boolean ticked = page.isBaseSchemaTicked();
		IFolder folder = (IFolder) target.getParent();
		IFile previous = null;

		if (choice.getReplacedFile() != null) {
			// A project can have only one Enterprise Architect project file: the new
			// one replaces the old, which is always removed
			String old = choice.getReplacedFile();
			String c = target.getName();
			// Cancel, which changes nothing, is the default
			MessageDialog dialog = new MessageDialog(shell, "Replace the Enterprise Architect project file", null,
					"A project can have only one Enterprise Architect project file.\n\n"
							+ "That means:\n   " + c + "\nreplaces the project's Enterprise Architect project file:\n   "
							+ old + "\n\n"
							+ "The previous file and its companion files will be removed from the project. "
							+ Task.BASE_SCHEMA_CHANGE_EFFECT,
					MessageDialog.CONFIRM, new String[] { "Replace", IDialogConstants.CANCEL_LABEL }, 1);
			if (dialog.open() != 0)
				return null;
			previous = folder.getFile(old);
		} else if (choice.needsConfirmation(ticked)) {
			String a = choice.getCurrentBase().getName();
			String c = target.getName();
			// The intro says why the file becomes the base: the user ticked the box, or
			// the box was ticked and greyed out because the file is an Enterprise
			// Architect project file. Each outcome has its own button, and Cancel,
			// which changes nothing, is the default, so Enter can neither remove a
			// file nor change the base.
			String intro = choice.isEnabled()
					? "On the Import Schema page, you chose to make this schema the project's base CIM schema."
					: "An Enterprise Architect project file is always the project's base CIM schema.";
			MessageDialog dialog = new MessageDialog(shell, "Change the base CIM schema", null,
					intro + "\n\nThat means:\n   " + c + "\nwill become the project's base CIM schema in place of:\n   "
							+ a + "\n\n" + Task.BASE_SCHEMA_CHANGE_EFFECT + "\n\n"
							+ "What should happen to " + a + "?\n\n"
							+ "Remove It: it and its companion files are removed from the project, "
							+ "for example when the new file is a later CIM release.\n\n"
							+ "Keep It: it stays in the project as one of its schema files, "
							+ "for example an extension that was the base only because it was imported first.",
					MessageDialog.CONFIRM,
					new String[] { "Remove It", "Keep It", IDialogConstants.CANCEL_LABEL }, CANCEL);
			int answer = dialog.open();
			if (answer == REMOVE_IT)
				previous = folder.getFile(a);
			else if (answer != KEEP_IT)
				return null;
		}

		IWorkspaceRunnable job = importJob;
		String baseAfter = choice.getBaseAfterImport(ticked);
		if (baseAfter != null)
			job = Task.chain(job, Task.setBaseSchema(folder.getFile(baseAfter)));
		if (previous != null)
			job = Task.chain(job, Task.removeSchema(previous));
		return job;
	}
}
