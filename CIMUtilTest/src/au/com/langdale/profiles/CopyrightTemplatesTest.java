/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Year;

import org.junit.jupiter.api.Test;

/**
 * {@link CopyrightTemplates#fillYear(String)} fills in the year variables of a
 * copyright template, the rule CIMTool and {@code cimtool-cli} share
 * (issue #423).
 */
class CopyrightTemplatesTest {

	private static final String YEAR = String.valueOf(Year.now().getValue());

	@Test
	void lowerCaseYearIsFilledIn() {
		assertEquals("Copyright " + YEAR + " Example", CopyrightTemplates.fillYear("Copyright ${year} Example"));
	}

	@Test
	void upperCaseYearIsFilledIn() {
		assertEquals("Copyright " + YEAR + " Example", CopyrightTemplates.fillYear("Copyright ${YEAR} Example"));
	}

	@Test
	void everyOccurrenceIsFilledIn() {
		assertEquals(YEAR + "\n" + YEAR + "-" + YEAR,
				CopyrightTemplates.fillYear("${year}\n${YEAR}-${year}"));
	}

	@Test
	void textWithoutAVariableIsUnchanged() {
		assertEquals("Copyright 2019 Example", CopyrightTemplates.fillYear("Copyright 2019 Example"));
	}

	@Test
	void fillingInTwiceGivesTheSameText() {
		String once = CopyrightTemplates.fillYear("Copyright ${year} Example");
		assertEquals(once, CopyrightTemplates.fillYear(once));
	}

	@Test
	void nullGivesNull() {
		assertNull(CopyrightTemplates.fillYear(null));
	}
}
