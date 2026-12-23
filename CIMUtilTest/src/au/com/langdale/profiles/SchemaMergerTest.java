package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.hp.hpl.jena.vocabulary.OWL2;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.profiles.SchemaMerger.ProblemType;
import au.com.langdale.profiles.SchemaMerger.Result;
import au.com.langdale.profiles.SchemaMerger.SchemaFile;

/**
 * Tests for {@link SchemaMerger}, which chooses the project's base CIM schema
 * and merges the schema files so that the base's ontology is the merged
 * schema's ontology (issue #391).
 */
class SchemaMergerTest {

	private static final String CIM = "http://iec.ch/TC57/CIM100";
	private static final String EUROPEAN = "http://iec.ch/TC57/CIM100-European";
	private static final String EXTENSIONS = "http://example.com/extensions";
	private static final String MAPPING = "http://www.ucaiug.io/mapping";
	private static final String CIM_GENERIC = "http://www.ucaiug.org/CIM-generic";

	/** A schema file whose model holds one header and one class. */
	private static SchemaFile file(String name, String ontology, boolean flagged) {
		OntModel model = ModelFactory.createMem();
		model.createIndividual(ontology, OWL2.Ontology);
		model.createClass(ontology + "#" + name.replace('.', '_'));
		return new SchemaFile(name, model, ontology + "#", flagged);
	}

	private static OntModel merged(Result result) {
		return ModelFactory.createMem(result.getGraph());
	}

	private static String ontology(Result result) {
		OntResource ontology = merged(result).getValidOntology();
		return ontology == null ? null : ontology.getURI();
	}

	private static ProblemType onlyProblem(Result result) {
		assertEquals(1, result.getProblems().size(), result.getProblems().toString());
		return result.getProblems().get(0).getType();
	}

	@Test
	void singleFileIsTheBase() {
		SchemaFile cim = file("cim.xmi", CIM, false);
		Result result = SchemaMerger.merge(Collections.singletonList(cim));
		assertSame(cim, result.getBase());
		assertEquals(CIM, ontology(result));
		assertTrue(result.getProblems().isEmpty());
	}

	@Test
	void flaggedFileIsTheBase() {
		SchemaFile eu = file("eu.xmi", EUROPEAN, false);
		SchemaFile cim = file("cim.xmi", CIM, true);
		Result result = SchemaMerger.merge(Arrays.asList(eu, cim));
		assertSame(cim, result.getBase(), "the flagged file is the base");
		assertEquals(CIM, ontology(result));
	}

	@Test
	void twoFlaggedFilesHaveNoBase() {
		Result result = SchemaMerger.merge(Arrays.asList(file("cim.xmi", CIM, true), file("eu.xmi", EUROPEAN, true)));
		assertNull(result.getBase());
		assertEquals(ProblemType.MULTIPLE_BASE_SCHEMAS, onlyProblem(result));
		assertTrue(result.hasErrors());
		assertNull(ontology(result));
	}

	@Test
	void withoutAFlagThereIsNoBase() {
		Result result = SchemaMerger.merge(Arrays.asList(file("eu.xmi", EUROPEAN, false), file("ext.xmi", EXTENSIONS, false)));
		assertNull(result.getBase());
		assertEquals(ProblemType.NO_BASE_SCHEMA, onlyProblem(result));
		assertEquals(2, result.getProblems().get(0).getFiles().size());
		assertNull(ontology(result));
	}

	/**
	 * No namespace selects the base: neither the namespace of the CIM nor the
	 * default of the Schema Namespace preference, which is only a default used
	 * when nothing else is provided (issue #391, Reference D-42).
	 */
	@Test
	void noNamespaceChoosesTheBase() {
		assertEquals(CIM_GENERIC + "#", SchemaMerger.DEFAULT_SCHEMA_NAMESPACE);
		SchemaFile cim = file("cim.xmi", CIM, false);
		SchemaFile generic = file("generic.xmi", CIM_GENERIC, false);
		SchemaFile secondCim = new SchemaFile("cim-b.owl", file("x", EXTENSIONS, false).getModel(), CIM + "#", false);
		Result result = SchemaMerger.merge(Arrays.asList(cim, generic, secondCim));
		assertNull(result.getBase());
		assertEquals(ProblemType.NO_BASE_SCHEMA, onlyProblem(result));
		assertEquals(3, result.getProblems().get(0).getFiles().size());
	}

