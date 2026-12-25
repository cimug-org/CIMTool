/*
 * This software is Copyright 2005,2006,2007,2008 Langdale Consultants.
 * Langdale Consultants can be contacted at: http://www.langdale.com.au
 */
package au.com.langdale.profiles;

import au.com.langdale.jena.JenaTreeModelBase;
import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.profiles.ProfileClass.PropertyInfo;
import au.com.langdale.profiles.ProfileModel.CatalogNode;
import au.com.langdale.profiles.ProfileModel.EnvelopeNode;
import au.com.langdale.profiles.ProfileModel.EnvelopeNode.MessageNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode.ElementNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode.ElementNode.SubTypeNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode.EnumValueNode;
import au.com.langdale.profiles.ProfileModel.NaturalNode.SuperTypeNode;
import au.com.langdale.profiles.ProfileModel.ProfileNode;
import au.com.langdale.profiles.ProfileModel.TypeNode;
import au.com.langdale.sax.AbstractReader;
import au.com.langdale.saxon.functions.NewUUIDFunction;
import au.com.langdale.saxon.functions.UUIDFromKeyFunction;
import au.com.langdale.util.NamespaceUtils;
import au.com.langdale.xmi.ShadowClassUtils;
import au.com.langdale.xmi.UML;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.xml.transform.ErrorListener;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Result;
import javax.xml.transform.Source;
import javax.xml.transform.SourceLocator;
import javax.xml.transform.Templates;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMResult;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import com.hp.hpl.jena.vocabulary.RDFS;
import com.hp.hpl.jena.vocabulary.XSD;

/**
 * Convert a message model to XML. The form of the XML is designed to be easily
 * transformed to specific schemas in any schema language.
 * 
 * A MessageSerializer is a SAX XMLReader. Calling parse(InputSource) causes it
 * to emit SAX events representing a message definition.
 * 
 * However, the write() method is a more convenient way to generate XML to a
 * file.
 * 
 * If setStylesheet() is called before write, the output is transformed into a
 * schema according to the given templates.
 */
public class ProfileSerializer extends AbstractReader {
	private static final Logger log = LoggerFactory.getLogger(ProfileSerializer.class);

	public static final String XSDGEN = "http://langdale.com.au/2005/xsdgen";

	/**
	 * Saxon is created directly rather than through
	 * {@link TransformerFactory#newInstance()}, which locates an implementation
	 * through the thread's context class loader. Under OSGi a thread can carry a
	 * context class loader that cannot see the Saxon library bundled in CIMUtil,
	 * and the JDK's own implementation would then be returned. Saxon is required in
	 * every case, since its extension functions are registered on it.
	 */
	TransformerFactory factory = new net.sf.saxon.TransformerFactoryImpl();
	private List<Templates> templates = new ArrayList();
	private final String xsd = XSD.anyURI.getNameSpace();
	private JenaTreeModelBase model;

	// Each instance of a ProfileSerializer that is executed
	private SortedMap<String, OntResource> packages = new TreeMap<String, OntResource>();

	/** The following are parameters to be passed into XSLT builders */
	private String fileName = "";
	private String baseURI = "";
	private String ontologyURI = "";
	private String schemaNamespace = NamespaceUtils.namespaceFor(ontologyURI);
	private String version = "";
	private String copyrightMultiLine = "";
	private String copyrightSingleLine = "";
	// Builder specific parameters...
	private String builderParameters = "";
	private String namespacePrefixesBuilderParameter = "";

	// Error handling for XSLT transformations
	private ErrorListener transformErrorListener;
	private boolean transformationErrors = false;

	private TreeSet primitivesDeferred = new TreeSet<OntResource>(new Comparator<OntResource>() {
		@Override
		public int compare(OntResource o1, OntResource o2) {
			return o1.getURI().compareTo(o2.getURI());
		}
	});

	private TreeSet cimDatatypesDeferred = new TreeSet<OntResource>(new Comparator<OntResource>() {
		@Override
		public int compare(OntResource o1, OntResource o2) {
			return o1.getURI().compareTo(o2.getURI());
		}
	});

	/**
	 * Construct a serializer for the given MessageModel.
	 */
	public ProfileSerializer(ProfileModel model) {
		this.model = model;
		registerExtensionFunctions();
	}

	final protected void registerExtensionFunctions() {
		net.sf.saxon.Configuration config = ((net.sf.saxon.TransformerFactoryImpl) factory).getConfiguration();
		config.registerExtensionFunction(new NewUUIDFunction());
		config.registerExtensionFunction(new UUIDFromKeyFunction());
	}

	/**
	 * A URI that is passed as the baseURI attribute of the root element and is
	 * generally used to establish a namespace for the generated schema.
	 */
	public String getBaseURI() {
		return baseURI;
	}

	/**
	 * Set the base URI (see above).
	 */
	public void setBaseURI(String baseURI) {
		this.baseURI = baseURI;
	}

	/**
	 * A URI that is passed as the onotologyURI attribute of the root element of the
	 * ontology from which the profile model was derived from. This is generally
	 * used to establish an xml:base URI that may be necessary for RDF-based schema
	 * that may be generated.
	 */
	public String getOntologyURI() {
		return ontologyURI;
	}

	/**
	 * Set the ontologies base URI (see above), and with it the schema namespace.
	 */
	public void setOntologyURI(String ontologyURI) {
		if (ontologyURI != null) {
			this.ontologyURI = ontologyURI;
			this.schemaNamespace = NamespaceUtils.namespaceFor(ontologyURI);
		}
	}

	/**
	 * The namespace of the schema's own terms, derived from the ontology URI:
	 * {@code http://x/y#} for {@code http://x/y}, and {@code http://x/y/} for
	 * {@code http://x/y/}. It is passed to the builders both as the
	 * schemaNamespace parameter and as the schemaNamespace attribute of the root
	 * element. A builder uses it in place of adding a "#" to the ontology URI,
	 * which is wrong for a slash namespace. Without an ontology URI it is "#".
	 */
	public String getSchemaNamespace() {
		return schemaNamespace;
	}

	/**
	 * A single-line copyright template that includes an embedded ${year} variable.
	 * The copyright template is passed to the serializer as an attribute named
	 * "coyright-single-line" therefore making it available to any XSLT builder for
	 * use as the copyright notice within the output generated by the builder. The
	 * template should contain a ${year} variable within it to be substituted with
	 * the current year during profile serialization. This is intended for use by
	 * any XSLT builder that required a single lined copyright as opposed to a
	 * multi-line copyright.
	 */
	public String getCopyrightSingleLine() {
		return copyrightSingleLine;
	}

