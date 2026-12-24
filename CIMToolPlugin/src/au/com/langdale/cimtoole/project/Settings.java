package au.com.langdale.cimtoole.project;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IResourceChangeListener;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.IResourceDeltaVisitor;
import org.eclipse.core.resources.IResourceVisitor;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.QualifiedName;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.graph.Triple;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.Property;
import au.com.langdale.kena.ResourceFactory;
import au.com.langdale.util.Jobs;

public class Settings extends Task {
	private static final Logger log = LoggerFactory.getLogger(Settings.class);

	public Settings() {
		ResourcesPlugin.getWorkspace().addResourceChangeListener(new ResourceListener(),
				IResourceChangeEvent.POST_CHANGE);
	}

	/**
	 * The session property used to cache models.
	 */
	public static final QualifiedName SETTINGS = new QualifiedName(CIMToolPlugin.PLUGIN_ID, "settings");

	public static final QualifiedName[] MIGRATED_SYMBOLS = new QualifiedName[] { //
			PROFILE_PATH, //
			BASE_MODEL_PATH, //
			PROFILE_ENVELOPE, //
			SCHEMA_NAMESPACE, //
			MERGE_SHADOW_EXTENSIONS, //
			SELF_HEAL_ON_IMPORT, //
			PROFILE_NAMESPACE, //
			INSTANCE_NAMESPACE, //
			MERGED_SCHEMA_PATH //
	};

	private OntModel migrateSettings(IProject project) throws CoreException {
		Migrator visitor = new Migrator();
		project.accept(visitor);
		OntModel store = visitor.getStore();
		project.setSessionProperty(SETTINGS, store);

		log.info("Saving migrated settings for {}", project.getName());
		Jobs.runJob(saveSettings(project, store), project, "Migrating CIMTool settings");
		return store;
	}

	private class Migrator implements IResourceVisitor {
		private OntModel store = ModelFactory.createMem();

		public OntModel getStore() {
			return store;
		}

		public boolean visit(IResource resource) throws CoreException {
			Map props = resource.getPersistentProperties();
			if (!props.isEmpty()) {
				OntResource subject = createSubject(resource.getProjectRelativePath(), store);
				for (int ix = 0; ix < MIGRATED_SYMBOLS.length; ix++) {
					Property prop = createSettingsProperty(MIGRATED_SYMBOLS[ix]);
					String value = (String) props.get(MIGRATED_SYMBOLS[ix]);
					if (value != null)
						subject.addProperty(prop, value);
				}
			}
			return true;
		}
	}

	public String getSetting(IResource resource, QualifiedName symbol) {
		try {
			return correctNamespace(symbol,
					createSubject(resource.getProjectRelativePath(), getSettingsStore(resource.getProject()))
							.getString(createSettingsProperty(symbol)));
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}
	}

	protected Property createSettingsProperty(QualifiedName symbol) {
		String qualifier = symbol.getQualifier();
		if (qualifier == null || CIMToolPlugin.PLUGIN_ID.equals(qualifier))
			qualifier = CIMToolPlugin.SETTING_NS;
		else
			qualifier += "#";

		return ResourceFactory.createProperty(qualifier + symbol.getLocalName());
	}

	private OntResource createSubject(IPath path, OntModel store) {
		try {
			return store.createResource(
					CIMToolPlugin.PROJECT_NS + new URI(null, path.toPortableString(), null).toASCIIString());
		} catch (URISyntaxException e) {
			throw new RuntimeException(e);
		}
	}

	private OntModel getSettingsStore(IProject project) throws CoreException {
		OntModel store = (OntModel) project.getSessionProperty(SETTINGS);
		if (store == null) {
			IFile settings = getSettings(project);
			if (settings.exists()) {
				log.info("Loading settings for {}", project.getName());
				store = Task.parse(settings);
				project.setSessionProperty(SETTINGS, store);
			} else
				store = migrateSettings(project);
			migrateBaseSchemaFlag(project);
			// The migration may have replaced the store
			store = (OntModel) project.getSessionProperty(SETTINGS);
		}
		return store;
	}

	/**
	 * Writes the base CIM schema flag of a project whose settings have none:
	 * when no schema file is flagged and the base is still identified, as
	 * the Enterprise Architect project file or the only schema file, that file's
	 * flag is written ({@link Info#writeBaseSchemaFlag(IProject)}). A project with
	 * several schema files and no flag has no base, so nothing is written and it
	 * keeps its marker until the user chooses the base. Runs when the project's
	 * settings are loaded, after they are cached, so the reads it makes use them.
	 * Once a file is flagged there is nothing left to do. A failure is logged and
	 * never stops the settings from loading.
	 *
	 * @param project the project whose settings were loaded
	 */
	private void migrateBaseSchemaFlag(IProject project) {
		try {
			if (!Info.selectBaseSchema(project).getFlaggedFiles().isEmpty())
				return;
			IFile flagged = Info.writeBaseSchemaFlag(project);
			if (flagged != null)
				log.info("Recorded {} as the base CIM schema of {}", flagged.getName(), project.getName());
		} catch (CoreException | RuntimeException e) {
			log.warn("Could not record the base CIM schema of " + project.getName(), e);
		}
	}

	private void replaceSettingsStore(IProject project, OntModel store) throws CoreException {
		IFile settings = getSettings(project);
		project.setSessionProperty(SETTINGS, store);
		Cache cache = CIMToolPlugin.getCache();
		if (cache != null)
			cache.settingsChanged(project);

		log.info("Saving modified settings for {}", project.getName());
		Jobs.runJob(saveSettings(project, store), settings, "Saving CIMTool settings");
	}

