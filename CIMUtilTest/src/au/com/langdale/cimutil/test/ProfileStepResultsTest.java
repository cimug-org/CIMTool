/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimutil.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;

/**
 * Tests that {@link ProfileStepResults} notices a difference between a profile
 * and its stored result (issue #494).
 */
class ProfileStepResultsTest {

	private static final String PROFILE = "http://example.com/Test";

	private static OntModel profile() {
		OntModel profile = ModelFactory.createMem();
		profile.createIndividual(PROFILE, profile.createResource(OWL.Ontology.getURI())).addLabel("Test", null);
		return profile;
	}

	private static OntResource addClass(OntModel profile, String name) {
		return profile.createClass(PROFILE + "#" + name);
	}

	/** One step, which adds a class, and the end. */
	private static String run(String stored, String name) {
		OntModel profile = profile();
		ProfileStepResults results = new ProfileStepResults("one step", stored);
		results.start(profile);
		addClass(profile, name);
		results.step("add a class", profile, Collections.singletonList("shown"));
		results.end(profile);
		return results.text();
	}

	private static void assertNoticed(String stored) {
		assertThrows(AssertionError.class, () -> run(stored, "A"));
	}

	@Test
	void theSameResultIsAccepted() {
		String stored = run(null, "A");
		assertEquals(stored, run(stored, "A"));
		assertEquals(stored, run(stored.replace("\n", "\r\n"), "A"), "whatever the line ends of the file");
	}

	@Test
	void aDifferenceIsNoticed() {
		String stored = run(null, "A");
		assertThrows(AssertionError.class, () -> run(stored, "B"));
		assertNoticed(stored.replace("+ A  rdf:type owl:Class\n", ""));
		assertNoticed(stored.replace("    shown\n", "    other\n"));
		assertNoticed(stored.replace("1. add a class", "1. add another class"));
		assertNoticed(stored + "\n2. a step that is not done\n");
		assertNoticed("");
	}

	@Test
	void aStepWithoutAChangeIsNoticed() {
		OntModel profile = profile();
		ProfileStepResults results = new ProfileStepResults("no change", null);
		results.start(profile);
		assertThrows(AssertionError.class, () -> results.step("nothing", profile, Collections.<String>emptyList()));
	}

	@Test
	void aChangeWhereThereShouldBeNoneIsNoticed() {
		OntModel profile = profile();
		ProfileStepResults results = new ProfileStepResults("a change", null);
		results.start(profile);
		addClass(profile, "A");
		assertThrows(AssertionError.class, () -> results.unchanged("save", profile, Collections.<String>emptyList()));
	}

	@Test
	void theLanguageAndDatatypeOfAValueAreInTheText() {
		OntModel plain = profile();
		addClass(plain, "A").addLabel("a", null);
		OntModel english = profile();
		addClass(english, "A").addLabel("a", "en");
		assertNotEquals(ProfileStepResults.lines(plain), ProfileStepResults.lines(english));
		assertTrue(ProfileStepResults.lines(english).contains("A  rdfs:label \"a\"@en"));

		OntModel text = profile();
		addClass(text, "A").addProperty(OWL.minCardinality, "1");
		OntModel number = profile();
		addClass(number, "A").addProperty(OWL.minCardinality, 1);
		assertNotEquals(ProfileStepResults.lines(text), ProfileStepResults.lines(number));
	}

	/** Equal elements are not counted as one, and an element that nothing refers to is in the text. */
	@Test
	void everyAnonymousElementIsInTheText() {
		OntModel profile = profile();
		int before = ProfileStepResults.lines(profile).size();
		for (int count = 1; count <= 2; count++) {
			profile.createClass().addLabel("local", null);
			assertEquals(before + 2 * count, ProfileStepResults.lines(profile).size());
		}
	}

	/** An element that two others refer to is described once, and named the second time. */
	@Test
	void aSharedAnonymousElementIsInTheTextOnce() {
		OntModel profile = profile();
		OntResource shared = profile.createClass();
		shared.addLabel("shared", null);
		addClass(profile, "A").addSuperClass(shared);
		addClass(profile, "B").addSuperClass(shared);
		List<String> lines = ProfileStepResults.lines(profile);
		assertEquals(1, lines.stream().filter(line -> line.endsWith("  rdfs:subClassOf (anonymous)")).count());
		assertEquals(1, lines.stream().filter(line -> line.contains("  rdfs:subClassOf the same as ")).count());
		assertEquals(1, lines.stream().filter(line -> line.endsWith("  rdfs:label \"shared\"")).count());
	}

	/** Statements that the text cannot show are reported, not left out. */
	@Test
	void anElementThatOnlyRefersToItselfIsReported() {
		OntModel profile = profile();
		OntResource element = profile.createClass();
		element.addProperty(RDFS.seeAlso, element);
		String message = assertThrows(AssertionError.class, () -> ProfileStepResults.lines(profile)).getMessage();
		assertTrue(message.contains("statements"), message);
	}

	@Test
	void aProfileWithoutAHeaderIsReported() {
		String message = assertThrows(AssertionError.class,
				() -> ProfileStepResults.lines(ModelFactory.createMem())).getMessage();
		assertTrue(message.contains("header"), message);
	}
}
