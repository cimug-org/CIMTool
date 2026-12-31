/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.kena.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;

import com.hp.hpl.jena.vocabulary.OWL2;
import com.hp.hpl.jena.vocabulary.RDF;

/**
 * Tests for {@link OntResource#removeFromLists()}, which takes a resource out of
 * every RDF list that holds it, and for {@link OntResource#isList()} (issue
 * #495). A profile stores the classes of an association as such a list. An entry
 * without a value is what CIMTool 2.3.1 left behind. The lists are made up, and no
 * profile is used.
 */
public class RemoveFromListsTest {

	private static final String NS = "http://example.com/lists#";
	private static final String EMPTY = "(empty)";

	private OntModel model;
	private OntResource owner;

	@BeforeEach
	public void setUp() {
		model = ModelFactory.createMem();
		owner = model.createClass(NS + "Owner");
	}

	private OntResource clss(String name) {
		return model.createResource(NS + name);
	}

	/** Gives the owner a list with an entry for each name. */
	private void store(OntResource owner, String... names) {
		OntResource list = model.createList();
		for (int ix = names.length - 1; ix >= 0; ix--)
			list = list.cons(clss(names[ix]));
		owner.addProperty(OWL2.unionOf, list);
	}

	/** Removes the value of an entry and leaves the entry, as CIMTool 2.3.1 does. */
	private void empty(OntResource owner, int position) {
		OntResource entry = owner.getResource(OWL2.unionOf);
		for (int ix = 0; ix < position; ix++)
			entry = entry.getRest();
		entry.removeAll(RDF.first);
	}

	private static List<String> stored(OntResource owner) {
		List<String> names = new ArrayList<>();
		for (OntResource entry = owner.getResource(OWL2.unionOf); !entry.isEmpty(); entry = entry.getRest())
			names.add(entry.getFirstResource() == null ? EMPTY : entry.getFirstResource().getLocalName());
		return names;
	}

	/** The list has these entries, and the model holds nothing besides the owner and the list. */
	private void assertStored(String... names) {
		assertEquals(Arrays.asList(names), stored(owner));
		int values = names.length - Collections.frequency(Arrays.asList(names), EMPTY);
		assertEquals(2 + names.length + values, model.size(), "statements: the owner and its list");
	}

	@Test
	public void theFirstEntry() {
		store(owner, "A", "B", "C");
		clss("A").removeFromLists();
		assertStored("B", "C");
	}

	@Test
	public void anEntryInTheMiddle() {
		store(owner, "A", "B", "C");
		clss("B").removeFromLists();
		assertStored("A", "C");
	}

	@Test
	public void theLastEntry() {
		store(owner, "A", "B", "C");
		clss("C").removeFromLists();
		assertStored("A", "B");
	}

	@Test
	public void theOnlyEntryLeavesAnEmptyList() {
		store(owner, "A");
		clss("A").removeFromLists();
		assertStored();
	}

	@Test
	public void everyListThatHoldsIt() {
		OntResource other = model.createClass(NS + "Other");
		store(owner, "A", "B");
		store(other, "B", "C", "A");
		clss("A").removeFromLists();
		assertEquals(Arrays.asList("B"), stored(owner));
		assertEquals(Arrays.asList("B", "C"), stored(other));
	}

	@Test
	public void anEntryAfterAnEmptyFirstOne() {
		store(owner, "A", "B", "C");
		empty(owner, 0);
		clss("B").removeFromLists();
		assertStored(EMPTY, "C");
	}

	@Test
	public void anEntryBeforeAnEmptyOne() {
		store(owner, "A", "B", "C");
		empty(owner, 1);
		clss("A").removeFromLists();
		assertStored(EMPTY, "C");
	}

	@Test
	public void aResourceInNoListChangesNothing() {
		store(owner, "A", "B");
		clss("C").removeFromLists();
		assertStored("A", "B");
	}

	@Test
	public void whatIsAList() {
		assertTrue(model.createList().isList(), "the empty list");
		store(owner, "A", "B");
		assertTrue(owner.getResource(OWL2.unionOf).isList(), "a list with entries");
		empty(owner, 0);
		assertTrue(owner.getResource(OWL2.unionOf).isList(), "a list whose first entry is empty");
		assertFalse(owner.isList(), "a class");
		assertFalse(clss("A").isList(), "a resource without statements");
	}
}