	@Test
	void baseWithoutAHeaderGetsOneFromItsNamespace() {
		OntModel model = ModelFactory.createMem();
		model.createClass(CIM + "#ACLineSegment");
		SchemaFile base = new SchemaFile("cim.owl", model, CIM + "#", true);
		Result result = SchemaMerger.merge(Arrays.asList(base, file("eu.xmi", EUROPEAN, false)));
		assertSame(base, result.getBase());
		assertEquals(ProblemType.BASE_SCHEMA_NO_HEADER, onlyProblem(result));
		assertFalse(result.hasErrors(), "a header built from the namespace is a warning");
		assertEquals(CIM, ontology(result));
		assertEquals(1, model.size(), "nothing is written to the base file's model");
	}

	@Test
	void baseWithTwoHeadersHasNoBase() {
		SchemaFile base = file("cim.owl", CIM, true);
		base.getModel().createIndividual(EXTENSIONS, OWL2.Ontology);
		Result result = SchemaMerger.merge(Arrays.asList(base, file("eu.xmi", EUROPEAN, false)));
		assertNull(result.getBase());
		assertEquals(ProblemType.BASE_SCHEMA_HEADERS, onlyProblem(result));
		assertNull(ontology(result));
	}

	/**
	 * A base file whose headers have one root, the shape of a merged schema file
	 * written by CIMTool, is accepted: the root is the project's ontology, and the
	 * merged schema imports the base's other headers too, since the file's own
	 * imports are hidden (issue #391).
	 */
	@Test
	void baseWhoseHeadersHaveOneRootIsAccepted() {
		SchemaFile base = file("merged.owl", CIM, true);
		OntModel model = base.getModel();
		OntResource root = model.createIndividual(CIM, OWL2.Ontology);
		root.addProperty(OWL2.imports, model.createIndividual(EXTENSIONS, OWL2.Ontology));
		root.addProperty(OWL2.imports, model.createIndividual(MAPPING, OWL2.Ontology));
		Result result = SchemaMerger.merge(Arrays.asList(base, file("eu.xmi", EUROPEAN, false)));
		assertSame(base, result.getBase());
		assertTrue(result.getProblems().isEmpty(), result.getProblems().toString());
		assertEquals(CIM, ontology(result));
	}

	/**
	 * A chain of imports has one root, the header no other imports, so the base
	 * is accepted, as getValidOntology() would accept the merged schema
	 * (issue #391).
	 */
	@Test
	void baseWhoseHeadersFormAChainIsAccepted() {
		SchemaFile base = file("merged.owl", CIM, true);
		OntModel model = base.getModel();
		OntResource extensions = model.createIndividual(EXTENSIONS, OWL2.Ontology);
		model.createIndividual(CIM, OWL2.Ontology).addProperty(OWL2.imports, extensions);
		extensions.addProperty(OWL2.imports, model.createIndividual(MAPPING, OWL2.Ontology));
		Result result = SchemaMerger.merge(Arrays.asList(base, file("eu.xmi", EUROPEAN, false)));
		assertSame(base, result.getBase());
		assertTrue(result.getProblems().isEmpty(), result.getProblems().toString());
		assertEquals(CIM, ontology(result));
	}