	/**
	 * Set the single line copyright notice (see above).
	 */
	public void setCopyrightSingleLine(String copyrightSingleLine) {
		this.copyrightSingleLine = CopyrightTemplates.fillYear(copyrightSingleLine);
	}

	/**
	 * A multi-line copyright template that includes an embedded ${year} variable.
	 * The copyright template is passed to the serializer as an attribute named
	 * "copyright" therefore making it available to any XSLT builder for use as the
	 * copyright notice within the output generated by the builder. The template
	 * should contain a ${year} variable within it to be substituted with the
	 * current year during profile serialization.
	 */
	public String getCopyrightMultiLine() {
		return copyrightMultiLine;
	}

	/**
	 * Set the base URI (see above).
	 */
	public void setCopyrightMultiLine(String copyright) {
		this.copyrightMultiLine = CopyrightTemplates.fillYear(copyright);
	}

	/**
	 * Install a stylesheet to transform the abstract message definition to a
	 * schema.
	 */
	public void setStyleSheet(InputStream s, String base) throws TransformerConfigurationException {
		templates.clear();
		addStyleSheet(s, base);
	}

	/**
	 * Install a stylesheet to apply after any previously installed stylesheets.
	 */
	public void addStyleSheet(InputStream s, String base) throws TransformerConfigurationException {
		templates.add(factory.newTemplates(new StreamSource(s, base)));
	}

	/**
	 * Install a stylesheet from the standard set. Use null for no stylesheet.
	 * 
	 * When the name is null it indicates that no stylesheets are to be applied. In
	 * this scenario the output of a call to the ProfileSerializer's write() method
	 * will simply be the output of CIMTool's internal message model as a formatted
	 * XML document. Therefore, any existing templates are "cleared" and only the
	 * "indent-xml.xsl" stylesheet will be applied in order to format the XML when
	 * written out. This stylesheet is for internal purposes only.
	 */
	public void setStyleSheet(String name) throws TransformerConfigurationException {
		if (name == null) {
			templates.clear();
			setStyleSheet(getClass().getResourceAsStream("indent-xml.xsl"), null);
		} else {
			setStyleSheet(standardStyleSheet(name), null);
		}
	}

	/**
	 * Install a stylesheet to apply after any previously installed stylesheets.
	 */
	public void addStyleSheet(String name) throws TransformerConfigurationException {
		if (name != null)
			addStyleSheet(standardStyleSheet(name), "");
	}

	/**
	 * Opens a stylesheet from the standard set.
	 *
	 * @throws TransformerConfigurationException naming the builder, if the
	 *                                           standard set has no stylesheet of
	 *                                           that name
	 */
	private InputStream standardStyleSheet(String name) throws TransformerConfigurationException {
		InputStream stylesheet = getClass().getResourceAsStream(name + ".xsl");
		if (stylesheet == null)
			throw new TransformerConfigurationException("No stylesheet found for builder '" + name + "'");
		return stylesheet;
	}

	/**
	 * Install a standard SAX ErrorHandler for errors in the stylesheet. This will
	 * be wrapped in the ErrorListener required by the transform framework.
	 */
	@Override
	public void setErrorHandler(final ErrorHandler errors) {
		ErrorListener listener = new ErrorListener() {

			public void error(TransformerException ex) throws TransformerException {
				try {
					errors.error(convert(ex));
				} catch (SAXException e) {
					throw convert(e);
				}
			}

			public void warning(TransformerException ex) throws TransformerException {
				try {
					errors.warning(convert(ex));
				} catch (SAXException e) {
					throw convert(e);
				}
			}

			public void fatalError(TransformerException ex) throws TransformerException {
				try {
					errors.fatalError(convert(ex));
				} catch (SAXException e) {
					throw convert(e);
				}
			}

			private SAXParseException convert(TransformerException ex) {
				Throwable cause = ex.getCause();
				if (cause instanceof SAXParseException)
					return (SAXParseException) cause;

				SourceLocator loc = ex.getLocator();
				if (loc != null)
					return new SAXParseException(ex.getMessage(), loc.getPublicId(), loc.getSystemId(),
							loc.getLineNumber(), loc.getColumnNumber());

				return new SAXParseException(ex.getMessage(), "", "", 0, 0);
			}

			private TransformerException convert(SAXException ex) {
				return new TransformerException(ex.getMessage(), ex);
			}
		};

		factory.setErrorListener(listener);
	}

	/**
	 * Enable console error output for XSLT transformations.
	 * 
	 * <p>
	 * This method configures the serializer to output XSLT transformation errors
	 * directly to the console (stdout for warnings, stderr for errors). It also
	 * tracks whether any errors occurred, which can be checked via
	 * {@link #hasTransformationErrors()}.
	 * </p>
	 * 
	 * <h3>CLI Usage:</h3>
	 * <p>
	 * This method is intended for command-line interface (CLI) usage where errors
	 * should be reported directly to the console. Call this method once after
	 * creating the serializer and before calling {@link #write(OutputStream)}.
	 * </p>
	 * 
	 * <pre>
	 * ProfileSerializer serializer = new ProfileSerializer(model);
	 * serializer.enableConsoleErrorOutput();
	 * // ... set parameters ...
	 * serializer.write(outputStream);
	 * if (serializer.hasTransformationErrors()) {
	 * 	// Handle error condition
	 * }
	 * </pre>
	 * 
	 * <h3>Eclipse UI Usage:</h3>
	 * <p>
	 * For the Eclipse UI, this method should generally NOT be called. Instead, use
	 * {@link #setErrorHandler(ErrorHandler)} to integrate with Eclipse's error
	 * reporting mechanisms, or let errors propagate as exceptions to be handled by
	 * the Eclipse workbench.
	 * </p>
	 * 
	 * @see #hasTransformationErrors()
	 * @see #resetTransformationErrors()
	 * @see #setTransformErrorListener(ErrorListener)
	 */
	public void enableConsoleErrorOutput() {
		this.transformErrorListener = new ErrorListener() {
			@Override
			public void warning(TransformerException e) throws TransformerException {
				log.warn("XSLT Warning: {}", formatException(e));
			}

			@Override
			public void error(TransformerException e) throws TransformerException {
				log.error("XSLT Error: {}", formatException(e));
				transformationErrors = true;
			}

			@Override
			public void fatalError(TransformerException e) throws TransformerException {
				log.error("XSLT Fatal Error: {}", formatException(e));
				transformationErrors = true;
				throw e;
			}

			private String formatException(TransformerException e) {
				SourceLocator loc = e.getLocator();
				if (loc != null) {
					return String.format("[%s line %d col %d] %s",
							loc.getSystemId() != null ? loc.getSystemId() : "unknown", loc.getLineNumber(),
							loc.getColumnNumber(), e.getMessage());
				}
				return e.getMessage();
			}
		};
	}

