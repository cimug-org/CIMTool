/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.hp.hpl.jena.graph.Graph;
import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.graph.Triple;
import com.hp.hpl.jena.util.iterator.ExtendedIterator;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.UML;

/**
 * Compares a profile, after each step of a sequence, with the stored result of
 * that sequence (issue #494).
 *
 * <p>
 * A stored result is a text file. For each step it has what the editor showed,
 * the statements the step removed ({@code -}) and added ({@code +}), and the
 * number of statements the profile then has. It ends with the whole profile, as
 * it is after saving. Every statement of the profile is in the text once, with
 * the datatype and language of its values. A restriction, which takes three or
 * four statements, is one line, and so is a list, in its order. The values of an
 * enumeration are sorted, because the editor writes them in no fixed order.
 * </p>
 *
 * <p>
 * This class is in CIMUtilTest and, but for its package, the same in
 * CIMToolTest, because neither project can use the other's classes.
 * {@code ProfileEditorStepsTest} fails when the two differ.
 * </p>
 */
public final class ProfileStepResults {

	private static final String INDENT = "    ";
	private static final String UNATTACHED = "(not attached)";

	private final String name;
	private final List<String> stored;
	private final List<String> actual = new ArrayList<>();
	private List<String> last = Collections.emptyList();
	private int steps;

	/**
	 * @param name   the name of the sequence, which is the first line of the text
	 * @param stored the stored result, or null to make a new one
	 */
	public ProfileStepResults(String name, String stored) {
		this.name = name;
		this.stored = stored == null ? null : Arrays.asList(stored.replace("\r", "").split("\n"));
		check(Collections.singletonList(name));
	}

	/** Takes the profile that a sequence starts from. */
	public void start(OntModel profile) {
		last = lines(profile);
		check(Arrays.asList("", "start", INDENT + "statements " + profile.getGraph().size()));
	}

	/**
	 * Compares the profile after a step.
	 *
	 * @param step  the step, in words
	 * @param shown what the editor shows, one line each
	 */
	public void step(String step, OntModel profile, List<String> shown) {
		List<String> now = lines(profile);
		if (now.equals(last))
			throw new AssertionError(name + ": the profile is the same after this step: " + step);
		List<String> block = new ArrayList<>(Arrays.asList("", ++steps + ". " + step));
		for (String line : shown)
			block.add(INDENT + line);
		for (String line : without(last, now))
			block.add(INDENT + "- " + line);
		for (String line : without(now, last))
			block.add(INDENT + "+ " + line);
		block.add(INDENT + "statements " + profile.getGraph().size());
		last = now;
		check(block);
	}

	/** Compares what the editor shows after something that leaves the profile as it is, such as saving. */
	public void unchanged(String step, OntModel profile, List<String> shown) {
		if (!lines(profile).equals(last))
			throw new AssertionError(name + ": the profile is not the same after: " + step + "\ngone: "
					+ without(last, lines(profile)) + "\nnew: " + without(lines(profile), last));
		List<String> block = new ArrayList<>(Arrays.asList("", step));
		for (String line : shown)
			block.add(INDENT + line);
		check(block);
	}

	/** Compares the whole profile at the end, and fails if the stored result has steps that were not done. */
	public void end(OntModel profile) {
		List<String> block = new ArrayList<>(Arrays.asList("", "the whole profile"));
		for (String line : lines(profile))
			block.add(INDENT + line);
		block.add(INDENT + "statements " + profile.getGraph().size());
		check(block);
		if (stored != null && stored.size() > actual.size())
			throw new AssertionError(
					name + ": not done, but in the stored result: " + stored.subList(actual.size(), stored.size()));
	}

	/** The text so far, to be stored when the editor is meant to give another result. */
	public String text() {
		return String.join("\n", actual) + "\n";
	}

	private void check(List<String> block) {
		int from = actual.size();
		actual.addAll(block);
		if (stored == null)
			return;
		List<String> expected = stored.subList(Math.min(from, stored.size()), Math.min(actual.size(), stored.size()));
		if (!block.equals(expected))
			throw new AssertionError(name + ": not as stored, from line " + (from + 1) + "\nstored:\n"
					+ String.join("\n", expected) + "\nnow:\n" + String.join("\n", block));
	}

	private static List<String> without(List<String> lines, List<String> others) {
		List<String> result = new ArrayList<>(lines);
		for (String other : others)
			result.remove(other);
		return result;
	}

	/** The profile as text, one or more statements a line, sorted. */
	public static List<String> lines(OntModel profile) {
		return new Text(profile).lines();
	}

	/** Writes one profile as text. */
	private static final class Text {
		private final Graph graph;
		private final String namespace;
		private final List<String> lines = new ArrayList<>();
		private final Map<Node, String> paths = new HashMap<>();
		private int written;

		Text(OntModel profile) {
			if (profile.getValidOntology() == null)
				throw new AssertionError("the profile has no valid header");
			graph = profile.getGraph();
			namespace = profile.getValidOntology().getURI() + "#";
		}

		List<String> lines() {
			Set<Node> named = new HashSet<>();
			Set<Node> anonymous = new HashSet<>();
			for (Triple statement : find(Node.ANY, Node.ANY))
				(statement.getSubject().isBlank() ? anonymous : named).add(statement.getSubject());
			for (Node subject : named)
				describe(subject, name(subject));
			// What is left is attached to nothing. The outermost elements come first.
			anonymous.removeAll(paths.keySet());
			Set<Node> inner = new HashSet<>();
			for (Node subject : anonymous)
				for (Triple statement : find(subject, Node.ANY))
					inner.add(statement.getObject());
			for (Node subject : anonymous)
				if (!inner.contains(subject))
					describe(subject, UNATTACHED);
			if (written != graph.size())
				throw new AssertionError("text for " + written + " of " + graph.size() + " statements");
			Collections.sort(lines);
			return lines;
		}

