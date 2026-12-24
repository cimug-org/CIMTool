/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.hp.hpl.jena.graph.FrontsNode;
import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.graph.Triple;
import com.hp.hpl.jena.shared.PrefixMapping;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.OWL2;
import com.hp.hpl.jena.vocabulary.RDF;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.util.NamespaceUtils;

/**
 * Corrects namespaces that end in {@code /#} when a schema or a profile is read. A
 * namespace ends in {@code /} or {@code #}, never in both, so {@code http://x/y/#} is read
 * as {@code http://x/y/}. The form dates from when CIMTool accepted only
 * {@code #}. CIMTool and cimtool-cli both apply these rules, so that a project
 * is built against the same schema in either tool.
 * <p>
 * Published vocabularies also hold ordinary web links that contain {@code /#},
 * such as {@code http://dublincore.org/usage/terms/history/#title-003}. A
 * namespace is therefore corrected only when it is used for the terms of a
 * schema, and then throughout the file. In a profile, the schema decides which
 * addresses are terms.
 * <p>
 * Each method that corrects a schema model edits it in place and returns the
 * namespaces the user should be told about, for {@link #warn(String, Set)}. The
 * files themselves are never changed. {@link #correctProfile(OntModel, OntModel)}
 * returns a corrected copy instead, which is stored when the profile is next saved.
 */
public final class SlashNamespaces {

	private static final Logger log = LoggerFactory.getLogger(SlashNamespaces.class);

	/** Properties that relate two terms. */
	private static final Set<Node> TERM_TO_TERM = nodes(RDFS.subClassOf, RDFS.subPropertyOf, RDFS.domain, RDFS.range,
			OWL.inverseOf, OWL.equivalentClass, OWL.equivalentProperty, UML.hasStereotype);

	/** Properties whose object is a term, whatever their subject is. */
	private static final Set<Node> TO_TERM = nodes(RDF.type, OWL.onProperty, OWL.allValuesFrom, OWL.someValuesFrom);

	/** The types of a term. */
	private static final Set<Node> TERM_TYPES = nodes(OWL.Class, RDFS.Class, RDFS.Datatype, RDF.Property,
			OWL.ObjectProperty, OWL.DatatypeProperty, OWL.AnnotationProperty, OWL.FunctionalProperty,
			OWL.InverseFunctionalProperty, OWL.SymmetricProperty, OWL.TransitiveProperty, OWL2.NamedIndividual,
			OWL.Ontology, UML.Package);

	private SlashNamespaces() {
	}

	/**
	 * Corrects the {@code baseuri} tagged values of a parsed schema that has not
	 * been translated yet.
	 * 
	 * @param raw the parsed model
	 * @return the namespaces corrected
	 */
	public static Set<String> correctBaseURIs(OntModel raw) {
		Set<String> corrected = new TreeSet<>();
		for (Triple t : triples(raw)) {
			if (!t.getObject().isLiteral())
				continue;
			String value = t.getObject().getLiteralLexicalForm().trim();
			String namespace = NamespaceUtils.withoutStrayHash(value);
			if (!namespace.equals(value) && isBaseURITag(raw, t.getPredicate())) {
				replace(raw, t, Triple.create(t.getSubject(), t.getPredicate(), Node.createLiteral(namespace)));
				corrected.add(value);
			}
		}
		return corrected;
	}

	/**
	 * Corrects an annotation file. Its subjects are elements and namespaces of the
	 * schema, so every namespace used for a subject is corrected, as well as those
	 * that {@link #correctTerms(OntModel)} corrects and the {@code baseuri} values.
	 * <p>
	 * An annotation file may name packages relative to the schema namespace, as in
	 * {@code <#Package_Core>}. With a slash schema namespace that gives an address
	 * containing {@code /#}, which is corrected but not reported, since the file is
	 * right.
	 * 
	 * @param annotations     the annotation file's model
	 * @param schemaNamespace the namespace of the schema it annotates
	 * @return the namespaces corrected, other than the one described above
	 */
	public static Set<String> correctAnnotations(OntModel annotations, String schemaNamespace) {
		Set<String> namespaces = findTermNamespaces(annotations);
		for (Triple t : triples(annotations))
			addNamespace(namespaces, t.getSubject());
		correct(annotations, namespaces);
		namespaces.remove(schemaNamespace + "#");
		namespaces.addAll(correctBaseURIs(annotations));
		return namespaces;
	}

