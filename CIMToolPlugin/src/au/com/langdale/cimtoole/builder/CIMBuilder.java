/*
 * This software is Copyright 2005,2006,2007,2008 Langdale Consultants. Langdale
 * Consultants can be contacted at: http://www.langdale.com.au
 */
package au.com.langdale.cimtoole.builder;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.IResourceDeltaVisitor;
import org.eclipse.core.resources.IResourceVisitor;
import org.eclipse.core.resources.IWorkspaceRunnable;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.MultiStatus;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Status;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.builder.ConsistencyChecks.ProfileChecker;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.CopyBuildlet;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.LegacyRDFSBuildlet;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.ProfileBuildlet;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.SimpleOWLBuildlet;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.TransformBuildlet;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.registries.ProfileBuildletRegistry;
import au.com.langdale.kena.Format;

/**
 * The builder for CIMTool projects.
 * 
 * This class divides the build into smaller units of work performed by
 * <code>Buildlets</code>.
 */
public class CIMBuilder extends IncrementalProjectBuilder {

	private static final Logger log = LoggerFactory.getLogger(CIMBuilder.class);

	public static final String BUILDER_ID = "au.com.langdale.cimtoole.CIMBuilder";

	private static final String MARKER_TYPE = "au.com.langdale.cimtoole.problem";

	/**
	 * @return an array of buildlets that together build a CIMTool project
	 */
	public Buildlet[] createBuildlets() {
		return allBuildlets();
	}

	private static Buildlet[] allBuildlets() {
		Buildlet[] defaultBuildlets = new Buildlet[] { //
				new SchemaBuildlet(), //
				new ProfileChecker(), //
				new TransformBuildlet(null, "xml"), //
				new SimpleOWLBuildlet(Format.RDF_XML.toFormat(), "simple-flat-owl", false), //
				new SimpleOWLBuildlet(Format.RDF_XML_ABBREV.toFormat(), "simple-owl", false), //
				new LegacyRDFSBuildlet(Format.RDF_XML.toFormat(), "legacy-rdfs", false), // Replaced by an XSLT equivalent
				new SimpleOWLBuildlet(Format.RDF_XML.toFormat(), "simple-flat-owl-augmented", true), //
				new SimpleOWLBuildlet(Format.RDF_XML_ABBREV.toFormat(), "simple-owl-augmented", true), //
				new LegacyRDFSBuildlet(Format.RDF_XML.toFormat(), "legacy-rdfs-augmented", true), // Replaced by an XSLT equivalent
				new CopyBuildlet(Format.TURTLE.toFormat(), "ttl"), //
				new ValidationBuildlet(), //
				new SplitValidationBuildlet(), //
				new IncrementalValidationBuildlet(), //
				new PlantUMLRealTimePreviewBuildlet(), //
		};

		ProfileBuildlet[] registered = ProfileBuildletRegistry.INSTANCE.getBuildlets();
		if (registered.length > 0) {
			Buildlet[] combined = new Buildlet[defaultBuildlets.length + registered.length];
			System.arraycopy(defaultBuildlets, 0, combined, 0, defaultBuildlets.length);
			System.arraycopy(registered, 0, combined, defaultBuildlets.length, registered.length);
			return combined;
		} else
			return defaultBuildlets;
	}

	/**
	 * Utility to add a problem marker to a file.
	 * 
	 * @param file the file to be marked
	 * @param message the text describing the problem
	 * @param lineNumber the line to be marked.
	 * @param severity the severity code (see <code>IMarker</code>).
	 * @throws CoreException
	 */
	public static void addMarker(IFile file, String message, int lineNumber, int severity) throws CoreException {
		IMarker marker = addMarker(file, message, severity);
		if (lineNumber == -1)
			lineNumber = 1;
		marker.setAttribute(IMarker.LINE_NUMBER, lineNumber);
	}

	/**
	 * Utility to add a problem marker to a file.
	 * 
	 * @param file the file to be marked
	 * @param message the text describing the problem
	 * @param severity the severity code (see <code>IMarker</code>).
	 * @throws CoreException
	 */
	public static IMarker addMarker(IFile file, String message, int severity) throws CoreException {
		IMarker marker = file.createMarker(MARKER_TYPE);
		marker.setAttribute(IMarker.MESSAGE, message);
		marker.setAttribute(IMarker.SEVERITY, severity);
		return marker;
	}

