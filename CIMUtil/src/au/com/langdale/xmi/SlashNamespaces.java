/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi;

import java.util.ArrayList;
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

import au.com.langdale.kena.OntModel;
import au.com.langdale.util.NamespaceUtils;

/**
 * Corrects namespaces that end in {@code /#} when a schema is read. A namespace
 * ends in {@code /} or {@code #}, never in both, so {@code http://x/y/#} is read
 * as {@code http://x/y/}. The form dates from when CIMTool accepted only
 * {@code #}. CIMTool and cimtool-cli both apply these rules, so that a project
 * is built against the same schema in either tool.
 * <p>
 * Published vocabularies also hold ordinary web links that contain {@code /#},
 * such as {@code http://dublincore.org/usage/terms/history/#title-003}. A
 * namespace is therefore corrected only when it is used for the terms of a
 * schema, and then throughout the file.
 * <p>
 * Each method that corrects a model edits it in place and returns the namespaces
 * the user should be told about, for {@link #warn(String, Set)}. The files
 * themselves are never changed.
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
