/*
 * Copyright (c) 2026 the CIMTool contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package au.com.langdale.xmi;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.healthmarketscience.jackcess.Database;
import com.healthmarketscience.jackcess.Database.FileFormat;
import com.healthmarketscience.jackcess.DatabaseBuilder;
import com.healthmarketscience.jackcess.impl.JetFormat;

import net.ucanaccess.jdbc.JackcessOpenerInterface;

/**
 * Opens a Sparx EA project file for UCanAccess and fixes the character set used
 * to read its text.
 * <p>
 * An <code>.eap</code> file is a Jet 3.5 database. Jet 3.5 has no Unicode
 * support, so its text is stored in a single-byte Windows code page, and
 * Jackcess decodes it with the JVM default character set unless told otherwise.
 * Since Java 18 that default is UTF-8 on every platform, which turns each
 * non-ASCII character in a description (for example a superscript two, a degree
 * sign or a typographic quotation mark) into the Unicode replacement character.
 * <p>
 * This opener therefore reads Jet 3.5 files as {@value #JET3_CHARSET_NAME},
 * the code page of the models CIMTool is used with. A model written under a
 * different code page can be read by setting the Jackcess system property
 * {@link #JET3_CHARSET_PROPERTY} to the name of that character set, which then
 * takes precedence. Files in any other format (an <code>.eapx</code> file is a
 * Jet 4.0 database, which stores Unicode) are opened exactly as UCanAccess
 * opens them by default.
 * <p>
 * UCanAccess creates the opener by reflection from its class name, given in the
 * <code>jackcessOpener</code> connection property, so the class and its no
 * argument constructor must stay public.
 */
public class EAPJackcessOpener implements JackcessOpenerInterface {

	/** The character set a Jet 3.5 file is read with unless overridden. */
	public static final String JET3_CHARSET_NAME = "windows-1252";

	/**
	 * The Jackcess system property that, when set, names the character set for
	 * Jet 3.5 files and takes precedence over {@link #JET3_CHARSET_NAME}.
	 */
	public static final String JET3_CHARSET_PROPERTY = Database.CHARSET_PROPERTY_PREFIX + JetFormat.VERSION_3;

	private static final Logger log = LoggerFactory.getLogger(EAPJackcessOpener.class);

	@Override
	public Database open(File file, String password) throws IOException {
		Database database = openAsUCanAccessDoes(file);
		if (database.getFileFormat() == FileFormat.V1997 && !isCharsetConfigured()) {
			if (Charset.isSupported(JET3_CHARSET_NAME)) {
				database.setCharset(Charset.forName(JET3_CHARSET_NAME));
				log.debug("Reading {} as {}", file.getName(), JET3_CHARSET_NAME);
			} else {
				log.warn("The {} character set is not available, so {} is read as {}", JET3_CHARSET_NAME,
						file.getName(), database.getCharset());
			}
		}
		return database;
	}

	/**
	 * Opens the file the way UCanAccess's own default opener does: writable
	 * where Jackcess allows it, otherwise read only.
	 */
	private static Database openAsUCanAccessDoes(File file) throws IOException {
		DatabaseBuilder builder = new DatabaseBuilder(file);
		builder.setAutoSync(false);
		try {
			builder.setReadOnly(false);
			return builder.open();
		} catch (IOException e) {
			builder.setReadOnly(true);
			return builder.open();
		}
	}

	private static boolean isCharsetConfigured() {
		String configured = System.getProperty(JET3_CHARSET_PROPERTY);
		return configured != null && !configured.trim().isEmpty();
	}
}