	/**
	 * Create a SAX error handler that converts each error into a marker.
	 * 
	 * @param result the file to which the markers will be attached
	 * @return the SAX error handler
	 * @throws CoreException
	 */
	public static ErrorHandler createErrorHandler(final IFile result) throws CoreException {
		removeMarkers(result);
		return new ErrorHandler() {
			private void log(final IFile result, SAXParseException ex, int severity) throws SAXException {
				try {
					addMarker(result, ex.getMessage(), ex.getLineNumber(), severity);
				} catch (CoreException e) {
					throw new SAXException(e);
				}
			}

			public void warning(SAXParseException ex) throws SAXException {
				log(result, ex, IMarker.SEVERITY_WARNING);
			}

			public void error(SAXParseException ex) throws SAXException {
				log(result, ex, IMarker.SEVERITY_ERROR);
			}

			public void fatalError(SAXParseException ex) throws SAXException {
				log(result, ex, IMarker.SEVERITY_ERROR);
			}
		};
	}

	/**
	 * Utility to add a problem marker with ERROR severity to a file.
	 * 
	 * @param file the file to be marked
	 * @param message the text describing the problem
	 * @throws CoreException
	 */
	public static IMarker addMarker(IFile file, String message) throws CoreException {
		return addMarker(file, message, IMarker.SEVERITY_ERROR);
	}

	/**
	 * Utility to remove all CIMTool markers from a file.
	 * 
	 * @param file the file
	 * @throws CoreException
	 */
	public static void removeMarkers(IFile file) throws CoreException {
		if (file.exists())
			file.deleteMarkers(MARKER_TYPE, false, IResource.DEPTH_ZERO);
	}

	private static class Worker implements IResourceDeltaVisitor, IResourceVisitor, IWorkspaceRunnable {
		private boolean cleanup;
		private boolean rebuild;
		private Buildlet[] buildlets;
		private Map work = new LinkedHashMap();

		public Worker(Buildlet[] buildlets, boolean cleanup) {
			this.buildlets = buildlets;
			this.cleanup = cleanup;
		}

		public boolean getRebuild() {
			return rebuild;
		}

		public boolean visit(IResourceDelta delta) throws CoreException {
			switch (delta.getKind()) {
			case IResourceDelta.ADDED:
			case IResourceDelta.REMOVED:
				collect(delta.getResource());
				break;

			case IResourceDelta.CHANGED:
				if ((delta.getFlags() & (IResourceDelta.CONTENT | IResourceDelta.REPLACED)) != 0)
					collect(delta.getResource());
				break;
			}
			return true;
		}

		public boolean visit(IResource resource) throws CoreException {
			collect(resource);
			return true;
		}

		private void collect(IResource resource) throws CoreException {
			rebuild = rebuild || Info.contributesToSchema(resource);

			for (int ix = 0; ix < buildlets.length; ix++) {
				Buildlet buildlet = buildlets[ix];
				Iterator outputs = buildlet.getOutputs(resource).iterator();
				while (outputs.hasNext()) {
					IFile output = (IFile) outputs.next();
					if (work.remove(output) != null)
						log.debug("CIMBuilder: push down in build order: {}", output.getName());
					else
						log.debug("CIMBuilder: adding to build: {}", output.getName());
					work.put(output, buildlet);
					collect(output); // not efficient since we might encounter an output many times
				}
			}
		}

		/**
		 * Builds every output, and then fails if any of them could not be built.
		 *
		 * @throws CoreException naming each output that could not be built
		 */
		public void run(IProgressMonitor monitor) throws CoreException {
			List<IStatus> failures = runAll(monitor);
			if (!failures.isEmpty())
				throw new CoreException(summarise(failures));
		}

