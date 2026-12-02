/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.jena;

import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

import com.hp.hpl.jena.rdf.model.Resource;
import com.hp.hpl.jena.rdf.model.ResourceFactory;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.cim.CIMS;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.UML;

/**
 * Writes a model in any RDF syntax with the conventions CIMTool uses for every
 * RDF file it writes: profiles, the outputs of the simple OWL, legacy RDFS and
 * {@code ttl} builders, the merged schema, and the project's settings and
 * preferences files. CIMTool and {@code cimtool-cli} both write through this
 * class, so the same model is written the same way by either tool.
 */
public final class ModelWriter {

	/**
	 * The types the RDF/XML-ABBREV writer uses as element names, so that
	 * resources of these types are written as top-level typed elements, such as
	 * {@code <owl:Class>} or {@code <uml:Package>}, and referenced elsewhere.
	 */
	private static final Resource[] PRETTY_TYPES = new Resource[] {
		OWL.Class,
		OWL.FunctionalProperty,
		OWL.ObjectProperty,
		OWL.DatatypeProperty,
		RDF.Property,
		RDFS.Class,
		RDFS.Datatype,
		ResourceFactory.createProperty(UML.Package.getURI()),
		ResourceFactory.createProperty(CIMS.ClassCategory.getURI())
	};

	private ModelWriter() {
	}

	/**
	 * Write a model to a stream.
	 *
	 * <p>
	 * When a namespace is given, any trailing {@code #} is removed and the
	 * result is passed to the writer as its base, so that URIs in that namespace
	 * are written relative to the document ({@code relativeURIs=same-document}),
	 * and, when {@code xmlbase} is set, declared as the document's
	 * {@code xml:base}. RDF/XML-ABBREV output uses CIMTool's preferred types.
	 * XML output starts with an XML declaration, followed by the copyright text
	 * in an XML comment when one is given. The copyright text is written as
	 * given; any template variables must already be substituted. The stream is
	 * not closed.
	 * </p>
	 *
	 * @param model     the model to write
	 * @param namespace the namespace the document's base is taken from, or null
	 *                  for none
	 * @param xmlbase   whether to declare the base as {@code xml:base}
	 * @param format    the RDF syntax, as named by {@link Format}
	 * @param out       the stream to write to
	 * @param copyright the copyright text for XML output, or null or blank for
	 *                  none
	 */
	public static void write(OntModel model, String namespace, boolean xmlbase, String format, OutputStream out,
			String copyright) {
		Map<String, Object> style = new HashMap<>();
		if (format != null && format.equals(Format.RDF_XML_ABBREV.toFormat()))
			style.put("prettyTypes", PRETTY_TYPES);
		if (namespace != null) {
			if (namespace.endsWith("#"))
				namespace = namespace.substring(0, namespace.length() - 1);
			if (xmlbase)
				style.put("xmlbase", namespace);
			style.put("relativeURIs", "same-document");
		}
		style.put("showXmlDeclaration", "true");

		if (copyright != null && !"".equals(copyright.trim()) && Format.isXML(format)) {
			IO.write(model, out, namespace, format, style, copyright);
		} else {
			IO.write(model, out, namespace, format, style);
		}
	}
}