	/**
	 * Corrects an OWL, N3 or schema mapping file.
	 * 
	 * @param model the file's model
	 * @return the namespaces corrected
	 */
	public static Set<String> correctTerms(OntModel model) {
		Set<String> namespaces = findTermNamespaces(model);
		correct(model, namespaces);
		return namespaces;
	}

	/**
	 * Corrects a profile's references to the terms of its schema, which has them in
	 * the slash namespace. An address is corrected only when the schema has the
	 * corrected one, so ordinary web links are kept.
	 * <p>
	 * Two namespaces are left alone: one that the schema itself uses for its
	 * subjects in the old form, and the profile's own, which is its header plus "#".
	 * <p>
	 * An import of the schema's header is corrected with the terms. A schema
	 * namespace stored as {@code http://x/y/#} used to give the header
	 * {@code http://x/y}, and now gives {@code http://x/y/}.
	 * <p>
	 * There is no warning, since the user has nothing to correct by hand.
	 * 
	 * @param profile the profile, which is not changed
	 * @param schema  the project's merged schema, or null if there is none
	 * @return the profile itself if there is nothing to correct, otherwise a
	 *         corrected copy with the same prefixes
	 */
	public static OntModel correctProfile(OntModel profile, OntModel schema) {
		if (profile == null || schema == null)
			return profile;

		OntResource header = profile.getValidOntology();
		OntResource schemaHeader = schema.getValidOntology();
		// cimtool-cli reads a profile with the prefixes its file declares, which are
		// held apart from the model's own and written in RDF output.
		Map<String, String> filePrefixes = new HashMap<String, String>(
				profile.getGraph().getPrefixMapping().getNsPrefixMap());
		List<Triple> triples = triples(profile);
		Set<Node> nodes = new HashSet<>();
		for (Triple t : triples)
			Collections.addAll(nodes, t.getSubject(), t.getPredicate(), t.getObject());

		Map<Node, Node> terms = new HashMap<>();
		Set<String> namespaces = new HashSet<>();
		for (Node node : nodes) {
			String namespace = node.isURI() ? strayNamespace(node.getURI()) : null;
			if (namespace == null)
				continue;
			Node corrected = correct(node, Collections.singleton(namespace));
			if (isUsed(schema, corrected)) {
				terms.put(node, corrected);
				namespaces.add(namespace);
			}
		}
		for (String namespace : filePrefixes.values())
			addNamespace(namespaces, namespace);
		if (header != null)
			namespaces.remove(header.getURI() + "#");
		removeSubjectNamespaces(schema, namespaces);

		terms.keySet().removeIf(node -> !namespaces.contains(strayNamespace(node.getURI())));
		boolean changed = false;
		List<Triple> corrected = new ArrayList<>();
		for (Triple t : triples) {
			Node object = t.getObject();
			if (header != null && schemaHeader != null && t.getSubject().equals(header.asNode())
					&& t.getPredicate().equals(OWL.imports.asNode()) && isOldHeader(schema, schemaHeader, object))
				object = schemaHeader.asNode();
			Triple c = Triple.create(terms.getOrDefault(t.getSubject(), t.getSubject()),
					terms.getOrDefault(t.getPredicate(), t.getPredicate()), terms.getOrDefault(object, object));
			changed |= !c.equals(t);
			corrected.add(c);
		}
		for (Map.Entry<String, String> prefix : filePrefixes.entrySet()) {
			String namespace = correct(prefix.getValue(), namespaces);
			changed |= !namespace.equals(prefix.getValue());
			prefix.setValue(namespace);
		}
		if (!changed)
			return profile;

		// Jena lists the statements about a node in the reverse of the order they were
		// added in. Adding them in reverse keeps the order the builders depend on, for
		// example for the stereotypes of a property.
		Collections.reverse(corrected);
		OntModel copy = ModelFactory.createMem();
		for (Triple t : corrected)
			copy.getGraph().add(t);
		copy.getGraph().getPrefixMapping().setNsPrefixes(filePrefixes);
		Map<String, String> prefixes = profile.getNsPrefixMap().getNsPrefixMap();
		for (Map.Entry<String, String> prefix : prefixes.entrySet())
			copy.setNsPrefix(prefix.getKey(), prefix.getValue());
		return copy;
	}

