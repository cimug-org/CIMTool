# CIMToolPlugin

The core Eclipse RCP plugin for the CIMTool application. It provides all of the
user-facing Eclipse UI, perspectives, editors, views, wizards, actions, and the
incremental build system, that together constitute the CIMTool workbench
experience.

This is the largest and most central of the in-repository plugins. All user
interaction with CIMTool at the GUI level flows through this plugin.



## Overview

CIMToolPlugin (`au.com.langdale.cimtoole`) is the Eclipse plugin activator and
primary UI contributor for CIMTool. It integrates with the Eclipse IDE framework
to provide:

- The **CIMTool Perspective** and the **CIMTool Browsing** and **Validation** perspectives
- Editors for CIM profiles, model artefacts, mappings, diagnosis output, and repair files
- Wizards to create CIMTool projects, profiles, rulesets and mappings, and to import schemas (Sparx EA `.eap`, `.eapx`, `.qea`, `.qeax` project files and `.xmi` files), profiles, spreadsheets, rules, copyright templates, XSLT transform builders, CIM/XML models and existing CIMTool projects
- An incremental **CIMBuilder** that runs automatically on workspace resource changes and produces all configured output artefacts from a CIM profile
- Views for project models, documentation, validation results, and the PlantUML Real-Time Preview of the active profile
- Preference and property pages for general settings and PlantUML builder configuration, at workspace, project and file level
- Extension point registries for pluggable model parsers and profile buildlets
- An embedded Pandoc distribution, extracted at startup and held for possible future use; no CIMTool feature currently invokes it
- A unified logging pipeline that installs the JUL-to-SLF4J bridge at startup and extracts `logging.properties` and `logback.xml` so all three logging subsystems (JUL, SLF4J, Log4j 1.x) converge into a single Logback-controlled output in `logs/cimtool.log`



## Project Structure

```
CIMToolPlugin/
├── META-INF/
│   └── MANIFEST.MF               ← OSGi bundle manifest and dependency declarations
├── lib/
│   ├── commons-io-2.5.jar
│   ├── commons-logging-1.1.1.jar
│   ├── joda-time-2.10.6.jar
│   └── jul-to-slf4j-2.0.17.jar
├── build.properties              ← PDE build configuration — source JAR, bin.includes
├── plugin.xml                    ← Eclipse extension point contributions
├── schema/
│   ├── model_parser.exsd         ← Extension point schema for pluggable model parsers
│   │                               (consumed by `com.cimphony.cimtoole` — registers Ecore and Ecore Registry parsers)
│   └── profile_buildlet.exsd     ← Extension point schema for pluggable profile buildlets
│                                   (consumed by `com.cimphony.cimtoole` — registers the Ecore buildlet)
├── native/
│   ├── Pandoc_win32-x86_64.zip   ← Embedded Pandoc binary (Windows x86_64)
│   ├── Pandoc_mac-x86_64.zip     ← Embedded Pandoc binary (macOS Intel)
│   ├── Pandoc_mac-arm64.zip      ← Embedded Pandoc binary (macOS Apple Silicon)
│   ├── Pandoc_linux-x86_64.zip   ← Embedded Pandoc binary (Linux x86_64), bundled ahead of Linux support
│   └── README.TXT                ← Documents the current bundled Pandoc version
├── js/                           ← Bundled JavaScript libraries (air-gap safe; no CDN dependency)
│   ├── svg-pan-zoom.js           ← svg-pan-zoom 3.6.2 — pan/zoom for the PlantUML Real-Time Preview SVG view
│   └── README.md                 ← Documents the bundled svg-pan-zoom version and source
├── icons/                        ← PNG icons used by the UI, rendered from graphics/
├── graphics/                     ← SVG source artwork for the icons
├── makeicons.sh                  ← Renders the PNG icons in icons/ from the SVG artwork in graphics/
├── makeicons.launch              ← Eclipse launch configuration that runs makeicons.sh
└── src/
    └── au/com/langdale/
        ├── cimtoole/             ← Main plugin package
        │   ├── CIMToolPlugin.java         ← Bundle activator — logging, Pandoc init, cache setup
        │   ├── CIMNature.java             ← Eclipse project nature for CIMTool projects
        │   ├── CIMToolPerspective.java    ← Default CIMTool workbench perspective
        │   ├── CIMToolBrowsingPerspective.java
        │   ├── ValidationPerspective.java
        │   ├── DisplayText.java
        │   ├── actions/          ← Toolbar and menu actions
        │   ├── builder/          ← Incremental build system (CIMBuilder + buildlets)
        │   ├── compare/          ← Eclipse Compare framework integration
        │   ├── editors/          ← Multi-page editors for profiles, models, mappings
        │   │   └── profile/      ← Profile editor pages (Detail, Hierarchy, Populate, etc.)
        │   ├── interceptors/     ← ProjectExplorerDoubleClickInterceptor (temporary SWT workaround)
        │   ├── pandoc/           ← Pandoc path resolution and conversion (not currently invoked)
        │   ├── preferences/      ← Preference pages and initializer
        │   ├── project/          ← Core project model — Cache, Settings, Task, importers
        │   ├── properties/       ← CIMTool and PlantUML Builder Preferences property pages, the rules of the base CIM schema checkbox, and their property tester
        │   ├── registries/       ← Model parser and profile buildlet registry infrastructure
        │   │   └── config/       ← JSON serialization for buildlet configuration
        │   ├── reporting/        ← CIM modelling guide violation report generation
        │   ├── views/            ← ProjectModelView, DocView, ValidationView, CurrentProfilePlantUmlSvgView, and their helpers
        │   └── wizards/          ← Import, New, and Export wizards
        ├── jena/                 ← Jena tree/check-tree JFace bindings
        ├── util/                 ← ProjectUtils, ValidateSchema
        └── workspace/            ← ResourceOutputStream, ResourceUI helpers
```



