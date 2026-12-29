/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.cimutil.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import au.com.langdale.jena.TreeModelBase.Node;
import au.com.langdale.kena.OntResource;
import au.com.langdale.profiles.ProfileClass;
import au.com.langdale.profiles.ProfileClass.PropertyInfo;
import au.com.langdale.profiles.ProfileModel.Cardinality;
import au.com.langdale.profiles.ProfileModel.SortedNode;
import au.com.langdale.profiles.ProfileUtility.PropertySpec;
import au.com.langdale.profiles.Refactory;
import au.com.langdale.profiles.SelectionOption;
import au.com.langdale.profiles.SelectionOptions;

/**
 * Fails when a test edits a profile without {@link ProfileEditorSteps}, the
 * helper that offers and does what the Profile Editor does (issue #494).
 *
 * <p>
 * A test that calls the editing code directly can make a profile that no user
 * can make, and then prove something about it. This test reads the compiled
 * test classes, so it knows which class a call belongs to: adding a superclass
 * to a schema class is fine, and adding one to a {@link ProfileClass} is not. It
 * follows subclasses, those in the tests included. The tests of CIMToolTest are
 * searched as text, comments included, for those of the names that are not
 * common in other code.
 * </p>
 *
 * <p>
 * <b>What it cannot see:</b> a profile written as text, statements added one by
 * one, reflection, a stored profile file, options that are not named (passed as
 * a number, looked up by name, or taken from all options), a
 * {@link ProfileClass} made for a new class, which copies the stereotypes of its
 * schema class, a call through an interface that a test defines, and other code
 * of CIMUtil that writes a profile, such as the methods with which a reorganizer
 * writes its result. Such a profile still has to come from the editor or from a
 * release of CIMTool, and the test says from which.
 * </p>
 */
class EditingGuardTest {

	/** The tests that may call an editing method, with the methods. An entry no test needs fails this test. */
	private static final Map<String, Set<String>> EXCEPTIONS = Collections.singletonMap(
			// tests ProfileClass.setBaseClass itself
			"au.com.langdale.profiles.ProfileClassUnresolvedBaseTest", Collections.singleton("ProfileClass.setBaseClass"));

	private static final Class<?> HELPER = ProfileEditorSteps.class;

	/** The editing methods of each class. Those that CIMUtil adds in a subclass count too. */
	private static final Map<Class<?>, Pattern> EDITING = new HashMap<>();
	static {
		// Not setByReference and setConcrete, which the Repair and Reorganize wizard calls in the same way
		EDITING.put(Refactory.class, Pattern.compile("createProfileClass|findOrCreateNamedProfile|createCompleteProfile"
				+ "|createDefaultRange|createAllProperties|remove"));
		EDITING.put(ProfileClass.class, Pattern.compile("(add|create|remove|set)([A-Z]\\w*)?"));
		// Not createProfileClass, which only gives access to a class
		EDITING.put(PropertyInfo.class, Pattern.compile("set\\w*Cardinality"));
		EDITING.put(Cardinality.class, Pattern.compile("set\\w*Cardinality"));
		EDITING.put(SortedNode.class, Pattern.compile("(profileAdd|profileRemove|create|set)([A-Z]\\w*)?|destroy"));
		EDITING.put(PropertySpec.class, Pattern.compile("create"));
	}

	/** The options that the Add/Remove tab does not have. */
	private static final Set<String> NOT_IN_THE_EDITOR = new HashSet<>(
			Arrays.asList("SelectionOption.IncludeAllAssociations", "SelectionOption.UseProfileCardinality"));

	/**
	 * The names of editing methods that are not common in other code, and those
	 * options. Without arguments, createProfileClass only gives access to a class.
	 */
	private static final Pattern AS_TEXT = Pattern.compile("(?:\\.|::)\\s*(?:profileAdd\\w*|profileRemove"
			+ "|createProfileClass(?!\\s*\\(\\s*\\))|findOrCreateNamedProfile|createCompleteProfile|createDefaultRange"
			+ "|createAllProperties|create(?:All|Some)ValuesFrom|createSuperClass|(?:create|add|remove)UnionMember"
			+ "|(?:add|remove)Individual|setRestrictedEnum|setBaseClass|setReference"
			+ "|set(?:Inverse)?(?:Min|Max)Cardinality|setAsciiDoc)\\b"
			+ "|\\b(?:IncludeAllAssociations|UseProfileCardinality)\\b");