	/** Headers that import each other have no root, so the base is a problem (issue #391). */
	@Test
	void baseWhoseHeadersImportEachOtherHasNoBase() {
		SchemaFile base = file("merged.owl", CIM, true);
		OntModel model = base.getModel();
		OntResource cim = model.createIndividual(CIM, OWL2.Ontology);
		OntResource extensions = model.createIndividual(EXTENSIONS, OWL2.Ontology);
		cim.addProperty(OWL2.imports, extensions);
		extensions.addProperty(OWL2.imports, cim);
		Result result = SchemaMerger.merge(Arrays.asList(base, file("eu.xmi", EUROPEAN, false)));
		assertNull(result.getBase());
		assertEquals(ProblemType.BASE_SCHEMA_HEADERS, onlyProblem(result));
		assertNull(ontology(result));
	}

	@Test
	void baseHeaderWithHashHasNoBase() {
		SchemaFile base = file("cim.owl", CIM + "#", true);
		Result result = SchemaMerger.merge(Arrays.asList(base, file("eu.xmi", EUROPEAN, false)));
		assertNull(result.getBase());
		assertEquals(ProblemType.BASE_SCHEMA_INVALID_URI, onlyProblem(result));
	}

	@Test
	void baseImportsEveryOtherFilesHeader() {
		SchemaFile cim = file("cim.xmi", CIM, true);
		Result result = SchemaMerger.merge(Arrays.asList(cim, file("eu.xmi", EUROPEAN, false), file("ext.owl", EXTENSIONS, false)));
		OntModel model = merged(result);
		OntResource base = model.createResource(CIM);
		assertTrue(base.hasProperty(OWL2.imports, model.createResource(EUROPEAN)));
		assertTrue(base.hasProperty(OWL2.imports, model.createResource(EXTENSIONS)));
		assertEquals(CIM, ontology(result));
	}

	@Test
	void anExtensionImportingTheBaseDoesNotChangeTheBase() {
		SchemaFile cim = file("cim.xmi", CIM, true);
		SchemaFile ext = file("ext.owl", EXTENSIONS, false);
		ext.getModel().createResource(EXTENSIONS).addProperty(OWL2.imports, ext.getModel().createResource(CIM));
		Result result = SchemaMerger.merge(Arrays.asList(cim, ext));
		assertEquals(CIM, ontology(result), "the extension's own import is hidden from the merged schema");
		assertFalse(merged(result).createResource(EXTENSIONS).hasProperty(OWL2.imports));
		assertTrue(ext.getModel().createResource(EXTENSIONS).hasProperty(OWL2.imports),
				"the file's own model keeps its import");
	}

	@Test
	void mergedSchemaHoldsEveryFilesContent() {
		List<SchemaFile> files = Arrays.asList(file("cim.xmi", CIM, true), file("eu.xmi", EUROPEAN, false));
		OntModel model = merged(SchemaMerger.merge(files));
		assertTrue(model.contains(model.createResource(CIM + "#cim_xmi"), com.hp.hpl.jena.vocabulary.RDF.type,
				com.hp.hpl.jena.vocabulary.OWL.Class));
		assertTrue(model.contains(model.createResource(EUROPEAN + "#eu_xmi"), com.hp.hpl.jena.vocabulary.RDF.type,
				com.hp.hpl.jena.vocabulary.OWL.Class));
	}

	@Test
	void nothingIsWrittenToTheFilesModels() {
		SchemaFile cim = file("cim.xmi", CIM, true);
		SchemaFile eu = file("eu.xmi", EUROPEAN, false);
		long cimSize = cim.getModel().size();
		long euSize = eu.getModel().size();
		OntModel model = merged(SchemaMerger.merge(Arrays.asList(cim, eu)));
		model.add(model.createResource(CIM), RDFS.comment, "written to the merged schema");
		assertEquals(cimSize, cim.getModel().size());
		assertEquals(euSize, eu.getModel().size());
	}

	@Test
	void anEAProjectFileIsTheBase() {
		SchemaFile qea = file("cim.qea", EUROPEAN, false);
		SchemaFile xmi = file("other.xmi", CIM, false);
		Result result = SchemaMerger.merge(Arrays.asList(xmi, qea));
		assertSame(qea, result.getBase(), "the EA project file is the base");
		assertEquals(EUROPEAN, ontology(result));
		assertTrue(result.getProblems().isEmpty());
	}

