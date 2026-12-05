package au.com.langdale.xmi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import au.com.langdale.xmi.CIMInterpreter;
import au.com.langdale.xmi.CIMInterpreterFactory;
import au.com.langdale.xmi.StereotypedNamespaces;

/**
 * Tests that {@link CIMInterpreterFactory} chooses the interpreter, and so the
 * translator, by the schema file's extension: XMI files are read with
 * {@code LegacyTranslator} and EA project files with {@code Translator}. The
 * namespace rules differ between the two (issue #440).
 */
class CIMInterpreterFactoryTest {

	private static final String XMI_INTERPRETER = "au.com.langdale.xmi.LegacyCIMInterpreterImpl";
	private static final String EA_PROJECT_INTERPRETER = "au.com.langdale.xmi.CIMInterpreterImpl";

	@ParameterizedTest
	@ValueSource(strings = { "a.xmi", "A.XMI", "European_Extensions.Xmi" })
	void xmiFilesUseTheXmiInterpreter(String name) {
		assertInterpreter(XMI_INTERPRETER, name);
	}

	@ParameterizedTest
	@ValueSource(strings = { "a.eap", "a.eapx", "a.qea", "a.qeax", "a.feap", "A.QEA" })
	void eaProjectFilesUseTheEAProjectInterpreter(String name) {
		assertInterpreter(EA_PROJECT_INTERPRETER, name);
	}

	/** Both factory methods choose the same interpreter for a file. */
	private static void assertInterpreter(String expected, String name) {
		File file = new File(name);
		CIMInterpreter plain = CIMInterpreterFactory.create(file);
		CIMInterpreter withNamespaces = CIMInterpreterFactory.create(new StereotypedNamespaces(), file);
		assertEquals(expected, plain.getClass().getName(), name);
		assertEquals(expected, withNamespaces.getClass().getName(), name);
	}
}
