package au.com.langdale.cimtoole.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.jobs.Job;

public class WorkspaceTest extends TestUtility {

	/** The names of the jobs in which CIMTool saves a project's settings. */
	protected static final String[] SETTINGS_SAVE_JOBS = { "Saving CIMTool settings", "Migrating CIMTool settings" };

	/** How long a test waits for a settings save left by the previous test. */
	private static final long SETTINGS_SAVE_TIMEOUT_MILLIS = 30000;

	protected IProject project;
	protected IProgressMonitor monitor;
	protected IWorkspace workspace;

	@Override
	protected void setUp() throws Exception {
		workspace = ResourcesPlugin.getWorkspace();
		monitor = new NullProgressMonitor();
		project = workspace.getRoot().getProject("TestProject");
		waitForSettingsSaves();
		if (project.exists())
			project.delete(true, monitor);
	}

	/**
	 * Waits until no job that saves a project's settings is waiting or running.
	 * CIMTool saves {@code .cimtool-settings} in the background, and every test
	 * uses the same project name, so a save left by the previous test could
	 * otherwise write that test's settings into the project this test creates
	 * (issue #391). Returns at once when no save is pending.
	 */
	protected static void waitForSettingsSaves() throws InterruptedException {
		long deadline = System.currentTimeMillis() + SETTINGS_SAVE_TIMEOUT_MILLIS;
		while (isSettingsSavePending()) {
			if (System.currentTimeMillis() > deadline)
				fail("timed out waiting for the previous test's settings to be saved");
			Thread.sleep(50);
		}
	}

	private static boolean isSettingsSavePending() {
		for (Job job : Job.getJobManager().find(null))
			for (String name : SETTINGS_SAVE_JOBS)
				if (name.equals(job.getName()))
					return true;
		return false;
	}

	/**
	 * Waits until no job that the test names is waiting, sleeping or running, and
	 * fails if one is still there at the limit. The list of jobs is read in one
	 * step, so a job that schedules the next one before it ends leaves no gap. Not
	 * for use while the job manager is suspended, since no waiting or sleeping job
	 * starts then (issue #328).
	 *
	 * @param what        what the test waits for, for the failure message
	 * @param pending     selects the jobs to wait for
	 * @param limitMillis the longest time to wait
	 */
	protected static void waitForJobs(String what, Predicate<Job> pending, long limitMillis)
			throws InterruptedException {
		long deadline = System.currentTimeMillis() + limitMillis;
		List<String> names = pendingJobs(pending);
		while (!names.isEmpty()) {
			if (System.currentTimeMillis() > deadline)
				fail("timed out waiting for " + what + ", with these jobs pending: " + names);
			Thread.sleep(100);
			names = pendingJobs(pending);
		}
	}

	/** The names of the jobs waiting, sleeping or running that the test names. */
	protected static List<String> pendingJobs(Predicate<Job> pending) {
		List<String> names = new ArrayList<String>();
		for (Job job : Job.getJobManager().find(null))
			if (pending.test(job))
				names.add(job.getName());
		return names;
	}

	@Override
	protected void tearDown() throws Exception {
//		if( project.exists())
//			project.delete(true, monitor);
	}

	protected void unzip(InputStream is, String destDirectory) {
		Path destDir = Paths.get(destDirectory);

		try (ZipInputStream zis = new ZipInputStream(is)) {
			
			// Create destination directory if it doesn't exist
			if (!Files.exists(destDir)) {
				Files.createDirectories(destDir);
			}
			
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				Path entryPath = destDir.resolve(entry.getName());

				// Security check: prevent zip slip vulnerability
				if (!entryPath.normalize().startsWith(destDir.normalize())) {
					throw new IOException("Bad zip entry: " + entry.getName());
				}

				if (entry.isDirectory()) {
					Files.createDirectories(entryPath);
				} else {
					// Create parent directories if needed
					Files.createDirectories(entryPath.getParent());
					// Extract file - this is the key method!
					Files.copy(zis, entryPath, StandardCopyOption.REPLACE_EXISTING);
				}
				zis.closeEntry();
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

}
