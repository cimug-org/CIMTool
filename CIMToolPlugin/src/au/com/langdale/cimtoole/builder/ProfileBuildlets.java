/*
 * This software is Copyright 2005,2006,2007,2008 Langdale Consultants. Langdale
 * Consultants can be contacted at: http://www.langdale.com.au
 */
package au.com.langdale.cimtoole.builder;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.Collections;

import javax.xml.transform.Source;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import com.hp.hpl.jena.vocabulary.RDF;

import au.com.langdale.cimtoole.CIMToolPlugin;
import au.com.langdale.cimtoole.project.Cache;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.registries.ProfileBuildletConfigUtils;
import au.com.langdale.cimtoole.registries.ProfileBuildletRegistry;
import au.com.langdale.jena.OntModelProvider;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.Resource;
import au.com.langdale.kena.ResourceFactory;
import au.com.langdale.profiles.MESSAGE;
import au.com.langdale.profiles.OWLGenerator;
import au.com.langdale.profiles.ProfileModel;
import au.com.langdale.profiles.ProfileSerializer;
import au.com.langdale.profiles.RDFSBasedGenerator;
import au.com.langdale.profiles.RDFSGenerator;
import au.com.langdale.profiles.SchemaMerger;
import au.com.langdale.ui.binding.BooleanModel;
import au.com.langdale.workspace.ResourceOutputStream;
import au.com.langdale.xmi.NamespacePrefixes;

/**
 * A series of <code>Buildlet</code>s for building profile artifacts.
 */
public class ProfileBuildlets extends Task {
	private static final Logger log = LoggerFactory.getLogger(ProfileBuildlets.class);

	private static ProfileBuildlet[] availableBuildlets;

	
	/**
	 * Buildlet for a profile artifact.
	 * 
	 * Each type of profile buildlet is characterised by a specific file type
	 * and a flag in the profile that enables it.
	 */
	public abstract static class ProfileBuildlet extends Buildlet {

		private String ext;

		protected ProfileBuildlet(String fileType) {
			ext = fileType;
		}

		@Override
		protected Collection getOutputs(IResource file) throws CoreException {
			if (isProfile(file))
				return Collections.singletonList(getRelated(file, getFileExt()));
			else
				return Collections.EMPTY_LIST;
		}

		public BooleanModel getFlag(final OntModelProvider context) {
			return new BooleanModel() {

				public boolean isTrue() {
					OntModel model = context.getModel();
					return model != null && isFlagged(model);
				}

				public void setTrue(boolean flag) {
					OntModel model = context.getModel();
					if (model != null)
						setFlagged(model, flag);
				}

				@Override
				public String toString() {
					return "Builder for " + getDisplayDescription();
				}
			};
		}

		public Resource getIdentifier() {
			return ResourceFactory.createResource(NS + getFileExt());
		}

		public String getFileExt() {
			return ext;
		}

		/**
		 * We want what is displayed in the 'Profile Summary' tab's builder list
		 * box to be overridable. For the purposes of backwards compatability this 
		 * default implementation should not be changed. However, it may be overridden 
		 * for any subtypes of the ProfileBuildlet class.
		 */
		public String getDisplayDescription() {
			StringBuffer descr = new StringBuffer();
			descr.append(getFileExt());
			descr.append("  (.").append(getFileExt()).append(")");
			return descr.toString();
		}

		public boolean isFlagged(IFile file) throws CoreException {
			Cache cache = CIMToolPlugin.getCache();
			OntModel model = cache.getOntologyWait(file);
			return model != null && isFlagged(model);
		}

		public boolean isFlagged(OntModel model) {
			return model.contains(getIdentifier(), RDF.type, MESSAGE.Flag);
		}

		public void setFlagged(OntModel model, boolean flag) {
			if (flag)
				model.add(getIdentifier(), RDF.type, MESSAGE.Flag);
			else
				model.remove(getIdentifier(), RDF.type, MESSAGE.Flag);
		}

		@Override
		public void run(IFile result, boolean cleanup, IProgressMonitor monitor) throws CoreException {
			IFile file = getRelated(result, "owl");
			if (cleanup || !file.exists() || !isFlagged(file))
				clean(result, monitor);
			else if (hasBaseSchemaErrors(file))
				// Without a valid base CIM schema the output would have no ontology URI,
				// so nothing is built and the existing output is left as it is. The
				// problem is shown as markers on the schema files (issue #391).
				return;
			else
				build(result, monitor);
		}

		/**
		 * Returns true if the project's schema files have no usable base CIM schema.
		 */
		protected static boolean hasBaseSchemaErrors(IFile profile) throws CoreException {
			IFolder schema = getSchemaFolder(profile.getProject());
			SchemaMerger.Result merge = CIMToolPlugin.getCache().getSchemaMergeWait(schema);
			return merge != null && merge.hasErrors();
		}

	}

