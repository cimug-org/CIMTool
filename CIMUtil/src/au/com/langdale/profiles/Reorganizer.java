/*
 * This software is Copyright 2005,2006,2007,2008 Langdale Consultants.
 * Langdale Consultants can be contacted at: http://www.langdale.com.au
 */
package au.com.langdale.profiles;

import au.com.langdale.kena.Composition;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.kena.ResourceFactory;
import au.com.langdale.profiles.ProfileClass.PropertyInfo;
import au.com.langdale.xmi.UML;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;
import com.hp.hpl.jena.vocabulary.RDFS;

/**
 * Transform a profile model to conform with CIM/XML RDFS schema rules as defined
 * in IEC 61970-501 Ed 1.0.  
 * 
 * In the resulting profile model, each base class or property is represented
 * by at most one profile class or property.
 */
public class Reorganizer extends SchemaGenerator {
	
	protected OntModel model, result;
	protected Map classes = new HashMap();
	protected Map proxies = new HashMap();
	protected boolean useRefs;
	protected OntResource ontNode;
	
	/**
	 * The summary of the property that {@link #generateProperty} is generating,
	 * or null outside of that method. It carries the minimum and maximum
	 * cardinality that the profile defines for the property, which
	 * {@link #emitDatatypeProperty} does not receive as arguments.
	 */
	protected PropertySpec currentProperty;
	
	private Set<String> stereotypeExtensions = Collections.emptySet();
	
	public Reorganizer(OntModel profile, OntModel background, boolean useRefs) {
		super(profile, background);
		result = ModelFactory.createMem();
		model = Composition.merge(result, background);
		this.useRefs = useRefs;
	}
	
	public OntModel getResult() {
		return result;
	}
	
	/**
	 * Name the stereotypes defined in the project's stereotype extensions file.
	 * A user can set these on any profile class, so the reorganized profile
	 * keeps them. Without this call none are recognized.
	 * 
	 * @param uris The URIs of the stereotypes.
	 */
	public void setStereotypeExtensions(Set<String> uris) {
		stereotypeExtensions = uris != null ? uris : Collections.<String>emptySet();
	}
	
	@Override
	public void run() {
		super.run();
		removeThing();
	}
	
	private void removeThing() {
		// In some rare instances, reorgs can result in a profile containing a profile 
		// class define as a subClassof OWL's "http://www.w3.org/2002/07/owl#Thing". 
		// Therefore, here a check is performed and the extraneous profile class removed.
		ResIterator ri = result.listSubjectsWithProperty(RDFS.label, "Thing");
		if (ri.hasNext()) {
			OntResource thingResource = ri.nextResource();
			String thingURI = getOntURI() + "#Thing";
			if (thingResource.getURI().equals(thingURI))
				thingResource.remove();
		}
	}
	
	@Override
	protected void generateProperty(PropertyGroup group) {
		currentProperty = group.getSummary();
		try {
			super.generateProperty(group);
		} finally {
			currentProperty = null;
		}
	}
	
	/**
	 * Restrict a property of a profile class to the given cardinality.
	 * 
	 * An attribute whose schema property is functional gets no explicit maximum
	 * of 1, because the schema property already limits it to one value and the
	 * reorganizers have never written one for it. Every other finite maximum is
	 * written, including a maximum of 1 on an association.
	 * 
	 * @param profile The profile class that restricts the property.
	 * @param prop    The schema property.
	 * @param min     The minimum cardinality.
	 * @param max     The maximum cardinality, or Integer.MAX_VALUE for unbounded.
	 * @return The class that represents the property within the profile class.
	 */
	protected OntResource createCardinalityProxy(ProfileClass profile, OntResource prop, int min, int max) {
		if (max == 1 && prop.isDatatypeProperty() && prop.isFunctionalProperty())
			max = Integer.MAX_VALUE; // tells createAllValuesFrom to write no maximum
		return profile.createAllValuesFrom(prop, min, max);
	}
	
	@Override
	protected void emitHeader(String uri, String label, String comment) {
		ontNode = model.createIndividual(uri, OWL.Ontology);
		if( label != null )
			ontNode.addLabel(label, null);
		if( comment != null )
			ontNode.addComment(comment, null);
	}
	
	@Override
	protected void emitImport(String uri) {
		ontNode.addProperty(OWL.imports, model.createResource(uri));
	}

	@Override
	protected void emitFlag(String uri) {
		model.add(model.createResource(uri), RDF.type, MESSAGE.Flag);
	}

	@Override
	protected void emitClass(String uri, String base) {
		OntResource clss = model.createClass(uri);
		ProfileClass profile = new ProfileClass(clss, clss.getNameSpace());
		profile.setBaseClass(model.createResource(base));
		classes.put(uri, profile);
	}

	@Override
	protected void emitComment(String uri, String base_comment, String comment) {
		if( comment == null)
			return;
		
		OntResource subject = getResultResource(uri);
		if( subject != null )
			subject.setComment(comment, null); 
	}