	/**
	 * Set a custom ErrorListener for XSLT transformations.
	 * 
	 * <p>
	 * This method allows setting a custom {@link ErrorListener} implementation for
	 * more fine-grained control over error handling during XSLT transformations.
	 * The listener will be applied to each transformer created during
	 * {@link #write(OutputStream)}.
	 * </p>
	 * 
	 * <h3>CLI Usage:</h3>
	 * <p>
	 * For typical CLI usage, prefer {@link #enableConsoleErrorOutput()} which
	 * provides a pre-configured listener that writes to stdout/stderr.
	 * </p>
	 * 
	 * <h3>Eclipse UI Usage:</h3>
	 * <p>
	 * For Eclipse UI integration, a custom listener can be provided that routes
	 * errors to Eclipse's logging or problem view mechanisms.
	 * </p>
	 * 
	 * @param listener the error listener to use, or null to disable custom error
	 *                 handling
	 * @see #enableConsoleErrorOutput()
	 */
	public void setTransformErrorListener(ErrorListener listener) {
		this.transformErrorListener = listener;
	}

	/**
	 * Check whether any XSLT transformation errors occurred.
	 * 
	 * <p>
	 * This method returns true if any errors (non-fatal or fatal) were reported
	 * during the most recent {@link #write(OutputStream)} call when using
	 * {@link #enableConsoleErrorOutput()}.
	 * </p>
	 * 
	 * <h3>CLI Usage:</h3>
	 * <p>
	 * After calling {@link #write(OutputStream)}, check this method to determine if
	 * the CLI should exit with an error code:
	 * </p>
	 * 
	 * <pre>
	 * serializer.write(outputStream);
	 * if (serializer.hasTransformationErrors()) {
	 * 	throw new TransformerException("Transformation completed with errors");
	 * }
	 * </pre>
	 * 
	 * <h3>Eclipse UI Usage:</h3>
	 * <p>
	 * For Eclipse UI, this method is typically not needed as errors are handled via
	 * the error handler or thrown as exceptions.
	 * </p>
	 * 
	 * @return true if transformation errors occurred, false otherwise
	 * @see #enableConsoleErrorOutput()
	 * @see #resetTransformationErrors()
	 */
	public boolean hasTransformationErrors() {
		return transformationErrors;
	}

	/**
	 * Reset the transformation errors flag.
	 * 
	 * <p>
	 * Call this method to reset the error tracking state before reusing a
	 * serializer instance for multiple transformations.
	 * </p>
	 * 
	 * <h3>CLI Usage:</h3>
	 * <p>
	 * When processing multiple profiles in a loop with the same serializer
	 * instance, call this method before each transformation to ensure accurate
	 * error tracking per transformation.
	 * </p>
	 * 
	 * <h3>Eclipse UI Usage:</h3>
	 * <p>
	 * Generally not needed for Eclipse UI as serializers are typically created
	 * fresh for each build operation.
	 * </p>
	 * 
	 * @see #hasTransformationErrors()
	 * @see #enableConsoleErrorOutput()
	 */
	public void resetTransformationErrors() {
		this.transformationErrors = false;
	}

	/**
	 * Generate a schema from the message definition and write it to the given
	 * stream.
	 */
	@Override
	public void write(OutputStream ostream) throws TransformerException {
		Transformer[] tx;
		if (!templates.isEmpty()) {
			tx = new Transformer[templates.size()];
			for (int ix = 0; ix < templates.size(); ix++) {
				Transformer ti = templates.get(ix).newTransformer();
				ti.setOutputProperty(OutputKeys.ENCODING, "UTF-8"); // Added in CIMTool 2.3.0
				ti.setParameter("baseURI", baseURI);
				ti.setParameter("ontologyURI", ontologyURI);
				ti.setParameter("schemaNamespace", schemaNamespace);
				ti.setParameter("version", version);
				ti.setParameter("envelope", model.getRoot().getName());
				ti.setParameter("copyright", copyrightMultiLine);
				ti.setParameter("copyright-single-line", copyrightSingleLine);
				ti.setParameter("fileName", fileName);
				ti.setParameter("namespacePrefixes", this.namespacePrefixesBuilderParameter);
				/**
				 * The follow line sets any builder-specific parameters. These types of
				 * parameters are defined as preferences in CIMTool that have default values
				 * defined. Such parameters are further designed to be overridable via a
				 * PropertyPage accessed via the right mouse menu selected on a specific
				 * generated artifact and selecting the "Properties". For an example, refer to
				 * the PlantUML preferences/properties..
				 */
				ti.setParameter("builderParameters", this.builderParameters);
				// Apply error listener if configured (e.g., for CLI usage)
				if (transformErrorListener != null) {
					ti.setErrorListener(transformErrorListener);
				}
				tx[ix] = ti;
			}
		} else {
			Transformer t = factory.newTransformer();
			if (transformErrorListener != null) {
				t.setErrorListener(transformErrorListener);
			}
			tx = new Transformer[] { t };
		}

		Result result = new StreamResult(ostream);
		Source source = new SAXSource(this, new InputSource());
		for (int ix = 0; ix < tx.length - 1; ix++) {
			DOMResult inter = new DOMResult();
			tx[0].transform(source, inter);
			source = new DOMSource(inter.getNode());
		}
		tx[tx.length - 1].transform(source, result);
	}

	protected void emit() throws SAXException {
		emit(model.getRoot());
	}

	private void emitPackages(CatalogNode node, TreeSet<OntResource> cimDatatypes, TreeSet<OntResource> primitives)
			throws SAXException {
		Iterator it = node.iterator();
		while (it.hasNext()) {
			Node nextNode = (Node) it.next();
			if (nextNode instanceof TypeNode) {
				TypeNode typeNode = (TypeNode) nextNode;
				OntResource aPackage = typeNode.getPackage();
				while (aPackage != null) {
					if (!packages.containsKey(aPackage.getURI()))
						packages.put(aPackage.getURI(), aPackage);
					aPackage = aPackage.getIsDefinedBy();
				}
			}
		}
		//
		if (!cimDatatypes.isEmpty()) {
			it = cimDatatypes.descendingIterator();
			while (it.hasNext()) {
				OntResource cimDatatype = (OntResource) it.next();
				OntResource aPackage = cimDatatype.getIsDefinedBy();
				while (aPackage != null) {
					if (!packages.containsKey(aPackage.getURI()))
						packages.put(aPackage.getURI(), aPackage);
					aPackage = aPackage.getIsDefinedBy();
				}
			}
		}
		//
		if (!primitives.isEmpty()) {
			it = primitives.descendingIterator();
			while (it.hasNext()) {
				OntResource primitive = (OntResource) it.next();
				OntResource aPackage = primitive.getIsDefinedBy();
				while (aPackage != null) {
					if (!packages.containsKey(aPackage.getURI()))
						packages.put(aPackage.getURI(), aPackage);
					aPackage = aPackage.getIsDefinedBy();
				}
			}
		}
		//
		for (OntResource aPackage : packages.values()) {
			emitPackage(aPackage);
		}
	}

