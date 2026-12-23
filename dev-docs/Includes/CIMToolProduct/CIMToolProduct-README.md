# CIMToolProduct

An Eclipse PDE product project that defines and packages the CIMTool application
as a standalone, distributable Eclipse RCP product.

This project contains no Java source of its own. Its sole purpose is to declare
the product identity, branding, launch configuration, and packaging metadata that
the Eclipse PDE build system uses to assemble a distributable CIMTool ZIP archive.



## Overview

In Eclipse PDE terminology a **product** is the outermost packaging unit. It
defines what an end user actually runs. The `CIMTool.product` file at the root of
this project is the authoritative descriptor for everything about the CIMTool
application from the user's perspective: its name, version, icons, splash screen,
JVM arguments, included plugins, and launcher name.

This project is responsible for:

1. Declaring the set of plugins that constitute the CIMTool application
2. Configuring branding assets (icons, splash screen, about dialog image)
3. Setting JVM arguments for the launched application
4. Defining default workspace preferences via `plugin_customization.ini`
5. Bundling `logging.properties` and `logback.xml` for extraction to the installation root at runtime, enabling the unified single-file logging architecture where all three logging subsystems (JUL, SLF4J-native, Log4j 1.x) converge into `logs/cimtool.log`
6. Producing the `CIMTool-<version>` ZIP archive via the Eclipse PDE product export



## Project Structure

```
CIMToolProduct/
├── CIMTool.product              ← Master product descriptor and the PDE export entry point
├── META-INF/
│   └── MANIFEST.MF             ← OSGi bundle manifest (au.com.langdale.cimtool.product)
├── build.properties            ← Declares files included in the bundle and export
├── plugin.xml                  ← Registers the product extension and branding properties
├── plugin.properties           ← Externalised strings for plugin.xml
├── plugin_customization.ini    ← Default workspace preferences (perspective, UI settings)
├── helpData.xml                ← Ordering of help table-of-contents entries
├── logging.properties          ← JUL pre-bridge config with handlers= empty and .level=ALL, so Logback is the sole output target
├── logback.xml                 ← Logback config for the SLF4J → Logback pipeline, extracted to the install root at startup
├── logback-dev.xml             ← Development-only Logback config, intentionally excluded from bin.includes and not bundled in the product export
├── release-cimtool.bat         ← Post-export signing and packaging pipeline for the Windows release
├── release-cimtool.sh          ← Packaging pipeline for a Linux export (no code signing), held ahead of Linux support
├── cimtool-about.png           ← Image shown in the Help > About dialog
├── splash.bmp                  ← Splash screen displayed on startup
├── cimtool-v2.ico              ← Windows application icon
├── cimtool-v2.icns             ← macOS application icon
├── cimtool-v2.xpm              ← Linux application icon
├── makeicons.sh                ← Script to regenerate icon assets from source
└── icons/                      ← Window title bar and taskbar icons at multiple resolutions
    ├── cimtool-v2_16x16.png
    ├── cimtool-v2_32x32.png
    ├── cimtool-v2_48x48.png
    ├── cimtool-v2_64x64.png
    ├── cimtool-v2_96x96.png
    ├── cimtool-v2_128x128.png
    ├── cimtool-v2_256x256.png
    └── ...                     ← BMP variants for Windows ICO assembly
```



## Dependencies on Other Projects

This project has **no compile-time dependencies**. It contains no Java source and
does not declare `Require-Bundle` dependencies in its MANIFEST. Instead it
references other plugins by symbolic name in `CIMTool.product` via the `<plugins>` list, which are resolved by the PDE export at packaging time.

The plugins that CIMTool.product explicitly includes which are developed within
this repository are:

| Plugin | Symbolic Name | Role |
| --- | --- | --- |
| CIMToolPlugin | `au.com.langdale.cimtoole` | Core Eclipse UI plugin: perspectives, editors, views, wizards, builders |
| CIMUtil | `au.com.langdale.cimutil` | Profile processing, XMI import, validation, XSLT transforms, CLI entry point |
| Kena | `au.com.langdale.kena` | RDF/OWL abstraction layer over Apache Jena |
| RCPUtil | `au.com.langdale.rcputil` | Reusable Eclipse RCP UI utilities (binding, builder, plumbing) |
| CIMToolHelp | `au.com.langdale.cimtoole.help` | Integrated HTML help documentation |
| com.cimphony.cimtoole | `com.cimphony.cimtoole` | Cimphony extensions: Ecore integration, additional buildlets |
| SLF4J Logback Binding | `io.ucaiug.slf4j.logback.binding` | OSGi fragment bundle: wires SLF4J 2.x to Logback as its logging provider |

All remaining plugins in the `<plugins>` list are Eclipse platform and third-party
plugins resolved from the active Eclipse target platform at export time.

`org.eclipse.m2e.logback` is intentionally excluded from the `<plugins>` list. This
m2e bundle registers a `LogbackConfigurator` OSGi service that re-configures Logback
after the initial startup sequence completes, replacing the FILE appender loaded from
`logback.xml` with its own console-only configuration. Including it causes
`logs/cimtool.log` to be created but remain permanently empty for the lifetime of the
JVM process.



## Key Configuration Files

### CIMTool.product

The central descriptor consumed by the PDE export wizard. Key settings:

| Setting | Value |
| --- | --- |
| Product UID | `au.com.langdale.cimtool.deployment` |
| Application | `org.eclipse.ui.ide.workbench` |
| Launcher name | `CIMTool` (produces `CIMTool.exe` on Windows, the platform for which releases are built) |
| JVM heap | `-Xms40m -Xmx4G` |
| Logging config (JUL) | `-Djava.util.logging.config.file=./logging.properties` |
| Logging config (Logback) | `-Dlogback.configurationFile=./logback.xml` |
| Java requirement | JavaSE-20, set for Windows and Linux; no macOS execution environment is set |

### plugin_customization.ini

Sets default Eclipse preference values that apply when a user first opens a new
workspace. Key settings:

- Opens the **CIMTool Perspective** by default (`au.com.langdale.cimtoole.CIMToolPerspective`)
- Enables new-style tabs
- Places the perspective switcher in the top-right
- Shows a progress indicator on startup
- Uses the window working set by default
- Orders the help books in the table of contents through `helpData.xml` (`org.eclipse.help/HELP_DATA`)

These are default values only, and users can override them through Eclipse preferences
and their choices are persisted per-workspace.

### logging.properties

Configures `java.util.logging` (JUL) for pre-bridge filtering in the CIMTool
application. This file is:

1. Bundled inside the `au.com.langdale.cimtool.product` plugin via `bin.includes`
2. Extracted by `CIMToolPlugin.extractLoggingProperties()` to the installation root on first startup
3. Loaded by the JVM on all subsequent startups via the `-Djava.util.logging.config.file=./logging.properties` JVM argument

