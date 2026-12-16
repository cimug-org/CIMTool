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
 * <h2>Stereotypes by category</h2>
 * <pre>
 * Category                Stereotypes                                 A user can set it
 * ----------------------  ------------------------------------------  ------------------------
 * Schema                  Primitive, ConstrainedPrimitive, Datatype,  Never, nor clear it
 *                         CIMDatatype, Enumeration, enum (a literal),
 *                         Compound, Attribute, AggregateOf,
 *                         OfAggregate, CompositeOf, OfComposite
 * Acted on by the import  Base, Union, ExtendedBy, Extension          Never, nor clear it
 * Extension markers       ShadowExtension, MixIn, CIMExtension        Never (not recognized
 *                                                                     as user stereotypes)
 * User                    Concrete, Description, XSDattributeGroup,   Where the table below
 *                         CodeList, ByReference, Preserve,            shows it
 *                         XSDattribute, XSDelement, HideOnDiagrams
 * Extensions file         Those defined in the project's              On every element
 *                         stereotype extensions file
 * Unknown                 Any other, such as a namespace stereotype   Never
 *                         of the schema like European
 * </pre>
 * 
 * <h2>Where a user can set each user stereotype</h2>
 * <pre>
 *                     Root  Class  Enum.  Comp.  Anon.  Local  Assoc.  Attr.  Comp.
 *                                                class  enum.                 attr.
 * Concrete             .     Y      .      .      .      .      .       .      .
 * Description          .     Y      .      .      .      .      .       .      .
 * XSDattributeGroup    .     Y      .      .      .      .      .       .      .
 * CodeList             .     .      Y      .      .      Y      .       .      .
 * ByReference          .     .      .      .      .      .      Y       .      .
 * Preserve             .     .      .      .      .      .      Y       .      .
 * XSDattribute         .     .      .      .      .      .      .       Y      .
 * XSDelement           .     .      .      .      .      .      .       Y      .
 * HideOnDiagrams       Y     Y      Y      Y      Y      Y      Y       Y      Y
 *
 * Y   settable.
 * .   not settable; where already set, as an earlier release may have left it,
 *     it can be cleared.
 *
 * Root    the root of the profile
 * Class   a top-level class          Enum.  a top-level enumeration
 * Comp.   a top-level compound       Anon.  an anonymous class beneath an association
 * Local   the local anonymous enumeration beneath an attribute
 * Assoc.  an association, whatever the form of its range
 * Attr.   an attribute whose type is a primitive or an enumeration
 * Comp. attr.  an attribute whose type is a compound
 *
 * Whether a property is an attribute or an association is taken from the
 * schema; see below.
 * </pre>
 * 
 * Stereotypes that come from the schema, such as enumeration or attribute, are
 * never editable. The others are editable only on the kind of element they
 * apply to: a top-level class, an enumeration, an attribute, an association or
 * the root of the profile. The hideondiagrams stereotype, which leaves an
 * element out of diagrams, applies to every element. Stereotypes defined in a
 * project's stereotype extensions file are editable on any element.
 * 
 * The range of a property in a profile is the target of an owl:allValuesFrom
 * restriction: an anonymous class, or a datatype for an attribute whose type is
 * a primitive. Whether the property is an attribute or an association is taken
 * from the property in the schema, not from the stereotypes or the form of its
 * range in the profile, which differ with the release that wrote the profile.
 * An object property whose type in the schema is an enumeration or compound is
 * an attribute, and any other object property is an association. Where the
 * schema does not have the property, the range decides: it is the range of an
 * attribute if it carries the attribute, enumeration or compound stereotype,
 * and of an association otherwise.
 * 
 * Only an association takes the byreference stereotype; an attribute never
 * does, whatever its type. An attribute whose type is an enumeration takes the
 * xsdattribute stereotype, but not the codelist stereotype. A named class is
 * never the range of an attribute, even where an earlier release left the
 * attribute stereotype on it.
 * 
 * The codelist stereotype describes an enumeration, and is set on it: on a
 * top-level enumeration, or on the local anonymous enumeration created beneath
 * an attribute to restrict its literals.
 * 
 * An anonymous class, such as one created beneath an association, is never
 * concrete, so the stereotypes of a top-level class are not editable on it.
 * 
 * The base, union, extendedby and extension stereotypes describe the UML of
 * the schema and are applied when it is imported: base and union make a class
 * a datatype, and extendedby and extension turn an association into a
 * generalization. They have no meaning in a profile, so they are never
 * editable there. The preserve stereotype applies to an association: on one
 * whose range offers a choice of classes, the XSD builders wrap the choice in
 * an element named after the association. The xsdelement stereotype applies to
 * an attribute, as the counterpart of xsdattribute.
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
	 * CIM UML, which the import of an XMI file or EA project file assigns, and
	 * the stereotypes the import acts on to make datatypes and generalizations.
	 */
	public static final Set<String> NON_EDITABLE = uris(UML.primitive, UML.constrainedprimitive, UML.datatype,
			UML.cimdatatype, UML.enumeration, UML.compound, UML.attribute, UML.enumliteral, UML.compositeOf,
			UML.ofComposite, UML.aggregateOf, UML.ofAggregate, UML.base, UML.union, UML.extendedBy, UML.extension);

	/** Stereotypes a user can set on a top-level class, but not on an enumeration or compound. */
	public static final Set<String> EDITABLE_ON_CLASS = uris(UML.concrete, UML.description, UML.xsdattributegroup);

	/** Stereotypes a user can set on a top-level enumeration only. */
	public static final Set<String> EDITABLE_ON_ENUMERATION = uris(UML.codelist);

	/** Stereotypes a user can set on an attribute only. */
	public static final Set<String> EDITABLE_ON_ATTRIBUTE = uris(UML.xsdattribute, UML.xmlelement);

	/** Stereotypes a user can set on an association only. */
	public static final Set<String> EDITABLE_ON_ASSOCIATION = uris(UML.byreference, UML.preserve);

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
		OntResource restriction = anonymous ? subject.getSubject(OWL.allValuesFrom) : null;
		boolean range = restriction != null;
		OntResource property = range ? restriction.getResource(OWL.onProperty) : null;
		boolean attribute;
		boolean association;
		if (isSchemaProperty(property)) {
			// the schema says what the property is, whichever release wrote the profile
			OntResource type = property.getRange();
			association = isAssociation(property);
			attribute = !association;
			enumeration = type != null && type.hasProperty(UML.hasStereotype, UML.enumeration);
			compound = type != null && type.hasProperty(UML.hasStereotype, UML.compound);
		} else {
			attribute = (anonymous && subject.hasProperty(UML.hasStereotype, UML.attribute))
					|| (range && (enumeration || compound));
			association = !attribute && (range || subject.hasProperty(OWL.unionOf));
		}
		if (isEditable(subject.isClass(), subject.isDatatype(), attribute, association, enumeration, compound,
				anonymous, stereotypeUri))
			return true;
		// a stereotype a user can set somewhere, set where it does not belong, can still be cleared
		return isUserSettable(stereotypeUri)
				&& subject.hasProperty(UML.hasStereotype, ResourceFactory.createResource(stereotypeUri));
	}

	/**
	 * Whether a property of the schema is an association: an object property
	 * whose type is not an enumeration or compound. Only an association takes
	 * the byreference stereotype.
	 * 
	 * @param property The property, as defined in the schema.
	 * @return true if the property is an association.
	 */
	public static boolean isAssociation(OntResource property) {
		if (property == null || !property.isObjectProperty())
			return false;
		OntResource type = property.getRange();
		return type == null || !(type.hasProperty(UML.hasStereotype, UML.enumeration)
				|| type.hasProperty(UML.hasStereotype, UML.compound));
	}

	/** Whether a property is defined in the model, as a property of the schema is. */
	private static boolean isSchemaProperty(OntResource property) {
		return property != null && (property.isObjectProperty() || property.isDatatypeProperty());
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

		// an attribute whose type is not a primitive: never by reference, and the
		// codelist stereotype is set on its enumeration instead
		if (isClass && attribute && (EDITABLE_ON_CLASS.contains(uri) || EDITABLE_ON_ASSOCIATION.contains(uri)
				|| EDITABLE_ON_ENUMERATION.contains(uri)))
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
