package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import au.com.langdale.cimutil.test.TestProjects;

/**
 * Tests that the {@code rdfs-2020} builder gives every enumeration literal its
 * enumeration as its {@code rdf:type}. The builder took the type from the
 * literal's URI by cutting it at the first dot followed by the literal's name,
 * so a literal whose name, preceded by a dot, also occurs in the namespace was
 * cut short: {@code UnitMultiplier.c} in {@code http://iec.ch/TC57/CIM100#}
 * was given the type {@code http://iec} (issue #451).
 *
 * <p>
 * The enumeration project holds {@code UnitMultiplier} with the literals
 * {@code c}, {@code k} and {@code m}. Only {@code c} was affected; {@code k}
 * and {@code m} show that the other literals are unchanged.
 * </p>
 */
class EnumerationLiteralTypeTest {

	private static final String RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";
	private static final String CIMS = "http://iec.ch/TC57/1999/rdf-schema-extensions-19990926#";

	@TempDir
	Path dir;

	@Test
	void everyLiteralHasItsEnumerationAsItsType() throws Exception {
		Map<String, String> expected = new TreeMap<>();
		expected.put("#UnitMultiplier.c", "#UnitMultiplier");
		expected.put("#UnitMultiplier.k", "#UnitMultiplier");
		expected.put("#UnitMultiplier.m", "#UnitMultiplier");

		assertEquals(expected, literalTypes());
	}

	/** Runs the rdfs-2020 builder and returns the rdf:type of each enumeration literal by its rdf:about. */
	private Map<String, String> literalTypes() throws Exception {
		CLIProfileTransformer transformer = TestProjects.enumeration(dir.resolve("project"));
		transformer.setBuilder("rdfs-2020");
		transformer.setOutputDirectory(dir.resolve("output").toFile());
		transformer.transform();

		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		Document output = factory.newDocumentBuilder().parse(transformer.getOutputFile());

		Map<String, String> types = new TreeMap<>();
		NodeList descriptions = output.getElementsByTagNameNS(RDF, "Description");
		for (int i = 0; i < descriptions.getLength(); i++) {
			Element description = (Element) descriptions.item(i);
			if (!isEnumerationLiteral(description))
				continue;
			Element type = (Element) description.getElementsByTagNameNS(RDF, "type").item(0);
			types.put(description.getAttributeNS(RDF, "about"), type.getAttributeNS(RDF, "resource"));
		}
		return types;
	}

	private static boolean isEnumerationLiteral(Element description) {
		NodeList stereotypes = description.getElementsByTagNameNS(CIMS, "stereotype");
		for (int i = 0; i < stereotypes.getLength(); i++)
			if ("enum".equals(stereotypes.item(i).getTextContent()))
				return true;
		return false;
	}
}
