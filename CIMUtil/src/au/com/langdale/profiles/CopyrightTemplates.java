/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import java.time.Year;

/**
 * The rule for filling in a project's copyright templates, shared by CIMTool
 * and {@code cimtool-cli}. A template may contain the variable
 * {@code ${year}}, or {@code ${YEAR}}, which is replaced with the current year
 * wherever the copyright is written into generated output.
 */
public final class CopyrightTemplates {

	private CopyrightTemplates() {
	}

	/**
	 * Fill in a copyright template.
	 *
	 * <p>
	 * Every occurrence of {@code ${year}} and {@code ${YEAR}} is replaced with
	 * the current year. Filling in is idempotent: text that has already been
	 * filled in contains no variable left to replace.
	 * </p>
	 *
	 * @param template the copyright template, may be null
	 * @return the filled-in text, or null if the template was null
	 */
	public static String fillYear(String template) {
		if (template == null)
			return null;
		String currentYear = String.valueOf(Year.now().getValue());
		return template.replace("${year}", currentYear).replace("${YEAR}", currentYear);
	}
}
