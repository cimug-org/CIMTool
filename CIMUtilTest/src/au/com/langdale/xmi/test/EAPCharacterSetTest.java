package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.healthmarketscience.jackcess.Database;
import com.healthmarketscience.jackcess.Database.FileFormat;
import com.healthmarketscience.jackcess.DatabaseBuilder;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.logging.SchemaImportLoggerFactory;
import au.com.langdale.xmi.EAPJackcessOpener;
import au.com.langdale.xmi.EAProjectParser;
import au.com.langdale.xmi.EAProjectParserFactory;

/**
 * Tests that the text of an {@code .eap} file is read with the right character
 * set. An {@code .eap} file is a Jet 3.5 database, whose text is stored in a
 * Windows code page. It was read with the JVM default character set, which is
 * UTF-8 from Java 18, so every non-ASCII character in a description became the
 * Unicode replacement character (issue #450).
 *
 * <p>
 * {@code CharactersetTest.eap} is a Jet 3.5 EA project file holding the
 * {@code Domain} package of the CIM with two of its enumerations,
 * {@code UnitSymbol} and {@code UnitMultiplier}, whose descriptions contain the
 * characters named in the constants below. The characters are written as
 * Unicode escapes so that this file does not depend on the encoding it is
 * compiled with.
 * </p>
 *
 * <p>
 * On a JVM whose default character set is already windows-1252 (Java 17 or
 * earlier on a Western European or US Windows system), the description tests
 * pass with or without {@link EAPJackcessOpener}. The tests of the opener
 * itself do not depend on the default.
 * </p>
 */
class EAPCharacterSetTest {

	private static final String RESOURCE = "/character-sets/CharactersetTest.eap";
	private static final String CIM = "http://iec.ch/TC57/CIM100#";

	private static final char SUPERSCRIPT_TWO = '\u00B2';
	private static final char SUPERSCRIPT_THREE = '\u00B3';
	private static final char DEGREE_SIGN = '\u00B0';
	private static final char MICRO_SIGN = '\u00B5';
	private static final char MIDDLE_DOT = '\u00B7';
	private static final char CAPITAL_THORN = '\u00DE';
	private static final char NO_BREAK_SPACE = '\u00A0';
	private static final char LEFT_SINGLE_QUOTE = '\u2018';
	private static final char RIGHT_SINGLE_QUOTE = '\u2019';
	private static final char LEFT_DOUBLE_QUOTE = '\u201C';
	private static final char RIGHT_DOUBLE_QUOTE = '\u201D';
	private static final char REPLACEMENT_CHARACTER = '\uFFFD';

	@TempDir
	Path dir;

	@Test
	void descriptionsKeepTheirNonAsciiCharacters() throws Exception {
		Map<String, String> descriptions = descriptions();

		assertEquals("Amperes squared (A" + SUPERSCRIPT_TWO + ").", descriptions.get("A2"));
		assertEquals("Volume in cubic metres (m" + SUPERSCRIPT_THREE + ").", descriptions.get("m3"));
		assertEquals("Ampere seconds (A" + MIDDLE_DOT + "s).", descriptions.get("As"));
		assertContains(descriptions.get("degC"), "the symbol is " + DEGREE_SIGN + "C.");
		assertContains(descriptions.get("gPerg"),
				"such a " + LEFT_SINGLE_QUOTE + MICRO_SIGN + RIGHT_SINGLE_QUOTE + " to express");
		assertContains(descriptions.get("dB"), "multiplier " + LEFT_DOUBLE_QUOTE + "d" + RIGHT_DOUBLE_QUOTE + " is");
		assertContains(descriptions.get("cosPhi"), "Note 2" + NO_BREAK_SPACE + ":");
	}

	@Test
	void classDescriptionsKeepTheirNonAsciiCharacters() throws Exception {
		Map<String, String> descriptions = descriptions();

		assertContains(descriptions.get("UnitSymbol"), "The degree symbol \"" + DEGREE_SIGN + "\" is replaced");
		assertContains(descriptions.get("UnitMultiplier"), "the symbol \"" + CAPITAL_THORN + "\" represents");
	}

	@Test
	void noDescriptionHoldsAReplacementCharacter() throws Exception {
		for (Map.Entry<String, String> description : descriptions().entrySet())
			assertFalse(description.getValue().indexOf(REPLACEMENT_CHARACTER) >= 0,
					"The description of " + description.getKey() + " holds a replacement character");
	}

	@Test
	void aJet3FileIsReadAsWindows1252() throws Exception {
		Database database = new EAPJackcessOpener().open(fixture(), null);
		try {
			assertEquals(FileFormat.V1997, database.getFileFormat());
			assertEquals(Charset.forName(EAPJackcessOpener.JET3_CHARSET_NAME), database.getCharset());
		} finally {
			database.close();
		}
	}

	@Test
	void theJackcessSystemPropertyTakesPrecedence() throws Exception {
		String previous = System.getProperty(EAPJackcessOpener.JET3_CHARSET_PROPERTY);
		System.setProperty(EAPJackcessOpener.JET3_CHARSET_PROPERTY, StandardCharsets.ISO_8859_1.name());
		try {
			Database database = new EAPJackcessOpener().open(fixture(), null);
			try {
				assertEquals(StandardCharsets.ISO_8859_1, database.getCharset());
			} finally {
				database.close();
			}
		} finally {
			if (previous == null)
				System.clearProperty(EAPJackcessOpener.JET3_CHARSET_PROPERTY);
			else
				System.setProperty(EAPJackcessOpener.JET3_CHARSET_PROPERTY, previous);
		}
	}

	@Test
	void aJet4FileKeepsItsOwnCharacterSet() throws Exception {
		File jet4 = dir.resolve("Jet4.eapx").toFile();
		DatabaseBuilder.create(FileFormat.V2000, jet4).close();

		Database database = new EAPJackcessOpener().open(jet4, null);
		try {
			assertEquals(FileFormat.V2000, database.getFileFormat());
			assertEquals(StandardCharsets.UTF_16LE, database.getCharset());
		} finally {
			database.close();
		}
	}

	/** Copies the fixture to the temporary folder, so that the original is never opened. */
	private File fixture() throws Exception {
		Path copy = dir.resolve("CharactersetTest.eap");
		TestProjects.copyResource(RESOURCE, copy);
		return copy.toFile();
	}

	/** Parses the fixture and returns each description in it by the label of what it describes. */
	private Map<String, String> descriptions() throws Exception {
		EAProjectParser parser = EAProjectParserFactory.createParser(CIM, fixture(), false, false, false,
				SchemaImportLoggerFactory.getLogger(EAPCharacterSetTest.class), null, null);
		parser.parse();
		OntModel model = parser.getModel();

		Map<String, String> descriptions = new TreeMap<>();
		ResIterator described = model.listSubjectsWithProperty(RDFS.comment);
		while (described.hasNext()) {
			OntResource resource = described.nextResource();
			descriptions.put(resource.getLabel(null), resource.getComment(null));
		}
		assertTrue(descriptions.size() > 100, "Only " + descriptions.size() + " descriptions were read");
		return descriptions;
	}

	private static void assertContains(String text, String expected) {
		assertTrue(text != null && text.contains(expected), "Expected <" + expected + "> in <" + text + ">");
	}
}