	private void emit(Node node) throws SAXException {
		if (node instanceof CatalogNode)
			emit((CatalogNode) node);
		else if (node instanceof EnvelopeNode)
			emit((EnvelopeNode) node);
		else if (node instanceof MessageNode)
			emit((MessageNode) node);
		else if (node instanceof TypeNode)
			emit((TypeNode) node);
		else if (node instanceof SuperTypeNode)
			emit((SuperTypeNode) node);
		else if (node instanceof ElementNode)
			emit((ElementNode) node);
		else if (node instanceof EnumValueNode)
			emit((EnumValueNode) node);
		else if (node instanceof SubTypeNode)
			emit((SubTypeNode) node);
		else if (node != null)
			emitChildren(node);
	}

	private void emitChildren(Node node) throws SAXException {
		Iterator it = node.iterator();
		while (it.hasNext()) {
			Node child = (Node) it.next();
			emit(child);
		}
	}

	private void emit(CatalogNode node) throws SAXException {
		Element elem = new Element("Catalog", MESSAGE.NS);
		elem.set("hideInDiagrams", (isHidden(node.getSubject()) ? Boolean.TRUE.toString() : Boolean.FALSE.toString()));
		elem.set("ontologyURI", ontologyURI);
		elem.set("schemaNamespace", schemaNamespace);
		elem.set("baseURI", baseURI);
		elem.set("xmlns:m", baseURI);
		elem.set("name", node.getName());
		emitNote(node);
		emitAsciiDoc(node);
		emitStereotypes(node.getSubject());
		emitChildren(node);

		Iterator it = cimDatatypesDeferred.iterator();
		while (it.hasNext()) {
			emitCIMDatatype((OntResource) it.next());
		}

		it = primitivesDeferred.iterator();
		while (it.hasNext()) {
			emitPrimitive((OntResource) it.next());
		}

		emitPackages(node, cimDatatypesDeferred, primitivesDeferred);
		elem.close();
	}

	private void emit(EnvelopeNode node) throws SAXException {
		Element elem = new Element("Message", MESSAGE.NS);
		elem.set("hideInDiagrams", (isHidden(node.getSubject()) ? Boolean.TRUE.toString() : Boolean.FALSE.toString()));
		elem.set("name", node.getName());
		emitChildren(node);
		elem.close();
	}

	/**
	 * Sets the {@code baseClass} attribute of an element that references a profile
	 * class, together with the {@code unresolved} attribute that accompanies every
	 * {@code baseClass}. When the schema does not declare the class the profile
	 * names, {@code baseClass} is that class rather than the {@code owl:Thing}
	 * sentinel, and {@code unresolved} is {@code true}.
	 */
	private void setBaseClass(Element elem, ProfileNode node) throws SAXException {
		OntResource unresolved = node.getProfile() != null ? node.getProfile().getUnresolvedBase() : null;
		elem.set("baseClass", (unresolved != null ? unresolved : node.getBaseClass()).getURI());
		elem.set("unresolved", Boolean.toString(unresolved != null));
	}

	/**
	 * Sets the {@code baseClass} attribute from a class taken directly from the
	 * schema, such as the range of a schema property, which is always resolved.
	 */
	private void setSchemaBaseClass(Element elem, OntResource schemaClass) throws SAXException {
		elem.set("baseClass", schemaClass.getURI());
		elem.set("unresolved", Boolean.FALSE.toString());
	}

	/**
	 * Sets the {@code baseClass} attribute from a class URI that the serializer
	 * builds itself rather than takes from the profile or the schema, such as the
	 * {@code UnitSymbol} and {@code UnitMultiplier} classes referenced by the
	 * {@code unit} and {@code multiplier} elements of a flattened CIMDatatype.
	 * Nothing guarantees that the schema declares such a class, so
	 * {@code unresolved} is {@code true} unless it does.
	 */
	private void setDeclaredBaseClass(Element elem, String classURI) throws SAXException {
		OntResource schemaClass = model.getOntModel() != null ? model.getOntModel().createResource(classURI) : null;
		elem.set("baseClass", classURI);
		elem.set("unresolved", Boolean.toString(schemaClass == null || !schemaClass.isClass()));
	}

	private void emit(SuperTypeNode node) throws SAXException {
		/** 
		 * A supertype whose own superclass chain leads back to the class being
		 * written closes a cycle. It is left out so that no builder receives a
		 * cyclic hierarchy. ProfileValidator reports the cycle.
		 */ 
		Node parent = node.getParent();
		if (parent instanceof NaturalNode) {
			OntResource subClass = ((NaturalNode) parent).getSubject();
			if (subClass != null && ProfileClass.superClassesLeadTo(node.getSubject(), subClass,
					node.getProfile().getNamespace()))
				return;
		}
		Element elem = new Element("SuperType");
		elem.set("name", node.getName());
		setBaseClass(elem, node);
		boolean isShadowExtension = ShadowClassUtils.isShadowClass(schemaNamespace, node.getBaseClass());
		elem.set("baseClassIsShadowExtension", Boolean.toString(isShadowExtension));
		elem.close();
	}

	private void emit(SubTypeNode node) throws SAXException {
		Element elem = select(node);
		elem.set("hideInDiagrams", (node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
				: Boolean.FALSE.toString()));
		elem.set("name", node.getName());
		if (node.getBase().hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(node.getBase().getString(UML.id)));
		elem.set("minOccurs", "1");
		elem.set("maxOccurs", "1");
		emitComment(node.getBaseClass().getComment(null));
		emitNote(node);
		emitAsciiDoc(node);
		emitStereotypes(node.getSubject());
		if (node.getSubject().isAnon()) {
			emitChildren(node);
		}
		elem.close();
	}

	private Element select(SubTypeNode node) throws SAXException {
		Element elem;
		boolean anon = node.getSubject().isAnon();
		if (node.isEnumerated()) {
			if (anon)
				elem = new Element("SimpleEnumerated");
			else
				elem = new Element("Enumerated");
		} else if (node.isCompound()) {
			if (anon)
				elem = new Element("SimpleCompound");
			else
				elem = new Element("Compound");
		} else {
			if (anon) {
				elem = new Element("Complex");
			} else {
				if (node.getParent() instanceof ElementNode && ((ElementNode) node.getParent()).isReference())
					elem = new Element("Reference");
				else
					elem = new Element("Instance");
			}
		}

		setBaseClass(elem, node);
		if (!anon) {
			elem.set("type", node.getName());
		}

		return elem;
	}