	@Test
	void anEAProjectFileOutranksAFlagOnAnotherFile() {
		SchemaFile qea = file("cim.qea", CIM, false);
		SchemaFile owl = file("ext.owl", EXTENSIONS, true);
		Result result = SchemaMerger.merge(Arrays.asList(qea, owl));
		assertSame(qea, result.getBase());
		assertEquals(ProblemType.IGNORED_BASE_FLAG, onlyProblem(result));
		assertEquals(Collections.singletonList(owl), result.getProblems().get(0).getFiles());
		assertFalse(result.hasErrors(), "an ignored flag is a warning");
		assertEquals(CIM, ontology(result));
	}

	@Test
	void anEAProjectFileFlaggedAsTheBaseHasNoProblem() {
		SchemaFile qea = file("cim.QEA", CIM, true);
		Result result = SchemaMerger.merge(Arrays.asList(qea, file("ext.owl", EXTENSIONS, false)));
		assertSame(qea, result.getBase(), "extensions are matched without regard to case");
		assertTrue(result.getProblems().isEmpty());
	}

	@Test
	void twoEAProjectFilesHaveNoBase() {
		Result result = SchemaMerger.merge(Arrays.asList(file("a.eap", CIM, false), file("b.qea", EUROPEAN, true)));
		assertNull(result.getBase());
		assertEquals(ProblemType.MULTIPLE_EA_SCHEMAS, onlyProblem(result));
		assertTrue(result.hasErrors());
		assertNull(ontology(result));
	}

	@Test
	void selectBaseNeedsNoModels() {
		SchemaFile eu = new SchemaFile("eu.xmi", null, EUROPEAN + "#", false);
		SchemaFile cim = new SchemaFile("cim.xmi", null, CIM + "#", true);
		SchemaMerger.Selection selection = SchemaMerger.selectBase(Arrays.asList(eu, cim));
		assertSame(cim, selection.getBase());
		assertTrue(selection.getProblems().isEmpty());
	}

	@Test
	void problemsNameTheFilesInvolved() {
		Result result = SchemaMerger.merge(Arrays.asList(file("cim.xmi", CIM, true), file("eu.xmi", EUROPEAN, true)));
		String description = result.getProblems().get(0).getDescription();
		assertNotNull(description);
		assertTrue(description.contains("cim.xmi") && description.contains("eu.xmi"), description);
	}

	/**
	 * A schema mapping file as CIMTool writes it: its own ontology header and one
	 * Functional Property created in the Mapping Editor. CIMTool records no
	 * namespace for a mapping file.
	 */
	private static SchemaFile mapping(String name, String namespace, boolean flagged) {
		OntModel model = ModelFactory.createMem();
		model.createIndividual(MAPPING, OWL2.Ontology);
		model.createIndividual(MAPPING + "#IdentifiedObject.BoundaryPoint", OWL2.FunctionalProperty);
		return new SchemaFile(name, model, namespace, flagged);
	}

	/**
	 * A mapping file is not counted when choosing the base, so a schema file
	 * whose namespace is not the Schema Namespace is still the only schema file,
	 * and so the base (issue #391).
	 */
	@Test
	void aMappingFileDoesNotCountAsASecondSchemaFile() {
		SchemaFile extensions = file("ext.xmi", EXTENSIONS, false);
		Result result = SchemaMerger.merge(Arrays.asList(extensions, mapping("Mappings.mapping-ttl", null, false)));
		assertSame(extensions, result.getBase());
		assertTrue(result.getProblems().isEmpty(), result.getProblems().toString());
		assertEquals(EXTENSIONS, ontology(result));
	}

