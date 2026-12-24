/*
 * This software is Copyright 2005-2024 Langdale Consultants.
 * Langdale Consultants can be contacted at: http://www.langdale.com.au
 */
package au.com.langdale.profiles.cl;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.logging.SchemaImportLogger;
import au.com.langdale.logging.SchemaImportLoggerFactory;
import au.com.langdale.preferences.GlobalPreferences;
import au.com.langdale.profiles.SchemaFiles;
import au.com.langdale.util.NamespaceUtils;
import au.com.langdale.xmi.CIMInterpreter;
import au.com.langdale.xmi.CIMInterpreterFactory;
import au.com.langdale.xmi.CIMInterpreterResult;
import au.com.langdale.xmi.EAProjectParser;
import au.com.langdale.xmi.EAProjectParserException;
import au.com.langdale.xmi.EAProjectParserFactory;
import au.com.langdale.xmi.NamespacePrefixes;
import au.com.langdale.xmi.SlashNamespaces;
import au.com.langdale.xmi.StereotypeExtensions;
import au.com.langdale.xmi.XMIParser;

/**
 * CLI-friendly schema parser for CIMTool.
 * 
 * <p>This class parses schema files into an OntModel that can be used for
 * profile transformations. It is a simplified version of the Eclipse-dependent
 * parsing logic in {@code Task.parse()}.</p>
 * 
 * <h2>Supported File Types</h2>
 * <ul>
 *   <li>{@code .eap} - Enterprise Architect Project (JET)</li>
 *   <li>{@code .eapx} - Enterprise Architect Project (JET compressed)</li>
 *   <li>{@code .qea} - Enterprise Architect Project (SQLite)</li>
 *   <li>{@code .qeax} - Enterprise Architect Project (SQLite compressed)</li>
 *   <li>{@code .xmi} - XMI export file</li>
 *   <li>{@code .owl}, {@code .n3} - OWL schema in RDF/XML or N3</li>
 *   <li>{@code .mapping-owl}, {@code .mapping-ttl} - schema mapping file in RDF/XML or Turtle</li>
 * </ul>
 * <p>OWL, N3 and mapping files are read as RDF in the syntax
 * {@link SchemaFiles#syntax(String)} gives for their extension, with the file's
 * URI followed by {@code #} as the base, as CIMTool reads them.</p>
 * 
 * <h2>Optional Related Files</h2>
 * <p>The parser looks for optional related files in the same directory as the schema:</p>
 * <ul>
 *   <li>{@code <schema>.annotation} - Additional annotations in Turtle format (XMI schemas only)</li>
 *   <li>{@code <schema>.stereotype-extensions} - Stereotype extensions (EA project files only)</li>
 *   <li>{@code <schema>.namespace-prefixes} - Namespace prefix mappings (EA project files only)</li>
 *   <li>{@code <schema>.namespaces} - Namespace definitions (EA project files only)</li>
 * </ul>
 * 
 * @see CLISettings
 */
public class CLISchemaParser {
	
	/** XMI extension */
	private static final String XMI_EXTENSION = "xmi";

	/**
	 * Extensions of the Ecore schema files that CIMTool merges into a project's
	 * schema and cimtool-cli does not read: Ecore models and references to Ecore
	 * packages registered in the Eclipse runtime.
	 */
	public static final List<String> ECORE_EXTENSIONS = Collections
			.unmodifiableList(Arrays.asList("ecore", "ecore-registry"));
	
	private final CLISettings settings;
	private final File projectDir;
	private boolean usePackageNames = false;
	
	/**
	 * Create a schema parser with the given settings.
	 * 
	 * @param settings the CLI settings (from .cimtool-settings)
	 * @param projectDir the project directory (for resolving relative paths)
	 */
	public CLISchemaParser(CLISettings settings, File projectDir) {
		this.settings = settings;
		this.projectDir = projectDir;
	}
	
