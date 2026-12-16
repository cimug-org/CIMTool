/*
 * This software is Copyright 2005,2006,2007,2008 Langdale Consultants.
 * Langdale Consultants can be contacted at: http://www.langdale.com.au
 */
package au.com.langdale.jena;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.Set;

import org.eclipse.core.resources.IProject;

import com.hp.hpl.jena.graph.FrontsNode;
import com.hp.hpl.jena.vocabulary.RDF;

import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.kena.ResourceFactory;
import au.com.langdale.profiles.ProfileStereotypes;
import au.com.langdale.ui.binding.BooleanModel;
import au.com.langdale.util.ProjectUtils;
import au.com.langdale.xmi.StereotypeExtensions;
/**
 * A set of BooleanModel's that reflect the contents of an ontology model.
 */
public class OntModelAdapters  {
	
	private static abstract class AdapterBase  implements BooleanModel {
		protected String comment;
		protected OntModelProvider context;
		
		public AdapterBase(String comment, OntModelProvider context) {
			this.comment = comment;
			this.context = context;
		}

		@Override
		public String toString() {
			return comment;
		}
	}

	private static class ClassInstance extends AdapterBase {
		private FrontsNode ident, clss;
		

		public ClassInstance(FrontsNode ident, FrontsNode clss, String comment, OntModelProvider context) {
			super(comment, context);
			this.ident = ident;
			this.clss = clss;
		}

		public boolean isTrue() {
			OntModel model = context.getModel();
			return model != null && model.contains(ident, RDF.type, clss);
		}

		public void setTrue(boolean flag) {
			OntModel model = context.getModel();
			if( model != null )
				if(flag)
					model.add(ident, RDF.type, clss);
				else
					model.remove(ident, RDF.type, clss);
		}
	}
	
	private static class Annotation extends AdapterBase {

		private FrontsNode ident;
		private FrontsNode prop;

		/**
		 * Loads stereotypes that are end-user defined extensions (not in the UML) and  
		 * specified via a *.stereotype-extensions file under the ..\Schema folder. Such 
		 * stereotypes are "editable", meaning they can be assigned to a class or attribute 
		 * in the profile in order to annotate it. This can be useful for either documentation 
		 * purposes or in PlantUML diagrams.
		 */
	    private static Set<String> getStereotypeExtensions() {
	    	IProject project = ProjectUtils.getCurrentSelectedProject();
	    	
	    	if (project == null)
	    		return Collections.emptySet();
	    		
	    	return StereotypeExtensions.getStereotypesURIs(project.getName());
	    }
		
		public Annotation(FrontsNode ident, FrontsNode prop, String comment, OntModelProvider context) {
			super(comment, context);
			this.ident = ident;
			this.prop = prop;
		}

		public boolean isTrue() {
			OntResource subject = context.getSubject();
			return subject != null && subject.hasProperty(prop, ident);
		}

		public void setTrue(boolean flag) {
			if(isEditable()){
				OntResource subject = context.getSubject();
				if(flag) {
					subject.addProperty(prop, ident);
				} else {
					subject.removeProperty(prop, ident);
				}
			}
		}
		
		/**
		 * Method to determine if this Annotation is editable for the currently selected subject.
		 * Delegates to ProfileStereotypes, which the reorganizers also use.
		 */
		public boolean isEditable() {
			return ProfileStereotypes.isEditable(context.getSubject(), ident.asNode().getURI(), getStereotypeExtensions());
		}
		
		@Override
		public String toString() {
			return comment + (!isEditable() ? "   [" + "Not Modifiable" + "]" : "");
		}
	}

	public static BooleanModel[] findClassInstances(OntResource clss, OntModelProvider context) {
		ArrayList flags = new ArrayList();
		for( Iterator it = clss.listInstances(); it.hasNext();) {
			OntResource ident = (OntResource)it.next();
			String comment = label(ident);
			if(comment != null) {
				flags.add( new ClassInstance(symbol(ident), symbol(clss), comment, context));
			}
		}
		return toArray(flags);
	}
	
	public static BooleanModel[] findAnnotations(FrontsNode seed, FrontsNode annot, OntModelProvider context) {
		OntModel model = context.getModel();
		if( model == null )
			return BooleanModel.EMPTY_FLAGS;
		
		OntResource clss = model.createResource(seed.asNode());
		if(! clss.isClass())
			return BooleanModel.EMPTY_FLAGS;

		ArrayList flags = new ArrayList();
		for( ResIterator it = clss.listInstances(); it.hasNext();) {
			OntResource ident = it.nextResource();
			String comment = label(ident);
			if(comment != null) {
				flags.add( new Annotation(symbol(ident), annot, comment, context));
			}
		}
		return toArray(flags);
	}
	
	private static BooleanModel[] toArray(Collection coll) {
		BooleanModel[] result = new BooleanModel[coll.size()];
		int ix = 0;
		for (Iterator it = coll.iterator(); it.hasNext();) {
			BooleanModel bm = (BooleanModel) it.next();
			result[ix++] = bm;
		}
		return result;
	}

	private static FrontsNode symbol(OntResource ident) {
		return ResourceFactory.createResource(ident.getURI());
	}

	private static String label(OntResource ident) {
		String comment = ident.getComment();
		if( comment == null)
			comment = ident.getLabel();
		if( comment == null && ident.isURIResource())
			comment = ident.getLocalName();
		return comment;
	}
}