	@Override
	protected void emitDatatype(String uri, String xsdtype) {
		// information resides in base model only
	}

	@Override
	protected void emitDatatypeProperty(String uri, OntResource baseProp, String domain,
			String type, String xsdtype, boolean required) {
		OntResource prop = model.createResource(baseProp.getURI());
		ProfileClass profile = (ProfileClass) classes.get(domain);
		
		SelectionOptions options = new SelectionOptions((required ? SelectionOption.PropertyRequired : SelectionOption.NoOp));
		OntResource proxy = profile.createAllValuesFrom(prop, options);
		proxies.put(uri, proxy);
	}

	@Override
	protected void emitDefinedBy(String uri, String container) {
		// information resides in base model only
	}

	@Override
	protected void emitInstance(String uri, String base, String type) {
		ProfileClass profile = (ProfileClass) classes.get(type);
		OntResource value = model.createResource(base);
		profile.addIndividual(value);
		proxies.put(uri, value);
	}

	@Override
	protected void emitInverse(String uri, String iuri) {
		// information resides in base model only
	}

	@Override
	protected void emitLabel(String uri, String label) {
		OntResource subject = getResultResource(uri);
		if( subject != null )
			subject.setLabel(label, null); 
	}

	@Override
	protected void emitObjectProperty(String uri, OntResource profileProp, String domain,
			String range, PropertySpec propSpec) {
		boolean required = propSpec.required;
		boolean functional = propSpec.functional;
		OntResource prop = model.createResource(profileProp.getURI());
		ProfileClass profile = (ProfileClass) classes.get(domain);
		
		OntResource proxy = profile.createAllValuesFrom(prop, getSelectionOptions(required));
		proxy.addSuperClass(model.createResource(range));
		proxies.put(uri, proxy);
		
		PropertyInfo info = profile.getPropertyInfo(prop);
		if(functional)
			info.setMaxCardinality(1);
		
		addByReference(proxy, profileProp);
	}
	
	/**
	 * Give a property the byreference stereotype when the option to set
	 * associations by reference is checked. Only an association takes it; an
	 * attribute whose type is an enumeration or compound never does (#462).
	 * 
	 * @param proxy The class that represents the property within the profile class.
	 * @param prop  The schema property, as the merged profile and schema model
	 *              defines it.
	 */
	protected void addByReference(OntResource proxy, OntResource prop) {
		if (useRefs && ProfileStereotypes.isAssociation(prop))
			proxy.addProperty(UML.hasStereotype, UML.byreference);
	}

	@Override
	protected void emitPackage(String uri) {
		// information resides in base model only
	}

	@Override
	protected void emitSuperClass(String subClass, String superClass) {
		ProfileClass subprof = (ProfileClass) classes.get(subClass);
		ProfileClass superprof = (ProfileClass) classes.get(superClass);
		subprof.addSuperClass(superprof.getSubject());
	}

	@Override
	protected void emitStereotype(String uri, String stereo) {
		ProfileClass profile = (ProfileClass) classes.get(uri);
		if( profile != null && ! belongsOnProfileClass(profile, stereo))
			return;
		
		OntResource subject = getResultResource(uri);
		if( subject != null)
			subject.addProperty(UML.hasStereotype, ResourceFactory.createResource(stereo));
	}
	
	/**
	 * A profile class keeps a stereotype that its schema class carries, or that
	 * a user can set on it. Any other stereotype was left on it in error, for
	 * example the stereotype of an attribute or association whose type is the
	 * class, and is dropped.
	 */
	private boolean belongsOnProfileClass(ProfileClass profile, String stereo) {
		OntResource base = profile.getBaseClass();
		if( base.hasProperty(UML.hasStereotype, ResourceFactory.createResource(stereo)))
			return true;
		
		return ProfileStereotypes.isEditableOnNamedClass(
				base.hasProperty(UML.hasStereotype, UML.enumeration),
				base.hasProperty(UML.hasStereotype, UML.compound),
				stereo, stereotypeExtensions);
	}

	@Override
	protected void emitBaseStereotype(String uri, String iuri) {
		// ignore base stereotypes
	}
	
	@Override
	protected void emitRestriction(String uri, String domain, String range) {
		// TODO Auto-generated method stub
		
	}

	@Override
	protected void emitRestriction(String uri, String domain, boolean required,
			boolean functional, int minCard, int maxCard) {
		// TODO Auto-generated method stub
		
	}

	private OntResource getResultResource(String uri) {
		OntResource subject = (OntResource) proxies.get(uri);
		if( subject == null )
			subject = result.createResource(uri);
		return subject;
	}

	protected SelectionOptions getSelectionOptions(boolean required) {
		return new SelectionOptions(required ? SelectionOption.PropertyRequired : SelectionOption.NoOp);
	}
	
}
