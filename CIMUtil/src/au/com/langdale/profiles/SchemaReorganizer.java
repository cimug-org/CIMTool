/*
 * This software is Copyright 2005,2006,2007,2008 Langdale Consultants.
 * Langdale Consultants can be contacted at: http://www.langdale.com.au
 */
package au.com.langdale.profiles;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.xmi.UML;

/**
 * Transform a profile model to conform with CIM/XML RDFS schema rules as defined
 * in IEC 61970-501 Ed 1.0 with the caveat that the min and max cardinalities of
 * properties will be reorganized to confirm to those as defined in the canonical 
 * schema for the project (i.e. the .XMI, .EAP, .QEAP, etc. file) 
 * 
 * Both the minimum and the maximum cardinality of every attribute and
 * association are reset to those of the schema, whatever the profile defines.
 * 
 * In the resulting profile model, each base class or property is represented
 * by at most one profile class or property.
 */
public class SchemaReorganizer extends Reorganizer {

	private static final Logger log = LoggerFactory.getLogger(SchemaReorganizer.class);

	public SchemaReorganizer(OntModel profile, OntModel background, boolean useRefs) {
		super(profile, background, useRefs);
	}

	@Override
	protected void emitObjectProperty(String uri, OntResource profileProp, String domain,
			String range, PropertySpec propSpec) {
		OntResource prop = model.createResource(profileProp.getURI());
		ProfileClass profile = (ProfileClass) classes.get(domain);
		
		OntResource proxy = createSchemaCardinalityProxy(profile, prop, propSpec);
		proxy.addSuperClass(model.createResource(range));
		proxies.put(uri, proxy);
		
		ProfileClass range_profile = (ProfileClass) classes.get(range);
		if(useRefs && ! range_profile.isEnumerated())
			proxy.addProperty(UML.hasStereotype, UML.byreference);
	}

	@Override
	protected void emitDatatypeProperty(String uri, OntResource baseProp, String domain,
			String type, String xsdtype, boolean required) {
		OntResource prop = model.createResource(baseProp.getURI());
		ProfileClass profile = (ProfileClass) classes.get(domain);
		
		OntResource proxy = createSchemaCardinalityProxy(profile, prop, currentProperty);
		proxies.put(uri, proxy);
	}

	/**
	 * Restrict a property of a profile class to the cardinality of the schema.
	 * 
	 * The schema cardinality is taken from the annotations that the schema import
	 * writes on the property. A negative maximum means unbounded. Where an
	 * annotation is missing, the maximum is 1 for a functional schema property,
	 * and otherwise the cardinality that the profile defines is kept, because
	 * the schema then gives no value to replace it with.
	 * 
	 * @param profile The profile class that restricts the property.
	 * @param prop    The schema property.
	 * @param spec    The summary of the property as the profile defines it.
	 * @return The class that represents the property within the profile class.
	 */
	private OntResource createSchemaCardinalityProxy(ProfileClass profile, OntResource prop, PropertySpec spec) {
		Integer schemaMin = prop.getInteger(UML.schemaMin);
		Integer schemaMax = prop.getInteger(UML.schemaMax);
		
		int min = schemaMin != null ? schemaMin.intValue() : spec.min;
		
		int max;
		if (schemaMax != null)
			max = schemaMax.intValue() < 0 ? Integer.MAX_VALUE : schemaMax.intValue();
		else if (prop.isFunctionalProperty())
			max = 1;
		else
			max = spec.max;
		
		if (schemaMin == null || schemaMax == null)
			log.warn("The schema records no complete cardinality for {}. The reorganized profile has {}..{} for it.",
					prop.getURI(), Math.min(Math.max(min, 0), max), max == Integer.MAX_VALUE ? "*" : String.valueOf(max));
		
		if (min < 0)
			min = 0;
		if (min > max)
			min = max;
		
		return createCardinalityProxy(profile, prop, min, max);
	}

}