	/**
	 * Set whether to use package names in the schema.
	 * 
	 * @param usePackageNames true to use package names
	 */
	public void setUsePackageNames(boolean usePackageNames) {
		this.usePackageNames = usePackageNames;
	}
	
	/**
	 * Get the namespace prefixes loaded from the namespace prefixes file of an EA
	 * project schema parsed by this parser, keyed by prefix. These are the
	 * prefixes to apply to each profile in the project, as CIMTool does.
	 * 
	 * @return the prefixes, or an empty map when no namespace prefixes file has
	 *         been loaded for the project
	 */
	public Map<String, String> getNamespacePrefixes() {
		return NamespacePrefixes.getPrefixToNamespaceMap(projectDir.getName());
	}
	
	/**
	 * Check if a file is a supported schema file type.
	 * 
	 * @param file the file to check
	 * @return true if the file is a supported schema type
	 */
	public static boolean isSupportedSchema(File file) {
		String ext = getExtension(file);
		if (ext == null) {
			return false;
		}
		
		return ext.equals(XMI_EXTENSION) || EAProjectParserFactory.isEAProject(file.getName())
				|| SchemaFiles.syntax(ext) != null;
	}
	
	/**
	 * Check if a file is an Ecore schema file, which cimtool-cli does not read.
	 * 
	 * @param file the file to check
	 * @return true if the file's extension is one of {@link #ECORE_EXTENSIONS}
	 */
	public static boolean isEcoreSchema(File file) {
		String ext = getExtension(file);
		return ext != null && ECORE_EXTENSIONS.contains(ext);
	}
	
	/**
	 * Check if a file is an EA project file.
	 * 
	 * @param file the file to check
	 * @return true if the file is an EA project
	 */
	public static boolean isEAProject(File file) {
		return EAProjectParserFactory.isEAProject(file.getName());
	}
	
	/**
	 * Check if a file is an XMI file.
	 * 
	 * @param file the file to check
	 * @return true if the file is an XMI file
	 */
	public static boolean isXMI(File file) {
		String ext = getExtension(file);
		return XMI_EXTENSION.equals(ext);
	}
	
	/**
	 * Get the list of supported schema file extensions.
	 * 
	 * @return array of supported extensions (without dots)
	 */
	public static String[] getSupportedExtensions() {
		List<String> result = new ArrayList<String>(EAProjectParserFactory.EXTENSIONS);
		result.add(XMI_EXTENSION);
		for (String extension : SchemaFiles.EXTENSIONS)
			if (SchemaFiles.syntax(extension) != null)
				result.add(extension);
		return result.toArray(new String[0]);
	}
	
	/**
	 * Parse a schema file into an OntModel.
	 * 
	 * @param schemaFile the schema file to parse
	 * @return the parsed OntModel
	 * @throws IOException if the file cannot be read
	 * @throws SchemaParseException if parsing fails
	 */
	public OntModel parse(File schemaFile) throws IOException, SchemaParseException {
		if (!schemaFile.exists()) {
			throw new IOException("Schema file not found: " + schemaFile.getAbsolutePath());
		}
		
		String ext = getExtension(schemaFile);
		if (ext == null) {
			throw new SchemaParseException("Schema file has no extension: " + schemaFile.getName());
		}
		
		if (ext.equals(XMI_EXTENSION)) {
			return parseXMI(schemaFile);
		} else if (isEAProject(schemaFile)) {
			CIMInterpreterResult result = parseEAProject(schemaFile);
			return result.getModel();
		} else if (SchemaFiles.syntax(ext) != null) {
			return parseRDF(schemaFile, SchemaFiles.syntax(ext));
		} else {
			throw new SchemaParseException("Unsupported schema file type: " + ext + 
				". Supported types: " + String.join(", ", getSupportedExtensions()));
		}
	}
	
