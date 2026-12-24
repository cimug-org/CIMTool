/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;

/**
 * {@link NamespacePrefixes#addToModel(OntModel, Map)} adds the prefixes of a
 * namespace prefixes file to a profile model. CIMTool and cimtool-cli both use
 * it, so it decides which prefixes the builders receive in either tool
 * (issue #421). A prefix is added only when neither the prefix nor its
 * namespace is already bound in the model.
 *
 * <p>
 * The prefixes and namespaces here are invented for the tests, so that the
 * tests do not depend on the contents of any real namespace prefixes file.
 * </p>
 */
class NamespacePrefixesTest {

	private static final String EXT = "http://example.com/CIMUtilTest/ext#";
	private static final String OTHER = "http://example.com/CIMUtilTest/other#";
	private static final String EXT2 = "http://example.com/CIMUtilTest/ext2#";

	@Test
	void addsPrefixesThatAreNotBound() {
		OntModel model = ModelFactory.createMem();
		NamespacePrefixes.addToModel(model, Map.of("ext", EXT, "ext2", EXT2));
		assertEquals(EXT, model.getNsPrefixMap().getNsPrefixURI("ext"));
		assertEquals(EXT2, model.getNsPrefixMap().getNsPrefixURI("ext2"));
	}

	@Test
	void keepsAPrefixAlreadyBoundToAnotherNamespace() {
		OntModel model = ModelFactory.createMem();
		model.setNsPrefix("ext", OTHER);
		NamespacePrefixes.addToModel(model, Map.of("ext", EXT));
		assertEquals(OTHER, model.getNsPrefixMap().getNsPrefixURI("ext"), "ext keeps its binding");
		assertNull(model.getNsPrefixMap().getNsURIPrefix(EXT), "the file's namespace is not bound");
	}

	@Test
	void keepsANamespaceAlreadyBoundToAnotherPrefix() {
		OntModel model = ModelFactory.createMem();
		model.setNsPrefix("other", EXT);
		NamespacePrefixes.addToModel(model, Map.of("ext", EXT));
		assertEquals("other", model.getNsPrefixMap().getNsURIPrefix(EXT), "the namespace keeps its prefix");
		assertNull(model.getNsPrefixMap().getNsPrefixURI("ext"), "the file's prefix is not bound");
	}

	@Test
	void addingTheSamePrefixesTwiceChangesNothing() {
		OntModel model = ModelFactory.createMem();
		Map<String, String> prefixes = Map.of("ext", EXT, "ext2", EXT2);
		NamespacePrefixes.addToModel(model, prefixes);
		Map<String, String> once = model.getNsPrefixMap().getNsPrefixMap();
		NamespacePrefixes.addToModel(model, prefixes);
		assertEquals(once, model.getNsPrefixMap().getNsPrefixMap());
	}

	@Test
	void anEmptyMapChangesNothing() {
		OntModel model = ModelFactory.createMem();
		Map<String, String> before = model.getNsPrefixMap().getNsPrefixMap();
		NamespacePrefixes.addToModel(model, Map.of());
		assertEquals(before, model.getNsPrefixMap().getNsPrefixMap());
	}

	/** A namespace ending in "/#" is read as one ending in "/" (issue #377). */
	@Test
	void readsAStrayHashAsASlashNamespace(@TempDir Path folder) throws IOException {
		Path file = folder.resolve("Schema.namespace-prefixes");
		Files.writeString(file, "dct=http://purl.org/dc/terms/#\next=" + EXT + "\n", StandardCharsets.UTF_8);
		String project = "NamespacePrefixesTest-" + folder.getFileName();
		NamespacePrefixes.init(project, file.toFile());

		assertEquals(Map.of("dct", "http://purl.org/dc/terms/", "ext", EXT),
				NamespacePrefixes.getPrefixToNamespaceMap(project));
		assertEquals("dct", NamespacePrefixes.getPrefix(project, "http://purl.org/dc/terms/"));
	}

	@Test
	void addsThePrefixesLoadedFromANamespacePrefixesFile(@TempDir Path folder) throws IOException {
		Path file = folder.resolve("Schema.namespace-prefixes");
		Files.writeString(file, "# A comment line\n\next=" + EXT + "\next2=" + EXT2 + "\n", StandardCharsets.UTF_8);
		String project = "NamespacePrefixesTest-" + folder.getFileName();
		NamespacePrefixes.init(project, file.toFile());

		OntModel model = ModelFactory.createMem();
		NamespacePrefixes.addToModel(model, NamespacePrefixes.getPrefixToNamespaceMap(project));
		assertEquals(EXT, model.getNsPrefixMap().getNsPrefixURI("ext"));
		assertEquals(EXT2, model.getNsPrefixMap().getNsPrefixURI("ext2"));
	}
}