	@Test
	void testsEditProfilesOnlyWithTheHelper() throws Exception {
		Map<String, Set<String>> found = new HashMap<>();
		for (String test : testClasses()) {
			String outer = test.replaceAll("\\$.*", "");
			if (outer.equals(HELPER.getName()) || outer.equals(EditingGuardTest.class.getName()))
				continue;
			Set<String> calls = editingCalls(test);
			if (!calls.isEmpty())
				found.computeIfAbsent(outer, name -> new TreeSet<>()).addAll(calls);
		}
		assertEquals(EXCEPTIONS, found,
				"tests that edit a profile without ProfileEditorSteps. The first list is the exceptions, all of them needed");
	}

	@Test
	void theTestsOfCIMToolTestDoNotCallTheEditingCode() throws IOException {
		Path sources = TestProjects.repositoryRoot().resolve("CIMToolTest/src");
		List<String> found = new ArrayList<>();
		int read = 0;
		try (Stream<Path> files = Files.walk(sources)) {
			for (Path file : files.filter(path -> path.toString().endsWith(".java")).collect(Collectors.toList())) {
				read++;
				for (String call : inText(Files.readString(file)))
					found.add(sources.relativize(file) + ": " + call);
			}
		}
		assertTrue(read > 0, "there are source files in " + sources);
		assertEquals(Collections.emptyList(), found, "editing methods called in CIMToolTest");
	}

	// The guard itself

	/** Each way to call an editing method, and calls that are not editing. It is never run. */
	@SuppressWarnings("unused")
	private static final class Samples {
		static class OwnClass extends ProfileClass {
			private boolean settled;

			OwnClass(OntResource clss) {
				super(clss, "");
			}

			void addLine() {
			}
		}

		void editing(Refactory refactory, ProfileClass clss, PropertyInfo info, SortedNode node,
				Cardinality limits, PropertySpec spec, OwnClass own, OntResource resource, Collection<?> items) {
			refactory.createProfileClass(resource, false);
			clss.addSuperClass(resource);
			info.setMinCardinality(1);
			limits.setMaxCardinality(1);
			node.profileAddAll(items, new SelectionOptions(SelectionOption.IncludeAllAssociations));
			spec.create(clss);
			own.setReference(true);
			Consumer<Node> remove = node::profileRemove;
		}

		void notEditing(Refactory refactory, ProfileClass clss, PropertyInfo info, OwnClass own, OntResource resource) {
			own.settled = true;
			own.addLine();
			refactory.setByReference();
			clss.getBaseClass();
			info.createProfileClass();
			resource.addSuperClass(resource);
		}
	}

	@Test
	void everyWayToCallAnEditingMethodIsSeen() throws Exception {
		assertEquals(new TreeSet<>(Arrays.asList("Refactory.createProfileClass", "ProfileClass.addSuperClass",
				"PropertyInfo.setMinCardinality", "Cardinality.setMaxCardinality", "SortedNode.profileAddAll",
				"SortedNode.profileRemove", "PropertySpec.create",
				"ProfileClass.setReference", "SelectionOption.IncludeAllAssociations")),
				editingCalls(Samples.class.getName()));
	}

	@Test
	void aCallInTheTextOfATestIsSeen() {
		assertEquals(
				Arrays.asList("createProfileClass", "profileRemove", "setInverseMaxCardinality", "UseProfileCardinality",
						"IncludeAllAssociations"),
				inText("refactory.createProfileClass(base, true); run(node::profileRemove); info.setInverseMaxCardinality(3);"
						+ " SelectionOption.UseProfileCardinality; new SelectionOptions(IncludeAllAssociations)"));
		assertEquals(Collections.emptyList(), inText(
				"void createProfileClass() { info.createProfileClass().isReference(); resource.addSuperClass(other); }"));
	}

	private static List<String> inText(String source) {
		List<String> found = new ArrayList<>();
		for (Matcher call = AS_TEXT.matcher(source); call.find();)
			found.add(call.group().replaceAll("\\W", ""));
		return found;
	}

