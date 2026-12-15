/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import com.hp.hpl.jena.vocabulary.OWL;

import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResourceFactory;
import au.com.langdale.xmi.UML;

/**
 * Classifies the stereotypes of a profile by the kind of element a user can
 * set them on, and determines whether a given stereotype is editable for a
 * given profile element.
 * 
 * Stereotypes that come from the schema, such as enumeration or attribute, are
 * never editable. The others are editable only on the kind of element they
 * apply to: a top-level class, an enumeration, an attribute, an association or
 * the root of the profile. Stereotypes defined in a project's stereotype
 * extensions file are editable on any element.
 * 
 * The range of an association is an anonymous class that is the target of an
 * owl:allValuesFrom restriction. When the association is added together with
 * the classes it refers to, the range also lists them in an owl:unionOf. When
 * it is added on its own, or rewritten by a reorganize, the range has no
 * owl:unionOf. Both forms are treated as an association.
 * 
 * The range of an attribute carries the attribute stereotype. A range that
 * carries the enumeration or compound stereotype but not the attribute
 * stereotype, as in profiles whose attributes were added by earlier releases,
 * is treated as the range of an attribute too. An attribute whose type is an
 * enumeration takes the xsdattribute stereotype, but not the byreference or
 * codelist stereotypes. A named class is never the range of an attribute, even
 * where an earlier release left the attribute stereotype on it.
 * 
 * The codelist stereotype describes an enumeration, and is set on it: on a
 * top-level enumeration, or on the local anonymous enumeration created beneath
 * an attribute to restrict its literals.
 * 
 * An anonymous class, such as one created beneath an association, is never
 * concrete, so the stereotypes of a top-level class are not editable on it.
 * 
 * An attribute whose type is a compound takes none of the byreference,
 * codelist or xsdattribute stereotypes: a compound is always embedded in full,
 * is not an enumeration, and is not a simple type that an XML Schema attribute
 * can hold.
 * 
 * A stereotype a user can set on some kind of element remains editable on an
 * element where it is already set, even where it does not belong, so that it
 * can be cleared.
 * 
 * Used by the profile editor to decide which stereotypes can be modified for
 * the selected element, and by the reorganizers to decide which stereotypes of
 * a profile class to keep.
 */
public final class ProfileStereotypes {

	/**
	 * Stereotypes that come from the schema and are never set by a user: the
	 * class-level, attribute-level and association-related stereotypes of the
	 * CIM UML, which the import of an XMI file or EA project file assigns.
	 */
	public static final Set<String> NON_EDITABLE = uris(UML.primitive, UML.constrainedprimitive, UML.datatype,
			UML.cimdatatype, UML.enumeration, UML.compound, UML.attribute, UML.enumliteral, UML.compositeOf,
			UML.ofComposite, UML.aggregateOf, UML.ofAggregate);

	/** Stereotypes a user can set on a top-level class, but not on an enumeration or compound. */
	public static final Set<String> EDITABLE_ON_CLASS = uris(UML.concrete, UML.description, UML.xsdattributegroup);

	/** Stereotypes a user can set on a top-level enumeration only. */
	public static final Set<String> EDITABLE_ON_ENUMERATION = uris(UML.codelist);

	/** Stereotypes a user can set on an attribute only. */
	public static final Set<String> EDITABLE_ON_ATTRIBUTE = uris(UML.xsdattribute);

	/** Stereotypes a user can set on an association only. */
	public static final Set<String> EDITABLE_ON_ASSOCIATION = uris(UML.byreference);

	/** Stereotypes a user can set on the root of the profile, which has no counterpart in the UML. */
	public static final Set<String> EDITABLE_ON_ROOT = uris(UML.hideOnDiagrams);

	private ProfileStereotypes() {
	}

	/**
	 * Whether a user can set a stereotype on an element of a profile.
	 * 
	 * @param subject       The element: a profile class, the class or datatype
	 *                      that stands for an attribute or association within
	 *                      one, or the profile's root. May be null.
	 * @param stereotypeUri The URI of the stereotype.
	 * @param extensionUris The URIs of the stereotypes defined in the project's
	 *                      stereotype extensions file, which a user can set on
	 *                      any element.
	 * @return true if the stereotype can be set on the element.
	 */
	public static boolean isEditable(OntResource subject, String stereotypeUri, Set<String> extensionUris) {
		if (extensionUris.contains(stereotypeUri))
			return true;
		if (subject == null)
			return false;
		boolean enumeration = subject.hasProperty(UML.hasStereotype, UML.enumeration);
		boolean compound = subject.hasProperty(UML.hasStereotype, UML.compound);
		boolean anonymous = subject.isAnon();
		boolean range = anonymous && subject.getSubject(OWL.allValuesFrom) != null;
		boolean attribute = (anonymous && subject.hasProperty(UML.hasStereotype, UML.attribute))
				|| (range && (enumeration || compound));
		boolean association = !attribute && (range || subject.hasProperty(OWL.unionOf));
		if (isEditable(subject.isClass(), subject.isDatatype(), attribute, association, enumeration, compound,
				anonymous, stereotypeUri))
			return true;
		// a stereotype a user can set somewhere, set where it does not belong, can still be cleared
		return isUserSettable(stereotypeUri)
				&& subject.hasProperty(UML.hasStereotype, ResourceFactory.createResource(stereotypeUri));
	}

