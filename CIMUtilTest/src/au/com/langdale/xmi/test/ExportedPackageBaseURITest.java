package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.hp.hpl.jena.graph.Node;
import com.hp.hpl.jena.graph.Triple;

import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.CIMInterpreterFactory;
import au.com.langdale.xmi.XMIParser;

/**
 * Tests that, with XMI, the {@code baseuri} of the exported package applies to
 * everything inside it. Sparx EA writes the package that was exported as the
 * {@code UML:Model} root of the XMI file, and the root's {@code baseuri} was
 * ignored, so the contents of the export took the schema namespace (issue #445).
 *
 * <p>
 * {@code European_Extensions.xmi} is the ENTSO-E European extensions as Sparx EA
 * exports them, where both the exported package {@code EuropeanCIMExtensions}
 * and the package {@code ExtIEC61970} inside it carry the {@code baseuri}
 * {@code http://iec.ch/TC57/CIM100-European#}. The tests remove the
 * {@code baseuri} of {@code ExtIEC61970} from a copy, so that only the exported
 * package carries one. {@code FlatExtensionExport.xmi} is an export whose root
 * holds its classes directly, with no packages inside it.
 * </p>
 */
class ExportedPackageBaseURITest {

	private static final String RESOURCES = "/namespace-rules/";
	private static final String SCHEMA_NAMESPACE = "http://example.org/default#";
	private static final String EUROPEAN = "http://iec.ch/TC57/CIM100-European#";
	private static final String CIM = "http://iec.ch/TC57/CIM100#";
	private static final String FLAT = "http://example.org/flat#";

	/** The baseuri tagged value of ExtIEC61970, the top-level package inside the European export. */
	private static final String EXT_IEC61970_BASEURI = "EAID_98EBF007_836C_4735_817B_7194F3325D49";

	/** The baseuri tagged value of the flat export's root. */
	private static final String FLAT_ROOT_BASEURI = "EAID_TV_ROOT_BASEURI";

	@TempDir
	Path dir;

	@ParameterizedTest(name = "Add package names: {0}")
	@ValueSource(booleans = { false, true })
	void theExportedPackageAloneGivesThePublishedResult(boolean packageNames) throws Exception {
		Path published = copy("European_Extensions.xmi");
		Path rootOnly = withoutTaggedValue(published, EXT_IEC61970_BASEURI, "RootOnly.xmi");
		assertEquals(statements(published, packageNames), statements(rootOnly, packageNames));
	}

	@ParameterizedTest(name = "Add package names: {0}")
	@ValueSource(booleans = { false, true })
	void theExportedPackagesBaseuriReachesItsContents(boolean packageNames) throws Exception {
		Path rootOnly = withoutTaggedValue(copy("European_Extensions.xmi"), EXT_IEC61970_BASEURI, "RootOnly.xmi");
		Set<String> uris = subjects(rootOnly, packageNames);
		for (String name : new String[] { "ExtIEC61970Version", "BoundaryPoint", "BoundaryPoint.fromEndIsoCode",
				"WindPowerPlant", "SolarPowerPlant.SolarGeneratingUnits", "LimitKind.patl",
				"IdentifiedObject.shortName" })
			assertTrue(uris.contains(EUROPEAN + name), name);
		assertTrue(uris.contains(CIM + "IdentifiedObject"), "a class's own baseuri still applies to the class");
	}

	@Test
	void typePlaceholdersAndPackagesKeepTheSchemaNamespace() throws Exception {
		Path rootOnly = withoutTaggedValue(copy("European_Extensions.xmi"), EXT_IEC61970_BASEURI, "RootOnly.xmi");
		Set<String> uris = subjects(rootOnly, false);
		for (String name : new String[] { "PowerSystemResource", "ConnectivityNode", "Package_ExtIEC61970",
				"Package_ExtEuCore" })
			assertTrue(uris.contains(SCHEMA_NAMESPACE + name), name);
	}

	@ParameterizedTest(name = "Add package names: {0}")
	@ValueSource(booleans = { false, true })
	void theContentsOfAFlatExportTakeTheRootsBaseuri(boolean packageNames) throws Exception {
		Set<String> uris = subjects(copy("FlatExtensionExport.xmi"), packageNames);
		for (String name : new String[] { "Widget", "Gadget", "WidgetKind", "Widget.size", "WidgetKind.big",
				"Widget.Gadgets", "Gadget.Widget" })
			assertTrue(uris.contains(FLAT + name), name);
		for (String name : new String[] { "FlatExt", "IdentifiedObject" })
			assertTrue(uris.contains(SCHEMA_NAMESPACE + name), "type placeholder " + name);
	}

	@Test
	void withoutARootBaseuriTheContentsTakeTheSchemaNamespace() throws Exception {
		Path untagged = withoutTaggedValue(copy("FlatExtensionExport.xmi"), FLAT_ROOT_BASEURI, "Untagged.xmi");
		Set<String> uris = subjects(untagged, false);
		for (String name : new String[] { "Widget", "Widget.size", "WidgetKind.big", "Widget.Gadgets" })
			assertTrue(uris.contains(SCHEMA_NAMESPACE + name), name);
		assertFalse(uris.stream().anyMatch(u -> u.startsWith(FLAT)), "nothing takes the removed baseuri");
	}

	private Path copy(String name) throws IOException {
		Path target = dir.resolve(name);
		try (InputStream in = getClass().getResourceAsStream(RESOURCES + name)) {
			if (in == null)
				throw new IOException("Test resource not found: " + RESOURCES + name);
			Files.copy(in, target);
		}
		return target;
	}

	/** Copies an XMI file without the UML:TaggedValue element of the given id. */
	private Path withoutTaggedValue(Path xmi, String id, String name) throws IOException {
		String text = Files.readString(xmi, StandardCharsets.ISO_8859_1);
		Matcher m = Pattern.compile("[ \\t]*<UML:TaggedValue xmi\\.id=\"" + Pattern.quote(id)
				+ "\"[\\s\\S]*?</UML:TaggedValue>\\r?\\n").matcher(text);
		assertTrue(m.find(), "tagged value " + id);
		Path target = dir.resolve(name);
		Files.writeString(target, m.replaceFirst(""), StandardCharsets.ISO_8859_1);
		return target;
	}

	/** Parses and interprets an XMI file as CIMTool imports it. */
	private static OntModel interpret(Path xmi, boolean packageNames) throws Exception {
		File file = xmi.toFile();
		XMIParser parser = new XMIParser();
		try (InputStream in = Files.newInputStream(xmi)) {
			parser.parse(in);
		}
		return CIMInterpreterFactory.create(file)
				.interpret(parser.getModel(), SCHEMA_NAMESPACE, null, packageNames, false, false).getModel();
	}

	private static Set<String> statements(Path xmi, boolean packageNames) throws Exception {
		Set<String> result = new TreeSet<>();
		for (Iterator<Triple> it = interpret(xmi, packageNames).getGraph().find(Node.ANY, Node.ANY, Node.ANY); it
				.hasNext();)
			result.add(it.next().toString());
		return result;
	}

	private static Set<String> subjects(Path xmi, boolean packageNames) throws Exception {
		Set<String> result = new TreeSet<>();
		for (Iterator<Triple> it = interpret(xmi, packageNames).getGraph().find(Node.ANY, Node.ANY, Node.ANY); it
				.hasNext();) {
			Node s = it.next().getSubject();
			if (s.isURI())
				result.add(s.getURI());
		}
		return result;
	}
}
