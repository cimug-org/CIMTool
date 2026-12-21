/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.wizards;

import au.com.langdale.ui.binding.Validators;

/**
 * Decides the Namespace URI field of the schema import wizard (issue #391). The
 * field starts at a namespace only when the project already holds one for the
 * file: on a re-import, the file's own namespace. Otherwise it starts empty and
 * the user chooses, so the workspace Schema Namespace preference is applied only
 * when the user picks its button (D-42).
 */
final class ImportNamespace {

	/** The page's message while a file is chosen and the field is empty. */
	static final String PROMPT = "Choose or enter the namespace URI for this schema.";

	private ImportNamespace() {
	}

	/**
	 * The value to fill in when the target file changes, or null to keep the
	 * field as it is because the user typed or chose its value.
	 *
	 * @param ownNamespace the target's own namespace from the project's settings,
	 *                     or null if the target is a new file or has none
	 * @param current      the field's value
	 * @param lastFilled   the value the page last filled in, or empty
	 */
	static String afterTargetChange(String ownNamespace, String current, String lastFilled) {
		if (current.length() > 0 && !current.equals(lastFilled))
			return null;
		return ownNamespace == null ? "" : ownNamespace;
	}

	/** The field's validation message, or null if the value is a namespace. */
	static String validate(String value) {
		if (value.length() == 0)
			return PROMPT;
		return Validators.NAMESPACE.validate(value);
	}
}
