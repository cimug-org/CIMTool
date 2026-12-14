package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.xmi.UML;

/**
 * Tests for ProfileStereotypes, which determines which stereotypes a user can
 * set on an element of a profile (issue #458). The profile editor and the
 * reorganizers both use it, so each kind of element the editor can select is
 * checked against every stereotype CIMTool knows.
 */
public class ProfileStereotypesTest {

	private static final String NS = "http://example.com/profile#";
	private static final String EXTENSION = "http://example.com/extensions#Reviewed";
	private static final Set<String> NO_EXTENSIONS = Collections.emptySet();

	/** Settable on every kind of element except the root of the profile. */
	private static final String[] COMMON = { "base", "extendedby", "extension", "hideondiagrams", "preserve", "union",
			"xsdelement" };

	private final OntModel model = ModelFactory.createMem();

	@Test
	public void theRootOfTheProfile() {
		OntResource root = model.createIndividual("http://example.com/profile", model.createResource(OWL.Ontology.getURI()));
		assertEquals(names("hideondiagrams"), editable(root));
	}

	@Test
	public void aTopLevelClass() {
		assertEquals(names(COMMON, "concrete", "description", "xsdattributegroup"), editable(model.createClass(NS + "Class")));
	}

	@Test
	public void aTopLevelEnumeration() {
		assertEquals(names(COMMON, "codelist"), editable(stereotyped(model.createClass(NS + "Kind"), UML.enumeration)));
	}

	@Test
	public void aTopLevelCompound() {
		assertEquals(names(COMMON), editable(stereotyped(model.createClass(NS + "Compound"), UML.compound)));
	}

	@Test
	public void anAssociation() {
		OntResource association = model.createClass();
		association.addProperty(OWL.unionOf, model.createResource(NS + "members"));
		assertEquals(names(COMMON, "byreference"), editable(association));
	}

	@Test
	public void anAttributeWhoseTypeIsAPrimitive() {
		assertEquals(names(COMMON, "xsdattribute"), editable(model.createIndividual(RDFS.Datatype)));
	}

	@Test
	public void anAttributeWhoseTypeIsAClass() {
		OntResource attribute = stereotyped(model.createClass(), UML.attribute);
		assertEquals(names(COMMON, "byreference", "codelist", "xsdattribute"), editable(attribute));
	}

	@Test
	public void anAttributeWhoseTypeIsAnEnumeration() {
		OntResource attribute = stereotyped(stereotyped(model.createClass(), UML.attribute), UML.enumeration);
		assertEquals(names(COMMON, "codelist"), editable(attribute));
	}

	@Test
	public void aStereotypeCIMToolDoesNotKnowIsNotEditable() {
		// for example a namespace stereotype of the schema, such as European
		assertFalse(ProfileStereotypes.isEditable(model.createClass(NS + "Class"), UML.NS + "european", NO_EXTENSIONS));
	}

	@Test
	public void aStereotypeOfTheProjectsExtensionsFileIsEditableOnEveryElement() {
		Set<String> extensions = Collections.singleton(EXTENSION);
		assertTrue(ProfileStereotypes.isEditable(model.createClass(NS + "Class"), EXTENSION, extensions));
		assertTrue(ProfileStereotypes.isEditable(model.createIndividual(RDFS.Datatype), EXTENSION, extensions));
		assertTrue(ProfileStereotypes.isEditable(null, EXTENSION, extensions));
		assertTrue(ProfileStereotypes.isEditableOnNamedClass(true, false, EXTENSION, extensions));
		assertFalse(ProfileStereotypes.isEditable(model.createClass(NS + "Class"), EXTENSION, NO_EXTENSIONS));
	}

	@Test
	public void nothingIsEditableWithoutAnElement() {
		for (String name : UML.stereotypes.keySet())
			assertFalse(ProfileStereotypes.isEditable(null, UML.stereotypes.get(name).getURI(), NO_EXTENSIONS), name);
	}

	@Test
	public void aNamedClassDescribedByItsKindGivesTheSameAnswerAsTheClassItself() {
		for (boolean enumeration : new boolean[] { false, true })
			for (boolean compound : new boolean[] { false, true }) {
				OntResource clss = model.createClass(NS + "Named" + enumeration + compound);
				if (enumeration)
					stereotyped(clss, UML.enumeration);
				if (compound)
					stereotyped(clss, UML.compound);
				for (String name : UML.stereotypes.keySet()) {
					String uri = UML.stereotypes.get(name).getURI();
					assertEquals(ProfileStereotypes.isEditable(clss, uri, NO_EXTENSIONS),
							ProfileStereotypes.isEditableOnNamedClass(enumeration, compound, uri, NO_EXTENSIONS),
							name + ", enumeration " + enumeration + ", compound " + compound);
				}
			}
	}

	/** The known stereotypes, by the names they are registered under, that a user can set on an element. */
	private Set<String> editable(OntResource subject) {
		Set<String> result = new TreeSet<String>();
		for (String name : UML.stereotypes.keySet())
			if (ProfileStereotypes.isEditable(subject, UML.stereotypes.get(name).getURI(), NO_EXTENSIONS))
				result.add(name);
		return result;
	}

	private static OntResource stereotyped(OntResource subject, com.hp.hpl.jena.graph.FrontsNode stereotype) {
		subject.addProperty(UML.hasStereotype, stereotype);
		return subject;
	}

	private static Set<String> names(String... names) {
		return new TreeSet<String>(Arrays.asList(names));
	}

	private static Set<String> names(String[] common, String... more) {
		Set<String> result = names(common);
		result.addAll(Arrays.asList(more));
		return result;
	}
}