	/**
	 * Whether a user can set a stereotype on a top-level (named) profile class.
	 * 
	 * @param enumeration   Whether the class is an enumeration.
	 * @param compound      Whether the class is a compound.
	 * @param stereotypeUri The URI of the stereotype.
	 * @param extensionUris The URIs of the stereotypes defined in the project's
	 *                      stereotype extensions file.
	 * @return true if the stereotype can be set on such a class.
	 */
	public static boolean isEditableOnNamedClass(boolean enumeration, boolean compound, String stereotypeUri,
			Set<String> extensionUris) {
		if (extensionUris.contains(stereotypeUri))
			return true;
		return isEditable(true, false, false, false, enumeration, compound, false, stereotypeUri);
	}

	/**
	 * Whether a stereotype is one a user can set on some kind of element: a
	 * stereotype CIMTool knows that does not come from the schema.
	 */
	private static boolean isUserSettable(String uri) {
		String localName = ResourceFactory.createResource(uri).asNode().getLocalName();
		return !NON_EDITABLE.contains(uri) && UML.stereotypes.containsKey(localName);
	}

	private static boolean isEditable(boolean isClass, boolean isDatatype, boolean attribute, boolean union,
			boolean enumeration, boolean compound, boolean anonymous, String uri) {
		if (!isUserSettable(uri))
			return false;

		// the root of the profile
		if (!isClass && !isDatatype && !EDITABLE_ON_ROOT.contains(uri))
			return false;

		// an attribute whose type is a primitive
		if (isDatatype && (EDITABLE_ON_ENUMERATION.contains(uri) || EDITABLE_ON_CLASS.contains(uri)
				|| EDITABLE_ON_ASSOCIATION.contains(uri)))
			return false;

		if (isClass && !attribute && !union) {
			// a top-level compound
			if (compound && (EDITABLE_ON_CLASS.contains(uri) || EDITABLE_ON_ASSOCIATION.contains(uri)
					|| EDITABLE_ON_ATTRIBUTE.contains(uri)))
				return false;
			// a top-level class
			if (!enumeration && (EDITABLE_ON_ENUMERATION.contains(uri) || EDITABLE_ON_ASSOCIATION.contains(uri)
					|| EDITABLE_ON_ATTRIBUTE.contains(uri)))
				return false;
			// a top-level enumeration
			if (enumeration && (EDITABLE_ON_CLASS.contains(uri) || EDITABLE_ON_ASSOCIATION.contains(uri)
					|| EDITABLE_ON_ATTRIBUTE.contains(uri)))
				return false;
			// an anonymous class, which is never concrete
			if (anonymous && EDITABLE_ON_CLASS.contains(uri))
				return false;
		}

		// an association
		if (isClass && !attribute && union
				&& (EDITABLE_ON_ENUMERATION.contains(uri) || EDITABLE_ON_CLASS.contains(uri)
						|| EDITABLE_ON_ATTRIBUTE.contains(uri))
				&& !EDITABLE_ON_ASSOCIATION.contains(uri))
			return false;

		// an attribute whose type is not a primitive; the enumeration stereotype
		// on it shows that its type is an enumeration
		if (isClass && attribute && (EDITABLE_ON_CLASS.contains(uri)
				|| (enumeration && (EDITABLE_ON_ASSOCIATION.contains(uri) || EDITABLE_ON_ENUMERATION.contains(uri)))))
			return false;

		// an attribute whose type is a compound
		if (isClass && attribute && compound && (EDITABLE_ON_ASSOCIATION.contains(uri)
				|| EDITABLE_ON_ATTRIBUTE.contains(uri) || EDITABLE_ON_ENUMERATION.contains(uri)))
			return false;

		return true;
	}

	private static Set<String> uris(com.hp.hpl.jena.graph.FrontsNode... stereotypes) {
		Set<String> result = new HashSet<String>();
		for (com.hp.hpl.jena.graph.FrontsNode stereotype : stereotypes)
			result.add(stereotype.asNode().getURI());
		return Collections.unmodifiableSet(result);
	}
}
