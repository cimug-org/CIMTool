package au.com.langdale.cimutil.test;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDFS;

import au.com.langdale.kena.Format;
import au.com.langdale.kena.IO;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.kena.OntResource;
import au.com.langdale.kena.ResIterator;
import au.com.langdale.profiles.cl.CLIBuilderPreferences;
import au.com.langdale.profiles.cl.CLIProfileTransformer;
import au.com.langdale.profiles.cl.CLISchemaParser;
import au.com.langdale.profiles.cl.CLISettings;

/**
 * The CIMTool projects the CIMUtilTest tests run against.
 *
 * <ul>
 * <li><b>Minimal project</b>: one profile class and one attribute, defined
 * against a hand-written schema of the same size, in
 * {@code test-resources/minimal-project}. Quick to load, for tests that only
 * need a builder to run.</li>
 * <li><b>Sample project</b>: the profile in
 * {@code test-resources/sample-project}, defined against the CGMES CIM17
 * schema. The schema and its {@code .namespaces} and
 * {@code .namespace-prefixes} files, as in the cimug-org/CGMES-CIM17 project,
 * are taken from
 * {@code CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip}, so no second copy
 * is kept in the repository. The project is set up as the New Project wizard
 * sets up a project whose schema is an EA project file: shadow and mix-in
 * extensions merged, self-healing enabled, and the CIM 17 (CIM100)
 * namespace.</li>
 * <li><b>Unmerged sample project</b>: the same project, with the profile in
 * {@code test-resources/sample-project-unmerged}, as it is when a user leaves
 * the wizard's option to merge shadow and mix-in extensions unchecked. A class
 * then keeps a shadow class as a second parent. That setup is a mistake for an
 * EA project schema, but builders must not fail on it.</li>
 * <li><b>ProfileP1</b>: a small profile built by hand against the CGMES CIM17
 * schema in CIMTool 1.9.7, 2.3.1 and 2.4.0, and kept in
 * {@code test-resources/profile-p1} as each release saved it. In 2.3.1 and
 * 2.4.0 the profile class 'EndDevice' has the compound attribute
 * 'electronicAddress', the enumeration attribute 'kind' and the association
 * 'EndDeviceInfo', and 'EndDevice1' has the same three properties with the
 * byreference stereotype set on each; 'AssetKind', 'ElectronicAddress' and
 * 'EndDeviceInfo' are profile classes too. The 1.9.7 profile has 'kind' and
 * 'EndDeviceInfo' on 'EndDevice' and 'EndDevice1', and for its compound
 * attribute uses 'mainAddress' on 'Location' and 'Location1', with the
 * byreference stereotype set on each property of 'EndDevice1' and
 * 'Location1'.</li>
 * <li><b>Steps schema</b>: a small XMI schema with names from the CIM, in
 * {@code CIMToolTest/CIMToolTestFiles/ProfileEditorSteps}, imported with the
 * namespace that a test gives. For tests that edit a profile step by step.</li>
 * </ul>
 *
 * <p>
 * Each sample project is assembled and its schema parsed once per test run,
 * since parsing the CGMES schema takes several seconds. Tests must treat both
 * the project folder and the schema model as read-only and write their output
 * elsewhere.
 * </p>
 */
public final class TestProjects {

	/** The profile name of both projects' profile files, without extension. */
	public static final String MINIMAL_PROFILE = "MinimalProfile";
	public static final String SAMPLE_PROFILE = "SampleProfile";
	public static final String ENUMERATION_PROFILE = "EnumerationProfile";

	/** The CGMES CIM17 schema in CIMToolTestFiles-CGMES.zip. */
	public static final String CGMES_SCHEMA = "CIM17-2_CGMES31v01_PROF-20v02_NC23v66_MS10v01_DES10v01";

	public static final String CIM100 = "http://iec.ch/TC57/CIM100#";
	public static final String CIM100_EUROPEAN = "http://iec.ch/TC57/CIM100-European#";
	public static final String SAMPLE_PROFILE_NAMESPACE = "http://example.com/CIMUtilTest/SampleProfile#";

