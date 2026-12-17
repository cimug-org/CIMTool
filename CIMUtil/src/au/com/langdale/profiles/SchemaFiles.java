/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import au.com.langdale.kena.Format;
import au.com.langdale.xmi.EAProjectParserFactory;

/**
 * Identifies the files under a project's {@code Schema} folder that the
 * project's merged schema includes. CIMTool and cimtool-cli both apply this
 * rule, so that a project is built against the same schema in either tool.
 * <p>
 * A schema file is a file at any depth under the {@code Schema} folder whose
 * extension, compared without regard to case, is one of {@link #EXTENSIONS} or
 * one of the extra extensions the caller supplies. CIMTool supplies the
 * extensions of the model parsers registered with it. Every other file is
 * ignored: a merged schema export ({@code .merged-owl}), builder output, and
 * the companion files that are read together with a schema file rather than
 * merged on their own, such as {@code .namespaces} or {@code .annotation}.
 * <p>
 * Files are listed in the order of their names, which is the order in which
 * CIMTool merges them. Where two files in different folders have the same name,
 * their paths relative to the {@code Schema} folder decide the order, so that
 * the list is the same on every run.
 */
public final class SchemaFiles {

	/**
	 * The extensions of the schema files that every project's merged schema
	 * includes: XMI, the Enterprise Architect project file types
	 * ({@link EAProjectParserFactory#EXTENSIONS}), OWL in RDF/XML and N3, and
	 * schema mapping files in RDF/XML and Turtle.
	 */
	public static final List<String> EXTENSIONS;

	static {
		List<String> extensions = new ArrayList<String>();
		extensions.add("xmi");
		extensions.addAll(EAProjectParserFactory.EXTENSIONS);
		extensions.add("owl");
		extensions.add("n3");
		extensions.add("mapping-owl");
		extensions.add("mapping-ttl");
		EXTENSIONS = Collections.unmodifiableList(extensions);
	}

	private SchemaFiles() {
	}

	/**
	 * Returns true if a file of this name is a schema file: its extension is one
	 * of {@link #EXTENSIONS} or one of the extra extensions, ignoring case.
	 *
	 * @param fileName        the file's name, without its folder
	 * @param extraExtensions further extensions to accept, in lower case, or an
	 *                        empty collection
	 * @return true if the merged schema includes a file of this name
	 */
	public static boolean isSchemaFile(String fileName, Collection<String> extraExtensions) {
		String extension = extension(fileName);
		if (extension == null)
			return false;
		return EXTENSIONS.contains(extension) || extraExtensions.contains(extension);
	}

	/**
	 * Returns true if a file of this name is a schema mapping file, created with
	 * the New Mappings wizard: its extension is {@code mapping-owl} or
	 * {@code mapping-ttl}, ignoring case. A mapping file is merged like any other
	 * schema file but is never the project's base CIM schema.
	 *
	 * @param fileName the file's name, without its folder
	 * @return true if the file is a schema mapping file
	 */
	public static boolean isMappingFile(String fileName) {
		String extension = extension(fileName);
		return "mapping-owl".equals(extension) || "mapping-ttl".equals(extension);
	}

	/**
	 * Returns the RDF syntax in which a schema file with this extension is read,
	 * as the name Jena gives it, or null for an extension whose files are read by
	 * a parser of their own (XMI, the Enterprise Architect project file types and
	 * any extra extensions) or that is not a schema extension. OWL files are read
	 * as RDF/XML with node identifiers, N3 files as N3, mapping files in RDF/XML
	 * as RDF/XML and mapping files in Turtle as Turtle.
	 *
	 * @param extension a file extension, without its dot, in any case
	 * @return the syntax, or null
	 */
	public static String syntax(String extension) {
		if (extension == null)
			return null;
		switch (extension.toLowerCase(Locale.ROOT)) {
		case "owl":
			return Format.RDF_XML_WITH_NODEIDS.toFormat();
		case "n3":
			return Format.N3.toFormat();
		case "mapping-owl":
			return Format.RDF_XML.toFormat();
		case "mapping-ttl":
			return Format.TURTLE.toFormat();
		default:
			return null;
		}
	}

	/**
	 * Lists the schema files under a {@code Schema} folder, at any depth, in the
	 * order in which they are merged.
	 *
	 * @param schemaFolder    the project's {@code Schema} folder
	 * @param extraExtensions further extensions to accept, in lower case, or an
	 *                        empty collection
	 * @return the schema files, or an empty list if the folder does not exist
	 * @throws IOException if the folder cannot be read
	 */
	public static List<File> list(File schemaFolder, Collection<String> extraExtensions) throws IOException {
		if (!schemaFolder.isDirectory())
			return Collections.emptyList();
		Path root = schemaFolder.toPath();
		try (Stream<Path> paths = Files.walk(root)) {
			return paths.filter(Files::isRegularFile)
					.filter(path -> isSchemaFile(path.getFileName().toString(), extraExtensions))
					.sorted(Comparator.comparing((Path path) -> path.getFileName().toString())
							.thenComparing(path -> root.relativize(path).toString().replace(File.separatorChar, '/')))
					.map(Path::toFile)
					.collect(Collectors.toList());
		}
	}

	/**
	 * Returns the extension of a file name in lower case: the text after its last
	 * dot. Returns null if the name has no dot or ends with one.
	 */
	private static String extension(String fileName) {
		if (fileName == null)
			return null;
		int dot = fileName.lastIndexOf('.');
		if (dot < 0 || dot == fileName.length() - 1)
			return null;
		return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
	}
}