	/**
	 * A mapping file is not a candidate even when it has the CIM's namespace, so
	 * the one schema file beside it is the only one, and the base (issue #391).
	 */
	@Test
	void aMappingFileWithTheSchemaNamespaceIsNotACandidate() {
		SchemaFile cim = file("cim.xmi", CIM, false);
		Result result = SchemaMerger.merge(Arrays.asList(cim, mapping("Mappings.mapping-owl", CIM + "#", false)));
		assertSame(cim, result.getBase());
		assertTrue(result.getProblems().isEmpty(), result.getProblems().toString());
	}

	/**
	 * A flag on a mapping file is ignored, with a warning of its own type, since
	 * its remedy differs from a schema file's (issue #391).
	 */
	@Test
	void aFlagOnAMappingFileIsIgnored() {
		SchemaFile extensions = file("ext.xmi", EXTENSIONS, false);
		SchemaFile flaggedMapping = mapping("Mappings.mapping-owl", null, true);
		Result result = SchemaMerger.merge(Arrays.asList(extensions, flaggedMapping));
		assertSame(extensions, result.getBase());
		assertEquals(ProblemType.IGNORED_MAPPING_BASE_FLAG, onlyProblem(result));
		assertEquals(Collections.singletonList(flaggedMapping), result.getProblems().get(0).getFiles());
		assertFalse(result.hasErrors(), "an ignored flag is a warning");
	}

	/** Mapping files alone have no base (issue #391). */
	@Test
	void mappingFilesAloneHaveNoBase() {
		Result result = SchemaMerger.merge(Collections.singletonList(mapping("Mappings.mapping-owl", null, false)));
		assertNull(result.getBase());
		assertEquals(ProblemType.NO_BASE_SCHEMA, onlyProblem(result));
		assertTrue(result.hasErrors());
	}

	/**
	 * The selection lists the files the rules consider, without the mapping
	 * files, and the flagged ones among them, so that callers such as the Import
	 * Schema wizard take them from here (issue #391).
	 */
	@Test
	void theSelectionListsTheCandidatesWithoutMappingFiles() {
		SchemaFile cim = file("cim.xmi", CIM, false);
		SchemaFile european = file("eu.xmi", EUROPEAN, true);
		SchemaFile flaggedMapping = mapping("Mappings.mapping-owl", null, true);
		SchemaMerger.Selection selection = SchemaMerger.selectBase(Arrays.asList(cim, european, flaggedMapping));
		assertEquals(Arrays.asList(cim, european), selection.getCandidates());
		assertEquals(Collections.singletonList(european), selection.getFlaggedFiles());
		assertTrue(selection.getEAProjectFiles().isEmpty());
		assertSame(european, selection.getBase());
	}

	/**
	 * The selection lists every flagged candidate, including one whose flag is
	 * ignored beside the Enterprise Architect project file (issue #391).
	 */
	@Test
	void theSelectionListsTheEAProjectFileAndAnIgnoredFlag() {
		SchemaFile cim = file("cim.eap", CIM, false);
		SchemaFile european = file("eu.xmi", EUROPEAN, true);
		SchemaMerger.Selection selection = SchemaMerger.selectBase(Arrays.asList(cim, european));
		assertSame(cim, selection.getBase());
		assertEquals(Collections.singletonList(cim), selection.getEAProjectFiles());
		assertEquals(Collections.singletonList(european), selection.getFlaggedFiles());
		assertEquals(ProblemType.IGNORED_BASE_FLAG, selection.getProblems().get(0).getType());
		assertEquals(Collections.singletonList(european), selection.getProblems().get(0).getFiles());
	}

	/** Mapping files alone leave no candidates (issue #391). */
	@Test
	void mappingFilesAloneLeaveNoCandidates() {
		SchemaMerger.Selection selection = SchemaMerger
				.selectBase(Collections.singletonList(mapping("Mappings.mapping-ttl", null, false)));
		assertTrue(selection.getCandidates().isEmpty());
		assertTrue(selection.getFlaggedFiles().isEmpty());
		assertNull(selection.getBase());
	}
}