	/** The files of {@code ProfileEditorStepsTest}, below the repository root. */
	static final String STEPS_FILES = "CIMToolTest/CIMToolTestFiles/ProfileEditorSteps";

	private static final String TEST_FILES_ZIP = "CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip";

	private static final SampleProject MERGED = new SampleProject("sample-project", true);
	private static final SampleProject UNMERGED = new SampleProject("sample-project-unmerged", false);

	private TestProjects() {
	}

	/**
	 * Copies the minimal project into {@code project} and returns a transformer
	 * with its profile and schema loaded. The caller selects a builder or
	 * stylesheet and an output directory.
	 */
	public static CLIProfileTransformer minimal(Path project) throws IOException {
		return load(project, "/minimal-project/", "Profiles/" + MINIMAL_PROFILE + ".owl", "Schema/MinimalSchema.owl");
	}

	/**
	 * Copies the enumeration project into {@code project} and returns a
	 * transformer with its profile and schema loaded. The profile holds one
	 * enumeration, {@code UnitMultiplier}, with the literals {@code c}, {@code k}
	 * and {@code m}, and the literal {@code custom} in an extension namespace. The
	 * caller selects a builder or stylesheet and an output directory.
	 */
	public static CLIProfileTransformer enumeration(Path project) throws IOException {
		return load(project, "/enumeration-project/", "Profiles/" + ENUMERATION_PROFILE + ".owl",
				"Schema/EnumerationSchema.owl");
	}

	private static CLIProfileTransformer load(Path project, String resources, String profile, String schema)
			throws IOException {
		copyResource(resources + profile, project.resolve(profile));
		copyResource(resources + schema, project.resolve(schema));
		CLIProfileTransformer transformer = new CLIProfileTransformer(new CLIBuilderPreferences(project.toFile()));
		transformer.setProfile(project.resolve(profile).toFile());
		try (InputStream in = Files.newInputStream(project.resolve(schema))) {
			OntModel model = ModelFactory.createMem();
			IO.read(model, in, CIM100, Format.RDF_XML.toFormat());
			transformer.addSchema(model);
		}
		return transformer;
	}

	/**
	 * Returns a transformer with the sample profile and the parsed CGMES schema
	 * loaded. The caller selects a builder or stylesheet and an output directory.
	 */
	public static CLIProfileTransformer sample() throws Exception {
		return MERGED.transformer();
	}

	/**
	 * As {@link #sample()}, for the project imported with shadow and mix-in
	 * extensions left unmerged.
	 */
	public static CLIProfileTransformer sampleUnmerged() throws Exception {
		return UNMERGED.transformer();
	}

	/** The sample project folder, assembled on first use. */
	public static Path sampleProject() throws IOException {
		return MERGED.folder();
	}

	/** The unmerged sample project folder, assembled on first use. */
	public static Path sampleUnmergedProject() throws IOException {
		return UNMERGED.folder();
	}

	/** The CGMES schema of the sample project, parsed once as the CLI parses it. */
	public static OntModel sampleSchema() throws Exception {
		return MERGED.schema();
	}

	/** The CGMES schema of the unmerged sample project, parsed once. */
	public static OntModel sampleUnmergedSchema() throws Exception {
		return UNMERGED.schema();
	}

	/**
	 * The namespace prefixes loaded from the sample project's
	 * {@code .namespace-prefixes} file when its schema is parsed, as
	 * {@link CLISchemaParser#getNamespacePrefixes()} returns them to the CLI.
	 */
	public static Map<String, String> sampleNamespacePrefixes() throws Exception {
		return MERGED.namespacePrefixes();
	}

