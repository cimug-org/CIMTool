/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.ProfileEditorSteps;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Option;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.xmi.UML;

/**
 * Tests that the XSD builders write an attribute whose type is an enumeration
 * as an XML Schema attribute when it carries the xsdattribute stereotype,
 * whether its type is a named enumeration or a local anonymous enumeration
 * restricted to some of the literals (issue #462).
 *
 * <p>
 * The XSD profile is made from the sample project's schema with the steps of the
 * profile editor. 'SynchronousMachine' has three attributes:
 * 'type', of the named enumeration 'SynchronousMachineKind', and
 * 'coolantType', restricted to 'air' and 'water' by a local anonymous
 * enumeration, both with the xsdattribute stereotype; and 'operatingMode'
 * without it. 'OperationalLimitType' carries the xsdattributegroup stereotype
 * and has 'direction', restricted to 'high' and 'low' by a local anonymous
 * enumeration. The Part 100 builder must also write its import before the
 * attribute group.
 * </p>
 */
@NoNetwork
class XsdAttributeBuildersTest {

	private static final String XS = "http://www.w3.org/2001/XMLSchema";
	private static final String CIM = TestProjects.CIM100;

	@ParameterizedTest
	@ValueSource(strings = { "xsd", "xsd-part100-ed2" })
	void anAttributeOfANamedEnumerationIsWrittenAsAnAttribute(String builder, @TempDir Path temp) throws Exception {
		Element machine = complexType(build(builder, temp), "SynchronousMachine");
		Element attribute = child(machine, "attribute", "type");
		assertNotNull(attribute, builder + ": 'type' is an xs:attribute");
		assertEquals("m:SynchronousMachineKind", attribute.getAttribute("type"), builder);
		assertNull(child(machine, "element", "type"), builder + ": 'type' is not also an xs:element");
	}

	@ParameterizedTest
	@ValueSource(strings = { "xsd", "xsd-part100-ed2" })
	void anAttributeOfALocalAnonymousEnumerationIsWrittenAsAnAttribute(String builder, @TempDir Path temp)
			throws Exception {
		Element machine = complexType(build(builder, temp), "SynchronousMachine");
		Element attribute = child(machine, "attribute", "coolantType");
		assertNotNull(attribute, builder + ": 'coolantType' is an xs:attribute");
		assertEquals(names("air", "water"), literals(attribute), builder);
		assertNull(child(machine, "element", "coolantType"), builder + ": 'coolantType' is not also an xs:element");
	}

	@ParameterizedTest
	@ValueSource(strings = { "xsd", "xsd-part100-ed2" })
	void anAttributeWithoutTheStereotypeIsStillAnElement(String builder, @TempDir Path temp) throws Exception {
		Element machine = complexType(build(builder, temp), "SynchronousMachine");
		assertNotNull(child(machine, "element", "operatingMode"), builder);
		assertNull(child(machine, "attribute", "operatingMode"), builder);
	}

	@ParameterizedTest
	@ValueSource(strings = { "xsd", "xsd-part100-ed2" })
	void anAttributeGroupHoldsAnAttributeOfALocalAnonymousEnumeration(String builder, @TempDir Path temp)
			throws Exception {
		Document xsd = build(builder, temp);
		Element group = null;
		NodeList groups = xsd.getElementsByTagNameNS(XS, "attributeGroup");
		for (int ix = 0; ix < groups.getLength(); ix++) {
			Element candidate = (Element) groups.item(ix);
			if (candidate.getAttribute("name").equals("OperationalLimitType"))
				group = candidate;
		}
		assertNotNull(group, builder + ": the attribute group 'OperationalLimitType'");
		Element attribute = child(group, "attribute", "direction");
		assertNotNull(attribute, builder + ": 'direction' is in the attribute group");
		assertEquals(names("high", "low"), literals(attribute), builder);
	}