	public void putSetting(IResource resource, QualifiedName symbol, String value) {

		try {
			IProject project = resource.getProject();
			OntModel store = getSettingsStore(project);
			Property prop = createSettingsProperty(symbol);
			IPath path = resource.getProjectRelativePath();
			String extant = createSubject(path, store).getString(prop);

			if (extant == null || !extant.equals(value)) {
				OntModel revised = Composition.copy(store);
				createSubject(path, revised).setProperty(prop, value, null);
				replaceSettingsStore(project, revised);
			}
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}

	}

	/**
	 * Removes a resource's setting from the project's {@code .cimtool-settings}
	 * file. Does nothing, and saves nothing, if the resource has no such setting.
	 * 
	 * @param resource the resource the setting applies to
	 * @param symbol   the setting
	 */
	public void removeSetting(IResource resource, QualifiedName symbol) {
		try {
			IProject project = resource.getProject();
			OntModel store = getSettingsStore(project);
			Property prop = createSettingsProperty(symbol);
			IPath path = resource.getProjectRelativePath();

			if (createSubject(path, store).getString(prop) == null)
				return;

			OntModel revised = Composition.copy(store);
			createSubject(path, revised).removeAll(prop);
			replaceSettingsStore(project, revised);
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Sets one setting on several resources of a project in a single change to
	 * the project's settings, which is saved once. A null value removes the
	 * resource's setting. Used to move the base CIM schema flag from one schema
	 * file to another, so that the project never has two bases or none.
	 *
	 * @param project the project whose resources are changed
	 * @param symbol  the setting
	 * @param values  each resource and its new value, or null to remove it
	 */
	public void putSettings(IProject project, QualifiedName symbol, Map<IResource, String> values) {
		try {
			OntModel store = getSettingsStore(project);
			Property prop = createSettingsProperty(symbol);
			OntModel revised = null;
			for (Map.Entry<IResource, String> entry : values.entrySet()) {
				IPath path = entry.getKey().getProjectRelativePath();
				String value = entry.getValue();
				String extant = createSubject(path, store).getString(prop);
				if (value == null ? extant == null : value.equals(extant))
					continue;
				if (revised == null)
					revised = Composition.copy(store);
				OntResource subject = createSubject(path, revised);
				if (value == null)
					subject.removeAll(prop);
				else
					subject.setProperty(prop, value, null);
			}
			if (revised != null)
				replaceSettingsStore(project, revised);
		} catch (CoreException e) {
			throw new RuntimeException(e);
		}
	}

	private class ResourceListener implements IResourceChangeListener {

		public void resourceChanged(IResourceChangeEvent event) {
			if (event.getType() != IResourceChangeEvent.POST_CHANGE)
				return;

			DeltaVisitor visitor = new DeltaVisitor();
			try {
				event.getDelta().accept(visitor);
			} catch (CoreException e) {
				throw new RuntimeException(e);
			}

			Iterator it = visitor.getRevised().entrySet().iterator();
			while (it.hasNext()) {
				Entry entry = (Entry) it.next();
				try {
					replaceSettingsStore((IProject) entry.getKey(), (OntModel) entry.getValue());
				} catch (CoreException e) {
					throw new RuntimeException(e);
				}
			}
		}
	}

	private class DeltaVisitor implements IResourceDeltaVisitor {
		private Map revised = new HashMap();

		public Map getRevised() {
			return revised;
		}

		public boolean visit(IResourceDelta delta) throws CoreException {
			if (delta.getResource().getType() == IResource.PROJECT
					&& (delta.getKind() == IResourceDelta.ADDED || delta.getKind() == IResourceDelta.REMOVED))
				return false;

			if ((delta.getFlags() & IResourceDelta.MOVED_TO) != 0)
				copySettings(delta.getResource().getFullPath(), delta.getMovedToPath());
			if ((delta.getFlags() & IResourceDelta.MOVED_FROM) != 0)
				copySettings(delta.getMovedFromPath(), delta.getResource().getFullPath());
			if (delta.getKind() == IResourceDelta.REMOVED)
				removeSettings(delta.getResource().getFullPath());

			return true;
		}

		private OntModel getRevised(IProject project) throws CoreException {
			OntModel result = (OntModel) revised.get(project);
			if (result == null) {
				result = Composition.copy(getSettingsStore(project));
				revised.put(project, result);
			}
			return result;
		}

		private void removeSettings(IPath fullPath) throws CoreException {
			IProject project = ResourcesPlugin.getWorkspace().getRoot().getProject(fullPath.segment(0));
			OntModel store = getSettingsStore(project);
			OntResource subject = createSubject(fullPath.removeFirstSegments(1), store);

			if (store.contains(subject)) {
				OntModel target = getRevised(project);
				target.removeSubject(subject);
			}
		}

		private void copySettings(IPath patha, IPath pathb) throws CoreException {
			IWorkspaceRoot root = ResourcesPlugin.getWorkspace().getRoot();
			IProject project = root.getProject(patha.segment(0));
			OntModel store = getSettingsStore(project);
			OntResource subject = createSubject(patha.removeFirstSegments(1), store);

			Iterator it = store.getGraph().find(subject.asNode(), Node.ANY, Node.ANY);
			if (it.hasNext()) {
				IProject target_project = root.getProject(pathb.segment(0));
				OntModel target_store = getRevised(target_project);
				OntResource target_subject = createSubject(pathb.removeFirstSegments(1), target_store);
				do {
					Triple t = (Triple) it.next();
					Property prop = ResourceFactory.createProperty(t.getPredicate());
					target_subject.addProperty(prop, t.getObject());
				} while (it.hasNext());
			}
		}
	}
}