	/** Tests whether a profile imports the header that the schema had before its namespace was corrected. */
	private static boolean isOldHeader(OntModel schema, OntResource schemaHeader, Node imported) {
		return imported.isURI() && NamespaceUtils.isSlashNamespace(schemaHeader.getURI())
				&& Translator.stripHash(schemaHeader.getURI()).equals(imported.getURI())
				&& !schema.getGraph().contains(imported, RDF.type.asNode(), OWL.Ontology.asNode());
	}

	/** Tests whether a node is the subject or object of a statement. */
	private static boolean isUsed(OntModel model, Node node) {
		return model.getGraph().contains(node, Node.ANY, Node.ANY)
				|| model.getGraph().contains(Node.ANY, Node.ANY, node);
	}

	/** Removes the namespaces that a schema uses for its subjects. */
	private static void removeSubjectNamespaces(OntModel schema, Set<String> namespaces) {
		if (namespaces.isEmpty())
			return;
		Iterator<Triple> it = schema.getGraph().find(Node.ANY, Node.ANY, Node.ANY);
		while (it.hasNext()) {
			Node subject = it.next().getSubject();
			if (subject.isURI() && subject.getURI().contains("/#"))
				namespaces.remove(strayNamespace(subject.getURI()));
		}
	}

	/**
	 * Corrects the namespace of one entry in a file of name and namespace pairs, and
	 * logs a warning if it had to be corrected.
	 * 
	 * @param fileName  the file's name
	 * @param entry     the entry's name
	 * @param namespace the entry's namespace
	 * @return the namespace to use
	 */
	static String correctEntry(String fileName, String entry, String namespace) {
		String corrected = NamespaceUtils.withoutStrayHash(namespace);
		if (corrected != null && !corrected.equals(namespace))
			log.warn("{}: the namespace {} of '{}' is read as {}. "
					+ "A namespace ends in '/' or '#', not both. Please correct the entry.", fileName, namespace, entry,
					corrected);
		return corrected;
	}

	/**
	 * Logs a warning for each namespace that was corrected in a file.
	 * 
	 * @param fileName   the file's name
	 * @param namespaces the namespaces as the file has them
	 */
	public static void warn(String fileName, Set<String> namespaces) {
		for (String namespace : namespaces)
			log.warn("{}: the namespace {} is read as {}. "
					+ "A namespace ends in '/' or '#', not both. Please correct the file.", fileName, namespace,
					NamespaceUtils.withoutStrayHash(namespace));
	}

	/** Finds the namespaces ending in "/#" that a model uses for terms. */
	private static Set<String> findTermNamespaces(OntModel model) {
		List<Triple> triples = triples(model);
		Set<Node> classes = new HashSet<>();
		for (Triple t : triples)
			if (t.getPredicate().equals(RDF.type.asNode())
					&& (t.getObject().equals(OWL.Class.asNode()) || t.getObject().equals(RDFS.Class.asNode())))
				classes.add(t.getSubject());

		Set<String> namespaces = new TreeSet<>();
		for (Triple t : triples) {
			Node subject = t.getSubject(), property = t.getPredicate(), object = t.getObject();
			addNamespace(namespaces, property);
			if (TERM_TO_TERM.contains(property)) {
				addNamespace(namespaces, subject);
				addNamespace(namespaces, object);
			} else if (TO_TERM.contains(property)) {
				addNamespace(namespaces, object);
				if (property.equals(RDF.type.asNode()) && (TERM_TYPES.contains(object) || classes.contains(object)))
					addNamespace(namespaces, subject);
			} else if (property.equals(RDFS.isDefinedBy.asNode())) {
				addNamespace(namespaces, subject);
			} else if (property.equals(OWL.unionOf.asNode()) || property.equals(OWL.oneOf.asNode())) {
				for (Node member : members(model, object))
					addNamespace(namespaces, member);
			} else if (property.equals(UML.cimdatatypeMapping.asNode()) && object.isLiteral()) {
				addNamespace(namespaces, object.getLiteralLexicalForm());
			}
		}
		return namespaces;
	}