	/**
	 * The {@code .cimtool-settings} that the New Project wizard writes for an EA
	 * project schema with its defaults (merge shadow/mix-in extensions and
	 * self-healing both checked, CIM 17 namespace), and that the New Profile
	 * wizard adds for the sample profile. With {@code merge} false, the merge
	 * option is left unchecked.
	 */
	static String wizardSettings(boolean merge) {
		return "@prefix project: <http://cimtoole.langdale.com.au/2009/project/> .\n"
				+ "@prefix tool: <http://cimtoole.langdale.com.au/2009/setting#> .\n\n"
				+ "project: tool:merge_shadow_extensions \"" + merge + "\" ;\n"
				+ "        tool:self_heal_on_import \"true\" .\n\n"
				+ "<http://cimtoole.langdale.com.au/2009/project/Schema/" + CGMES_SCHEMA + ".qea>\n"
				+ "        tool:schema_namespace \"" + CIM100 + "\" .\n\n"
				+ "<http://cimtoole.langdale.com.au/2009/project/Profiles/" + SAMPLE_PROFILE + ".owl>\n"
				+ "        tool:profile_envelope \"Profile\" ;\n"
				+ "        tool:profile_namespace \"" + SAMPLE_PROFILE_NAMESPACE + "\" .\n";
	}

	/**
	 * A sample project: the profile in {@code test-resources/<resources>}, the
	 * CGMES schema and its {@code .namespaces} file, and a
	 * {@code .cimtool-settings} as written by the New Project and New Profile
	 * wizards.
	 */
	private static final class SampleProject {
		private final String resources;
		private final boolean merge;
		private Path folder;
		private OntModel schema;
		private Map<String, String> namespacePrefixes;

		SampleProject(String resources, boolean merge) {
			this.resources = resources;
			this.merge = merge;
		}

		CLIProfileTransformer transformer() throws Exception {
			Path project = folder();
			CLIProfileTransformer transformer = new CLIProfileTransformer(new CLIBuilderPreferences(project.toFile()));
			transformer.setProfile(project.resolve("Profiles/" + SAMPLE_PROFILE + ".owl").toFile());
			transformer.addSchema(schema());
			transformer.setNamespacePrefixes(namespacePrefixes());
			return transformer;
		}

		synchronized Path folder() throws IOException {
			if (folder != null)
				return folder;
			Path zip = repositoryRoot().resolve(TEST_FILES_ZIP);
			Path project = Files.createTempDirectory("cimutiltest-" + resources);
			Path schemaFolder = Files.createDirectories(project.resolve("Schema"));
			try (ZipFile archive = new ZipFile(zip.toFile())) {
				extract(archive, CGMES_SCHEMA + ".qea", schemaFolder);
				extract(archive, CGMES_SCHEMA + ".namespaces", schemaFolder);
				extract(archive, CGMES_SCHEMA + ".namespace-prefixes", schemaFolder);
			}
			copyResource("/" + resources + "/Profiles/" + SAMPLE_PROFILE + ".owl",
					project.resolve("Profiles/" + SAMPLE_PROFILE + ".owl"));
			Files.writeString(project.resolve(".cimtool-settings"), wizardSettings(merge), StandardCharsets.UTF_8);
			deleteOnExit(project);
			folder = project;
			return project;
		}

		synchronized OntModel schema() throws Exception {
			if (schema != null)
				return schema;
			File project = folder().toFile();
			CLISettings settings = new CLISettings(project);
			CLISchemaParser parser = new CLISchemaParser(settings, project);
			schema = parser.parse(settings.getSchemaFiles().get(0));
			namespacePrefixes = parser.getNamespacePrefixes();
			return schema;
		}

		synchronized Map<String, String> namespacePrefixes() throws Exception {
			schema();
			return namespacePrefixes;
		}
	}

	/**
	 * Finds the repository root by walking up from the working folder to the
	 * folder containing {@code CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip}.
	 * Tests needing it are skipped when run outside a repository checkout.
	 */
	public static Path repositoryRoot() {
		Path folder = Paths.get("").toAbsolutePath();
		while (folder != null && !Files.isRegularFile(folder.resolve(TEST_FILES_ZIP)))
			folder = folder.getParent();
		assumeTrue(folder != null, "not run from within a CIMTool repository checkout containing " + TEST_FILES_ZIP);
		return folder;
	}

