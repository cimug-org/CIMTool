/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.profiles.cl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.hp.hpl.jena.vocabulary.OWL;

import au.com.langdale.cimutil.test.NoNetwork;
import au.com.langdale.cimutil.test.TestProjects;
import au.com.langdale.jena.ModelWriter;
import au.com.langdale.kena.Composition;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.profiles.ProfileClass;
import au.com.langdale.profiles.Refactory;
import au.com.langdale.profiles.SelectionOptions;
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
 * attribute instead, and are written as before. The profile is built from the
 * sample project's schema the way the 'Add/Remove' tab builds it, with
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
		OntModel schema = TestProjects.sampleSchema();
		OntModel profile = ModelFactory.createMem();
		String namespace = TestProjects.SAMPLE_PROFILE_NAMESPACE;
		profile.createIndividual(namespace.substring(0, namespace.length() - 1),
				profile.createResource(OWL.Ontology.getURI()));
		OntModel full = Composition.merge(profile, schema);
		Refactory refactory = new Refactory(profile, full);

		ProfileClass machine = new ProfileClass(
				refactory.createProfileClass(full.createResource(CIM + "SynchronousMachine"), true),
				refactory.getNamespace());
		OntResource prop = full.createResource(CIM + "SynchronousMachine.coolantType");
		machine.createAllValuesFrom(prop, new SelectionOptions());
		ProfileClass range = machine.getPropertyInfo(prop).createProfileClass();
		ProfileClass local = new ProfileClass(range.createUnionMember(full.createResource(CIM + "CoolantType")),
				machine.getNamespace());
		local.addIndividual(full.createResource(CIM + "CoolantType.air"));
		local.addIndividual(full.createResource(CIM + "CoolantType.water"));
		if (onEnumeration)
			local.setStereotype(UML.codelist, true);
		if (onAttribute)
			range.setStereotype(UML.codelist, true);

		File file = temp.resolve("Profiles").resolve("CodeList.owl").toFile();
		file.getParentFile().mkdirs();
		try (OutputStream out = Files.newOutputStream(file.toPath())) {
			ModelWriter.write(profile, namespace, true, Format.RDF_XML_ABBREV.toFormat(), out, null);
		}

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