## Dependencies on Other Projects

CIMToolPlugin has direct OSGi `Require-Bundle` dependencies on all other
in-repository plugins:

| Plugin | Symbolic Name | What CIMToolPlugin uses from it |
| --- | --- | --- |
| CIMUtil | `au.com.langdale.cimutil` | Profile model, XMI import, XSLT transform engine, validation framework, all builder output generation logic, EA project parser |
| Kena | `au.com.langdale.kena` | RDF/OWL graph API (`OntModel`, `ModelFactory`, graph traversal) used throughout the project model, cache, editors, and views |
| RCPUtil | `au.com.langdale.rcputil` | Eclipse UI infrastructure: data binding (`UIBinding`), form builder, JFace plumbing, wizard and editor base classes |

It also depends on the following standard Eclipse platform bundles:

| Bundle | What it provides |
| --- | --- |
| `org.eclipse.ui` | Core Eclipse workbench UI framework: `IWorkbench`, `IWorkbenchPage`, `IWorkbenchPart`, action and command infrastructure |
| `org.eclipse.core.runtime` | OSGi runtime utilities: `IProgressMonitor`, `Platform`, `FileLocator`, extension registry, `IPath`, `Status` |
| `org.eclipse.core.resources` | Eclipse workspace resource model: `IProject`, `IFile`, `IFolder`, `IResource`, resource change listeners, workspace build API |
| `org.eclipse.ui.ide` | IDE-specific workbench extensions: `ResourceUtil`, file editor input, IDE markers, open resource dialog |
| `org.eclipse.jface.text` | JFace text framework: `IDocument`, `ITextViewer`, source viewer infrastructure used by text-based editors |
| `org.eclipse.ui.editors` | Standard editor contributions: base classes for text editors, editor registry, `FileDocumentProvider` |
| `org.eclipse.ui.views` | Standard Eclipse view contributions: `IViewPart`, content outline view, properties view infrastructure |
| `org.eclipse.ui.forms` | Eclipse Forms UI toolkit: `FormToolkit`, `ScrolledForm`, `Section`, used to build the multi-page profile and model editors |
| `org.eclipse.help` | Eclipse help system API: `HelpSystem` and `IContext`, used by the CIMTool Context Help view (`CIMToolHelpView`) to look up context help, and `ILiveHelpAction`, implemented by `OpenInSystemBrowserAction` to open help links in the system browser |
| `org.eclipse.core.commands` | Command framework: `IExecutionListener`, used by `CIMToolHelpCompanion` to show the CIMTool Context Help panel whenever the workbench's Context Help command (`org.eclipse.ui.help.dynamicHelp`) runs |
| `org.eclipse.core.expressions` | Expression framework: `PropertyTester`, which `CIMToolPropertyTester` extends to decide which resources show the PlantUML Builder Preferences property page |
| `org.eclipse.compare` | Eclipse Compare framework: `CompareEditorInput`, structure and content merge viewer APIs used by the model diff/compare feature |
| `org.eclipse.ui.themes` | Eclipse theming bundle. It is listed in `Require-Bundle`, but no CIMToolPlugin code uses it. |
| `org.eclipse.core.filesystem` | Abstraction over file system access: `IFileStore`, `EFS`, used for file operations that span local and remote file systems |
| `net.sourceforge.plantuml.library` | PlantUML rendering library: generates SVG diagrams from `.puml` source in the Real-Time Preview pipeline. Declared as a hard `Require-Bundle` dependency. |
| `net.sourceforge.plantuml.eclipse` | PlantUML Eclipse integration bundle. Declared as a hard `Require-Bundle` dependency. It provides the PlantUML Svg view (`net.sourceforge.plantuml.eclipse.views.PlantUmlSvgView`) that the CIMTool perspective places beside the Profile Real-Time Preview. |

### Vendored Third-Party Libraries

> **Note: Keeping vendored libraries in sync:** Adding, removing, or upgrading any library listed in this section must be mirrored in the same change across this project's `META-INF/MANIFEST.MF` (`Bundle-ClassPath`), `build.properties`, and `.classpath`, as well as the repository-wide reference chain. See the [Vendored Library Change Checklist](../CIMToolProduct/CIMToolProduct-README.md#maintaining-vendored-third-party-libraries) in the CIMToolProduct documentation.

The following JARs are included directly in the plugin bundle via `Bundle-ClassPath`
in `MANIFEST.MF` (not resolved from the target platform):