	/**
	 * Parse an OWL, N3 or schema mapping file, which is RDF in the given syntax.
	 * In a file directly in the project's {@code Schema} folder, a namespace ending
	 * in {@code /#} is corrected as CIMTool corrects it.
	 */
	private OntModel parseRDF(File file, String syntax) throws IOException, SchemaParseException {
		OntModel model = ModelFactory.createMem();
		try (BufferedInputStream is = new BufferedInputStream(new FileInputStream(file))) {
			IO.read(model, is, file.toURI().toString() + "#", syntax);
		} catch (RuntimeException e) {
			throw new SchemaParseException("Can't parse schema file " + file.getName() + ": " + e.getMessage(), e);
		}
		File schemaFolder = new File(projectDir, "Schema").getCanonicalFile();
		if (schemaFolder.equals(file.getCanonicalFile().getParentFile()))
			SlashNamespaces.warn(file.getName(), SlashNamespaces.correctTerms(model));
		return model;
	}

	/**
	 * Parse an XMI file.
	 */
	private OntModel parseXMI(File file) throws IOException, SchemaParseException {
		XMIParser parser = new XMIParser();
		try (BufferedInputStream is = new BufferedInputStream(new FileInputStream(file))) {
			parser.parse(is);
		} catch (Exception e) {
			throw new SchemaParseException("Cannot parse XMI file: " + file.getName(), e);
		}
		return interpretSchema(parser.getModel(), file);
	}
	
	/**
	 * Parse an EA project file.
	 */
	private CIMInterpreterResult parseEAProject(File file) throws IOException, SchemaParseException {
		EAProjectParser parser;
		try {
			boolean selfHealOnImport = settings.isSelfHealOnImport();
			SchemaImportLogger logger = SchemaImportLoggerFactory.getLogger(CLISchemaParser.class);
			
			// Load stereotype extensions if available
			Set<String> stereotypeExtensions = new HashSet<>();
			File stereotypeExtensionsFile = getRelatedFile(file, "stereotype-extensions");
			if (stereotypeExtensionsFile.exists()) {
				String projectName = projectDir.getName();
				StereotypeExtensions.initStereotypeExtensions(projectName, stereotypeExtensionsFile);
				stereotypeExtensions = StereotypeExtensions.getStereotypes(projectName);
			}
			
			// Load namespace prefixes if available
			File namespacePrefixesFile = getRelatedFile(file, "namespace-prefixes");
			if (namespacePrefixesFile.exists()) {
				String projectName = projectDir.getName();
				try {
					NamespacePrefixes.init(projectName, namespacePrefixesFile);
				} catch (Exception e) {
					throw new SchemaParseException(
						"Duplicate namespace prefix mapping found in file: " + namespacePrefixesFile.getName(), e);
				}
			}
			
			// Load namespaces file if available
			File namespacesFile = getRelatedFile(file, "namespaces");
			File namespacesFileArg = namespacesFile.exists() ? namespacesFile : null;
			
			// Get schema namespace
			String schemaNamespace = getSchemaNamespace(file);
			
			// Create and run parser
			parser = EAProjectParserFactory.createParser(
				schemaNamespace,
				file,
				selfHealOnImport,
				false, // validateModel
				usePackageNames,
				logger,
				namespacesFileArg,
				stereotypeExtensions
			);
			parser.parse();
			
		} catch (EAProjectParserException e) {
			throw new SchemaParseException("Cannot access EA project: " + file.getName(), e);
		}
		
		// Interpret the raw model
		return interpretSchema(parser.getModel(), file, parser.getStereotypedNamespaces());
	}
	
	/**
	 * Interpret a raw XMI/schema model into a proper CIM model.
	 */
	private OntModel interpretSchema(OntModel raw, File file) throws IOException, SchemaParseException {
		boolean mergeShadowExtensions = settings.isMergeShadowExtensions();
		String base = getSchemaNamespace(file);
		
		// Load annotation file if available
		OntModel annote = loadAnnotationModel(file, base);
		SlashNamespaces.warn(file.getName(), SlashNamespaces.correctBaseURIs(raw));
		
		// Create interpreter and interpret
		CIMInterpreter interpreter = CIMInterpreterFactory.create(file);
		CIMInterpreterResult result = interpreter.interpret(
			raw, base, annote, usePackageNames, mergeShadowExtensions, false);
		
		return result.getModel();
	}
	
