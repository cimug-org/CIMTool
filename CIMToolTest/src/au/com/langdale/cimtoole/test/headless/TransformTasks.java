package au.com.langdale.cimtoole.test.headless;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Year;
import java.util.regex.Pattern;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;

import au.com.langdale.cimtoole.builder.ProfileBuildlets.AsciiDocBuildlet;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.LegacyRDFSBuildlet;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.SimpleOWLBuildlet;
import au.com.langdale.cimtoole.builder.ProfileBuildlets.XSDBuildlet;
import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.ProjectTest;
import au.com.langdale.kena.Format;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.NamespacePrefixes;

public class TransformTasks extends ProjectTest {

	public static final String PART9_CASES = "Part9";
	public static final String PART9_SAMPLE_PROFILE = "MeterReadings.owl";
	public static final String PART9_SCHEMA = "iec61970cim17v38_iec61968cim13v13b_iec62325cim03v17a_CIM100.2.qea";
	public static final String PART9_SCHEMA_NS = "http://iec.ch/TC57/2007/CIM-schema-cim12#";

	public static final XSDBuildlet xsdBuildlet = new XSDBuildlet("xsd", "xsd");
	public static final AsciiDocBuildlet asciiDocBuildlet = new AsciiDocBuildlet("adoc-article-rdfs", "article-rdfs.adoc");
	public static final SimpleOWLBuildlet simpleOwlBuildlet = new SimpleOWLBuildlet(Format.RDF_XML_ABBREV.toFormat(),
			"simple-owl", false);
	public static final LegacyRDFSBuildlet legacyRdfsBuildlet = new LegacyRDFSBuildlet(Format.RDF_XML.toFormat(),
			"legacy-rdfs", false);

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		setupSchema();
		setupProfile();
	}

	protected String getProfileForTesting() {
		return PART9_SAMPLE_PROFILE;
	}

	protected String getSchemaForTesting() {
		return PART9_SCHEMA;
	}

	protected String getSchemaNSForTesting() {
		return PART9_SCHEMA_NS;
	}
	
	protected void setupProfile() throws CoreException {
		setupProfile(getPart9Folder() + PART9_SAMPLE_PROFILE);
	}

	protected String getPart9Folder() {
		IPath rootPath = workspace.getRoot().getLocation();
		IPath part9Folder = rootPath.removeLastSegments(1).append(SAMPLES_FOLDER).append(PART9_CASES);
		String osString = part9Folder.addTrailingSeparator().toOSString();
		return osString;
	}

	public final void testXSDGeneration() throws CoreException {
		OntModel model = Task.getProfileModel(profile);
		xsdBuildlet.setFlagged(model, true);
		workspace.run(Task.saveProfile(profile, model), monitor);
		workspace.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, monitor);
		assertTrue("generated XSD exists", getRelated("xsd").exists());
		assertTrue("generated XSD valid",
				getRelated("xsd").findMaxProblemSeverity(null, true, IResource.DEPTH_ZERO) < IMarker.SEVERITY_ERROR);
	}

	public final void testCustomXSDGeneration() throws CoreException {
		workspace.run(Task.importRules(getRelated("xsd-xslt"), getSamplesFolder() + ALT_XSD_RULES), monitor);
		OntModel model = Task.getProfileModel(profile);
		xsdBuildlet.setFlagged(model, true);
		workspace.run(Task.saveProfile(profile, model), monitor);
		workspace.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, monitor);
		assertTrue("generated XSD exists", getRelated("xsd").exists());
		assertTrue("generated XSD valid",
				getRelated("xsd").findMaxProblemSeverity(null, true, IResource.DEPTH_ZERO) < IMarker.SEVERITY_ERROR);
	}

	public final void testAsciiDocGenerationEnsuresProfilesConfig() throws CoreException, IOException {
		IFile config = Info.getProfilesFolder(project).getFile(Task.PROFILES_ASCIIDOCTOR_CONFIG_FILE);
		assertFalse("config absent before the build", config.exists());
		OntModel model = Task.getProfileModel(profile);
		asciiDocBuildlet.setFlagged(model, true);
		workspace.run(Task.saveProfile(profile, model), monitor);
		workspace.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, monitor);
		assertTrue("generated AsciiDoc exists", getRelated("article-rdfs.adoc").exists());
		assertTrue("diagram referenced through profilesdir",
				read(getRelated("article-rdfs.adoc")).contains("plantuml::{profilesdir}/"));
		assertTrue("config created by the build", config.exists());
		assertTrue("config defines profilesdir", read(config).contains(":profilesdir: {asciidoctorconfigdir}"));
	}

	/**
	 * The simple OWL and legacy RDFS outputs are written with an xml:base, an XML
	 * declaration and the project's copyright, with its year filled in
	 * (issue #423). {@code cimtool-cli} writes these outputs through the same
	 * writer.
	 */
	public final void testRdfOutputsAreWrittenWithBaseDeclarationAndCopyright() throws CoreException, IOException {
		IFile copyright = Info.getMultiLineCopyrightFile(project);
		byte[] template = "Copyright ${year} Example Utility".getBytes(StandardCharsets.UTF_8);
		if (copyright.exists())
			copyright.setContents(new ByteArrayInputStream(template), true, false, monitor);
		else
			copyright.create(new ByteArrayInputStream(template), true, monitor);

		OntModel model = Task.getProfileModel(profile);
		simpleOwlBuildlet.setFlagged(model, true);
		legacyRdfsBuildlet.setFlagged(model, true);
		workspace.run(Task.saveProfile(profile, model), monitor);
		workspace.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, monitor);

		String expected = "Copyright " + Year.now().getValue() + " Example Utility";
		for (String ext : new String[] { "simple-owl", "legacy-rdfs" }) {
			assertTrue("generated " + ext + " exists", getRelated(ext).exists());
			String text = read(getRelated(ext));
			assertTrue(ext + " starts with an XML declaration", text.startsWith("<?xml "));
			assertTrue(ext + " declares an xml:base",
					Pattern.compile("xml:base=\"http://[^\"]+\"").matcher(text).find());
			assertTrue(ext + " carries the project copyright", text.contains(expected));
		}
	}

	/**
	 * The simple OWL and legacy RDFS outputs declare the prefixes of the schema's
	 * namespace prefixes file, without replacing a standard binding (issue #424).
	 * The prefixes are loaded with {@link NamespacePrefixes#init}, as parsing an
	 * EA project file with such a file beside it loads them, and are cleared
	 * again afterwards.
	 */
	public final void testRdfOutputsDeclareTheSchemaPrefixes() throws CoreException, IOException {
		String ext = "http://example.com/CIMToolTest/ext#";
		String other = "http://example.com/CIMToolTest/other#";
		loadPrefixes("ext=" + ext + "\numl=" + other + "\n");
		try {
			OntModel model = Task.getProfileModel(profile);
			simpleOwlBuildlet.setFlagged(model, true);
			legacyRdfsBuildlet.setFlagged(model, true);
			workspace.run(Task.saveProfile(profile, model), monitor);
			workspace.build(IncrementalProjectBuilder.INCREMENTAL_BUILD, monitor);

			for (String output : new String[] { "simple-owl", "legacy-rdfs" }) {
				String text = read(getRelated(output));
				assertTrue(output + " declares ext", text.contains("xmlns:ext=\"" + ext + "\""));
				assertTrue(output + " keeps the standard uml binding",
						text.contains("xmlns:uml=\"http://langdale.com.au/2005/UML#\""));
				assertFalse(output + " does not declare the other namespace", text.contains(other));
				assertFalse(output + " does not bind the empty prefix", text.contains("xmlns=\""));
			}
		} finally {
			loadPrefixes("");
		}
	}

	/** Loads the prefixes held for the test project, as parsing its EA project file would. */
	private void loadPrefixes(String lines) throws IOException {
		Path file = Files.createTempFile("TransformTasks", ".namespace-prefixes");
		try {
			Files.writeString(file, lines, StandardCharsets.UTF_8);
			NamespacePrefixes.init(project.getName(), file.toFile());
		} finally {
			Files.delete(file);
		}
	}

	private static String read(IFile file) throws CoreException, IOException {
		try (InputStream in = file.getContents(true)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}
}