`CIMToolPlugin.configureLogging()` installs `SLF4JBridgeHandler` at startup which
redirects all JUL events into the SLF4J → Logback pipeline. `logging.properties`
is therefore retained solely to ensure JUL does not pre-filter events before they reach the bridge, declaring `handlers=` empty and `.level=ALL`. JUL has no
handlers of its own, so Logback is the sole log output target. UCanAccess and
HSQLDB are set to `SEVERE` at the JUL level to keep their noise from reaching the
bridge at all.

Changes to `logging.properties` take effect on the next restart.

### logback.xml

Configures Logback for the CIMTool application. This file is:

1. Bundled inside the `au.com.langdale.cimtool.product` plugin via `bin.includes`
2. Extracted by `CIMToolPlugin.extractLoggingProperties()` to the installation root on first startup alongside `logging.properties`
3. Loaded by Logback via the `-Dlogback.configurationFile=./logback.xml` JVM argument

SLF4J is wired to Logback via the `io.ucaiug.slf4j.logback.binding` fragment bundle,
a minimal OSGi fragment that attaches to `slf4j.api` and provides the
`META-INF/services/org.slf4j.spi.SLF4JServiceProvider` registration that makes
`LogbackServiceProvider` visible through `slf4j.api`'s classloader. This requires
no bytecode weaving and has no impact on security scanning tools.

The following logging sources route through `logback.xml`:

- **SLF4J API calls**: direct (Saxon-HE, m2e/Aether, UCanAccess, and other vendored libraries)
- **Log4j 1.x API calls**: routed via `log4j-over-slf4j` bridge in Kena
- **JUL API calls**: bridged via `SLF4JBridgeHandler` installed in `CIMToolPlugin.configureLogging()` at startup, including `System.out`/`System.err` console output in production mode which is routed through the `CIMTool.console` JUL logger

`logback.xml` configures a rolling `FileAppender` writing to `logs/cimtool.log`
under the installation root, rolling it over daily and at 10 MB, keeping 5 days of
history and at most 50 MB in total, suppresses spurious
UCanAccess/HSQLDB warnings at `ERROR` level, and sets the root logger to `WARN`
for production use.

> **Support diagnostics:** To capture detailed output when investigating a
> reported issue, change `<root level="WARN">` to `<root level="DEBUG">` or
> `<root level="TRACE">` in `logback.xml` and restart CIMTool. Restore to
> `WARN` when diagnostics are complete.

Changes to `logback.xml` take effect on the next restart.



## Release Process

The CIMTool release process consists of four sequential phases. All phases must be completed in order, with no phase beginning until the previous one is fully
complete and verified.

| Phase | Description |
| --- | --- |
| **1: Pre-Build Preparation** | Versioning, release notes, PR to master |
| **2: PDE Product Export** | Eclipse product export to a local directory |
| **3: Code Signing and Packaging** | Signing, cimtool-cli build, ZIP assembly, checksums |
| **4: Post-Build and Publishing** | `lib-repo/` PR, GitHub Release creation, tagging, artifact upload |

### Phase 1: Pre-Build Preparation

All preparation work must be completed, reviewed, and merged to master via Pull
Request **before** any build or signing activity begins. Master is intended to
always reflect the latest release state and must be in a clean, final condition
before the export is performed.

#### Versioning

Before performing a product export or any of the subsequent steps in the release
process, all relevant sub-project versions must be reviewed and updated as needed
to reflect the release being prepared. Shipping a release with stale or
inconsistent version values is difficult to retract once published, and will
produce incorrectly identified artifacts on the GitHub releases page. Version
review and update is the mandatory first step in every release cycle.

