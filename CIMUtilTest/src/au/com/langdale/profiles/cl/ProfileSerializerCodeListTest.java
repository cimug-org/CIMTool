/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.ProfileEditorSteps;
import au.com.langdale.cimutil.test.ProfileEditorSteps.Option;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.xmi.UML;

/**
 * Tests that the codelist stereotype set on a local anonymous enumeration
 * reaches the builders (issue #462).
 *
 * <p>
 * An attribute whose type is a local anonymous enumeration is written to the
 * profile XML as one 'SimpleEnumerated' element carrying the attribute's
 * stereotypes. The codelist stereotype is set on the enumeration, so it is
 * carried onto that element too. Profiles made earlier may carry it on the
 * attribute instead, and are written as before. The XSD profile is made from the
 * sample project's schema with the steps of the profile editor, with
 * 'SynchronousMachine.coolantType' restricted to 'air' and 'water'.
 * </p>
 */
@NoNetwork
class ProfileSerializerCodeListTest {

	private static final String CIM = TestProjects.CIM100;

	@Test
	void theCodeListOnTheEnumerationIsWrittenOnTheAttribute(@TempDir Path temp) throws Exception {
		assertEquals(1, codeLists(serialize(temp, true, false)));
	}

	@Test
	void theCodeListOnTheAttributeIsWrittenAsBefore(@TempDir Path temp) throws Exception {
		assertEquals(1, codeLists(serialize(temp, false, true)));
	}

	@Test
	void theCodeListOnBothIsWrittenOnce(@TempDir Path temp) throws Exception {
		assertEquals(1, codeLists(serialize(temp, true, true)));
	}

	@Test
	void noCodeListIsWrittenWhereNoneIsSet(@TempDir Path temp) throws Exception {
		assertEquals(0, codeLists(serialize(temp, false, false)));
	}

	/** The number of codelist stereotypes on the element written for 'coolantType'. */
	private static int codeLists(Document xml) {
		NodeList elements = xml.getElementsByTagNameNS("*", "SimpleEnumerated");
		for (int ix = 0; ix < elements.getLength(); ix++) {
			Element element = (Element) elements.item(ix);
			if (!element.getAttribute("name").equals("coolantType"))
				continue;
			int found = 0;
			for (org.w3c.dom.Node node = element.getFirstChild(); node != null; node = node.getNextSibling())
				if (node instanceof Element && node.getLocalName().equals("Stereotype")
						&& node.getTextContent().trim().equals(UML.codelist.getURI()))
					found++;
			return found;
		}
		throw new AssertionError("the profile XML has a SimpleEnumerated element for 'coolantType'");
	}

	/**
	 * Builds the profile, with the codelist stereotype on the local enumeration,
	 * on the attribute, on both or on neither, and writes its profile XML.
	 */
	private static Document serialize(Path temp, boolean onEnumeration, boolean onAttribute) throws Exception {
		ProfileEditorSteps editor = new ProfileEditorSteps(
				TestProjects.emptyProfile(TestProjects.SAMPLE_PROFILE_NAMESPACE), TestProjects.sampleSchema());
		editor.add(CIM + "SynchronousMachine", Option.CONCRETE).select("SynchronousMachine");
		editor.add(CIM + "SynchronousMachine.coolantType").select("SynchronousMachine", "coolantType");
		editor.addLocalClass(CIM + "CoolantType").select("SynchronousMachine", "coolantType", "CoolantType");
		editor.removeAllValuesExcept("air", "water");
		if (onEnumeration)
			editor.stereotype(UML.codelist.getURI(), true);
		if (onAttribute)
			// 2.3.1 let a user set it here, and the editor no longer does
			editor.select("SynchronousMachine", "coolantType").selected().getSubject().addProperty(UML.hasStereotype,
					UML.codelist);

		File file = temp.resolve("Profiles").resolve("CodeList.owl").toFile();
		file.getParentFile().mkdirs();
		Files.write(file.toPath(), editor.save());

		CLIProfileTransformer transformer = TestProjects.sample();
		transformer.setProfile(file);
		transformer.setBuilder("xml");
		transformer.setOutputDirectory(temp.resolve("output").toFile());
		transformer.transform();

		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		return factory.newDocumentBuilder().parse(transformer.getOutputFile());
	}
}