	/** Lists the members of an RDF list. */
	private static Set<Node> members(OntModel model, Node list) {
		Set<Node> cells = new HashSet<>(), members = new HashSet<>();
		while (list != null && cells.add(list)) {
			Iterator<Triple> it = model.getGraph().find(list, RDF.first.asNode(), Node.ANY);
			while (it.hasNext())
				members.add(it.next().getObject());
			Iterator<Triple> rest = model.getGraph().find(list, RDF.rest.asNode(), Node.ANY);
			list = rest.hasNext() ? rest.next().getObject() : null;
		}
		return members;
	}

	/**
	 * Corrects these namespaces wherever the model uses them: in its statements, in
	 * the addresses that cimdatatypeMapping holds as text, and in the prefixes the
	 * file declares.
	 */
	private static void correct(OntModel model, Set<String> namespaces) {
		if (namespaces.isEmpty())
			return;
		for (Triple t : triples(model)) {
			Node object = t.getObject();
			if (object.isLiteral() && t.getPredicate().equals(UML.cimdatatypeMapping.asNode()))
				object = Node.createLiteral(correct(object.getLiteralLexicalForm(), namespaces));
			replace(model, t, Triple.create(correct(t.getSubject(), namespaces), correct(t.getPredicate(), namespaces),
					correct(object, namespaces)));
		}
		PrefixMapping prefixes = model.getGraph().getPrefixMapping();
		for (Map.Entry<String, String> prefix : new HashMap<String, String>(prefixes.getNsPrefixMap()).entrySet()) {
			String corrected = correct(prefix.getValue(), namespaces);
			if (!corrected.equals(prefix.getValue()))
				prefixes.setNsPrefix(prefix.getKey(), corrected);
		}
	}

	private static Node correct(Node node, Set<String> namespaces) {
		if (!node.isURI())
			return node;
		String corrected = correct(node.getURI(), namespaces);
		return corrected.equals(node.getURI()) ? node : Node.createURI(corrected);
	}

	private static String correct(String uri, Set<String> namespaces) {
		String namespace = strayNamespace(uri);
		if (namespace == null || !namespaces.contains(namespace))
			return uri;
		return NamespaceUtils.withoutStrayHash(namespace) + NamespaceUtils.localNameOf(uri);
	}

	private static void addNamespace(Set<String> namespaces, Node node) {
		if (node.isURI())
			addNamespace(namespaces, node.getURI());
	}

	private static void addNamespace(Set<String> namespaces, String uri) {
		String namespace = strayNamespace(uri);
		if (namespace != null)
			namespaces.add(namespace);
	}

	/**
	 * Returns the namespace of a URI if it ends in "/#", otherwise null. A local name
	 * never contains a "/", so an address such as http://host/#/page has none.
	 */
	private static String strayNamespace(String uri) {
		String namespace = NamespaceUtils.namespaceOf(uri);
		if (NamespaceUtils.withoutStrayHash(namespace).equals(namespace)
				|| NamespaceUtils.localNameOf(uri).contains("/"))
			return null;
		return namespace;
	}

	/**
	 * Tests whether a property of a parsed model is the baseuri tag: the property
	 * itself, or one that the parser made for the tag's definition, which has the
	 * tag's name as its label.
	 */
	private static boolean isBaseURITag(OntModel raw, Node property) {
		if (property.equals(UML.baseuri.asNode()))
			return true;
		String tag = raw.createResource(property).getString(RDFS.label);
		return tag != null && UML.baseuri.equals(LegacyTranslator.annotationResource(tag));
	}

	private static void replace(OntModel model, Triple old, Triple corrected) {
		if (!corrected.equals(old)) {
			model.getGraph().delete(old);
			model.getGraph().add(corrected);
		}
	}

	/** Copies a model's statements into a list, so that the model can be edited. */
	private static List<Triple> triples(OntModel model) {
		List<Triple> triples = new ArrayList<>();
		Iterator<Triple> it = model.getGraph().find(Node.ANY, Node.ANY, Node.ANY);
		while (it.hasNext())
			triples.add(it.next());
		return triples;
	}

	private static Set<Node> nodes(FrontsNode... resources) {
		Set<Node> nodes = new HashSet<>();
		for (FrontsNode resource : resources)
			nodes.add(resource.asNode());
		return nodes;
	}
}