	/** The names of the compiled classes of this test project. */
	private static List<String> testClasses() throws Exception {
		Path folder = Paths.get(EditingGuardTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		String self = EditingGuardTest.class.getName().replace('.', '/') + ".class";
		assertTrue(Files.exists(folder.resolve(self)), "the compiled tests are in " + folder);
		try (Stream<Path> files = Files.walk(folder)) {
			return files.map(file -> folder.relativize(file).toString().replace('\\', '/'))
					.filter(name -> name.endsWith(".class") && !name.endsWith("-info.class"))
					.map(name -> name.substring(0, name.length() - ".class".length()).replace('/', '.')).sorted()
					.collect(Collectors.toList());
		}
	}

	/** The editing methods and options that a class refers to. */
	private static Set<String> editingCalls(String test) throws Exception {
		Set<String> found = new TreeSet<>();
		for (String[] member : members(test)) {
			Class<?> owner = load(member[0]);
			for (Map.Entry<Class<?>, Pattern> editing : EDITING.entrySet())
				if (member[2] == null && editing.getKey().isAssignableFrom(owner)
						&& editing.getValue().matcher(member[1]).matches() && isInProduction(owner, member[1]))
					found.add(editing.getKey().getSimpleName() + "." + member[1]);
			String name = owner.getSimpleName() + "." + member[1];
			if (NOT_IN_THE_EDITOR.contains(name))
				found.add(name);
		}
		return found;
	}

	/** Whether the class has a method of that name that no test has added. */
	private static boolean isInProduction(Class<?> owner, String method) {
		List<Method> methods = new ArrayList<>(Arrays.asList(owner.getMethods()));
		for (Class<?> clss = owner; clss != null; clss = clss.getSuperclass())
			methods.addAll(Arrays.asList(clss.getDeclaredMethods()));
		return methods.stream().anyMatch(each -> each.getName().equals(method) && !isTest(each.getDeclaringClass()));
	}

	private static boolean isTest(Class<?> clss) {
		CodeSource source = clss.getProtectionDomain().getCodeSource();
		return source != null
				&& source.getLocation().equals(EditingGuardTest.class.getProtectionDomain().getCodeSource().getLocation());
	}

	private static Class<?> load(String name) throws ClassNotFoundException {
		return name.startsWith("[") ? Object[].class : Class.forName(name, false, EditingGuardTest.class.getClassLoader());
	}

	/**
	 * The fields and methods that a class refers to, each with the class named
	 * with it, and marked if it is a field, from the constant pool of the class
	 * file (Java Virtual Machine Specification, section 4.4).
	 */
	private static List<String[]> members(String test) throws IOException {
		try (InputStream file = EditingGuardTest.class.getResourceAsStream("/" + test.replace('.', '/') + ".class");
				DataInputStream in = new DataInputStream(file)) {
			in.readInt(); // magic number
			in.readInt(); // version
			int size = in.readUnsignedShort();
			String[] texts = new String[size];
			int[][] entries = new int[size][];
			for (int ix = 1; ix < size; ix++) {
				int tag = in.readUnsignedByte();
				switch (tag) {
				case 1: // Utf8
					texts[ix] = in.readUTF();
					break;
				case 5: // Long
				case 6: // Double
					in.readLong();
					ix++; // takes two entries
					break;
				case 3: // Integer
				case 4: // Float
					in.readInt();
					break;
				case 7: // Class
				case 8: // String
				case 16: // MethodType
				case 19: // Module
				case 20: // Package
					entries[ix] = new int[] { tag, in.readUnsignedShort() };
					break;
				case 15: // MethodHandle
					in.readUnsignedByte();
					in.readUnsignedShort();
					break;
				case 9: // Fieldref
				case 10: // Methodref
				case 11: // InterfaceMethodref
				case 12: // NameAndType
				case 17: // Dynamic
				case 18: // InvokeDynamic
					entries[ix] = new int[] { tag, in.readUnsignedShort(), in.readUnsignedShort() };
					break;
				default:
					throw new IOException("constant " + tag + " in " + test);
				}
			}
			List<String[]> members = new ArrayList<>();
			for (int[] entry : entries)
				if (entry != null && entry[0] >= 9 && entry[0] <= 11)
					members.add(new String[] { texts[entries[entry[1]][1]].replace('/', '.'),
							texts[entries[entry[2]][1]], entry[0] == 9 ? "field" : null });
			return members;
		}
	}
}