		private void describe(Node subject, String path) {
			if (subject.isBlank())
				paths.put(subject, path);
			for (Triple statement : find(subject, Node.ANY)) {
				written++;
				Node predicate = statement.getPredicate();
				Node object = statement.getObject();
				if (!object.isBlank())
					line(path, relation(predicate, object));
				else if (paths.containsKey(object))
					line(path, name(predicate) + " the same as " + paths.get(object));
				else if (isList(object))
					describeList(predicate, object, path);
				else if (isRestriction(object))
					describeRestriction(predicate, object, path);
				else {
					line(path, name(predicate) + " (anonymous)");
					describe(object, path + " / " + name(predicate));
				}
			}
		}

		private String relation(Node predicate, Node object) {
			if (predicate.equals(RDFS.subClassOf.asNode()) && object.isURI())
				return (object.getURI().startsWith(namespace) ? "superclass " : "schema class ") + name(object);
			if (predicate.equals(UML.hasStereotype.asNode()))
				return "stereotype " + name(object);
			return name(predicate) + " " + name(object);
		}

		/** A restriction: its type, its property and one limit or type of the values. */
		private boolean isRestriction(Node node) {
			return find(node, Node.ANY).size() == 3 && find(node, RDF.type.asNode()).size() == 1
					&& OWL.Restriction.asNode().equals(value(node, RDF.type.asNode()))
					&& find(node, OWL.onProperty.asNode()).size() == 1;
		}

		private void describeRestriction(Node predicate, Node restriction, String path) {
			String property = name(value(restriction, OWL.onProperty.asNode()));
			String inner = path + " / " + property;
			paths.put(restriction, inner);
			String relation = predicate.equals(RDFS.subClassOf.asNode()) ? "" : name(predicate) + " ";
			for (Triple statement : find(restriction, Node.ANY)) {
				written++;
				Node limit = statement.getPredicate();
				if (limit.equals(RDF.type.asNode()) || limit.equals(OWL.onProperty.asNode()))
					continue;
				Node object = statement.getObject();
				if (!object.isBlank())
					line(inner, relation + name(limit) + " " + name(object));
				else if (paths.containsKey(object))
					line(inner, relation + name(limit) + " the same as " + paths.get(object));
				else {
					line(inner, relation + name(limit) + " (anonymous)");
					describe(object, inner);
				}
			}
		}

		/** A list in which every cell has one value and one next cell, and nothing else. */
		private boolean isList(Node cell) {
			Set<Node> cells = new HashSet<>();
			while (!cell.equals(RDF.nil.asNode())) {
				int size = find(cell, Node.ANY).size() - find(cell, RDF.type.asNode()).size();
				if (!cells.add(cell) || size != 2 || find(cell, RDF.first.asNode()).size() != 1
						|| find(cell, RDF.rest.asNode()).size() != 1)
					return false;
				for (Triple type : find(cell, RDF.type.asNode()))
					if (!type.getObject().equals(RDF.List.asNode()))
						return false;
				cell = value(cell, RDF.rest.asNode());
			}
			return true;
		}

		private void describeList(Node predicate, Node cell, String path) {
			List<Node> values = new ArrayList<>();
			for (; !cell.equals(RDF.nil.asNode()); cell = value(cell, RDF.rest.asNode())) {
				paths.put(cell, path + " / " + name(predicate));
				written += find(cell, Node.ANY).size();
				values.add(value(cell, RDF.first.asNode()));
			}
			List<String> names = new ArrayList<>();
			for (Node value : values)
				names.add(value.isBlank() ? local(value) : name(value));
			if (predicate.equals(OWL.oneOf.asNode()))
				Collections.sort(names);
			line(path, name(predicate) + " " + names);
			for (Node value : values)
				if (value.isBlank() && !paths.containsKey(value))
					describe(value, path + " / " + local(value));
		}

		private String local(Node clss) {
			for (Triple statement : find(clss, RDFS.subClassOf.asNode()))
				if (statement.getObject().isURI() && !statement.getObject().getURI().startsWith(namespace))
					return "local " + name(statement.getObject());
			return "local";
		}

		private void line(String path, String text) {
			lines.add(path + "  " + text);
		}

		private Node value(Node subject, Node predicate) {
			return find(subject, predicate).get(0).getObject();
		}

		private List<Triple> find(Node subject, Node predicate) {
			List<Triple> result = new ArrayList<>();
			for (ExtendedIterator<?> it = graph.find(subject, predicate, Node.ANY); it.hasNext();)
				result.add((Triple) it.next());
			return result;
		}

		private String name(Node node) {
			if (node.isLiteral())
				return '"' + node.getLiteralLexicalForm() + '"'
						+ (node.getLiteralLanguage().isEmpty() ? "" : "@" + node.getLiteralLanguage())
						+ (node.getLiteralDatatypeURI() == null ? "" : "^^" + shorter(node.getLiteralDatatypeURI()));
			return shorter(node.getURI());
		}

		private String shorter(String uri) {
			if (uri.startsWith(namespace))
				return uri.substring(namespace.length());
			String[][] known = { { "cim:", "http://iec.ch/TC57/CIM100#" }, { "uml:", UML.NS }, { "owl:", OWL.NS },
					{ "rdf:", RDF.getURI() }, { "rdfs:", RDFS.getURI() },
					{ "xsd:", "http://www.w3.org/2001/XMLSchema#" } };
			for (String[] prefix : known)
				if (uri.startsWith(prefix[1]))
					return prefix[0] + uri.substring(prefix[1].length());
			return "<" + uri + ">";
		}
	}
}
