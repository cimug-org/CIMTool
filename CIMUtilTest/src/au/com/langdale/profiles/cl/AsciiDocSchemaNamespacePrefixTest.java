/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;

/**
 * The AsciiDoc builders label only extension members with a namespace prefix,
 * even when the schema's namespace prefixes file also binds a prefix to the
 * schema's own namespace, such as {@code cim=http://iec.ch/TC57/CIM100#}
 * (issue #427). A member of the schema's own namespace gets no prefix marker,
 * and an extension member keeps its label.
 */
@NoNetwork
class AsciiDocSchemaNamespacePrefixTest {

	/** The marker the builders write with an empty prefix, which renders as a stray {@code ##}. */
	private static final String EMPTY_MARKER = "[.extension-prefix]####";

	@ParameterizedTest
	@ValueSource(strings = { "adoc-article-rdfs", "adoc-inline-rdfs", "adoc-article-rdfs-mappings",
			"adoc-inline-rdfs-mappings", "adoc-article-xsd", "adoc-inline-xsd", "adoc-article-json",
			"adoc-inline-json" })
	void aPrefixForTheSchemaNamespaceAddsNoMarkerToItsMembers(String builder, @TempDir Path output)
			throws Exception {
		CLIProfileTransformer transformer = TestProjects.sample();
		Map<String, String> prefixes = new LinkedHashMap<>(TestProjects.sampleNamespacePrefixes());
		prefixes.put("cim", TestProjects.CIM100);
		transformer.setNamespacePrefixes(prefixes);
		String text = build(transformer, builder, output);
		assertFalse(text.contains(EMPTY_MARKER), "no member is written with an empty prefix marker");
		assertFalse(text.contains("[.extension-prefix]##cim:"), "no member is labelled with the schema's prefix");
		assertTrue(text.contains("[.extension-prefix]##eu:​##"), "an extension member keeps its label");
	}

	private static String build(CLIProfileTransformer transformer, String builder, Path output) throws Exception {
		transformer.setBuilder(builder);
		transformer.setOutputDirectory(output.toFile());
		transformer.transform();
		return Files.readString(transformer.getOutputFile().toPath(), StandardCharsets.UTF_8);
	}
}