		/**
		 * Builds every output. An output that cannot be built is recorded and the
		 * outputs after it are still built, so that one failure does not leave the
		 * rest of the project out of date. A request to cancel ends the run at once.
		 *
		 * @return a status for each output that could not be built, empty when
		 *         every output was built
		 */
		public List<IStatus> runAll(IProgressMonitor monitor) {
			List<IStatus> failures = new ArrayList<>();
			Iterator outputs = work.keySet().iterator();
			while (outputs.hasNext()) {
				if (monitor != null && monitor.isCanceled())
					throw new OperationCanceledException();
				IFile output = (IFile) outputs.next();
				Buildlet buildlet = (Buildlet) work.get(output);
				log.debug("CIMBuilder: building: {}", output.getName());
				try {
					buildlet.run(output, cleanup, monitor);
				} catch (OperationCanceledException e) {
					throw e;
				} catch (CoreException | RuntimeException e) {
					log.debug("CIMBuilder: could not build: {}", output.getName(), e);
					failures.add(new Status(IStatus.ERROR, CIMToolPlugin.PLUGIN_ID,
							"Could not generate " + output.getFullPath() + ": " + describe(e), e));
				}
			}
			return failures;
		}
	}

	/**
	 * The message of an exception followed by the messages of its causes, so that
	 * the underlying reason is not hidden behind a general one.
	 */
	private static String describe(Throwable problem) {
		StringBuilder text = new StringBuilder();
		for (Throwable cause = problem; cause != null; cause = cause.getCause()) {
			String message = cause.getMessage();
			if (message != null && text.indexOf(message) < 0)
				text.append(text.length() == 0 ? "" : ": ").append(message);
			if (cause.getCause() == cause)
				break;
		}
		return text.length() == 0 ? problem.getClass().getSimpleName() : text.toString();
	}

	/**
	 * Combines the failures of a build into one status that names each output
	 * that could not be generated.
	 */
	private static IStatus summarise(List<IStatus> failures) {
		String message = failures.size() == 1 ? "1 artifact could not be generated"
				: failures.size() + " artifacts could not be generated";
		return new MultiStatus(CIMToolPlugin.PLUGIN_ID, IStatus.ERROR, failures.toArray(new IStatus[0]), message,
				null);
	}

	@Override
	protected IProject[] build(int kind, Map args, IProgressMonitor monitor) throws CoreException {
		Buildlet[] buildlets = createBuildlets();
		Worker worker = new Worker(buildlets, false);
		IProject project = getProject();

		boolean wholeProject = false;
		if (kind == FULL_BUILD) {
			project.accept(worker);
			wholeProject = true;
		} else {
			IResourceDelta delta = getDelta(getProject());
			if (delta == null) {
				project.accept(worker);
				wholeProject = true;
			} else {
				delta.accept(worker);
				if (worker.getRebuild()) {
					project.accept(worker);
					wholeProject = true;
				}
			}
		}

		List<IStatus> failures = worker.runAll(monitor);

		// The running version's builders have been run over the whole project, whether
		// or not every artifact could be generated.
		if (wholeProject)
			UpgradeRegeneration.stampRunningVersion(project);
		if (!failures.isEmpty())
			throw new CoreException(summarise(failures));
		return null;
	}

	/**
	 * Regenerates every profile artifact in the project, building the outputs of
	 * the builders enabled on each profile and cleaning the others, exactly as a
	 * full build does for profiles. The schema and instance validation are not
	 * rebuilt (issue #310).
	 *
	 * <p>
	 * An artifact that cannot be generated does not stop the others. Each one is
	 * named in the status returned.
	 * </p>
	 *
	 * @param project the project
	 * @param monitor for progress reporting
	 * @return an OK status when every artifact was generated, otherwise a status
	 *         naming each artifact that could not be
	 * @throws CoreException if the project could not be read
	 */
	public static IStatus regenerateProfileArtifacts(IProject project, IProgressMonitor monitor) throws CoreException {
		List<Buildlet> profileBuildlets = new ArrayList<>();
		for (Buildlet buildlet : allBuildlets())
			if (buildlet instanceof ProfileBuildlet)
				profileBuildlets.add(buildlet);
		Worker worker = new Worker(profileBuildlets.toArray(new Buildlet[0]), false);
		project.accept(worker);
		List<IStatus> failures = worker.runAll(monitor);
		return failures.isEmpty() ? Status.OK_STATUS : summarise(failures);
	}

	@Override
	protected void clean(IProgressMonitor monitor) throws CoreException {
		Worker worker = new Worker(createBuildlets(), true);
		getProject().accept(worker);
		worker.run(monitor);
	}
}
