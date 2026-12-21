/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.properties;

import java.util.List;

import au.com.langdale.profiles.SchemaMerger;

/**
 * Decides how the base CIM schema checkbox on a schema file's Properties page
 * behaves: whether it is ticked, whether the user may change it, the hint shown
 * under it, and what Apply does.
 * <p>
 * Every count and candidate comes from {@link SchemaMerger#selectBase}, which
 * alone applies the rules for choosing the base. The page is this class's only
 * user. A schema mapping file has no schema Properties page, so it is never the
 * file the page is for.
 */
final class BaseSchemaState {

	/** The checkbox's states, in the order in which they are tested. */
	enum Row {
		/** The project has two or more Enterprise Architect project files. */
		TWO_EA_FILES,
		/** This file is flagged, but the Enterprise Architect project file is the base. */
		STRAY_FLAG_BESIDE_EA_FILE,
		/** This file is one of several flagged files, so there is no base. */
		STRAY_FLAG_AMONG_SEVERAL,
		/** This file is the base and the project's only schema file. */
		ONLY_FILE,
		/** This file is the base. */
		BASE,
		/** The project's Enterprise Architect project file is the base. */
		BESIDE_EA_FILE,
		/** Another file is the base. */
		ANOTHER_BASE,
		/** The project has no base. */
		NO_BASE
	}

	/** What Apply does with the base CIM schema flags. */
	enum Action {
		/** This file becomes the base: its flag is set and every other flag removed. */
		MAKE_BASE,
		/** This file's flag is removed, and no other. */
		CLEAR_FLAG,
		/** The flags are left as the user found them. */
		KEEP
	}

	private final Row row;
	private final String fileName;
	private final SchemaMerger.SchemaFile base;

	private BaseSchemaState(Row row, String fileName, SchemaMerger.SchemaFile base) {
		this.row = row;
		this.fileName = fileName;
		this.base = base;
	}

	/**
	 * Decides the checkbox for a schema file.
	 *
	 * @param files                     the project's schema files, with their
	 *                                  namespaces and flags; their models are not
	 *                                  needed and may be null
	 * @param fileName                  the name of the file the page is for
	 * @param schemaNamespacePreference the Schema Namespace preference
	 */
	static BaseSchemaState decide(List<SchemaMerger.SchemaFile> files, String fileName,
			String schemaNamespacePreference) {
		SchemaMerger.Selection selection = SchemaMerger.selectBase(files, schemaNamespacePreference);
		SchemaMerger.SchemaFile base = selection.getBase();
		boolean isBase = base != null && base.getName().equals(fileName);
		boolean flagged = false;
		for (SchemaMerger.SchemaFile file : selection.getFlaggedFiles())
			if (file.getName().equals(fileName))
				flagged = true;
		int eaFiles = selection.getEAProjectFiles().size();

		Row row;
		if (eaFiles > 1)
			row = Row.TWO_EA_FILES;
		else if (flagged && !isBase && eaFiles == 1)
			row = Row.STRAY_FLAG_BESIDE_EA_FILE;
		else if (flagged && !isBase)
			row = Row.STRAY_FLAG_AMONG_SEVERAL;
		else if (isBase && selection.getCandidates().size() == 1)
			row = Row.ONLY_FILE;
		else if (isBase)
			row = Row.BASE;
		else if (eaFiles == 1)
			row = Row.BESIDE_EA_FILE;
		else if (base != null)
			row = Row.ANOTHER_BASE;
		else
			row = Row.NO_BASE;
		return new BaseSchemaState(row, fileName, base);
	}

	Row getRow() {
		return row;
	}

	/** The checkbox's state when the page opens. */
	boolean isChecked() {
		switch (row) {
		case STRAY_FLAG_BESIDE_EA_FILE:
		case STRAY_FLAG_AMONG_SEVERAL:
		case ONLY_FILE:
		case BASE:
			return true;
		default:
			return false;
		}
	}

	/** Whether the user may change the checkbox. */
	boolean isEnabled() {
		switch (row) {
		case STRAY_FLAG_BESIDE_EA_FILE:
		case STRAY_FLAG_AMONG_SEVERAL:
		case ANOTHER_BASE:
		case NO_BASE:
			return true;
		default:
			return false;
		}
	}

	/** The one-line hint shown under the checkbox. */
	String getHint() {
		switch (row) {
		case TWO_EA_FILES:
			return "Remove all but one Enterprise Architect project file from the project.";
		case STRAY_FLAG_BESIDE_EA_FILE:
			return "This file is marked as the base CIM schema, but another file is the base; clear this.";
		case STRAY_FLAG_AMONG_SEVERAL:
			return "Several files are marked as the base CIM schema; clear all but one.";
		case ONLY_FILE:
			return "The only schema file of a project is its base CIM schema.";
		case BASE:
			return "This file is the project's base CIM schema. To change it, use another schema file's Properties.";
		case BESIDE_EA_FILE:
			return "The project's Enterprise Architect project file is always its base CIM schema.";
		case ANOTHER_BASE:
			return "The project already has a base CIM schema; ticking this replaces it.";
		default:
			return "The project has no base CIM schema yet.";
		}
	}

	/** The project's base CIM schema when the page opened, or null if it had none. */
	SchemaMerger.SchemaFile getBase() {
		return base;
	}

	/**
	 * What Apply does with the flags, given the checkbox's state. Whatever it
	 * does, the page then writes the base's own flag if the base has none
	 * ({@code Info.writeBaseSchemaFlag}).
	 */
	Action getAction(boolean ticked) {
		if (!isEnabled() || ticked == isChecked())
			return Action.KEEP;
		return ticked ? Action.MAKE_BASE : Action.CLEAR_FLAG;
	}

	/**
	 * Whether Apply replaces an existing base with this file, which the user is
	 * asked to confirm first.
	 */
	boolean needsConfirmation(boolean ticked) {
		return row == Row.ANOTHER_BASE && ticked;
	}

	/** The confirmation's text, naming this file and the base it replaces. */
	String getConfirmation() {
		return "Make " + fileName + " the project's base CIM schema in place of " + base.getName() + "? " + fileName
				+ "'s ontology becomes the project's ontology and imports the other schemas, and all profiles are rebuilt.";
	}
}
