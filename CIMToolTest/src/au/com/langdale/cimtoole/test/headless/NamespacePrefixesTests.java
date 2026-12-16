/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimtoole.test.headless;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.CoreException;

import au.com.langdale.cimtoole.project.Info;
import au.com.langdale.cimtoole.project.Task;
import au.com.langdale.cimtoole.test.WorkspaceTest;
import au.com.langdale.kena.ModelFactory;
import au.com.langdale.kena.OntModel;
import au.com.langdale.xmi.NamespacePrefixes;

/**
 * CIMTool adds the prefixes of a schema's namespace prefixes file to each
 * profile model, through {@link NamespacePrefixes#addToModel}, when a profile
 * is created, loaded or saved. The builders receive the prefixes of the loaded
 * model (issue #421).
 *
 * <p>
 * The prefixes are loaded here directly with {@link NamespacePrefixes#init},
 * as parsing an EA project file loads them, so that no EA project file is
 * needed. Each test leaves no prefixes held for the test project.
 * </p>
 */
public class NamespacePrefixesTests extends WorkspaceTest {

	private static final String EXT = "http://example.com/CIMToolTest/ext#";
	private static final String OTHER = "http://example.com/CIMToolTest/other#";
	private static final String PROFILE_NS = "http://example.com/CIMToolTest/profile#";
	private static final String ENVELOPE = "Envelope";

	private IFile profile;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		workspace.run(Task.createProject(project, null), monitor);
		profile = Info.getProfilesFolder(project).getFile("PrefixProfile.owl");
		load("ext=" + EXT + "\n");
	}

	@Override
	protected void tearDown() throws Exception {
		load("");
		super.tearDown();
	}

	public final void testCreatedProfileDeclaresTheFilePrefixes() throws Exception {
		workspace.run(Task.createProfile(profile, PROFILE_NS, ENVELOPE), monitor);
		assertTrue("profile declares ext", read().contains("xmlns:ext=\"" + EXT + "\""));
	}

	public final void testLoadedProfileCarriesTheFilePrefixes() throws Exception {
		workspace.run(Task.createProfile(profile, PROFILE_NS, ENVELOPE), monitor);
		OntModel model = Task.getProfileModel(profile);
		assertEquals("ext bound in the loaded model", EXT, model.getNsPrefixMap().getNsPrefixURI("ext"));
	}

	public final void testSavingKeepsAPrefixTheProfileAlreadyBinds() throws Exception {
		workspace.run(Task.createProfile(profile, PROFILE_NS, ENVELOPE), monitor);
		OntModel model = ModelFactory.createMem();
		model.setNsPrefix("ext", OTHER);
		model.add(Task.getProfileModel(profile));
		workspace.run(Task.saveProfile(profile, model), monitor);
		String owl = read();
		assertTrue("ext keeps its binding", owl.contains("xmlns:ext=\"" + OTHER + "\""));
		assertFalse("the file's namespace is not declared", owl.contains(EXT));
	}

	/** Loads the prefixes held for the test project, as parsing its EA project file would. */
	private void load(String lines) throws IOException {
		Path file = Files.createTempFile("NamespacePrefixesTests", ".namespace-prefixes");
		try {
			Files.writeString(file, lines, StandardCharsets.UTF_8);
			NamespacePrefixes.init(project.getName(), file.toFile());
		} finally {
			Files.delete(file);
		}
	}

	private String read() throws CoreException, IOException {
		try (InputStream in = profile.getContents()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}
}