	private void emit(ElementNode node) throws SAXException {
		Element elem;

		if (node.isDatatype()) {
			OntResource range = node.getBaseProperty().getRange();
			if (range == null)
				range = model.getOntModel().createResource(XSD.xstring.asNode());
			if (range.hasProperty(UML.hasStereotype, UML.primitive)
					|| range.hasProperty(UML.hasStereotype, UML.constrainedprimitive)
					|| range.getNameSpace().equals(xsd)) {
				elem = new Element("Simple");
				elem.set("hideInDiagrams",
						(node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
								: Boolean.FALSE.toString()));
				elem.set("name", node.getName());
				elem.set("xstype", xstype(range));
				elem.set("dataType", range.getURI());
				String cimDatatype = range.getString(UML.cimdatatypeMapping);
				elem.set("cimDatatype", (cimDatatype != null ? cimDatatype : ""));
				primitivesDeferred.add(range);
			} else {
				elem = new Element("Domain");
				elem.set("hideInDiagrams",
						(node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
								: Boolean.FALSE.toString()));
				elem.set("name", node.getName());
				elem.set("type", range.getLocalName());
				elem.set("xstype", xstype(range));
				elem.set("dataType", range.getURI());
				cimDatatypesDeferred.add(range);
			}
			emit(node, elem);
		} else {
			int size = node.getChildren().size();

			if (size == 0) {
				OntResource range = node.getBaseProperty().getRange();
				elem = new Element("Reference");
				elem.set("hideInDiagrams",
						(node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
								: Boolean.FALSE.toString()));
				elem.set("name", node.getName());
				if (range != null && range.isURIResource()) {
					elem.set("type", range.getLocalName());
					setSchemaBaseClass(elem, range);
				}
				emit(node, elem);

				OntResource inverse = (node.getBaseProperty() != null ? node.getBaseProperty().getInverse() : null);
				if ((inverse != null) && (node.getProfile().getPropertyInfo(inverse) != null)) {
					elem.close(); // First, close "Reference"...
					elem = new Element("InverseReference");
					elem.set("hideInDiagrams",
							(node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
									: Boolean.FALSE.toString()));
					emitInverse(node, elem);
				}
			} else if (size == 1) {
				SubTypeNode child = (SubTypeNode) node.getChildren().get(0);
				elem = select(child);
				elem.set("hideInDiagrams",
						(node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
								: Boolean.FALSE.toString()));
				elem.set("name", node.getName());
				emit(node, elem);
				if (child.getSubject().isAnon()) {
					if (child.isEnumerated())
						emitCodeList(node, child);
					emitChildren(child);
				} else if (!child.isRestrictedClass()) {
					// If child is not an enumeration and not anonymous it indicates it is an
					// Instance or Reference element and an InverseInstance or InverseReference
					// must be created...
					OntResource inverse = (node.getBaseProperty() != null ? node.getBaseProperty().getInverse() : null);
					if ((inverse != null) && (node.getProfile().getPropertyInfo(inverse) != null)) {
						elem.close(); // First, close out the "Reference" or "Instance" element...
						if (child.getParent() instanceof ElementNode
								&& ((ElementNode) child.getParent()).isReference()) {
							elem = new Element("InverseReference");
						} else {
							elem = new Element("InverseInstance");
						}
						elem.set("hideInDiagrams",
								(node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
										: Boolean.FALSE.toString()));
						emitInverse(node, elem);
					}
				}
			} else {
				elem = new Element("Choice");
				emitChoice(node, elem);
				emitChildren(node);
			}
		}

		elem.close();
	}

	private void emitInverse(ElementNode node, Element elem) throws SAXException {
		OntResource inverse = (node.getBaseProperty() != null ? node.getBaseProperty().getInverse() : null);
		if (inverse != null) {
			if (inverse.getLabel() != null)
				elem.set("name", inverse.getLabel());
			elem.set("type", inverse.getRange().getLocalName());
			if (inverse.hasProperty(UML.id))
				elem.set("ea_guid", EAGuidUtils.fixEAGuid(inverse.getString(UML.id)));
			setSchemaBaseClass(elem, inverse.getRange());
			if (inverse.getURI() != null)
				elem.set("baseProperty", inverse.getURI());
			if (inverse.getDomain() != null)
				elem.set("basePropertyClass", inverse.getDomain().getURI());
			elem.set("inverseBaseProperty", node.getBaseProperty().getURI());
			if (node.getBaseProperty() != null && node.getBaseProperty().getDomain() != null) {
				elem.set("inverseBasePropertyClass", node.getBaseProperty().getDomain().getURI());
			}

			PropertyInfo info = node.getProfile().getPropertyInfo(inverse);
			if (!info.getProperty().isDatatypeProperty()) {
				int min = info.getMinCardinality();
				int max = info.getMaxCardinality();
				elem.set("minOccurs", ProfileModel.cardString(min));
				elem.set("maxOccurs", ProfileModel.cardString(max, "unbounded"));
			}

			emitComment(info.getProperty().getComment(null));
			emitStereotypes(info.getProperty());
		}
	}

	private void emit(ElementNode node, Element elem) throws SAXException {
		if (node.getBase().hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(node.getBase().getString(UML.id)));
		elem.set("baseProperty", node.getBaseProperty().getURI());
		if (node.getBaseProperty().getDomain() != null) {
			elem.set("basePropertyClass", node.getBaseProperty().getDomain().getURI());
		}

		OntResource inverse = node.getBaseProperty().getInverse();
		if ((inverse != null) && (inverse.getURI() != null)) {
			elem.set("inverseBaseProperty", inverse.getURI());
		}
		if ((inverse != null) && (inverse.getDomain() != null)) {
			elem.set("inverseBasePropertyClass", inverse.getDomain().getURI());
		} else if (node.isRestrictedClass()) {
			// Technically, restricted classes (e.g. enumerations, compounds, etc.)
			// do not have inverses yet to properly display errors in PlantUML diagrams
			// we minimally provide the below property (mapped from domain) so that the
			// error association can be rendered via PlantUML.
			if (node.getBaseProperty().getDomain() != null) {
				elem.set("inverseBasePropertyClass", node.getBaseProperty().getDomain().getURI());
			}
		}

		elem.set("minOccurs", ProfileModel.cardString(node.getMinCardinality()));
		elem.set("maxOccurs", ProfileModel.cardString(node.getMaxCardinality(), "unbounded"));

		emitComment(node.getBaseProperty().getComment(null));
		emitNote(node);
		emitAsciiDoc(node);
		emitStereotypes(node.getSubject());
	}

