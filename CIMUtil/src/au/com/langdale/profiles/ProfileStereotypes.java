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
		return isEditable(subject.isClass(), subject.isDatatype(), //
				subject.hasProperty(UML.hasStereotype, UML.attribute), //
				subject.hasProperty(OWL.unionOf), //
				subject.hasProperty(UML.hasStereotype, UML.enumeration), //
				subject.hasProperty(UML.hasStereotype, UML.compound), //
				stereotypeUri);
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
		return isEditable(true, false, false, false, enumeration, compound, stereotypeUri);
	}

	private static boolean isEditable(boolean isClass, boolean isDatatype, boolean attribute, boolean union,
			boolean enumeration, boolean compound, String uri) {
		String localName = ResourceFactory.createResource(uri).asNode().getLocalName();
		boolean isNonStandardStereotype = !UML.stereotypes.containsKey(localName);

		if (NON_EDITABLE.contains(uri) || isNonStandardStereotype)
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
				|| (enumeration && (EDITABLE_ON_ASSOCIATION.contains(uri) || EDITABLE_ON_ATTRIBUTE.contains(uri)))))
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
