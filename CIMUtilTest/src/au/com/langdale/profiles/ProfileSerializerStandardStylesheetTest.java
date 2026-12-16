package au.com.langdale.profiles;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import javax.xml.transform.TransformerConfigurationException;

import org.junit.jupiter.api.Test;

/**
 * Tests that {@code ProfileSerializer} names the builder when the standard set
 * has no stylesheet for it. The serializer passed a missing stylesheet to the
 * XSLT processor as a null stream, which failed with a message about a null
 * {@code spec} that did not say which builder was missing (issue #452).
 */
class ProfileSerializerStandardStylesheetTest {

	private static final String MISSING = "no-such-builder";
	private static final String MESSAGE = "No stylesheet found for builder 'no-such-builder'";

	@Test
	void settingAMissingStylesheetNamesTheBuilder() {
		ProfileSerializer serializer = new ProfileSerializer(new ProfileModel());

		TransformerConfigurationException thrown = assertThrows(TransformerConfigurationException.class,
				() -> serializer.setStyleSheet(MISSING));

		assertEquals(MESSAGE, thrown.getMessage());
	}

	@Test
	void addingAMissingStylesheetNamesTheBuilder() {
		ProfileSerializer serializer = new ProfileSerializer(new ProfileModel());

		TransformerConfigurationException thrown = assertThrows(TransformerConfigurationException.class,
				() -> serializer.addStyleSheet(MISSING));

		assertEquals(MESSAGE, thrown.getMessage());
	}

	@Test
	void aStandardStylesheetIsStillFound() {
		ProfileSerializer serializer = new ProfileSerializer(new ProfileModel());

		assertDoesNotThrow(() -> serializer.setStyleSheet("indent"));
		assertDoesNotThrow(() -> serializer.addStyleSheet("indent"));
		assertDoesNotThrow(() -> serializer.setStyleSheet((String) null));
	}
}