All CIMTool sub-projects follow **Semantic Versioning** as defined at [https://semver.org](https://semver.org). A version number takes the form `MAJOR.MINOR.PATCH`, where each element is incremented according to the following rules:

- **MAJOR**: incremented when incompatible API or behavioral changes are introduced that would break existing consumers of the component.
- **MINOR**: incremented when new functionality is added in a backward-compatible manner (new features, new builders, new extension points, etc.).
- **PATCH**: incremented for backward-compatible bug fixes, documentation corrections, or minor internal changes that do not alter the component's public interface or behavior.

#### Product-Aligned Projects

The following projects must always be versioned in lockstep with the primary CIMTool release version declared in `CIMTool.product`. When a new release is prepared, all of these must be updated consistently before the product export is run:

| Project | Version Descriptor(s) | Notes |
| --- | --- | --- |
| CIMToolProduct | `CIMTool.product`, `META-INF/MANIFEST.MF`, `plugin.xml` | Primary release anchor |
| CIMToolPlugin | `META-INF/MANIFEST.MF` | Core UI plugin, ships in every release |
| CIMToolHelp | `META-INF/MANIFEST.MF` | Help content is release-specific |
| CIMUtil | `META-INF/MANIFEST.MF` | Core processing library, ships in every release |
| RCPUtil | `META-INF/MANIFEST.MF` | Eclipse RCP utility layer, ships in every release |
| CIMToolFeature | `feature.xml` | Top-level feature version matches the product version; the `<plugin>` entries use `0.0.0` and require no manual updates, but the `<requires>` minimums for `au.com.langdale.cimutil`, `au.com.langdale.rcputil` and `au.com.langdale.cimtoole` are raised to the release version |

> **Note:** Before running a product export at release time, verify that all version references above are updated and consistent. Exporting with stale or mismatched version values will produce an incorrectly versioned distribution that is difficult to retract once published.

The CIMUtil `Bundle-Version` also decides when upgraded workspaces regenerate their artifacts: CIMTool regenerates a project's profile artifacts once when the running CIMUtil version is newer than the version recorded on the project (see [Regeneration After an Upgrade](../CIMToolPlugin/CIMToolPlugin-README.md#regeneration-after-an-upgrade)). A release that misses the CIMUtil bump therefore also leaves every upgraded workspace with the previous release's artifacts.

Two sets of minimum versions also follow the release but are not version descriptors of their own: the `<requires>` imports in `CIMToolFeature/feature.xml` noted above, and the `bundle-version` minimums for `au.com.langdale.cimutil`, `au.com.langdale.rcputil` and `au.com.langdale.cimtoole` in the `Require-Bundle` of `com.cimphony.cimtoole/META-INF/MANIFEST.MF`. Raising the latter changes com.cimphony.cimtoole's manifest, so its own version is then incremented as described under Independently-Versioned Projects. `ReleaseVersionConsistencyTest` does not check either set.

`ReleaseVersionConsistencyTest` in CIMUtilTest checks the descriptors in this table, together with the product's reference to the CIMTool feature, against `CIMTool.product`'s version, and the `cimtool-cli/pom.xml` project, `cimutil`, and `kena` versions against their bundles. It reports every mismatch in one run, so running it is the quickest way to confirm the versioning before the product export.

#### Independently-Versioned Projects

The following projects maintain their own version lifecycle and should only be updated when changes are actually made to that project:

| Project | Current Version | Notes |
| --- | --- | --- |
| Kena | `3.5.0` | RDF/OWL abstraction library; versioned on its own API contract independent of the CIMTool release cycle. **When Kena's version changes, the `kena` dependency version in `cimtool-cli/pom.xml` must also be updated to match before running `install-jars.bat`.** |
| com.cimphony.cimtoole | `1.1.2` | Cimphony extensions; versioned independently of the core product |
| CIMToolTest | `1.4.0` | Test suite; only increment when tests or test infrastructure are changed or added |
| CIMUtilTest | `1.1.0` | Test suite for CIMUtil; only increment when tests or test infrastructure are changed or added |
| KenaTest | `1.0.0` | Test suite for Kena; only increment when tests or test infrastructure are changed or added |
| SLF4J Logback Binding | `1.0.0` | `io.ucaiug.slf4j.logback.binding` fragment; only increment when the fragment changes |

#### Dormant Projects

The following projects are currently dormant. Their versions do not need to be actively managed or maintained:

| Project | Current Version |
| --- | --- |
| CIMToolUpdate | `1.8.3` |
| SKena | `1.1.0` |
| ScalaRCP | `1.1.0` |
| ScalaUtil | `1.1.0` |

#### Release Notes

Before the release is built, the public-facing release notes page must be updated.
This page is located at `docs/release-notes.md` in the repository and is the
source of content for the CIMTool website at
[https://cimtool.ucaiug.io](https://cimtool.ucaiug.io). A new entry for the
release being prepared must be added at the top of the file following the
established format used by prior releases.

The content of this entry is also used verbatim as the release notes body when
creating the GitHub Release in Phase 4. Authoring the release notes here first,
as part of the pre-build PR, ensures the notes are reviewed before publication
and that the GitHub Release and the public website remain in sync.

Once versioning updates and release notes are complete, open a Pull Request to
merge all changes to master and obtain the required review approval before
proceeding.

### Phase 2: PDE Product Export

The CIMTool distribution is produced via the Eclipse PDE product export. The export must always target a **Directory** destination. The distribution ZIP is produced by the code signing pipeline in the subsequent step, not by the PDE exporter directly.

1. From the Eclipse menu select **File > Export**
2. In the Export dialog select **Plug-in Development > Eclipse product** and click **Next**
3. Set the fields as shown in the screenshot below:
   - **Configuration:** `/CIMToolProduct/CIMTool.product`
   - **Root directory:** `CIMTool-<version>` (e.g. `CIMTool-2.3.0-RC8`), replaced with the actual release version being built
   - **Destination:** Select **Directory** and set the path to your release staging area (e.g. `D:\CIMTool-Releases`)
   - Check **Synchronize before exporting**
   - Check **Allow for binary cycles in target platform**
4. Click **Finish**

![Eclipse Product Export dialog](readme-images/Eclipse_Product_Export.png)

The export produces a versioned directory under the destination path:

```
<export-root>/
└── CIMTool-<version>/
    ├── CIMTool.exe             ← Windows launcher
    ├── CIMTool.ini             ← JVM arguments (heap, logging config paths)
    ├── logging.properties      ← Extracted here by CIMToolPlugin on first run
    ├── logback.xml             ← Extracted here by CIMToolPlugin on first run
    ├── jre/                    ← Bundled Java runtime (JavaSE-20); jre\bin\javaw.exe must exist
    ├── logs/                   ← Created by CIMToolPlugin on first run; contains cimtool.log
    ├── plugins/
    │   ├── au.com.langdale.cimtoole_<version>/
    │   ├── au.com.langdale.cimutil_<version>/
    │   ├── au.com.langdale.kena_<version>/
    │   └── ...
    └── ...
```

> **Note:** Neither `logging.properties` nor `logback.xml` at the installation
> root are placed there by the PDE export directly. Both are extracted from the
> `au.com.langdale.cimtool.product` plugin bundle at first startup by
> `CIMToolPlugin.extractLoggingProperties()`.

Before exporting:

1. In **Window > Preferences > Java > Installed JREs**, check whether the Java 20
   JRE to bundle is listed (Zulu 20 for 2.3.x and 2.4.0). If it isn't, add it.
2. In **Installed JREs > Execution Environments**, select **JavaSE-20** and check
   that this JRE is ticked. If it isn't, tick it.

**Verify the bundled JRE.** The export must contain `CIMTool-<version>\jre\bin\javaw.exe`. The JRE comes from the JavaSE-20 execution environment on the **Launching** tab of `CIMTool.product` ("Bundle JRE for this environment with the product"). PDE bundles the JRE that Eclipse assigns to JavaSE-20 under **Window > Preferences > Java > Installed JREs > Execution Environments**, and leaves it out without an error if none is assigned (the cause of the CIMTool 2.3.1 ZIP that was republished as release 2.3.1-r2). `release-cimtool.bat` stops before signing if the JRE is missing.

> **Note:** Do not launch the export before signing. A first launch writes runtime data into the `configuration` folder (including the OSGi bundle cache) and creates a `logs` folder, all of which would go into the ZIP. Check `java.home` (Help > About CIMTool > Installation Details > Configuration) on the extracted ZIP instead; it must end in `\CIMTool-<version>\jre`.

> **Note: exporting into an existing folder.** Each plug-in keeps its classes in an
> inner JAR (`cimtoole.jar` in `au.com.langdale.cimtoole`). On first start, the
> OSGi framework extracts that JAR to `configuration/org.eclipse.osgi/<id>/0/.cp/`
> and loads classes from the extracted copy. The bundle versions carry no build
> qualifier (for example `2.3.1`), so a later export into the same folder looks to
> the framework like the same bundle, and it keeps running the old extracted
> classes. Non-Java resources such as help pages are unaffected. After exporting
> into a folder that already holds a product, either:
>
> - start the product once with `CIMTool.exe -clean`, or
> - delete the `configuration/org.eclipse.osgi/` folder before starting.
>
> A release build exported into a new `CIMTool-<version>` folder is not affected.

Once the export completes, proceed immediately to Phase 3, Code Signing and Packaging, before creating the distribution ZIP.



### Phase 3: Code Signing and Packaging

> ⚠️ **Authorized Personnel Only**
>
> The code signing procedure described in this section may only be performed by a
> UCA vetted and approved representative. EV (Extended Validation) code signing
> requires a combination of specialized hardware and software installed and
> configured on a designated build machine: a SafeNet USB hardware security token
> issued by IdenTrust that physically stores the private signing key, the SafeNet
> Authentication Client (SAC) software that manages access to the token, and the
> Eclipse Temurin JDK and Windows SDK tools used to perform the signing operations.
> Because the private key never leaves the hardware token, the signing procedure
> can only be carried out on the machine where the token is present and the
> supporting software is installed. Unauthorized use of the signing certificate is
> a violation of the UCA Users Group's certificate policy and the terms of the
> IdenTrust EV certificate agreement.

All CIMTool release artifacts must be code signed before distribution. Signing serves two purposes: it assures end users that the software originates from the UCA International Users Group and has not been tampered with, and it prevents Windows SmartScreen from flagging the `CIMTool.exe` launcher as an unknown or untrusted application.

CIMTool uses an EV (Extended Validation) code signing certificate issued to **UCA USERS GROUP** by TrustID (IdenTrust). The certificate is stored on a SafeNet USB hardware token and the private key never leaves the token. All signing operations are performed on the hardware itself.

> **Certificate renewal:** The UCA Users Group EV code signing certificate is renewed annually per industry requirements. All releases must therefore be signed with an RFC 3161 TSA timestamp so that signed artifacts remain valid after the certificate expires. Releases signed with a timestamp remain trusted indefinitely regardless of certificate expiry. A renewal or reissue adds the new certificate to the hardware token and leaves the previous one there, so the script's `CERT_ALIAS` and `CERT_SHA1` must be updated before the next signing session, as described in [Verifying the Signing Certificate](#verifying-the-signing-certificate).

#### Prerequisites

Ensure the following are in place on the build machine before running the signing script:

1. **Eclipse Temurin JDK 20**: must be installed from [https://adoptium.net](https://adoptium.net). Temurin is specifically required because it includes the `SunPKCS11` security provider that `jarsigner` uses to communicate with the IdenTrust EV hardware token. Other OpenJDK distributions such as Zulu omit this provider and cannot be used for JAR signing. The script expects `jarsigner` at `C:\Program Files\Eclipse Adoptium\jdk-20.0.2.9-hotspot\bin\jarsigner.exe` (the default install location for the `OpenJDK20U-jdk_x64_windows_hotspot_20.0.2_9` installer); update the `JARSIGNER` variable in the script if your installation path differs.

2. **Windows SDK `signtool.exe`**: used to apply Authenticode signatures to `CIMTool.exe`. Installed with Visual Studio or as a standalone Windows SDK download. The script expects it at `C:\Program Files (x86)\Windows Kits\10\bin\10.0.26100.0\x64\signtool.exe`; update the `SIGNTOOL` variable in the script if your installation path differs.

3. **SafeNet Authentication Client (SAC)**: must be installed **and running**, and the IdenTrust EV USB token must be inserted, before launching the script. Installing SAC is not sufficient on its own: the SafeNet service that backs the PKCS#11 library must be active for `jarsigner` and `keytool` to reach the token, so launch SafeNet Authentication Client and confirm it lists the inserted token before running `release-cimtool.bat`. SAC installs the PKCS#11 library at `C:\Windows\System32\eTPKCS11.dll`; if this file is not found the script automatically attempts the alternate location `C:\Windows\System32\pkcs11.dll`.

4. **Token PIN**: the script prompts for the hardware token PIN once at startup
   using a masked input field. **No characters, asterisks, or cursor movement
   appear as the PIN is typed**. This is expected; type the PIN and press Enter
   once. Wait for the prompt to appear before typing, and avoid pressing Enter on
   an empty line, which submits no PIN and fails without authenticating. The PIN is
   held in memory for the duration of the signing session, cleared immediately on
   completion, and never written to disk.

5. **Signing certificate**: The `CERT_ALIAS` and `CERT_SHA1` variables in the
   script identify the certificate to sign with. `CERT_ALIAS` is the certificate's
   PKCS#11 alias, which `jarsigner` uses; it is a UUID that the token assigns
   internally and does not match the friendly display name (`UCA USERS GROUP`)
   shown in SafeNet Authentication Client. `CERT_SHA1` is the certificate's SHA-1
   thumbprint, which `signtool` and the script's certificate checks use. Both must
   name the current certificate, and both change whenever the certificate is renewed
   or reissued. See [Verifying the Signing Certificate](#verifying-the-signing-certificate).

#### Hardware Token PIN Management and Lockout Prevention

The UCA Users Group EV code signing key (used to sign all UCA open source project releases, not CIMTool alone) is protected by a PIN held entirely on the hardware token, and the token enforces its own retry counter. A sequence of failed authentication attempts can lock the token, and, depending on how the token was provisioned, a fully locked token may require replacement and certificate re-issuance. Understanding the token's PIN model before running a signing session is therefore essential.

**PIN objects on the token.** The IdenTrust EV token used to sign UCA open source project releases is a SafeNet/Thales IDPrime device that exposes more than one PIN object, and they are not interchangeable:

- **Token Passcode**: the user PIN that protects the code signing key, with a maximum of **15** retries on this token. SAC calls it the Token Passcode; the signing script calls it the token PIN, and `keytool` and `jarsigner` ask for it as the "keystore password". All three are the same value, and every wrong entry counts against the same counter. **A successful login does not restore the counter on this token.** In November 2026, after a sequence of failed attempts, a successful `keytool` login left SAC reporting 5 of 15 retries remaining, unchanged after the token was removed and reinserted. Each failed attempt should therefore be treated as permanently spent until the token is unlocked, as described in *Recovering a locked token* below.
- **Digital Signature PIN / PUK**: a separate PIN object (maximum 3 retries each) that exists on the token but does **not** protect the code signing key. Its much tighter limit is a hazard only if a signing operation is mistakenly bound to it.

To confirm which PIN protects the signing key, open the certificate's **Private key** detail in SafeNet Authentication Client (SAC): Advanced View > Tokens > IdenTrust Token > User certificates > the certificate. The field **Token authentication on board** reading **No** confirms the key is gated by the standard Token Passcode rather than a separate on-board authentication object. On this token the signing key uses the **eToken Base Cryptographic Provider** with key specification **AT_KEYEXCHANGE**, gated by the Token Passcode.

![SafeNet Authentication Client private key detail showing the signing key gated by the Token Passcode. Token authentication on board reads No, with key specification AT_KEYEXCHANGE](readme-images/SAC_Private_Key_PIN_Binding.png)

> ⚠️ **Inspecting token status is safe; guessing the PIN is not.** Viewing the token's properties and retry counters in SAC consumes no attempts, since only an actual authentication with an incorrect PIN decrements the counter. Before any signing session, inspect **Token Passcode retries remaining** in SAC. If it is below maximum, a previous session left the counter eroded; do not run anything that submits a PIN until the correct PIN is confirmed. Never "test" the token by trying candidate PINs.

![SafeNet Authentication Client token detail showing Token Passcode retries remaining against the maximum of 15](readme-images/SAC_Token_Passcode_Retries.png)

**Why the signing script fails fast.** `release-cimtool.bat` signs the entire `plugins/` set, more than 300 JARs for CIMTool 2.3.1, in a single loop. If that loop continued past a failed signing attempt, an incorrect PIN or an unusable keystore would produce one failed token authentication *per JAR*, draining the retry counter and locking the token within a single run. To prevent this, the script treats the first JAR as a live token-access test: if the first signing attempt fails, the script aborts immediately, before any further `jarsigner` invocation. A misconfigured run therefore costs at most one attempt rather than the entire counter. This guard is intentional and must be preserved in any future revision of the signing pipeline.

> **Note: Distinguishing a keystore-load failure from a PIN failure:** Not every `jarsigner` failure is a wrong-PIN failure, and the distinction matters for the retry counter. A failure reported as `keystore load: load failed` or a provider error generally occurs in the JVM/PKCS#11 provider layer *before* a PIN is ever submitted to the token, and does not necessarily decrement the retry counter. A common cause on JDK 9 and later is the deprecated `-providerClass sun.security.pkcs11.SunPKCS11` invocation, which can fail to load the provider; the supported form is `-addprovider SunPKCS11` (retaining `-providerArg <pkcs11.cfg>`). To verify token access independently of the full pipeline, run a single `keytool` listing with PKCS#11 debug enabled, using the configuration file created in step 4 of [Verifying the Signing Certificate](#verifying-the-signing-certificate). Run the command on its own and type the PIN at the prompt (see the caution in that step):
> ```cmd
> "C:\Program Files\Eclipse Adoptium\jdk-20.0.2.9-hotspot\bin\keytool.exe" -list -keystore NONE -storetype PKCS11 -addprovider SunPKCS11 -providerArg "%TEMP%\cimtool-pkcs11.cfg" -J-Djava.security.debug=sunpkcs11
> ```
> A clean listing of the UCA USERS GROUP certificate confirms both that the provider invocation is correct and that the token is accessible. The `sunpkcs11` debug output names the underlying PKCS#11 `CKR_*` result code when something is wrong, which distinguishes a provider or library problem from a genuine PIN rejection.

> **Note: Recovering a locked token:** If the Token Passcode counter reaches zero the token locks. On this token the **Token unlock object** is the **Administrator Passcode** (there is no user PUK). SAC's **Unlock Token** does not, however, ask for the Administrator Passcode: it is a challenge-response unlock that displays a one-time **Challenge Code** and requires a **Response Code** calculated from the token's administrator key by the token's administrator, after which a new Token Passcode is set and the counter returns to its maximum. Unless the Response Code can be produced locally, an unlock therefore requires contacting IdenTrust with the Challenge Code shown at the time. Do not type the Administrator Passcode or any other guess into the Response Code field: the administrator credential has its own independent retry limit that can also lock permanently. Cancelling the dialog submits nothing. Treat a lockout as a worst case that may require a replacement token and certificate re-issuance from IdenTrust, and keep a margin of retries rather than relying on an unlock.
>
> ![The Unlock Token dialog in SafeNet Authentication Client, with its Challenge Code redacted, asking for the Response Code provided by the administrator](readme-images/SAC_Unlock_Token_Challenge_Response.png)

![SafeNet Authentication Client token detail showing the Token unlock object is the Administrator Passcode, with the separate three-retry Digital Signature PIN and PUK](readme-images/SAC_Token_Unlock_Object.png)


#### Verifying the Signing Certificate

Each renewal or reissue of the EV certificate adds a new certificate to the IdenTrust token and **leaves the previous certificate on it**, so the token can hold more than one certificate issued to UCA USERS GROUP. In November 2026, for example, the token held the certificate first issued in April 2026, which IdenTrust had revoked when it reissued the certificate in September 2026, as well as the reissued certificate. `release-cimtool.bat` identifies the certificate to sign with by two values in its USER CONFIGURATION section, which must name the same, current certificate:

- `CERT_ALIAS`: the certificate's PKCS#11 alias, used by `jarsigner`.
- `CERT_SHA1`: the certificate's SHA-1 thumbprint, without spaces or colons, used by `signtool` and by the script's certificate checks.

The serial numbers, thumbprint and alias shown in this section are those of the certificate in use in November 2026 and serve only as examples. Take the values for `CERT_ALIAS` and `CERT_SHA1` from the commands run against the token at the time, never from this page.

Confirm both values before a signing session, and always after the certificate has been renewed or reissued. Only step 4 requires the token PIN.

1. **Check for more than one certificate.** In SafeNet Authentication Client (SAC), open Advanced View and expand Tokens > IdenTrust Token > User certificates. Each entry named **UCA USERS GROUP** is a certificate on the token. More than one entry means that a renewal or reissue has left an earlier certificate behind.

   ![SafeNet Authentication Client listing two UCA USERS GROUP entries under User certificates](readme-images/SAC_User_Certificates.png)

2. **Identify the current certificate.** Select each entry and compare its **Serial number** and **Valid from**. The certificate with the latest **Valid from** is the current one: when a certificate is renewed or reissued, IdenTrust issues the new certificate with a **Valid from** of the day the request is processed and revokes the previous certificate, which nevertheless remains on the token. Here the certificate issued on 8-Apr-2026 was superseded by the one issued on 11-Sep-2026, the day the reissue was processed; both are valid to 8-Apr-2027, so **Valid to** does not distinguish them.

   ![Certificate details in SafeNet Authentication Client for the superseded certificate, serial 40 01 9D 6D, valid from 8-Apr-2026](readme-images/SAC_Superseded_Certificate.png)

   ![Certificate details in SafeNet Authentication Client for the current certificate, serial 40 01 A0 91, valid from 11-Sep-2026](readme-images/SAC_Current_Certificate.png)

   > ⚠️ **SAC does not show revocation.** The **State** field in SAC checks only a certificate's dates. A certificate that IdenTrust has revoked, for example as superseded by a reissue, still appears as **Valid**, as the superseded certificate does here. Always confirm the certificate with the revocation check in step 3.

   ![The superseded certificate in SafeNet Authentication Client with State reading Valid although IdenTrust has revoked it](readme-images/SAC_Revoked_Certificate_State_Valid.png)

3. **Check the certificate's revocation status and note its thumbprint.** List the certificates issued to UCA USERS GROUP in the current user's store:
   ```cmd
   certutil -user -store My "UCA USERS GROUP"
   ```
   The output has one block per certificate. Find the block whose `Serial Number` and `NotBefore` match the current certificate from step 2. Its `Cert Hash(sha1)` line is the certificate's **thumbprint**, the value for `CERT_SHA1`; here it is `baced1e8fdc8071ac84646bb9a3e20312a485052`:
   ```
   My "Personal"
   ================ Certificate 2 ================
   Serial Number: 4001a09148413037aeadd67401696fb2
   Issuer: CN=TrustID EV Code Signing CA 4, O=IdenTrust, C=US
    NotBefore: 11-Sep-26 10:23 AM
    NotAfter: 08-Apr-27 10:22 AM
   Subject: CN=UCA USERS GROUP, OU=UCA USERS GROUP, O=UCA USERS GROUP, ...
   Non-root Certificate
   Cert Hash(sha1): baced1e8fdc8071ac84646bb9a3e20312a485052
     Key Container = (redacted)
     Provider = SafeNet Smart Card Key Storage Provider
   Private key is NOT exportable
   Encryption test passed
   CertUtil: -store command completed successfully.
   ```
   Then export that certificate by its thumbprint and check it against IdenTrust's revocation services:
   ```cmd
   certutil -user -store My baced1e8fdc8071ac84646bb9a3e20312a485052 cert.cer
   certutil -urlfetch -verify cert.cer
   ```
   The output is long. Only its last lines matter. For the current certificate they read:
   ```
   Verified Issuance Policies:
       2.23.140.1.3
       2.16.840.1.113839.0.6.14.1
   Verified Application Policies:
       1.3.6.1.5.5.7.3.3 Code Signing
   Cert is an End Entity certificate
   Leaf certificate revocation check passed
   CertUtil: -verify command completed successfully.
   ```
   For a superseded certificate they read:
   ```
   The certificate is revoked. 0x80092010 (-2146885616 CRYPT_E_REVOKED)
   ------------------------------------
   Certificate is REVOKED
   Cert is an End Entity certificate
   Leaf certificate is REVOKED (Reason=4)
   CertUtil: -verify command completed successfully.
   ```
   Reason 4 is *superseded*. Note that the final line, `CertUtil: -verify command completed successfully.`, appears in both cases: it means only that the check ran. The certificate can be used only if the output contains `Leaf certificate revocation check passed`. Never sign with a revoked certificate: `jarsigner` does not check revocation and signs with it without warning. Delete `cert.cer` afterwards.

4. **Find the certificate's alias.** SAC does not show the PKCS#11 alias that `jarsigner` uses. List the token's entries with Temurin's `keytool`, which prompts once for the token PIN (see [Hardware Token PIN Management and Lockout Prevention](#hardware-token-pin-management-and-lockout-prevention) before entering it):
   1. Create the PKCS#11 configuration file that `keytool` needs:
      ```cmd
      echo name = IdenTrust-EV> "%TEMP%\cimtool-pkcs11.cfg"
      echo library = C:\Windows\System32\eTPKCS11.dll>> "%TEMP%\cimtool-pkcs11.cfg"
      ```
   2. Run `keytool`, on its own:
      ```cmd
      "C:\Program Files\Eclipse Adoptium\jdk-20.0.2.9-hotspot\bin\keytool.exe" -list -v -keystore NONE -storetype PKCS11 -addprovider SunPKCS11 -providerArg "%TEMP%\cimtool-pkcs11.cfg"
      ```
   3. Afterwards, delete the configuration file:
      ```cmd
      del "%TEMP%\cimtool-pkcs11.cfg"
      ```

   > ⚠️ **Run the `keytool` command by itself and type the PIN.** `keytool` reads the PIN from the console, so any text pasted together with the command, such as the `del` line above, is read as the PIN and counts as a failed attempt. Paste or type only the single `keytool` line, wait for `Enter keystore password:`, and then type the PIN; nothing is displayed as it is typed. A response of `CKR_PIN_INCORRECT` means the token rejected the PIN and one retry has been used: check **Token Passcode retries remaining** in SAC before trying again, and see [Hardware Token PIN Management and Lockout Prevention](#hardware-token-pin-management-and-lockout-prevention).

   The listing reports how many entries the token holds, then gives one block per certificate on the token, each ending with two lines of asterisks. Each block starts with `Alias name`, followed by the certificate's `Serial number`, `Valid from` and `SHA1` fingerprint (the thumbprint from step 3, in upper case with colons). Find the block whose `Serial number` matches the current certificate; its `Alias name` is the value for `CERT_ALIAS`, here `6f6c6115-4950-cfbb-f82e-2200a0d6581e`:
   ```
   Keystore type: PKCS11
   Keystore provider: SunPKCS11-IdenTrust-EV

   Your keystore contains 1 entry

   Alias name: 6f6c6115-4950-cfbb-f82e-2200a0d6581e
   Entry type: PrivateKeyEntry
   Certificate chain length: 3
   Certificate[1]:
   Owner: CN=UCA USERS GROUP, OU=UCA USERS GROUP, O=UCA USERS GROUP, ...
   Issuer: CN=TrustID EV Code Signing CA 4, O=IdenTrust, C=US
   Serial number: 4001a09148413037aeadd67401696fb2
   Valid from: Fri Sep 11 11:23:46 CDT 2026 until: Thu Apr 08 11:22:46 CDT 2027
   Certificate fingerprints:
            SHA1: BA:CE:D1:E8:FD:C8:07:1A:C8:46:46:BB:9A:3E:20:31:2A:48:50:52
            SHA256: 47:C4:6E:C5:C6:99:CB:F1:F8:57:92:74:6B:78:00:3D:...
   ...
   *******************************************
   *******************************************
   ```
   If the token still holds a superseded certificate, the listing contains a second block with a different alias, serial number and fingerprint. Do not use that alias.

5. **Update the script.** Open `CIMToolProduct\release-cimtool.bat` in a text editor. In the USER CONFIGURATION section near the top of the file, set `CERT_ALIAS` to the alias from step 4 and `CERT_SHA1` to the thumbprint from step 3. Replace only the text after `=`, with no quotes and no spaces. The thumbprint may be pasted as `certutil` prints it; upper case is used here only for readability, because letter case does not matter. With the values above, the two lines read:
   ```bat
   REM CERT_SHA1: the certificate's SHA-1 thumbprint without spaces or colons, used
   REM   by signtool and by the certificate checks below.
   set CERT_ALIAS=6f6c6115-4950-cfbb-f82e-2200a0d6581e
   set CERT_SHA1=BACED1E8FDC8071AC84646BB9A3E20312A485052
   ```
   Save the file, then commit the change through a branch and pull request like any other change.

The script also checks these values itself. Before it asks for the token PIN, it confirms that the `CERT_SHA1` certificate is in the current user's store with its private key, has not expired and passes the revocation check. After signing the first JAR, it confirms that the JAR's signer is the `CERT_SHA1` certificate, which proves that `CERT_ALIAS` names the same certificate. If either check fails, the script stops, lists every certificate issued to UCA USERS GROUP with its thumbprint and dates, and refers to this section. A failure after the first JAR leaves that JAR signed with the wrong certificate, so delete the export and export the product again before re-running the script.

**Removing a superseded certificate (optional).** Once step 3 shows that a certificate is revoked or expired, it can no longer produce valid signatures and may be deleted from the token in SAC. Deleting it is not required, because the script selects the certificate by its alias and thumbprint, but it removes any chance of selecting it by mistake. To delete it, right-click the certificate under User certificates and choose **Delete Certificate**. Deletion cannot be undone, so first confirm the serial number of the certificate being deleted, and never delete the current certificate. **Export Certificate…** on the same menu saves a copy of the public certificate, without its private key, if a record of it is wanted.

![The Delete Certificate option on the right-click menu of the superseded certificate in SafeNet Authentication Client](readme-images/SAC_Delete_Certificate.png)

After a confirmation, SAC asks for the **Token Passcode**. Type it carefully: a wrong entry counts against the retry counter, which a later successful login does not restore.

![SafeNet Authentication Client Token Logon dialog asking for the Token Passcode before deleting the certificate](readme-images/SAC_Delete_Certificate_Token_Logon.png)

SAC then reports that the certificate was deleted, and User certificates lists only the remaining certificate. Confirm with `certutil -user -store My "UCA USERS GROUP"`, which should now list only the current certificate, and with the `keytool` listing in step 4, which should report one entry.

![SafeNet Authentication Client reporting that the certificate was deleted successfully](readme-images/SAC_Delete_Certificate_Success.png)

#### Running the Signing Script

The `release-cimtool.bat` script located in the `CIMToolProduct/` directory handles the complete post-export signing and packaging pipeline. It must be run from a standard Windows Command Prompt (not PowerShell) after the PDE product export completes.

**Usage:**
```cmd
release-cimtool.bat <export-root> <version-string>
```

**Example:**
```cmd
release-cimtool.bat D:\CIMTool-Releases CIMTool-2.3.0-RC8
```

Before Step 1 the script checks that the export contains the bundled JRE (`jre\bin\javaw.exe`) and stops if it does not, verifies the signing certificate, as described in [Verifying the Signing Certificate](#verifying-the-signing-certificate), and then prompts for the token PIN. The script then performs the following steps in sequence:

1. **Signs all JAR files** in the `plugins/` directory using `jarsigner` with the IdenTrust EV token via PKCS#11, SHA-256 digest, and a TSA timestamp  (approximately 20+ minutes)
2. **Signs `CIMTool.exe`** using `signtool` Authenticode with SHA-256 and a TSA timestamp, selecting the certificate by its thumbprint (`CERT_SHA1`)
3. **Populates `cimtool-cli/lib-repo/`** by invoking `install-jars.bat` with the signed export directory
4. **Builds `cimtool-cli.jar`** by invoking `mvn clean package` in the `cimtool-cli/` project
5. **Signs `cimtool-cli.jar`** using `jarsigner` with the IdenTrust EV token via PKCS#11
6. **Deploys `cimtool-cli.jar`** to `cimtool-cli/dist/` and generates its SHA-256 checksum
7. **Packages** the signed export directory into `CIMTool-<version>-win32.win32.x86_64.zip`
8. **Generates** a `CIMTool-<version>-win32.win32.x86_64.zip.sha256` checksum file alongside the ZIP

The script exits immediately with a non-zero error code if any step fails.

#### Script Execution Walkthrough

The script runs its eight steps without further input except at the points shown below. The steps it performs automatically are described in [Running the Signing Script](#running-the-signing-script) above.

**Before Step 1: confirm the token and SafeNet Authentication Client, then enter the token PIN.** The script asks for confirmation that the EV USB token is inserted and that SafeNet Authentication Client is running, then prompts for the token PIN at a masked prompt:

![Prompt to confirm that the EV USB token is inserted and SafeNet Authentication Client is running](readme-images/Step1.png)

**Step 2: enter the Token Passcode again.** This screenshot was taken with an earlier version of the script, so its console reads `[Step 2/4]`; the script prints `[Step 2/8] Signing CIMTool.exe...`.

![SafeNet Authentication Client Token Logon dialog during the signing of CIMTool.exe](readme-images/Step2.png)

When Step 2 begins, the SafeNet Authentication Client presents a native GUI dialog
prompting for the **Token Passcode** again. This second prompt is expected and cannot be automated, because `signtool` communicates with the hardware token through
Windows CryptoAPI rather than the PKCS#11 path used by `jarsigner`, which triggers
a separate authentication dialog from the SafeNet middleware. Enter the token PIN
in this dialog and click **OK** to proceed.

**On completion: the summary of the four release artifacts.** The script lists the distribution ZIP, the `cimtool-cli.jar` and their SHA-256 checksums, which are uploaded in Phase 4:

![Signing and packaging complete, listing the four release artifacts](readme-images/Step4.png)

> **Note: Expected `jarsigner` console warnings:** During JAR signing the
> following three warnings will appear in the console output for every JAR
> processed. They are all purely informational and do not indicate any problem
> with the signing process. The presence of **`jar signed.`** after each JAR
> is the only confirmation needed that signing succeeded.
>
> - `The timestamp will expire within one year on <date>. However, the JAR will be valid until the signer certificate expires on <date>.`
>   This warning has two distinct subjects that are easy to conflate. The first
>   date refers to the **TSA server's own infrastructure certificate**, the
>   IdenTrust timestamp authority server's cert, not the UCA Users Group signing
>   cert and not the timestamp embedded in the JAR. When that cert expires
>   IdenTrust simply renews it as with any server cert, and it has no effect
>   whatsoever on timestamps already embedded in signed JARs. The second date is
>   the EV signing certificate's expiry, with `jarsigner` confirming that the JAR
>   remains valid through the signing cert's full lifetime.
>   More importantly: once a JAR is signed with a TSA timestamp embedded, it
>   remains trusted and valid **indefinitely**, even after the EV signing cert
>   expires. The timestamp is permanent cryptographic proof that the signature was
>   created while the cert was valid. This is how every major software vendor ships
>   signed software and is precisely why timestamping is mandatory for all release
>   builds.
>
> - `POSIX file permission and/or symlink attributes detected. These attributes are ignored when signing and are not protected by the signature.`
>   Some JARs contain Unix-style file metadata. These attributes are harmless and
>   are simply ignored by `jarsigner` during the signing process.
>
> - `The signer certificate will expire on <date>.`
>   Informational only, confirming the expiry date of the EV signing certificate.
>   No action required until renewal time.

> **Note: Unpacked plugin resources:** Some plugins in the CIMTool distribution
> are deployed with resources unpacked directly onto the filesystem rather than
> bundled inside a JAR. For example, the `au.com.langdale.cimutil_<version>\builders\`
> directory contains `.xsl` transform files that are written loose to disk so that
> the Saxon XSLT processor can access them directly at runtime. These files are not
> covered by JAR signing, since there is no JAR container for `jarsigner` to sign. Their
> integrity is instead protected by the SHA-256 checksum published alongside the ZIP
> archive. Users who verify the checksum before extracting the distribution are
> assured of the integrity of all contents, including unpacked resources.

> **Note: Third-party library JAR re-signing:** The `plugins/` directory contains
> third-party library JARs bundled under `\lib\` subdirectories (for example,
> Saxon, Apache Commons, HSQLDB, and others under
> `au.com.langdale.cimutil_<version>\lib\`). These JARs were originally signed by
> their respective publishers. When `jarsigner` processes them as part of this
> pipeline it replaces those original publisher signatures with the UCA Users Group
> EV certificate signature. This is standard practice for Eclipse RCP distributions:
> by re-signing all bundled JARs under a single certificate the UCA Users Group is
> asserting that this specific combination of libraries, as integrated, tested, and
> shipped in CIMTool, has been reviewed and vouched for. The original publisher
> signatures served their purpose at the point of download; at the point of
> redistribution the responsibility for the bundled artifact passes to the
> distributor. Running `jarsigner -verify` on any `\lib\` JAR after signing will
> show the UCA Users Group signature rather than the original publisher signature.
> This is expected and correct.

> **Note: Known unsignable JARs:** One JAR in the distribution cannot be signed
> due to a structural defect in the JAR itself that is outside of CIMTool's
> control: `asp-server-asciidoctorj-dist.jar`, part of the `de.jcup.asciidoctoreditor`
> plugin. It contains a duplicate `META-INF/BSDL` entry in its internal ZIP
> structure which causes `jarsigner` to reject it with a `ZipException: duplicate entry`
> error. The signing script handles this automatically via the `SKIP_JARS`
> configuration variable; the JAR is skipped without aborting the pipeline and
> is reported in the final summary as a skipped entry rather than an error. The
> JAR remains protected by the distribution ZIP SHA-256 checksum. If future
> releases of the AsciiDoc editor plugin correct this defect, the entry can be
> removed from `SKIP_JARS`.

### Phase 4: Post-Build and Publishing

#### Commit lib-repo/ Changes

`release-cimtool.bat` invokes `install-jars.bat` during Step 3, which purges
and reinstalls `kena` and `cimutil` entries in `cimtool-cli/lib-repo/`. Since
`lib-repo/` is committed to source control, the build may produce changes to it
that must be committed back to master before the release is tagged.

> **Note:** This commit is only required when the Kena or CIMUtil versions have
> actually changed since the previous release. If both versions are unchanged,
> `install-jars.bat` reinstalls identical JARs producing identical checksums,
> resulting in no git diff, and no PR is needed.

When changes are present, open a Pull Request containing only the `lib-repo/`
changes, obtain review approval, and merge to master. **The tag must not be
created until this PR is merged**: the tag must capture the exact `lib-repo/`
state that produced the release, so that any developer cloning at the tag can
immediately run `mvn clean package` without needing to re-run `install-jars.bat`.

#### Create the GitHub Release

Navigate to [https://github.com/cimug-org/CIMTool/releases](https://github.com/cimug-org/CIMTool/releases)
and create a new release against the `master` target. By project convention the
release tag is a **new** tag named for the release version, not an existing tag.
Open the **Select tag** dropdown, type the release version exactly as it should
appear (for this example, `2.3.0`, the bare version, with no `v` prefix, matching
the existing tags such as `2.2.0`), and choose **Create new tag** so the tag is
created on the `master` target when the release is published:

![GitHub release tag selection: create a new tag named for the release version, e.g. 2.3.0, targeting master](readme-images/Tag_Release.png)

Copy the release notes entry for this version from `docs/release-notes.md`
into the release notes body. Attach all four release artifacts by dropping them
into the Assets upload area highlighted below, then click **Publish release**:

- `CIMTool-<version>-win32.win32.x86_64.zip`
- `CIMTool-<version>-win32.win32.x86_64.zip.sha256`
- `cimtool-cli.jar`
- `cimtool-cli.jar.sha256`

![GitHub Release Assets upload area](readme-images/Release_Artifacts.png)

Publishing the release simultaneously creates the tag on master at the current
HEAD commit, which at this point includes all pre-build version changes, release
notes, and the post-build `lib-repo/` commit. This tagged commit is the definitive
reproducible state for this release.

#### Verifying Signatures

To verify JAR signing:
```cmd
jarsigner -verify -verbose -certs plugins\au.com.langdale.cimtoole_<version>.jar
```

To verify the `CIMTool.exe` Authenticode signature:
```cmd
signtool verify /pa /v CIMTool.exe
```

#### macOS

In the event of future macOS support, `codesign` would be used in place of `signtool` for signing the macOS launcher (`CIMTool.app`). JAR signing via `jarsigner` would remain unchanged across platforms.



## Maintaining Vendored Third-Party Libraries

CIMTool does not pull third-party libraries from Maven Central at build time; every third-party JAR is vendored, committed to the repository and referenced explicitly. A vendored JAR is therefore referenced in several places at once, and adding, removing, or upgrading one requires updating *all* of its references in the same change. Missing one typically produces a build that passes in the IDE but fails at PDE export or runtime, or a CLI build that cannot resolve the dependency.

There are two vendoring patterns, with different reference sets.

**Pattern A: JAR bundled inside a plugin.** The JAR lives in `<Plugin>/lib/` and is woven into that plugin's classpath. When it changes, update all of the following in that plugin, in lockstep:

- `<Plugin>/lib/`: add, remove, or replace the physical JAR (the filename carries the version)
- `<Plugin>/META-INF/MANIFEST.MF`: the `Bundle-ClassPath` entry
- `<Plugin>/build.properties`: the `bin.includes` and/or `jars.extra.classpath` entry, so PDE export ships the JAR
- `<Plugin>/.classpath`: the `kind="lib"` classpath entry, so the IDE compiles against it
- The project's README: `Project Structure` tree and `Vendored Third-Party Libraries` table

Plugins using this pattern include CIMToolPlugin, CIMUtil, and Kena.

**Pattern B: library shipped as its own bundle in the product.** The library is a standalone OSGi bundle listed in the product. When it changes, update:

- `CIMToolProduct/CIMTool.product`: the `<plugin id="…"/>` entry
- `CIMToolProduct/build.properties`: where the bundle is referenced
- This README's product composition documentation

Two cross-cutting layers apply to any vendored JAR, regardless of pattern:

**Signing (release).** `release-cimtool.bat` discovers and signs every JAR in the exported `plugins/` directory automatically, so no per-JAR list is maintained for signing, *except* `SKIP_JARS`. A newly added JAR that cannot be signed (for example, one already signed by its vendor) must be added to `SKIP_JARS`; a removed JAR should be pruned from it.

**CLI (Maven / cimtool-cli).** If the CLI uses the library, it is vendored into the CLI's local `lib-repo/` rather than fetched from Maven Central. Update, together:

- `cimtool-cli/pom.xml`: the `<dependency>` (groupId / artifactId / version)
- `cimtool-cli/install-jars.bat` and `cimtool-cli/install-jars.sh`: the `mvn install:install-file` line that seeds `lib-repo/` (keep the two in sync; the `.sh` retains LF line endings)
- `cimtool-cli/lib-repo/`: the installed artifact, regenerated by running `install-jars`



## Relationship to cimtool-cli

The PDE product export produces versioned plugin folders under `plugins/`. Two of
these, `au.com.langdale.kena_<version>/kena.jar` and
`au.com.langdale.cimutil_<version>/cimutil.jar`, are consumed by the
`cimtool-cli` project's `install-jars.bat` script to assemble the standalone CLI
uber JAR. See the [cimtool-cli documentation](../cimtool-cli/cimtool-cli-README.md) for details.

> **Note:** Whenever the Kena project version changes, the `kena` dependency
> version declared in `cimtool-cli/pom.xml` must be updated to match the new
> plugin folder name (e.g. `au.com.langdale.kena_3.4.0` → version `3.4.0`).
> Failure to keep these in sync will cause the `cimtool-cli` Maven build to fail
> with a dependency resolution error.