	private void emitChoice(ElementNode node, Element elem) throws SAXException {
		elem.set("hideInDiagrams", (node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
				: Boolean.FALSE.toString()));
		elem.set("name", node.getName());
		if (node.getBase().hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(node.getBase().getString(UML.id)));
		elem.set("baseProperty", node.getBaseProperty().getURI());
		elem.set("minOccurs", ProfileModel.cardString(node.getMinCardinality()));
		elem.set("maxOccurs", ProfileModel.cardString(node.getMaxCardinality(), "unbounded"));
		/**
		 * We obtain the topmost class in the hierarchy via the call to
		 * node.getBaseClass(). We then loop through all of the child nodes of the
		 * choice and locate the one that matches the base class associated with the
		 * Choice property. This is the one we must use when generating the
		 * 'inheritanceBaseClass' and 'inheritanceBaseType' attributes for the Choice.
		 * These two attributes indicate the URI of the topmost base class in the
		 * hierarchy and the name of that class as specified in the context of the
		 * profile defined.
		 */
		OntResource baseClass = node.getBaseClass();
		Iterator it = node.iterator();
		while (it.hasNext()) {
			Node childNode = (Node) it.next();
			if (childNode.getBase().equals(baseClass)) {
				elem.set("inheritanceBaseClass", childNode.getSubject().getURI());
				elem.set("inheritanceBaseType", childNode.getName());
				break;
			}
		}

		emitComment(node.getBaseProperty().getComment(null));
		emitNote(node);
		emitAsciiDoc(node);
		emitStereotypes(node.getSubject());
	}

	private void emitComment(String comment) throws SAXException {
		emit("Comment", comment);
	}

	private static Pattern delimiter = Pattern.compile(" *([\r\n] *)+");

	private void emit(String ename, String comment) throws SAXException {
		if (comment == null)
			return;
		String[] pars = delimiter.split(comment.trim());
		for (int ix = 0; ix < pars.length; ix++) {
			Element elem = new Element(ename);
			elem.append(pars[ix]);
			elem.close();
		}
	}

	private void emitNote(Node node) throws SAXException {
		emit("Note", node.getSubject().getComment(null));
	}

	private void emitAsciiDoc(Node node) throws SAXException {
		String asciiDoc = node.getSubject().getString(UML.asciidoc, null);
		if (asciiDoc == null)
			return;
		Stream<String> lines = asciiDoc.lines();
		lines.forEach(line -> {
			Element elem;
			try {
				elem = new Element("AsciiDoc");
				elem.set("xml:space", "preserve");
				elem.append(line);
				elem.close();
			} catch (SAXException e) {
				e.printStackTrace();
			}
		});
	}

	private boolean isHidden(OntResource subject) throws SAXException {
		ResIterator it = subject.listProperties(UML.hasStereotype);
		boolean isHidden = false;
		while (it.hasNext()) {
			OntResource stereo = it.nextResource();
			if (!stereo.isURIResource())
				continue;
			if ((UML.hideOnDiagrams.getURI().equals(stereo.getURI())) || (stereo.getLocalName() != null
					&& stereo.getLocalName().equals(UML.hideOnDiagrams.getLocalName())))
				return true;
		}
		return isHidden;
	}

	/**
	 * An attribute whose type is a local anonymous enumeration is written as one
	 * element carrying the attribute's stereotypes. The codelist stereotype
	 * describes the enumeration, and is set there, so it is carried onto that
	 * element too, unless the attribute already carries it, as in profiles made
	 * before the stereotype was set on the enumeration.
	 */
	private void emitCodeList(ElementNode node, SubTypeNode child) throws SAXException {
		if (node.getSubject() != null && node.getSubject().hasProperty(UML.hasStereotype, UML.codelist))
			return;
		ResIterator it = child.getSubject().listProperties(UML.hasStereotype);
		while (it.hasNext()) {
			OntResource stereotype = it.nextResource();
			if (stereotype.asNode().equals(UML.codelist.asNode()))
				emitStereotype(stereotype);
		}
	}

	private void emitStereotypes(OntResource subject) throws SAXException {
		ResIterator it = subject.listProperties(UML.hasStereotype);
		while (it.hasNext()) {
			OntResource stereotype = it.nextResource();
			emitStereotype(stereotype);
		}
	}

	private void emitStereotype(OntResource stereo) throws SAXException {
		if (!stereo.isURIResource())
			return;
		if ((UML.hideOnDiagrams.getURI().equals(stereo.getURI()))
				|| (stereo.getLocalName() != null && stereo.getLocalName().equals(UML.hideOnDiagrams.getLocalName())))
			return;
		Element elem = new Element("Stereotype");
		if (stereo.getLabel() != null) {
			elem.set("label", stereo.getLabel());
		} else {
			if (stereo.getLocalName() != null)
				elem.set("label", stereo.getLocalName());
			else
				elem.set("label", "");
		}
		elem.append(stereo.getURI());
		elem.close();
	}

	private String xstype(OntResource type) {
		/**
		 * NEW code is temporarily commented out below...OLD code is after it...
		 * 
		 * if (type.getNameSpace().equals(xsd)) return type.getLocalName();
		 * 
		 * if (type.hasProperty(UML.hasStereotype, UML.primitive)) { OntResource xsdType
		 * = type.getEquivalentClass();
		 * 
		 * if (xsdType != null && xsdType.getNameSpace().equals(xsd)) return
		 * xsdType.getLocalName(); } else if (type.hasProperty(UML.hasStereotype,
		 * UML.cimdatatype)) { OntResource cimPrimitive = type.getEquivalentClass(); if
		 * (cimPrimitive != null) { OntResource xsdType =
		 * cimPrimitive.getEquivalentClass(); if (xsdType != null &&
		 * xsdType.getNameSpace().equals(xsd)) { return xsdType.getLocalName(); } } }
		 * System.out.println("Warning: undefined datatype: " + type); return "string";
		 * 
		 */

		if (type.getNameSpace().equals(xsd))
			return type.getLocalName();

		OntResource xtype = type.getEquivalentClass();
		if (xtype != null && xtype.getNameSpace().equals(xsd))
			return xtype.getLocalName();

		log.warn("Undefined datatype: {}", type);
		return "string";
	}