	/**
	 * Buildlet that merely outputs the profile in a different language.
	 */
	public static class CopyBuildlet extends ProfileBuildlet {
		private String format;

		public CopyBuildlet(String format, String ext) {
			super(ext);
			this.format = format;
		}

		@Override
		protected void build(IFile result, IProgressMonitor monitor) throws CoreException {
			IFile file = getRelated(result, "owl");
			OntModel model = getProfileModel(file);
			writeOntology(result, model, format, monitor);
		}

	}

	/**
	 * A type of buildlet for generating artifacts that are produced by an XSLT
	 * transform. The class may further be subclassed to provide additional
	 * functionality based on the types of output produced (e.g. an XSD schema,
	 * a JSON schema, etc.) or it may be used as is.
	 */
	public static class TransformBuildlet extends ProfileBuildlet {

		private String style;
		private DateTime datetime;
		private String includesFile;
		
		public TransformBuildlet(String style, String ext) {
			super(ext);
			this.style = style;
			this.datetime = DateTime.now(DateTimeZone.UTC);
		}
		
		public TransformBuildlet(String style, String ext, String includesFile) {
			super(ext);
			this.style = style;
			this.datetime = DateTime.now(DateTimeZone.UTC);
			this.includesFile = includesFile;
		}
		
		public TransformBuildlet(String style, String ext, DateTime datetime) {
			super(ext);
			this.style = style;
			this.datetime = (datetime == null ? DateTime.now(DateTimeZone.UTC) : datetime);
		}
		
		public TransformBuildlet(String style, String ext, DateTime datetime, String includesFile) {
			super(ext);
			this.style = style;
			this.datetime = (datetime == null ? DateTime.now(DateTimeZone.UTC) : datetime);
			this.includesFile = includesFile;
		}
		
		@Override
		protected Collection getOutputs(IResource file) throws CoreException {
			if (isProfile(file) || isRuleSet(file, style + "-xslt") && isProfile(getRelated(file, "owl")))
				return Collections.singletonList(getRelated(file, getFileExt()));
			else
				return Collections.EMPTY_LIST;
		}
		
		protected void setupPostProcessors(ProfileSerializer serializer) throws TransformerConfigurationException {
		}
		
		@Override
		protected void build(IFile result, IProgressMonitor monitor) throws CoreException {
			IFile file = getRelated(result, "owl");
			ProfileModel tree = getMessageModel(file);
			ProfileSerializer serializer = new ProfileSerializer(tree);
			try {
				String fileName = result.getName().substring(0, result.getName().indexOf('.'));
				serializer.setFileName(fileName);
				serializer.setBaseURI(tree.getNamespace());
				serializer.setOntologyURI(tree.getOntologyNamespace());
				
				// Set available copyright headers for use during profile generation.
				serializer.setCopyrightMultiLine(Info.getMultiLineCopyrightText(file.getProject()));
				serializer.setCopyrightSingleLine(Info.getSingleLineCopyrightText(file.getProject()));

				// Set builder specific preferences passed to the serializer as parameters.
				serializer.setBuilderParameters(Info.getBuilderParameters(result));
				serializer.setNamespacePrefixesBuilderParameter(Info.getNamespacePrefixesBuilderParameter(tree.getNsPrefixMap()));
			
				// TODO: make this better
				serializer.setVersion("Beta");

				IFile local = getRelated(result, style + "-xslt");
				if (local.exists()) {
					serializer.setErrorHandler(CIMBuilder.createErrorHandler(local));
					serializer.setStyleSheet(local.getContents(), null);
				} else {
					InputStream is = null;
					try {
						/**
						 * We attempt to first load in any custom XSLT transform
						 * builders. If is == null means that none are available  
						 * at which point we "fallback" to an alternate invocation 
						 * to setStyleSheet(style) method.
						 */
						is = ProfileBuildletConfigUtils.getTransformBuildletInputStream(style);
						if (is != null) {
							serializer.setStyleSheet(is, null);
						} else {
							serializer.setStyleSheet(style);
						}
					} catch (Exception e) {
						/**
						 * Exception thrown so we attempt to perform a call to
						 * setStyleSheet(style) which will attempt to load and set 
						 * an XSL file packaged within the CIMUtil bundled jar.
						 */
						serializer.setStyleSheet(style);
					}
				}
				
				setupPostProcessors(serializer);
				
			} catch (TransformerConfigurationException e) {
				error("error parsing XSLT script", e);
			}

			try {
				ResourceOutputStream ostream = new ResourceOutputStream(result, monitor, false, true);
				serializer.write(ostream);
				ostream.close();
			} catch (TransformerException e) {
				error("error transforming profile", e);
			} catch (IOException e) {
				error("error writing output", e);
			}
		}

