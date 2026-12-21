/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.project;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.swt.graphics.Image;
import org.eclipse.ui.IMarkerResolution;
import org.eclipse.ui.IMarkerResolution2;
import org.eclipse.ui.IMarkerResolutionGenerator2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.profiles.SchemaFiles;
import au.com.langdale.profiles.SchemaMerger.ProblemType;

/**
 * Offers Quick Fixes for the base CIM schema problems that {@link
 * SchemaMergeMarkers} shows on schema files (issue #391). A fix runs the same
 * operation as the schema file's Properties page: {@link Task#setBaseSchema(IFile)}
 * to make a file the base, or {@link Settings#removeSetting} to clear a flag
 * that does not decide the base. Registered in plugin.xml for the marker type
 * {@link SchemaMergeMarkers#MARKER_TYPE}.
 */
public class BaseSchemaMarkerResolutions implements IMarkerResolutionGenerator2 {

	private static final Logger log = LoggerFactory.getLogger(BaseSchemaMarkerResolutions.class);

	private static final IMarkerResolution[] NONE = new IMarkerResolution[0];

	@Override
	public boolean hasResolutions(IMarker marker) {
		return getResolutions(marker).length > 0;
	}

	/**
	 * The fixes for a marker: making its file the base when the project has no
	 * single base, or clearing a flag that is ignored. A schema mapping file is
	 * never made the base, nor is a file without a namespace of its own, which
	 * would give the project no namespace; the Properties page sets both at once.
	 */
	@Override
	public IMarkerResolution[] getResolutions(IMarker marker) {
		if (!(marker.getResource() instanceof IFile))
			return NONE;
		IFile file = (IFile) marker.getResource();
		ProblemType type = problemType(marker);
		if (type == null)
			return NONE;
		boolean mapping = SchemaFiles.isMappingFile(file.getName());
		List<IMarkerResolution> fixes = new ArrayList<IMarkerResolution>();
		switch (type) {
		case NO_BASE_SCHEMA:
			if (!mapping && hasNamespace(file))
				fixes.add(new MakeBase(file, "Make " + file.getName() + " the base CIM schema"));
			break;
		case MULTIPLE_BASE_SCHEMAS:
			if (!mapping && hasNamespace(file))
				fixes.add(new MakeBase(file, "Make " + file.getName() + " the only base CIM schema"));
			break;
		case IGNORED_BASE_FLAG:
		case IGNORED_MAPPING_BASE_FLAG:
			fixes.add(new ClearFlag(file));
			break;
		default:
			break;
		}
		return fixes.toArray(NONE);
	}

	private static ProblemType problemType(IMarker marker) {
		String name = marker.getAttribute(SchemaMergeMarkers.PROBLEM_TYPE, null);
		if (name == null)
			return null;
		try {
			return ProblemType.valueOf(name);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static boolean hasNamespace(IFile file) {
		String namespace = CIMToolPlugin.getSettings().getSetting(file, Info.SCHEMA_NAMESPACE);
		return namespace != null && namespace.length() > 0;
	}

	/** Makes the marked file the project's base CIM schema. */
	private static final class MakeBase implements IMarkerResolution2 {
		private final IFile file;
		private final String label;

		MakeBase(IFile file, String label) {
			this.file = file;
			this.label = label;
		}

		@Override
		public String getLabel() {
			return label;
		}

		@Override
		public String getDescription() {
			return "Marks " + file.getName() + " as the project's base CIM schema and removes the flag from every other "
					+ "schema file. " + Task.BASE_SCHEMA_CHANGE_EFFECT;
		}

		@Override
		public Image getImage() {
			return null;
		}

		@Override
		public void run(IMarker marker) {
			try {
				Task.setBaseSchema(file).run(new NullProgressMonitor());
			} catch (CoreException e) {
				log.error("Could not make " + file.getName() + " the base CIM schema", e);
			}
		}
	}

	/** Removes the base CIM schema flag from the marked file. */
	private static final class ClearFlag implements IMarkerResolution2 {
		private final IFile file;

		ClearFlag(IFile file) {
			this.file = file;
		}

		@Override
		public String getLabel() {
			return "Clear the base CIM schema flag on " + file.getName();
		}

		@Override
		public String getDescription() {
			return "Removes the base CIM schema flag from " + file.getName()
					+ ", which does not decide the project's base CIM schema.";
		}

		@Override
		public Image getImage() {
			return null;
		}

		@Override
		public void run(IMarker marker) {
			CIMToolPlugin.getSettings().removeSetting(file, Info.CANONICAL_SCHEMA);
		}
	}
}