	private void emitPackage(OntResource aPackage) throws SAXException {
		if (aPackage != null) {
			Element elem = new Element("Package");
			elem.set("name", aPackage.getLabel());
			if (aPackage.hasProperty(UML.id))
				elem.set("ea_guid", EAGuidUtils.fixPackageEAGuid(aPackage.getString(UML.id)));
			elem.set("basePackage", aPackage.getURI());
			emitComment(aPackage.getComment(null));
			emitStereotypes(aPackage);
			// Determine if there is an owner package...
			if (aPackage.getIsDefinedBy() != null) {
				OntResource theOwnerPackage = aPackage.getIsDefinedBy();
				Element parentPackageElem = new Element("ParentPackage");
				parentPackageElem.set("name", theOwnerPackage.getLabel());
				parentPackageElem.set("basePackage", theOwnerPackage.getURI());
				parentPackageElem.close();
			}
			elem.close();
		}
	}

	private void emit(TypeNode node) throws SAXException {
		Element elem;

		if (node.isConstrainedPrimitive()) {
			elem = new Element("ConstrainedPrimitiveType");
			OntResource constrainedPrimitive = node.getSubject();
			elem.set("hideInDiagrams",
					(constrainedPrimitive != null && isHidden(constrainedPrimitive) ? Boolean.TRUE.toString()
							: Boolean.FALSE.toString()));
			elem.set("dataType", constrainedPrimitive.getString(UML.cimdatatypeMapping));
			elem.set("name", constrainedPrimitive.getLabel());
			if (constrainedPrimitive.hasProperty(UML.id))
				elem.set("ea_guid", EAGuidUtils.fixEAGuid(constrainedPrimitive.getString(UML.id)));
			OntResource defin = constrainedPrimitive.getResource(RDFS.isDefinedBy);
			if (defin != null) {
				elem.set("package", defin.getLabel());
				elem.set("packageURI", defin.getURI());
			}
			elem.set("xstype", xstype(constrainedPrimitive));

			// emitComment(node.getBaseClass().getComment(null));
			emitComment(constrainedPrimitive.getComment(null));
			emitNote(node);
			emitAsciiDoc(node);

			emitStereotypes(constrainedPrimitive);
			elem.close();
			return;
		}

		/** Only Root, ComplexType and EnumeratedType(s) can be shadow classes **/
		if (node.hasStereotype(UML.concrete)) {
			elem = new Element("Root");
			boolean isShadowClass = ShadowClassUtils.isShadowClass(schemaNamespace, node.getBaseClass());
			if (isShadowClass) {
				OntResource classShadowedByThisType = ShadowClassUtils.getClassBeingShadowed(schemaNamespace,
						node.getBaseClass());
				if (classShadowedByThisType != null)
					elem.set("classShadowedByThisType", classShadowedByThisType.getURI());
			}
		} else if (node.isEnumerated()) {
			elem = new Element("EnumeratedType");
			boolean isShadowClass = ShadowClassUtils.isShadowClass(schemaNamespace, node.getBaseClass());
			if (isShadowClass) {
				OntResource classShadowedByThisType = ShadowClassUtils.getClassBeingShadowed(schemaNamespace,
						node.getBaseClass());
				if (classShadowedByThisType != null)
					elem.set("classShadowedByThisType", classShadowedByThisType.getURI());
			}
		} else if (node.hasStereotype(UML.compound)) {
			elem = new Element("CompoundType");
		} else {
			elem = new Element("ComplexType");
			boolean isShadowClass = ShadowClassUtils.isShadowClass(schemaNamespace, node.getBaseClass());
			if (isShadowClass) {
				OntResource classShadowedByThisType = ShadowClassUtils.getClassBeingShadowed(schemaNamespace,
						node.getBaseClass());
				if (classShadowedByThisType != null)
					elem.set("classShadowedByThisType", classShadowedByThisType.getURI());
			}
		}

		elem.set("hideInDiagrams", (node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
				: Boolean.FALSE.toString()));
		elem.set("name", node.getName());
		if (node.getBaseClass().hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(node.getBaseClass().getString(UML.id)));
		setBaseClass(elem, node);
		elem.set("package", node.getPackageName());
		if (node.getPackage() != null) {
			elem.set("packageURI", node.getPackage().getURI());
		}
		elem.set("minOccurs", ProfileModel.cardString(node.getMinCardinality()));
		elem.set("maxOccurs", ProfileModel.cardString(node.getMaxCardinality(), "unbounded"));
		emitComment(node.getBaseClass().getComment(null));
		emitNote(node);
		emitAsciiDoc(node);
		emitStereotypes(node.getSubject());

		emitChildren(node);
		elem.close();
	}

	private void emit(MessageNode node) throws SAXException {
		Element elem = new Element("Root");
		elem.set("hideInDiagrams", (node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
				: Boolean.FALSE.toString()));
		elem.set("name", node.getName());
		if (node.getBaseClass().hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(node.getBaseClass().getString(UML.id)));
		setBaseClass(elem, node);

		emitComment(node.getBaseClass().getComment(null));
		emitNote(node);
		emitAsciiDoc(node);
		emitStereotypes(node.getSubject());

		emitChildren(node);
		elem.close();
	}