| Library | Version | Purpose |
| --- | --- | --- |
| commons-io | 2.5 | File and stream utilities used in import/export operations |
| commons-logging | 1.1.1 | Logging facade required by other vendored dependencies |
| joda-time | 2.10.6 | Date/time handling used in builder preferences and buildlet configuration |
| jul-to-slf4j | 2.0.17 | JUL-to-SLF4J bridge: `SLF4JBridgeHandler` is installed at startup to redirect all `java.util.logging` events into the SLF4J → Logback pipeline. Wired to the platform SLF4J 2.x bundle via `Import-Package`, with `MANIFEST.MF` declaring `org.slf4j`, `org.slf4j.event`, `org.slf4j.helpers`, and `org.slf4j.spi`. |



## Extension Points

CIMToolPlugin both **defines** and **contributes to** Eclipse extension points.

### Defined Extension Points

These extension points allow third-party plugins to contribute to CIMTool:

| Extension Point | Purpose |
| --- | --- |
| `au.com.langdale.cimtoole.model_parser` | Pluggable model parsers: allows contributors to register parsers for additional model file formats beyond the built-in EA/XMI support. Schema: `schema/model_parser.exsd` |
| `au.com.langdale.cimtoole.profile_buildlet` | Pluggable profile buildlets: allows contributors to register additional transform builders that produce new output artefact types from a CIM profile. Schema: `schema/profile_buildlet.exsd` |

### Contributed Extension Points

CIMToolPlugin contributes to the following Eclipse platform extension points via
`plugin.xml`:

