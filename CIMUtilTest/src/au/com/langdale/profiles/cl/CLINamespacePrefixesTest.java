/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;

/**
 * cimtool-cli applies the prefixes of the schema's {@code .namespace-prefixes}
 * file to each profile, as CIMTool does, so that the builders receive them
 * (issue #421).
 *
 * <p>
 * The sample project's {@code .namespace-prefixes} file binds {@code eu} to
 * {@code http://iec.ch/TC57/CIM100-European#} and {@code nc} to
 * {@code http://entsoe.eu/ns/nc#}. The sample profile's {@code .owl} file
 * declares neither, and has rows for the European extension attribute
 * {@code IdentifiedObject.energyIdentCodeEic} and the NC extension association
 * {@code Equipment.AggregatedEquipment}. The AsciiDoc builders label each such
 * row with its prefix.
 * </p>
 *
 * <p>
 * Neither CIMTool nor cimtool-cli passes the builders the {@code xmlns}
 * declarations of a profile's own {@code .owl} file: the Kena model keeps its
 * own prefix map, which reading the file does not change. A profile's own
 * declarations therefore neither supply prefixes nor override those of the
 * file.
 * </p>
 */
@NoNetwork
class CLINamespacePrefixesTest {

	private static final String BUILDER = "adoc-inline-rdfs";
	private static final String EUROPEAN_ROW = "[.extension (.European) ]##energyIdentCodeEic##";
	private static final String NC_ROW = "[.extension (.NC) ]##AggregatedEquipment##";

	/** The AsciiDoc builders' namespace prefix label, as in {@code ##eu:##}. */
	private static String label(String prefix) {
		return "[.extension-prefix]##" + prefix + ":​##";
	}

	@Test
	void extensionRowsCarryThePrefixesOfTheFile(@TempDir Path output) throws Exception {
		String text = build(TestProjects.sample(), output);
		assertEveryRowLabelled(text, EUROPEAN_ROW, "eu");
		assertEveryRowLabelled(text, NC_ROW, "nc");
	}

	@Test
	void theOrderOfSettingThePrefixesAndTheProfileDoesNotMatter(@TempDir Path before, @TempDir Path after)
			throws Exception {
		Path profile = TestProjects.sampleProject().resolve("Profiles/" + TestProjects.SAMPLE_PROFILE + ".owl");

		CLIProfileTransformer prefixesFirst = transformer();
		prefixesFirst.setNamespacePrefixes(TestProjects.sampleNamespacePrefixes());
		prefixesFirst.setProfile(profile.toFile());
		prefixesFirst.addSchema(TestProjects.sampleSchema());

		CLIProfileTransformer profileFirst = transformer();
		profileFirst.setProfile(profile.toFile());
		profileFirst.setNamespacePrefixes(TestProjects.sampleNamespacePrefixes());
		profileFirst.addSchema(TestProjects.sampleSchema());

		String text = build(prefixesFirst, before);
		assertEveryRowLabelled(text, EUROPEAN_ROW, "eu");
		assertEquals(text, build(profileFirst, after));
	}

	/**
	 * Without the file's prefixes, no row is labelled, even when the profile's
	 * {@code .owl} file declares {@code eu} and {@code nc} itself.
	 */
	@Test
	void aProfilesOwnDeclarationsDoNotReachTheBuilders(@TempDir Path folder, @TempDir Path output)
			throws Exception {
		CLIProfileTransformer transformer = transformer();
		transformer.setProfile(profileDeclaring(folder,
				"xmlns:eu=\"" + TestProjects.CIM100_EUROPEAN + "\" xmlns:nc=\"http://entsoe.eu/ns/nc#\"").toFile());
		transformer.addSchema(TestProjects.sampleSchema());
		String text = build(transformer, output);
		assertTrue(text.contains(EUROPEAN_ROW), "the European row is written");
		assertFalse(text.contains("[.extension-prefix]"), "no row is labelled");
	}

	/**
	 * A profile whose {@code .owl} file binds the European namespace to another
	 * prefix, or binds {@code eu} to another namespace, is built exactly as one
	 * that declares neither: the file's prefixes apply.
	 */
	@ParameterizedTest
	@ValueSource(strings = { "xmlns:eur=\"http://iec.ch/TC57/CIM100-European#\"",
			"xmlns:eu=\"http://example.com/CIMUtilTest/other#\"" })
	void aProfilesOwnDeclarationsDoNotOverrideTheFile(String declaration, @TempDir Path folder,
			@TempDir Path expected, @TempDir Path actual) throws Exception {
		CLIProfileTransformer declaring = TestProjects.sample();
		declaring.setProfile(profileDeclaring(folder, declaration).toFile());
		assertEquals(build(TestProjects.sample(), expected), build(declaring, actual));
	}

	/**
	 * The {@code ttl} builder writes the profile model itself, so its output
	 * declares the file's prefixes, as CIMTool's output does.
	 */
	@Test
	void ttlDeclaresThePrefixesOfTheFile(@TempDir Path output) throws Exception {
		String text = build(TestProjects.sample(), "ttl", output);
		assertTrue(Pattern.compile("@prefix eu: +<" + Pattern.quote(TestProjects.CIM100_EUROPEAN) + ">").matcher(text)
				.find(), "ttl declares eu");
		assertTrue(Pattern.compile("@prefix nc: +<http://entsoe\\.eu/ns/nc#>").matcher(text).find(),
				"ttl declares nc");
	}

	private static void assertEveryRowLabelled(String text, String row, String prefix) {
		int rows = 0;
		for (String line : text.split("\\r?\\n")) {
			if (line.contains(row)) {
				rows++;
				assertTrue(line.contains(label(prefix) + row), "row is labelled " + prefix + ": " + line);
			}
		}
		assertTrue(rows > 0, "a row for " + row + " is written");
	}

	/** A transformer for the sample project, with nothing loaded. */
	private static CLIProfileTransformer transformer() throws Exception {
		return new CLIProfileTransformer(new CLIBuilderPreferences(TestProjects.sampleProject().toFile()));
	}

	/**
	 * A copy of the sample profile, in a {@code Profiles} folder under
	 * {@code folder}, whose {@code rdf:RDF} element also carries
	 * {@code declaration}.
	 */
	private static Path profileDeclaring(Path folder, String declaration) throws Exception {
		String name = "Profiles/" + TestProjects.SAMPLE_PROFILE + ".owl";
		String owl = Files.readString(TestProjects.sampleProject().resolve(name), StandardCharsets.UTF_8);
		String anchor = "xmlns:uml=\"http://langdale.com.au/2005/UML#\"";
		assertEquals(1, owl.split(Pattern.quote(anchor), -1).length - 1, "the sample profile declares uml once");
		Path profile = folder.resolve(name);
		Files.createDirectories(profile.getParent());
		Files.writeString(profile, owl.replace(anchor, anchor + " " + declaration), StandardCharsets.UTF_8);
		return profile;
	}

	private static String build(CLIProfileTransformer transformer, Path output) throws Exception {
		return build(transformer, BUILDER, output);
	}

	private static String build(CLIProfileTransformer transformer, String builder, Path output) throws Exception {
		transformer.setBuilder(builder);
		transformer.setOutputDirectory(output.toFile());
		transformer.transform();
		return Files.readString(transformer.getOutputFile().toPath(), StandardCharsets.UTF_8);
	}
}