	private void emitCIMDatatype(OntResource type) throws SAXException {
		Element elem = new Element("SimpleType");
		elem.set("hideInDiagrams",
				(type != null && isHidden(type) ? Boolean.TRUE.toString() : Boolean.FALSE.toString()));
		elem.set("name", type.getLocalName());
		elem.set("xstype", xstype(type));
		elem.set("dataType", type.getURI());
		if (type.hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(type.getString(UML.id)));
		OntResource defin = type.getResource(RDFS.isDefinedBy);
		if (defin != null) {
			String defLabel = defin.getLabel();
			elem.set("package", defLabel != null ? defLabel : "");
			elem.set("packageURI", defin.getURI());
		}

		emitComment(type.getComment(null));
		emitStereotypes(type);

		Element valueElem = new Element("Simple");
		valueElem.set("hideInDiagrams", Boolean.FALSE.toString());
		valueElem.set("name", "value");
		valueElem.set("xstype", xstype(type));
		if (type.getEquivalentClass() != null) {
			primitivesDeferred.add(type.getEquivalentClass());
		}
		valueElem.set("dataType", (type.getEquivalentClass() != null ? type.getEquivalentClass().getURI()
				: schemaNamespace + type.getLabel()));
		valueElem.set("cimDatatype", schemaNamespace + "Float");
		String valueEAGUID = type.hasProperty(UML.valueEAGUID) ? type.getString(UML.valueEAGUID) : "";
		valueElem.set("ea_guid", valueEAGUID);
		valueElem.set("baseProperty", type.getURI() + ".value");
		valueElem.set("basePropertyClass", type.getURI());
		valueElem.set("minOccurs", "0");
		valueElem.set("maxOccurs", "1");
		String valueComment = type.hasProperty(UML.valueComment) ? type.getString(UML.valueComment) : "";
		emitComment(valueComment);
		Element stereoElem = new Element("Stereotype");
		stereoElem.set("label", "Attribute");
		stereoElem.append(UML.NS + "attribute");
		stereoElem.close();
		valueElem.close();

		Element unitElem = new Element("Enumerated");
		unitElem.set("hideInDiagrams", Boolean.FALSE.toString());
		unitElem.set("name", "unit");
		unitElem.set("type", "UnitSymbol");
		String unitConstant = type.hasProperty(UML.hasUnits) ? type.getString(UML.hasUnits) : "";
		unitElem.set("constant", unitConstant);
		String unitEAGUID = type.hasProperty(UML.unitEAGUID) ? type.getString(UML.unitEAGUID) : "";
		unitElem.set("ea_guid", unitEAGUID);
		setDeclaredBaseClass(unitElem, schemaNamespace + "UnitSymbol");
		unitElem.set("baseProperty", type.getURI() + ".unit");
		unitElem.set("basePropertyClass", type.getURI());
		unitElem.set("minOccurs", "0");
		unitElem.set("maxOccurs", "1");
		String unitComment = type.hasProperty(UML.unitComment) ? type.getString(UML.unitComment) : "";
		emitComment(unitComment);
		stereoElem = new Element("Stereotype");
		stereoElem.set("label", "enumeration");
		stereoElem.append(UML.NS + "enumeration");
		stereoElem.close();
		stereoElem = new Element("Stereotype");
		stereoElem.set("label", "Attribute");
		stereoElem.append(UML.NS + "attribute");
		stereoElem.close();
		unitElem.close();

		Element multiplierElem = new Element("Enumerated");
		multiplierElem.set("hideInDiagrams", Boolean.FALSE.toString());
		multiplierElem.set("name", "multiplier");
		multiplierElem.set("type", "UnitMultiplier");
		String multiplierConstant = type.hasProperty(UML.hasMultiplier) ? type.getString(UML.hasMultiplier) : "";
		multiplierElem.set("constant", multiplierConstant);
		String multiplierEAGUID = type.hasProperty(UML.multiplierEAGUID) ? type.getString(UML.multiplierEAGUID) : "";
		multiplierElem.set("ea_guid", multiplierEAGUID);
		setDeclaredBaseClass(multiplierElem, schemaNamespace + "UnitMultiplier");
		multiplierElem.set("baseProperty", type.getURI() + ".multiplier");
		multiplierElem.set("basePropertyClass", type.getURI());
		multiplierElem.set("minOccurs", "0");
		multiplierElem.set("maxOccurs", "1");
		String multiplierComment = type.hasProperty(UML.multiplierComment) ? type.getString(UML.multiplierComment) : "";
		emitComment(multiplierComment);
		stereoElem = new Element("Stereotype");
		stereoElem.set("label", "enumeration");
		stereoElem.append(UML.NS + "enumeration");
		stereoElem.close();
		stereoElem = new Element("Stereotype");
		stereoElem.set("label", "Attribute");
		stereoElem.append(UML.NS + "attribute");
		stereoElem.close();
		multiplierElem.close();

		elem.close();
	}

	private void emitConstrainedPrimitive(OntResource constrainedPrimitive) throws SAXException {
		Element elem = new Element("ConstrainedPrimitiveType");
		elem.set("hideInDiagrams",
				(constrainedPrimitive != null && isHidden(constrainedPrimitive) ? Boolean.TRUE.toString()
						: Boolean.FALSE.toString()));
		elem.set("dataType", constrainedPrimitive.getString(UML.cimdatatypeMapping));
		elem.set("name", constrainedPrimitive.getLabel());
		if (constrainedPrimitive.hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(constrainedPrimitive.getString(UML.id)));
		OntResource defin = constrainedPrimitive.getResource(RDFS.isDefinedBy);
		if (defin != null) {
			elem.set("package", defin.getLabel());
			elem.set("packageURI", defin.getURI());
		}
		elem.set("xstype", xstype(constrainedPrimitive));

		emitComment(constrainedPrimitive.getComment(null));
		emitStereotypes(constrainedPrimitive);
		elem.close();
	}

	private void emitPrimitive(OntResource primitive) throws SAXException {
		Element elem = new Element("PrimitiveType");
		elem.set("hideInDiagrams",
				(primitive != null && isHidden(primitive) ? Boolean.TRUE.toString() : Boolean.FALSE.toString()));

		String label = primitive.getLabel();
		elem.set("name", label != null ? label : "");

		elem.set("xstype", xstype(primitive));
		String dataType = primitive.getString(UML.cimdatatypeMapping);
		elem.set("dataType", dataType != null ? dataType : "");

		if (primitive.hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(primitive.getString(UML.id)));
		OntResource defin = primitive.getResource(RDFS.isDefinedBy);
		if (defin != null) {
			String defLabel = defin.getLabel();
			elem.set("package", defLabel != null ? defLabel : "");
			elem.set("packageURI", defin.getURI());
		}

		emitComment(primitive.getComment(null));
		emitStereotypes(primitive);
		elem.close();
	}

	private void emit(EnumValueNode node) throws SAXException {
		OntResource value = node.getSubject();
		Element elem = new Element("EnumeratedValue");
		elem.set("hideInDiagrams", (node.getSubject() != null && isHidden(node.getSubject()) ? Boolean.TRUE.toString()
				: Boolean.FALSE.toString()));
		elem.set("name", node.getName());
		if (node.getBase().hasProperty(UML.id))
			elem.set("ea_guid", EAGuidUtils.fixEAGuid(node.getBase().getString(UML.id)));
		elem.set("baseResource", node.getBase().getURI());
		if (value.hasProperty(UML.hasInitialValue)) {
			elem.set("code", value.getString(UML.hasInitialValue));
		} else {
			elem.set("code", "");
		}
		emitComment(value.getComment(null));
		emitAsciiDoc(node);
		elem.close();
	}

	public String getFileName() {
		return this.fileName;
	}

	public void setFileName(String fileName) {
		this.fileName = fileName;
	}

	public String getVersion() {
		return version;
	}

	public void setVersion(String version) {
		this.version = version;
	}

	public String getBuilderParameters(String builderParameters) {
		return this.builderParameters;
	}

	public void setBuilderParameters(String builderParameters) {
		this.builderParameters = builderParameters;
	}

	public String getNamespacePrefixesBuilderParameter() {
		return this.namespacePrefixesBuilderParameter;
	}

	public void setNamespacePrefixesBuilderParameter(String namespacePrefixesBuilderParameter) {
		this.namespacePrefixesBuilderParameter = namespacePrefixesBuilderParameter;
	}

}