| Extension Point | What CIMToolPlugin contributes |
| --- | --- |
| `org.eclipse.core.resources.builders` | Registers `CIMBuilder` as an incremental project builder that runs automatically on workspace resource changes to produce all configured CIM profile output artefacts |
| `org.eclipse.core.resources.natures` | Registers `CIMNature` as the Eclipse project nature that marks a project as a CIMTool project and associates it with `CIMBuilder` |
| `org.eclipse.core.resources.markers` | Defines CIMTool-specific problem markers used to display build errors and validation warnings in the Eclipse Problems view and editor gutter, including the base CIM schema problems on schema files (see The Base CIM Schema below) |
| `org.eclipse.ui.ide.markerResolution` | Registers `BaseSchemaMarkerResolutions`, the Quick Fixes for the base CIM schema problems (see The Base CIM Schema below) |
| `org.eclipse.core.contenttype.contentTypes` | Defines the "CIMTool Profile" content type (XML-based, for `.owl` files) to which the Profile Editor is bound, and associates `.xml-log` files with plain text and `.rdfs` files with XML |
| `org.eclipse.ui.perspectives` | Registers the CIMTool Perspective, CIMTool Browsing Perspective, and Validation Perspective, defining the initial layout of views, editors, and toolbars for each |
| `org.eclipse.ui.editors` | Registers the Model Browser (`.xmi`, `.simple-owl`, `.merged-owl`, and the EA project files `.eap`, `.eapx`, `.qea`, `.qeax`, `.feap`), Profile Editor (`.owl`), Diagnostic Browser (`.diagnostic`), Profile Repair Editor (`.repair`) and Mapping Editor (`.mapping-ttl`, `.mapping-owl`) |
| `org.eclipse.ui.views` | Registers five views: Project Model, Validation, Documentation, Profile Real-Time Preview (`CurrentProfilePlantUmlSvgView`), and CIMTool Context Help (`CIMToolHelpView`). The PlantUML Svg view that the CIMTool perspective also shows is registered by `net.sourceforge.plantuml.eclipse` itself. |
| `org.eclipse.ui.importWizards` | Registers twelve import wizards under the CIMTool category: Schema, Profile, Spreadsheet as Profile, Validation Rules, Incremental Validation Rules, HTML Rules, XML Schema Rules, Copyright Templates, XSLT Transform Builder, Model (CIM/XML file), Incremental CIM/XML file, and CIMTool Projects |
| `org.eclipse.ui.newWizards` | Registers seven new-resource wizards: Project, Profile, Ruleset, HTML Rules, XML Schema Rules, Incremental Ruleset, and Mappings |
| `org.eclipse.ui.exportWizards` | Registers the schema export wizard under the CIMTool category |
| `org.eclipse.ui.popupMenus` | Contributes the "Add/Remove CIM Nature" action to the context menu of projects |
| `org.eclipse.ui.actionSets` | Contributes toolbar and menu actions to the Eclipse workbench window when a CIMTool perspective is active |
| `org.eclipse.ui.viewActions` | Contributes actions to the toolbar and drop-down menus of specific CIMTool views |
| `org.eclipse.ui.preferencePages` | Registers the "CIMTool" page (`GeneralPreferencesPage`) and, under it, the "PlantUML Builder Preferences" page (`PlantUMLBuildersPreferencesPage`) in the Eclipse Preferences dialog |
| `org.eclipse.ui.propertyPages` | Registers the "CIMTool" property page (`PropertyPage`), shown when the user opens Properties on a CIMTool project or resource, and, under it, the "PlantUML Builder Preferences" property page (`PlantUMLBuilderPropertyPage`), shown only for the resources that `CIMToolPropertyTester` selects |
| `org.eclipse.core.expressions.propertyTesters` | Registers `CIMToolPropertyTester`, whose `hasPlantUMLPreferences` test selects CIMTool projects, profiles (`.owl`) and generated PlantUML (`.puml`) files for the PlantUML Builder Preferences property page |
| `org.eclipse.ui.keywords` | Defines the keywords that the CIMTool preference and property pages declare, so that the filter in the Preferences and Properties dialogs finds them by the settings they hold |
| `org.eclipse.core.runtime.preferences` | Registers `PreferenceInitializer` to set default values for all CIMTool preferences when a new workspace is created |
| `org.eclipse.core.runtime.adapters` | Registers `PropertySupport` as the adapter factory that adapts model tree nodes to `IPropertySource`, so the Properties view can show them |
| `org.eclipse.ui.startup` | Registers four startup classes, each in its own extension. `UpgradeRegenerationStartup` queues CIMTool projects whose artifacts were produced by an earlier CIMTool release for regeneration (see Regeneration After an Upgrade below). `CIMToolHelpCompanion` opens the CIMTool Context Help panel beside Eclipse's Help view in the CIMTool perspective. `PlantUmlEditorDefaultStartup` makes the Text Editor the default editor for generated PlantUML (`*.puml`) files at every startup, in place of the Asciidoctor Editor's PlantUML editor. `ProjectExplorerDoubleClickInterceptor` is a temporary workaround for Eclipse SWT [issue #1848](https://github.com/eclipse-platform/eclipse.platform.swt/issues/1848), restoring double-click and Enter in the Project Explorer while the PlantUML preview holds focus, and is removed at the platform upgrade that resolves that issue |
| `org.eclipse.compare.structureCreators` | Registers the CIMTool model structure creator so that the Eclipse Compare framework can parse CIM model files into a comparable tree structure |
| `org.eclipse.compare.structureMergeViewers` | Registers the model structure merge viewer used in side-by-side diff operations on CIM model files |
| `org.eclipse.compare.contentMergeViewers` | Registers the model content merge viewer used for inline content comparison within the Eclipse Compare editor |



## Plugin Activator: CIMToolPlugin.java

The bundle activator (`CIMToolPlugin.java`) runs when the plugin is first
activated and is responsible for:

1. **`configureLogging()`**: First calls `SLF4JBridgeHandler.removeHandlersForRootLogger()` to remove any existing JUL handlers from the root logger, preventing duplicate log output. Then installs `SLF4JBridgeHandler` to redirect all JUL events into the SLF4J → Logback pipeline, giving CIMTool a single unified log output in `logs/cimtool.log`. Filters `System.err` via an `AtomicBoolean`-guarded `PrintStream` to suppress the multi-line UCanAccess reserved-word warning, which originates from a direct `System.err.println` call inside the JDBC driver and cannot be suppressed via logging configuration. In production mode (`!Platform.inDevelopmentMode()`) additionally redirects `System.out` and `System.err` through JUL loggers `CIMTool.console.out` (INFO) and `CIMTool.console.err` (WARNING) so all console output is also captured in `logs/cimtool.log` via the bridge. In development mode the streams are left untouched so output remains visible in the Eclipse Console view.

2. **`extractLoggingProperties()`**: On first run, extracts both
   `logging.properties` and `logback.xml` from the
   `au.com.langdale.cimtool.product` plugin bundle to the installation root
   directory, and creates the `logs/` subdirectory. On subsequent runs both
   files are already present and are loaded by the JVM and Logback respectively
   via the `-Djava.util.logging.config.file` and
   `-Dlogback.configurationFile` JVM arguments set in `CIMTool.ini`.

3. **`loadEmbeddedPandocLibraries()`**: On first run, extracts the
   platform-specific Pandoc binary ZIP from the `native/` directory of this
   bundle to the Eclipse state location. On subsequent runs the already-extracted
   binary is used directly.

4. Installs the CIMTool icon cache, then initialises the shared **`Cache`**, **`Settings`**, **`BuilderPreferences`**,
   and **`GlobalPreferencesSynchronizer`** singletons that the rest of the plugin
   accesses via static getters.

### Development vs Production Mode

`Platform.inDevelopmentMode()` returns `true` when CIMTool is launched from an
Eclipse Run Configuration (i.e. the developer's IDE), and `false` when running
from an exported product. The activator uses this flag to gate stream redirection:
in development mode `System.out` and `System.err` are left untouched so all
output remains visible in the Eclipse Console view. The `System.err` UCanAccess
filter is always active regardless of mode. In production mode both streams are
redirected through JUL loggers `CIMTool.console.out` (INFO) and `CIMTool.console.err`
(WARNING), which are bridged to SLF4J by `SLF4JBridgeHandler` and captured in
`logs/cimtool.log` via Logback.



### The Global Preferences File for the CLI

A project's `.cimtool-global-preferences` file mirrors the CIMTool preferences of
the workspace in use, so that `cimtool-cli`, which cannot read the Eclipse
preference store, uses the same customized defaults as the desktop application.
`GlobalPreferencesExporter` writes the file from the preference store, replacing
its contents only when they differ, so an up-to-date file is left untouched:

- when a CIMTool project is opened or imported, through the
  `GlobalPreferencesSynchronizer` resource change listener;
- when CIMTool starts, through the synchronizer's one-time startup scan, for every
  CIMTool project that is already open, since such projects raise no open event;
- when changes are applied on the **CIMTool** and **PlantUML Builder Preferences**
  preference pages, for every open CIMTool project.

Project-level and profile-level settings made on a project's **Properties** pages
are stored in `.builder-preferences` and take precedence over the file, in the
desktop builders and in `cimtool-cli` alike.



## Preferences and Properties

CIMTool settings are made at three levels:

| Level | Where it is set | Where it is stored |
| --- | --- | --- |
| Workspace | **Window > Preferences > CIMTool** (`GeneralPreferencesPage`) and its **PlantUML Builder Preferences** child page (`PlantUMLBuildersPreferencesPage`) | The Eclipse preference store, with defaults set by `PreferenceInitializer`. It is exported to each project's `.cimtool-global-preferences` for `cimtool-cli`, as described above. |
| Project | **Properties > CIMTool** on the project (`PropertyPage`) and its **PlantUML Builder Preferences** child page (`PlantUMLBuilderPropertyPage`) | Project settings, such as the merged schema file name, self-healing and the merging of shadow and mix-in extensions, in `.cimtool-settings` (`Settings`). PlantUML builder preferences, including the Profile Real-Time Preview Diagram Style, in `.builder-preferences` (`BuilderPreferences`). |
| File | **Properties > CIMTool** on a schema, instance or incremental file, and **Properties > PlantUML Builder Preferences** on a profile (`.owl`) or a generated PlantUML file (`.puml`) | Namespaces and the other file settings in `.cimtool-settings`; PlantUML builder preferences in `.builder-preferences` |

The **CIMTool** property page of a profile or `.puml` file is read-only. It shows
the file's location and points to where its settings are made.
`CIMToolPropertyTester` decides which resources show the **PlantUML Builder
Preferences** property page: CIMTool projects, profiles and generated `.puml`
files. The pages declare keywords, so the filter in the Preferences and
Properties dialogs finds them by the settings they hold, such as spacing, theme,
preview or mapping.

**Resolution.** A PlantUML builder preference resolves from the most specific
level that has a value of its own: the file's value, then its project's value,
then the workspace value (`Info.getBuilderPreference`). `cimtool-cli` resolves it
the same way from the project's files: `.builder-preferences` for the file and
project levels, then `.cimtool-global-preferences`, then the built-in default from
`CLIGlobalPreferenceDefaults` (`CLIBuilderPreferences`).

**Only genuine overrides are stored.** A project or file stores a builder
preference only when it differs from the value the resource would otherwise
inherit. Choosing the inherited value, or leaving the value empty, removes the
entry, so the resource keeps following later changes at a higher level
(`Info.setBuilderOverride`). Colors are compared without regard to case.

**Restore Defaults.** On a project or file page, Restore Defaults sets each
control to the value the resource inherits, so the following Apply removes that
page's overrides. On the workspace pages it restores the shipped defaults, as on
any Eclipse preference page.

**One save per Apply.** All the changes made by one Apply on a PlantUML Builder
Preferences property page are written to `.builder-preferences` in a single save
(`BuilderPreferences.runBatch`).

**Reading never writes.** Reading a setting that a resource does not hold
returns the inherited value without copying it into `.cimtool-settings`
(`Info.getProperty`). Values that must stay fixed for a resource, such as a
schema's namespace, are written when the resource is created or imported.

**Diagram Style from earlier releases.** Releases before 2.4.0 stored a
project's Diagram Style in `.cimtool-settings`. When a project's builder
preferences are loaded, `BuilderPreferences` moves such a value into
`.builder-preferences`, keeping any value already there and dropping an empty
one, and removes it from `.cimtool-settings`.



## Incremental Build System

The `builder/` package implements CIMTool's incremental build system, which
integrates with the Eclipse workspace build mechanism:

- **`CIMBuilder`**: the Eclipse `IncrementalProjectBuilder` implementation. Registered via `org.eclipse.core.resources.builders` in `plugin.xml`. Determines which resources have changed and dispatches to the appropriate buildlets. An output that cannot be generated does not stop the others: every output is attempted, and the build then fails with one error that names each output that could not be generated.
- **`Buildlet`**: abstract base class for all build steps. Each buildlet is responsible for one output artefact type.
- **`ProfileBuildlets`**: orchestrates the full set of buildlets for a profile build, including consistency checks, all registered transform builders, and report generation.
- **`ConsistencyChecks`**: validates the profile against the background model before building.
- **`ValidationBuildlet`** / **`IncrementalValidationBuildlet`** / **`SplitValidationBuildlet`**: buildlets for the various validation output modes.
- **`ValidationBaseBuildlet`**: shared base class for the validation buildlets.
- **`SchemaBuildlet`**: handles schema-related build steps.
- **`PlantUMLRealTimePreviewBuildlet`**: generates a hidden dot-prefixed `.puml` file in the `Profiles/` folder on every `.owl` profile save, triggering the Real-Time Preview pipeline. See the PlantUML Real-Time Preview section below.
- **`UpgradeRegeneration`**: records the CIMTool version whose builders were last run over each project and regenerates the project's profile artifacts once after an upgrade. See Regeneration After an Upgrade below.
- **`UpgradeRegenerationStartup`**: the startup class and resource change listener that queue projects for `UpgradeRegeneration`.

The build is triggered automatically by Eclipse whenever a relevant workspace
resource changes. It can also be triggered manually via **Project > Build Project**.

### The Base CIM Schema

`Cache` merges each project's schema files with `SchemaMerger` (see the CIMUtil
documentation), so that profiles are built against the project's base CIM schema
([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). The files
merged are those directly in the `Schema` folder that `SchemaFiles` identifies,
together with the extensions of the parsers registered through `model_parser`,
such as the Ecore types. `Info.contributesToSchema()` applies the same rule to
decide whether a changed file rebuilds the profiles, and `Info.getSchemaFiles()`
counts the same files. The base is the project's Enterprise Architect project
file, otherwise the schema file checked as the base CIM schema, otherwise the
only schema file; no namespace selects it. A schema mapping file is never the
base.
`Info.getSchemaNamespace(IProject)` returns the base's namespace, or the
preference when there is no base. The files are merged again when one is added
or removed, and when a project's settings change; they are parsed again only
when their content changes. The
parsing and merging run in the background. A file or folder whose model is out
of date is marked when that work is scheduled, and a change to a project's
settings marks its `Schema` folder at once, before `.cimtool-settings` is saved.
`getOntologyWait()`, `getMergedOntologyWait()` and `getSchemaMergeWait()` first
bring a marked model up to date in the caller's thread, so a build that starts
before the background work builds from the current schema files and settings.
The editors read the cache without waiting and are updated when the background
work completes.

`SchemaMergeMarkers` shows each problem found choosing the base as a marker of
type `au.com.langdale.cimtoole.schemaproblem` (a kind of CIMTool problem) on
the schema files involved. The marker states what is wrong and how to resolve
it: the checkbox on a schema file's Properties page, or, for a flag on a
schema mapping file, which has no such page, the project's `.cimtool-settings`
file. The markers are written in a background job after each merge, and are
replaced each time, so they disappear once the problem is resolved.

`BaseSchemaMarkerResolutions` offers Quick Fixes on these markers, running the
same operations as the Properties page. When the project has no base, or
several files are flagged, the fix on a schema file makes it the base through
`Task.setBaseSchema()`. A flag that does not decide the base, beside the
Enterprise Architect project file or on a schema mapping file, is cleared
through `Settings.removeSetting()`; for a mapping file this is the only remedy
in the user interface. No fix makes a schema mapping file the base, or a file
without a namespace of its own, which would leave the project without a
namespace. The marker's remedy text mentions Quick Fix wherever one applies.

When the problem is an error, there is no usable base, and output built now
would have no ontology URI. `ProfileBuildlet.run()` therefore builds none of the
project's profile outputs, and leaves the existing outputs as they are. Cleaning
a profile's outputs is not affected. A project with no schema files builds as
before.

The `Import Schema` and `New Project` wizards (`SchemaWizardPage`) have a
"Make this schema the project's base CIM schema (canonical CIM)" checkbox. Its
state comes from `BaseSchemaChoice`, which is private to the `wizards` package
since the wizard is its only user, and is loaded only when the target project
or file changes, so the user's choice survives re-validation. It takes every
count and candidate from `SchemaMerger.selectBase()` and applies none of the
rules itself, so schema mapping files never count. A line under the
checkbox explains its state: why it cannot be changed (the first schema file,
a re-import of the base, an Enterprise Architect project file), or what
ticking it does. When finishing would make the imported file the base in place
of another, `BaseSchemaFinish` explains why (the user ticked the checkbox, or
the file is an Enterprise Architect project file) and asks the user to choose:
Remove It, which also removes the previous base and its companion files; Keep
It, which keeps the previous base as one of the project's schema files, for
example an extension that was the base only because it was imported first; or
Cancel, the default, which imports nothing. A project can have only one
Enterprise Architect project file, so importing a differently named one, such
as a later CIM release, replaces it: after the user confirms, the old file and
its companion files are always removed. The import, `Task.setBaseSchema()` and, if chosen, `Task.removeSchema()`
then run as one workspace operation. `Task.setBaseSchema()` sets the flag on
the new base and removes it from every other file through
`Settings.putSettings()`, a single change to the project's settings, so the
project never has two bases or none. Every import leaves the project with an
explicit base. Since the import changes a schema file, `CIMBuilder` rebuilds the
project's profiles, including any skipped while there was no base.

The same page's Namespace URI field starts empty, with no namespace button
selected, so the user chooses the namespace of every imported schema. The one
exception is a re-import of a file of the same name, where the field starts at
that file's own namespace from the project's settings. While a file is chosen
and the field is empty, the page asks "Choose or enter the namespace URI for
this schema." and Finish is disabled. The workspace Schema Namespace preference
is applied only when the user picks its button. The field's value is decided by
`ImportNamespace`, which is private to the `wizards` package, and is replaced
when the target file changes only if the page filled it in, so a namespace the
user typed or chose is kept.

A schema file's **Properties > CIMTool** page (`PropertyPage`) has a "This
schema is the project's base CIM schema (canonical CIM)" checkbox, with a line
under it that explains its state. The state comes from `BaseSchemaState`, which
is private to the `properties` package and, like `BaseSchemaChoice`, takes every
count and candidate from `SchemaMerger.selectBase()`. The base is ticked and
cannot be changed there. Another file can be ticked to replace it, after the
user confirms, or to become the base of a project that has none. A file beside
the Enterprise Architect project file cannot be ticked, and with two Enterprise
Architect project files no file can. A flag that does not decide the base, on a
file beside the Enterprise Architect project file or on one of several flagged
files, shows ticked and can be unticked, which removes that file's flag alone
(`Settings.removeSetting()`). The confirmation comes before anything is
written, so Cancel leaves the page open with nothing changed. Its text comes
from `Task.setBaseSchemaConfirmation()`, which puts each file name on a line of
its own, since schema file names are often long. Every dialog that confirms a
change of base states its effect in the words of
`Task.BASE_SCHEMA_CHANGE_EFFECT`. On every Apply,
after the namespace is written, `Info.writeBaseSchemaFlag()` flags a base that
was chosen without a flag, and changes no other file's flag.

Projects whose settings have no base CIM schema flag, such as those from
releases before the flag existed, get one when their settings load, if their
base is still identified. After `Settings` loads a project's `.cimtool-settings`
and keeps it for the session, it checks whether any schema file is flagged. If
none is, it calls `Info.writeBaseSchemaFlag()`, which flags the Enterprise
Architect project file or the only schema file and writes nothing otherwise. A
project with several schema files and no flag has no base, so it keeps its
marker until the user ticks the base on a schema file's Properties page. Once a
file is flagged, later loads find it and do nothing. A failure is logged as a
warning and never stops the settings from loading.

### Regeneration After an Upgrade

`CIMBuilder` rebuilds only the outputs of resources that change, so a newer
CIMTool release opening a workspace built by an earlier one would otherwise leave
every generated artifact as the earlier builders produced it. CIMTool therefore
regenerates each project's profile artifacts once, the first time the project is
opened by a newer release.

**The stamp.** Each project carries an Eclipse persistent property,
`au.com.langdale.cimtoole:lastFullBuildVersion`, holding the CIMTool version
(major.minor.micro, for example `2.3.1`) whose builders were last run over the
whole project. Persistent properties live in the workspace's `.metadata`, not in the
project folder, so the stamp never appears in Git and never travels with the
project. It is intentionally not stored in `.cimtool-settings`, which is the
project's portable configuration shared through Git and read by `cimtool-cli`: a
stamp written there by one workspace would suppress regeneration in another
workspace that never built the project. For the same reason, the property key is
defined in `UpgradeRegeneration` rather than in `QualifiedNames`, whose constants
`Settings` maps into `.cimtool-settings`.

**The version.** The running version is the `Bundle-Version` of CIMUtil
(`au.com.langdale.cimutil`), which holds the builders, `ProfileSerializer`, and
the post-processing stylesheets, reduced to major.minor.micro so that the build
qualifier is ignored. Versions compare numerically as
`org.osgi.framework.Version`, so 2.10.0 is newer than 2.9.0, and a version
written with fewer components is completed with zeros, so 2.4 equals 2.4.0.

**When the stamp is written.**

- `CIMBuilder` writes it after a build that traversed the whole project (a full
  build, a first build with no prior build state, or a rebuild triggered by a
  schema change), whether or not every artifact could be generated. Incremental
  builds and cancelled builds leave it unchanged.
- Regeneration writes it once every profile artifact of the project has been
  attempted.
- `Task.createProject` writes it when a project is created, since a project
  created by the running release has no artifacts from an earlier one.

**When a project is regenerated.** A project is regenerated when it is open, has
the CIMTool nature, and its stamp is missing or older than the running version
(`UpgradeRegeneration.needsUpgradeRebuild`). A stamp equal to or newer than the
running version never triggers regeneration, so opening a workspace with an older
CIMTool does nothing.

**What is regenerated.** Only the profile artifacts: every `ProfileBuildlet`
returned by `CIMBuilder`, run through the same worker as a build. Each output is
built when its builder is enabled on the profile and removed otherwise, exactly as
a full build does. The schema and instance validation are not rebuilt.

**When an artifact cannot be generated.** The stamp records that the builders
were run, not that every artifact was produced. An artifact can fail for a reason
that belongs to the project, for example a profile whose Profile Real-Time
Preview style names an imported builder that this installation does not have.
The remaining artifacts are still generated, the project is stamped, and the
failure is reported once, naming each artifact and its cause. Withholding the
stamp would regenerate the whole project at every start without ever producing
the missing artifact. Once the cause is removed, an ordinary build generates it.

**Triggers.** All three queue projects through `UpgradeRegeneration.schedule`:

| Trigger | Covers |
| --- | --- |
| `UpgradeRegenerationStartup.earlyStartup()` | Every open project when CIMTool starts, which covers a new release launched against an existing workspace |
| The resource change listener registered by `earlyStartup()` | Projects added to the workspace or opened later, for example by a generic Eclipse import or by opening a closed project |
| The Import CIMTool Projects wizard | The projects it imports, so that they are covered even when startup contributions are disabled under **Window > Preferences > General > Startup and Shutdown** |

Queued projects are regenerated by a single background job ("Regenerating CIMTool
artifacts after upgrade to X.Y.Z"). The job first waits for any automatic build in
progress, since the first build of a newly imported project already stamps it, and
then re-checks each project's stamp under the workspace build rule, skipping those
already current. It runs whether or not **Build Automatically** is enabled, and
writes one entry per project to the Error Log: an INFO entry when the project was
regenerated, or an error entry naming the artifacts that could not be generated.

> **Note:** Because the running version comes from CIMUtil's `Bundle-Version`, a
> release that does not bump it never triggers regeneration in upgraded workspaces.
> `ReleaseVersionConsistencyTest` in CIMUtilTest fails when the product-aligned
> versions disagree.



## Pandoc Integration

Pandoc is bundled in anticipation of possible future use. No CIMTool feature currently invokes it, and whether to keep it or remove it is still to be decided.

Pandoc is embedded as platform-specific ZIP archives in the `native/` directory and extracted on first run by `CIMToolPlugin.loadEmbeddedPandocLibraries()`. The current bundled version is documented in `native/README.TXT`. Extraction is implemented for Windows and macOS. A Linux archive is bundled ahead of Linux support, which is tracked in [Issue #325](https://github.com/cimug-org/CIMTool/issues/325).

The `pandoc/` package holds the supporting classes:

- **`PandocPathResolver`**: resolves the path to the Pandoc executable within the extraction directory: `pandoc.exe` on Windows, and `bin/pandoc` on macOS and Linux.
- **`PandocConverter`**: runs the Pandoc executable as a subprocess to convert a file from one format to another. No code calls it at present.



## PlantUML Real-Time Preview

The Real-Time Preview feature renders a live PlantUML class diagram of the active
CIM profile in the `CurrentProfilePlantUmlSvgView` view. The pipeline has three
components:

- **`PlantUMLRealTimePreviewBuildlet`**: a `TextBuildlet` registered in `CIMBuilder` that fires on every `.owl` profile save. It generates a hidden dot-prefixed `.puml` file (e.g. `.EndDeviceConfig.puml`) in the project's `Profiles/` folder. The dot-prefix keeps the file out of CIMTool's resource model and prevents it from appearing in the user's workspace as a build artefact.
- **`CurrentProfilePlantUmlSvgView`**: a `ViewPart` that tracks the active profile editor via `IPartListener2` and the generated `.puml` file via `IResourceChangeListener`. When either changes, it invokes the PlantUML library (`net.sourceforge.plantuml.library`) with `PLANTUML_SECURITY_PROFILE=SANDBOX` to render the `.puml` to SVG, then injects the SVG into the embedded `Browser` widget using in-place DOM replacement via `BrowserFunction` + `DOMParser` to avoid visual flash-of-content artifacts.
- **`svg-pan-zoom.js`** (`js/svg-pan-zoom.js`), the pan/zoom library bundled locally and injected into the Browser widget. Bundled locally rather than loaded from a CDN to ensure air-gap compliance in utility company environments with no internet access.

Diagram style (the XSLT builder used to generate the `.puml`) is configurable via
a three-tier preference hierarchy: profile-level → project-level → global. Global
defaults are set in `PlantUMLBuildersPreferencesPage`. The profile and project
levels are stored in `.builder-preferences`, as described in
[Preferences and Properties](#preferences-and-properties).

`net.sourceforge.plantuml.library` is a hard `Require-Bundle` dependency, since
the preview pipeline calls the PlantUML API directly. `net.sourceforge.plantuml.eclipse`
is also a hard `Require-Bundle` dependency, because the CIMTool perspective places
its PlantUML Svg view, but the preview pipeline does not use it.



## Relationship to Other Projects

- **CIMUtil**: CIMToolPlugin is the Eclipse UI shell around CIMUtil's core logic. The build system in `builder/` delegates all model parsing, profile processing, and artefact generation to classes in CIMUtil. CIMToolPlugin never duplicates this logic.
- **Kena**: the RDF graph used by the `Cache` and the editors is the Kena `OntModel` API. CIMToolPlugin never calls Apache Jena directly.
- **RCPUtil**: all custom Eclipse UI infrastructure (form binding, wizard base classes, JFace plumbing) comes from RCPUtil. CIMToolPlugin's editors and wizards extend RCPUtil base classes rather than raw Eclipse classes.
- **CIMToolProduct**: the product project that packages CIMToolPlugin into a runnable application. `CIMToolPlugin.java` references the product bundle (`au.com.langdale.cimtool.product`) by its symbolic name when extracting `logging.properties` and `logback.xml` at startup.
- **com.cimphony.cimtoole**: contributes to both extension points that CIMToolPlugin defines, registering Ecore model parsers through `model_parser` and the Ecore buildlet through `profile_buildlet`.
- **CIMToolTest**: a fragment of CIMToolPlugin that tests it as JUnit Plug-in Tests.
- **cimtool-cli**: the CLI project sources `cimutil.jar` from the PDE export of this plugin's sibling projects. CIMToolPlugin itself is not used at runtime by the CLI, but the same underlying CIMUtil logic is what the CLI invokes headlessly.