		public String getStyle() {
			return style;
		}

		protected void setStyle(String style) {
			this.style = style;
		}

		/**
		 * We override the getDisplayDescription() method as we have a slightly
		 * different way to derive the description for TransformBuildlets.
		 */
		public String getDisplayDescription() {
			StringBuffer descr = new StringBuffer();

			descr.append(getStyle() != null ? getStyle() : getFileExt());
			descr.append("  (.").append(getFileExt()).append(")");

			return descr.toString();
		}

		@Override
		public String toString() {
			return "Builder for " + getDisplayDescription();
		}

		@Override
		public int hashCode() {
			final int prime = 31;
			int result = 1;
			result = prime * result + ((style == null) ? 0 : style.hashCode());
			return result;
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj)
				return true;
			if (obj == null)
				return false;
			if (getClass() != obj.getClass())
				return false;
			TransformBuildlet other = (TransformBuildlet) obj;
			if (style == null) {
				if (other.style != null)
					return false;
			} else if (!style.equals(other.style))
				return false;
			return true;
		}

		public DateTime getDateTimeCreated() {
			return this.datetime;
		}

		public String getIncludesFile() {
			return this.includesFile;
		}

	}

	/**
	 * Buildlet for XML Schema profiles.
	 * 
	 * The basic XSLT transform is followed by XML Schema validation.
	 */
	public static class XSDBuildlet extends TransformBuildlet {

		public XSDBuildlet(String style, String ext) {
			super(style, ext);
		}
		
		public XSDBuildlet(String style, String ext, String includesFile) {
			super(style, ext, includesFile);
		}

		public XSDBuildlet(String style, String ext, DateTime datetime) {
			super(style, ext, datetime);
		}
		
		public XSDBuildlet(String style, String ext, DateTime datetime, String includesFile) {
			super(style, ext, datetime, includesFile);
		}

		@Override
		protected void build(IFile result, IProgressMonitor monitor) throws CoreException {
			super.build(result, monitor);
			SchemaFactory parser = SchemaFactory.newInstance("http://www.w3.org/2001/XMLSchema");
			parser.setErrorHandler(CIMBuilder.createErrorHandler(result));
			Source source = new StreamSource(result.getContents());
			try {
				parser.newSchema(source);
			} catch (SAXException e) {
				throw error("error validating generated schema", e);
			}
		}
	}

	/**
	 * Buildlet for java artifacts.
	 */
	public static class TextBuildlet extends TransformBuildlet {

		public TextBuildlet(String style, String ext) {
			super(style, ext);
		}
		
		public TextBuildlet(String style, String ext, String includesFile) {
			super(style, ext, includesFile);
		}

		public TextBuildlet(String style, String ext, DateTime datetime) {
			super(style, ext, datetime);
		}
		
		public TextBuildlet(String style, String ext, DateTime datetime, String includesFile) {
			super(style, ext, datetime, includesFile);
		}

		@Override
		protected void setupPostProcessors(ProfileSerializer serializer) throws TransformerConfigurationException {
			serializer.addStyleSheet("indent");
		}
	}

	/**
	 * Buildlet for AsciiDoc document artifacts. Behaves identically to
	 * {@link TextBuildlet} in all respects except post-processing stylesheet
	 * selection. The indent-asciidoc.xsl stylesheet is applied instead of
	 * indent.xsl so that authored whitespace in AsciiDoc documentation (marked
	 * xml:space="preserve" by ProfileSerializer.emitAsciiDoc()) is preserved
	 * verbatim in the generated artifacts. See defect #288.
	 */
	public static class AsciiDocBuildlet extends TextBuildlet {

		public AsciiDocBuildlet(String style, String ext) {
			super(style, ext);
		}

		public AsciiDocBuildlet(String style, String ext, String includesFile) {
			super(style, ext, includesFile);
		}

		public AsciiDocBuildlet(String style, String ext, DateTime datetime) {
			super(style, ext, datetime);
		}

		public AsciiDocBuildlet(String style, String ext, DateTime datetime, String includesFile) {
			super(style, ext, datetime, includesFile);
		}

		@Override
		protected void setupPostProcessors(ProfileSerializer serializer) throws TransformerConfigurationException {
			serializer.addStyleSheet("indent-asciidoc");
		}

		/**
		 * Generated AsciiDoc references its diagrams through {profilesdir} (issue
		 * #291), so the Profiles folder's Asciidoctor editor configuration is ensured
		 * before each build. This covers projects that reach this release without the
		 * New Project or Import CIMTool Projects wizards, such as an existing workspace
		 * opened by a newer CIMTool, a generic Eclipse import, or a Git clone where the
		 * hidden configuration file is not under version control.
		 */
		@Override
		protected void build(IFile result, IProgressMonitor monitor) throws CoreException {
			ensureProfilesAsciiDoctorConfigFile(result.getProject()).run(monitor);
			super.build(result, monitor);
		}
	}

	/**
	 * Buildlet for profile artifacts that are related to the simplified RDFS
	 * representation.
	 */
	public static abstract class RDFSBasedBuildlet extends ProfileBuildlet {
		private String lang;
		protected boolean withInverses;

		protected RDFSBasedBuildlet(String lang, String fileType, boolean withInverses) {
			super(fileType);
			this.lang = lang;
			this.withInverses = withInverses;
		}

		@Override
		protected void build(IFile result, IProgressMonitor monitor) throws CoreException {
			IFile file = getRelated(result, "owl");
			boolean preserveNS = getPreferenceOption(PRESERVE_NAMESPACES);

			OntModel profileModel = getProfileModel(file);
			OntModel backgroundModel = getBackgroundModel(file);
			RDFSBasedGenerator generator = getGenerator(profileModel, backgroundModel, preserveNS);
			generator.run();
			OntModel resultModel = generator.getResult();
			log.debug("Generated ontology size: {}", resultModel.size());
			NamespacePrefixes.addToModel(resultModel,
					NamespacePrefixes.getPrefixToNamespaceMap(file.getProject().getName()));

			Task.write(resultModel, generator.getOntURI(), true, result, lang, monitor);
			result.setDerived(true);
		}

		protected abstract RDFSBasedGenerator getGenerator(OntModel profileModel, OntModel backgroundModel,
				boolean preserveNS) throws CoreException;
	}

	/**
	 * Buildlet for the simple OWL representation of the profile.
	 */
	public static class SimpleOWLBuildlet extends RDFSBasedBuildlet {
		public SimpleOWLBuildlet(String lang, String fileType, boolean withInverses) {
			super(lang, fileType, withInverses);
		}

		@Override
		protected RDFSBasedGenerator getGenerator(OntModel profileModel, OntModel backgroundModel, boolean preserveNS)
				throws CoreException {
			return new OWLGenerator(profileModel, backgroundModel, preserveNS, withInverses);
		}
	}

	/**
	 * Buildlet for a profile in the original IEC RDFS language.
	 */
	public static class LegacyRDFSBuildlet extends RDFSBasedBuildlet {
		public LegacyRDFSBuildlet(String lang, String fileType, boolean withInverses) {
			super(lang, fileType, withInverses);
		}

		@Override
		protected RDFSBasedGenerator getGenerator(OntModel profileModel, OntModel backgroundModel, boolean preserveNS)
				throws CoreException {
			return new RDFSGenerator(profileModel, backgroundModel, preserveNS, withInverses);
		}
	}

	public static void reload() {
		availableBuildlets = null;
	}

	public static BooleanModel[] getAvailable(OntModelProvider context) {
		ProfileBuildlet[] buildlets = getAvailable();

		BooleanModel[] flags = new BooleanModel[buildlets.length];
		for (int ix = 0; ix < buildlets.length; ix++)
			flags[ix] = buildlets[ix].getFlag(context);

		return flags;
	}

	/**
	 * @return: a list of all profile buildlets.
	 */
	private static ProfileBuildlet[] getAvailable() {
		if (availableBuildlets == null) {

			ProfileBuildlet[] defaultBuildlets = new ProfileBuildlet[] { //
			new TransformBuildlet(null, "xml"), //
					new SimpleOWLBuildlet(Format.RDF_XML.toFormat(), "simple-flat-owl", false), //
					new SimpleOWLBuildlet(Format.RDF_XML_ABBREV.toFormat(), "simple-owl", false), //
					new LegacyRDFSBuildlet(Format.RDF_XML.toFormat(), "legacy-rdfs", false), // Replaced by an XSLT equivalent
					new SimpleOWLBuildlet(Format.RDF_XML.toFormat(), "simple-flat-owl-augmented", true), //
					new SimpleOWLBuildlet(Format.RDF_XML_ABBREV.toFormat(), "simple-owl-augmented", true), //
					new LegacyRDFSBuildlet(Format.RDF_XML.toFormat(), "legacy-rdfs-augmented", true), // Replaced by an XSLT equivalent
					new CopyBuildlet(Format.TURTLE.toFormat(), "ttl") //
			};

			ProfileBuildlet[] registered = ProfileBuildletRegistry.INSTANCE.getBuildlets();

			if (registered.length > 0) {
				ProfileBuildlet[] combined = new ProfileBuildlet[defaultBuildlets.length + registered.length];
				System.arraycopy(defaultBuildlets, 0, combined, 0, defaultBuildlets.length);
				System.arraycopy(registered, 0, combined, defaultBuildlets.length, registered.length);
				availableBuildlets = combined;
			} else
				availableBuildlets = defaultBuildlets;

		}

		return availableBuildlets;
	}
}