	/**
	 * Interpret a raw EA project model into a proper CIM model.
	 */
	private CIMInterpreterResult interpretSchema(OntModel raw, File file, 
			au.com.langdale.xmi.StereotypedNamespaces stereotypedNamespaces) throws IOException, SchemaParseException {
		boolean mergeShadowExtensions = settings.isMergeShadowExtensions();
		String base = getSchemaNamespace(file);
		
		// Annotation files are supported for XMI schemas only. An EA project file's
		// namespaces are assigned in the model itself, with baseuri tagged values or
		// a .namespaces file, so no annotation file is read here.
		OntModel annote = null;
		Set<String> corrected = SlashNamespaces.correctBaseURIs(raw);
		if (!stereotypedNamespaces.hasNamespaces()) // otherwise baseuri values are ignored
			SlashNamespaces.warn(file.getName(), corrected);
		
		// Create interpreter and interpret
		CIMInterpreter interpreter = CIMInterpreterFactory.create(stereotypedNamespaces, file);
		return interpreter.interpret(raw, base, annote, usePackageNames, mergeShadowExtensions, false);
	}
	
	/**
	 * Load an annotation model from a related .annotation file if it exists.
	 */
	private OntModel loadAnnotationModel(File schemaFile, String base) throws IOException {
		File annotationFile = getRelatedFile(schemaFile, "annotation");
		if (!annotationFile.exists()) {
			return null;
		}
		
		OntModel annote = ModelFactory.createMem();
		try (BufferedInputStream is = new BufferedInputStream(new FileInputStream(annotationFile))) {
			IO.read(annote, is, base, Format.TURTLE.toFormat());
		}
		SlashNamespaces.warn(annotationFile.getName(), SlashNamespaces.correctAnnotations(annote, base));
		return annote;
	}
	
	/**
	 * Returns the namespace a schema file is read with, as CIMTool chooses it: the
	 * file's own namespace in {@code .cimtool-settings}, otherwise the project's
	 * Schema Namespace preference from {@code .cimtool-global-preferences},
	 * otherwise that preference's default.
	 */
	private String getSchemaNamespace(File file) throws IOException {
		String ns = settings.getSchemaNamespace(file);
		if (ns != null)
			return ns;
		String preference = new CLIGlobalPreferences(projectDir).getPreference(GlobalPreferences.PREF_SCHEMA_NAMESPACE);
		return preference != null ? NamespaceUtils.withoutStrayHash(preference)
				: CLIGlobalPreferenceDefaults.getDefault(GlobalPreferences.PREF_SCHEMA_NAMESPACE);
	}
	
	/**
	 * Get a related file with a different extension.
	 * For example, getRelatedFile("schema.eap", "annotation") returns "schema.annotation"
	 */
	private File getRelatedFile(File file, String extension) {
		String name = file.getName();
		int lastDot = name.lastIndexOf('.');
		String baseName = (lastDot > 0) ? name.substring(0, lastDot) : name;
		return new File(file.getParentFile(), baseName + "." + extension);
	}
	
	/**
	 * Get the lowercase extension of a file.
	 */
	private static String getExtension(File file) {
		String name = file.getName();
		int lastDot = name.lastIndexOf('.');
		if (lastDot < 0 || lastDot == name.length() - 1) {
			return null;
		}
		return name.substring(lastDot + 1).toLowerCase();
	}
	
	/**
	 * Exception thrown when schema parsing fails.
	 */
	public static class SchemaParseException extends Exception {
		private static final long serialVersionUID = 1L;
		
		public SchemaParseException(String message) {
			super(message);
		}
		
		public SchemaParseException(String message, Throwable cause) {
			super(message, cause);
		}
	}
}