	/**
	 * The Part 100 builder imports the Part 100 message namespace for the
	 * envelope. XML Schema requires every import to precede every definition, and
	 * the attribute group written for 'OperationalLimitType' is a definition
	 * (issue #462).
	 */
	@ParameterizedTest
	@ValueSource(strings = { "xsd-part100-ed2" })
	void theImportPrecedesEveryDefinition(String builder, @TempDir Path temp) throws Exception {
		Element schema = build(builder, temp).getDocumentElement();
		boolean imported = false;
		for (org.w3c.dom.Node node = schema.getFirstChild(); node != null; node = node.getNextSibling()) {
			if (!(node instanceof Element) || !XS.equals(node.getNamespaceURI()))
				continue;
			String kind = node.getLocalName();
			if (kind.equals("import"))
				imported = true;
			else if (!kind.equals("annotation") && !kind.equals("include"))
				assertTrue(imported, builder + ": the xs:import precedes the first definition, xs:" + kind);
		}
		assertTrue(imported, builder + ": the schema imports the Part 100 message namespace");
	}

	/** Builds the profile described above, runs the builder over it, and parses the result. */
	private static Document build(String builder, Path temp) throws Exception {
		ProfileEditorSteps editor = new ProfileEditorSteps(
				TestProjects.emptyProfile(TestProjects.SAMPLE_PROFILE_NAMESPACE), TestProjects.sampleSchema());
		editor.add(Arrays.asList(CIM + "SynchronousMachine", CIM + "OperationalLimitType"), Option.CONCRETE);

		editor.select("SynchronousMachine").add(CIM + "SynchronousMachine.type");
		editor.select("SynchronousMachine", "type").add(CIM + "SynchronousMachineKind");
		editor.stereotype(UML.xsdattribute.getURI(), true);
		restrict(editor, "SynchronousMachine", "coolantType", "CoolantType", "air", "water");
		editor.select("SynchronousMachine", "coolantType").stereotype(UML.xsdattribute.getURI(), true);
		editor.select("SynchronousMachine").add(CIM + "SynchronousMachine.operatingMode");
		editor.select("SynchronousMachine", "operatingMode").add(CIM + "SynchronousMachineOperatingMode");

		editor.select("OperationalLimitType").stereotype(UML.xsdattributegroup.getURI(), true);
		restrict(editor, "OperationalLimitType", "direction", "OperationalLimitDirectionKind", "high", "low");

		File file = temp.resolve("Profiles").resolve("XsdAttributes.owl").toFile();
		file.getParentFile().mkdirs();
		Files.write(file.toPath(), editor.save());

		CLIProfileTransformer transformer = TestProjects.sample();
		transformer.setProfile(file);
		transformer.setBuilder(builder);
		transformer.setOutputDirectory(temp.resolve("output").toFile());
		transformer.transform();

		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		return factory.newDocumentBuilder().parse(transformer.getOutputFile());
	}

	/**
	 * Adds an attribute and restricts its type to some literals: creates a local,
	 * anonymous enumeration, which has every literal, and removes the others.
	 */
	private static void restrict(ProfileEditorSteps editor, String owner, String attribute, String enumeration,
			String... literals) {
		editor.select(owner).add(CIM + owner + "." + attribute);
		editor.select(owner, attribute).addLocalClass(CIM + enumeration);
		editor.select(owner, attribute, enumeration).removeAllValuesExcept(literals);
	}

	private static Element complexType(Document xsd, String name) {
		NodeList types = xsd.getElementsByTagNameNS(XS, "complexType");
		for (int ix = 0; ix < types.getLength(); ix++) {
			Element type = (Element) types.item(ix);
			if (type.getAttribute("name").equals(name))
				return type;
		}
		throw new AssertionError("the schema declares the complex type " + name);
	}

	/** The descendant xs:element or xs:attribute of the given name, or null. */
	private static Element child(Element parent, String kind, String name) {
		NodeList children = parent.getElementsByTagNameNS(XS, kind);
		for (int ix = 0; ix < children.getLength(); ix++) {
			Element child = (Element) children.item(ix);
			if (child.getAttribute("name").equals(name))
				return child;
		}
		return null;
	}

	private static Set<String> literals(Element attribute) {
		Set<String> found = new TreeSet<String>();
		NodeList values = attribute.getElementsByTagNameNS(XS, "enumeration");
		for (int ix = 0; ix < values.getLength(); ix++)
			found.add(((Element) values.item(ix)).getAttribute("value"));
		return found;
	}

	private static Set<String> names(String... names) {
		return new TreeSet<String>(Arrays.asList(names));
	}
}