	/**
	 * The small schema of {@code ProfileEditorStepsTest}, imported as the CLI and
	 * the New Project wizard import an XMI file.
	 *
	 * @param project   an empty folder for the project
	 * @param namespace the namespace to import the schema with
	 */
	public static OntModel stepsSchema(Path project, String namespace) throws Exception {
		Files.createDirectories(project.resolve("Schema"));
		Files.copy(repositoryRoot().resolve(STEPS_FILES).resolve("Steps.xmi"), project.resolve("Schema/Steps.xmi"));
		Files.writeString(project.resolve(".cimtool-settings"),
				"@prefix project: <http://cimtoole.langdale.com.au/2009/project/> .\n"
						+ "@prefix tool: <http://cimtoole.langdale.com.au/2009/setting#> .\n\n"
						+ "project: tool:merge_shadow_extensions \"true\" ;\n"
						+ "        tool:self_heal_on_import \"true\" .\n\n"
						+ "<http://cimtoole.langdale.com.au/2009/project/Schema/Steps.xmi>\n"
						+ "        tool:schema_namespace \"" + namespace + "\" .\n",
				StandardCharsets.UTF_8);
		File folder = project.toFile();
		CLISettings settings = new CLISettings(folder);
		return new CLISchemaParser(settings, folder).parse(settings.getSchemaFiles().get(0));
	}

	/** A new profile that has a header and no classes yet. */
	public static OntModel emptyProfile(String namespace) {
		OntModel profile = ModelFactory.createMem();
		String uri = namespace.substring(0, namespace.length() - 1);
		profile.createIndividual(uri, profile.createResource(OWL.Ontology.getURI()));
		return profile;
	}

	/** The ProfileP1 profile as the given CIMTool release saved it. */
	public static OntModel profileP1(String release) throws IOException {
		String resource = "/profile-p1/ProfileP1-" + release + ".owl";
		try (InputStream in = TestProjects.class.getResourceAsStream(resource)) {
			if (in == null)
				throw new IOException("Test resource not found: " + resource);
			OntModel model = ModelFactory.createMem();
			IO.read(model, in, "http://example.com/ProfileP1", Format.RDF_XML.toFormat());
			return model;
		}
	}

	/**
	 * The range of a property within a named profile class: the target of the
	 * owl:allValuesFrom restriction on the CIM100 property, as a profile records
	 * it.
	 * 
	 * @param model    The profile, on its own or merged with its schema.
	 * @param owner    The local name of the profile class, such as 'EndDevice1'.
	 * @param property The CIM100 property, such as 'Asset.kind'.
	 */
	public static OntResource range(OntModel model, String owner, String property) {
		for (ResIterator it = model.listSubjectsWithProperty(OWL.onProperty, model.createResource(CIM100 + property)); it
				.hasNext();) {
			OntResource restriction = it.nextResource();
			OntResource range = restriction.getResource(OWL.allValuesFrom);
			if (range == null)
				continue;
			for (ResIterator owners = model.listSubjectsWithProperty(RDFS.subClassOf, restriction); owners.hasNext();) {
				OntResource clss = owners.nextResource();
				if (clss.isURIResource() && clss.getURI().endsWith("#" + owner))
					return range;
			}
		}
		throw new AssertionError("the profile class " + owner + " restricts the range of " + property);
	}

	/** Copies a test resource to {@code target}, creating its folder. */
	public static void copyResource(String resource, Path target) throws IOException {
		Files.createDirectories(target.getParent());
		try (InputStream in = TestProjects.class.getResourceAsStream(resource)) {
			if (in == null)
				throw new IOException("Test resource not found: " + resource);
			Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static void extract(ZipFile archive, String name, Path folder) throws IOException {
		ZipEntry entry = archive.stream()
				.filter(e -> !e.isDirectory() && (e.getName().equals(name) || e.getName().endsWith("/" + name))).findFirst()
				.orElseThrow(() -> new IOException(name + " not found in " + archive.getName()));
		try (InputStream in = archive.getInputStream(entry)) {
			Files.copy(in, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static void deleteOnExit(Path folder) {
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			try (var paths = Files.walk(folder)) {
				paths.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
			} catch (IOException e) {
				// Best effort: the folder is in the system temporary directory.
			}
		}));
	}
}
