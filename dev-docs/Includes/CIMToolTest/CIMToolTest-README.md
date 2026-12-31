# CIMToolTest

An Eclipse plugin fragment that provides the JUnit test suite for the CIMTool
application. It tests the core build system, validation engine, profile
transforms, topology processing, upgrade regeneration, preference handling,
and UI wizards.

> **Note:** The unit tests in this project are currently in the process of being
> brought up to date. Some tests may not pass or may require additional setup
> against the current codebase. The known problems are listed under
> [Known Problems](#known-problems). Contributions to expand and modernise the
> test suite are welcome.



## Overview

CIMToolTest is structured as an Eclipse **plugin fragment** whose `MANIFEST.MF` declares `Fragment-Host: au.com.langdale.cimtoole`, which means it attaches
directly to the `CIMToolPlugin` bundle at runtime and has access to all of its
packages without requiring explicit exports. This is the standard Eclipse pattern
for test fragments: the tests run inside the same OSGi bundle as the code under
test, giving them access to package-private and internal APIs.

The test suite is divided into two main categories:

- **Headless tests**: run without a UI, exercising the core model, validation, schema processing, profile transforms, and incremental build and upgrade regeneration logic
- **UI tests**: exercise the Eclipse wizard and workbench UI components using the Eclipse workbench testing infrastructure

The tests read their input data from ZIP archives in `CIMToolTestFiles/`,
which `ProjectTest` extracts at the start of each test, and from the small files
in `CIMToolTestFiles/BaseSchema/` and `CIMToolTestFiles/ProfileEditorSteps/`.

The tests of Kena's own code, including the split model reader and the
rule-based extractor, are in KenaTest, which runs as plain JUnit 5 tests
without the Eclipse platform.



## Project Structure

```
CIMToolTest/
├── META-INF/
│   └── MANIFEST.MF                          ← Fragment manifest: declares Fragment-Host
├── build.properties                         ← Source and bin.includes configuration
├── builders/
│   ├── builders.json                        ← Registers the junit-test builder (type TRANSFORM,
│   │                                           extension junit-ext)
│   ├── junit-test.xsl                       ← Stylesheet registered as a custom builder by
│   │                                           ProfileBuildletConfigUtilsTest
│   └── junit-test2.xsl                      ← Identical copy of junit-test.xsl, used as a second
│                                               custom builder
├── CIMToolTestFiles/                        ← Test data ZIPs loaded at runtime by the test framework
│   ├── BaseSchema/                          ← Two small XMI schemas and a profile, read by
│   │   │                                       BaseSchemaTests
│   │   ├── Base.xmi                         ← Base CIM schema (http://iec.ch/TC57/CIM100#)
│   │   ├── European.xmi                     ← Extension schema (http://iec.ch/TC57/CIM100-European#)
│   │   └── MultiSchemaProfile.owl           ← Profile with one class from each schema
│   ├── ProfileEditorSteps/                  ← Read by ProfileEditorScreenTest, and by
│   │   │                                       ProfileEditorStepsTest, RemoveClassTest and
│   │   │                                       RemapperStereotypeTest in CIMUtilTest
│   │   ├── Steps.xmi                        ← Small schema with names from the CIM
│   │   ├── StepsXSD.owl                     ← Starting profile for the XSD builders
│   │   ├── StepsRDFS.owl                    ← Starting profile for the RDFS builders
│   │   ├── HollowClass.owl                  ← Profile with an inverse cardinality on an
│   │   │                                       association without a class
│   │   └── Results/                         ← The result of each sequence of steps, as text
│   ├── CIMToolTestFiles.zip                 ← Primary test fixture archive: extracted on setUp()
│   │                                           by ProjectTest.setUpTestData() via the OSGi
│   │                                           classloader; contains the SmallCases/ validation
│   │                                           fixtures, the Part9/ profiles, schemas and other
│   │                                           inputs used by the tests that extend ProjectTest
│   ├── CIMToolTestFiles-CGMES.zip           ← CGMES CIM17 schema archive (.qea, .namespaces and
│   │                                           .namespace-prefixes); extracted alongside
│   │                                           CIMToolTestFiles.zip by ProjectTest.setUpTestData(),
│   │                                           and read by the CIMUtilTest sample projects
│   └── IOP10Kit.zip                         ← CIM/XML interoperability test models, the CIM 11
│                                               schema and the CPSM 2007 profile; not read by any
│                                               test
├── lib/
│   └── findsecbugs-plugin-1.14.0.jar        ← FindSecBugs plug-in for SpotBugs; not on the
│                                               classpath and not loaded by the build
└── src/
    ├── ValidationCases/                     ← Copy of the SmallCases/ fixtures in
    │   │                                       CIMToolTestFiles.zip; not read by any test
    │   ├── cpsm2007.owl                     ← CPSM profile with topology
    │   ├── cpsm2007_no_topol.owl            ← CPSM profile without topology
    │   ├── base_case.xml / .ttl             ← Base validation case
    │   ├── base_voltages.xml / .ttl         ← Base voltages validation case
    │   ├── topology_case.xml / .ttl         ← Topology validation case
    │   ├── abstract_class.xml / .ttl
    │   ├── association_case.xml / .ttl
    │   ├── domain_of_property.xml / .ttl
    │   ├── literal_value_for_object.xml / .ttl
    │   ├── loop_created.xml / .ttl
    │   ├── minimum_cardinality_*.xml / .ttl ← Cardinality constraint cases (3 variants each)
    │   ├── maximum_cardinality_*.xml / .ttl
    │   ├── undefined_class.xml / .ttl
    │   ├── undefined_property.xml / .ttl
    │   ├── duplicate_property.xml
    │   ├── missing_property.xml
    │   ├── failed_precondition.xml
    │   ├── missing_terminal_*.xml / .ttl    ← Terminal connectivity cases (3 variants each)
    │   ├── extra_terminals_*.xml / .ttl     ← (2 variants each)
    │   ├── isolated_node_*.xml / .ttl       ← (2 variants each)
    │   ├── untyped_object.xml / .ttl
    │   ├── untyped_subject.xml / .ttl
    │   ├── range_of_datatype_*.xml / .ttl   ← Range constraint cases (2 variants each)
    │   ├── range_of_object.xml / .ttl
    │   ├── add_case.xml / remove_case.xml   ← Incremental model change cases
    │   ├── add_undefined_class.xml          ← Incremental add: undefined class case
    │   ├── add_undefined_property.xml       ← Incremental add: undefined property case
    │   ├── copyright-*.txt                  ← Copyright templates (not in SmallCases/)
    │   ├── build.sh                         ← Regenerates each .xml from its .ttl with Convert
    │   └── run.sh                           ← Runs a Java class on a classpath built from a
    │                                           hard-coded workspace path
    └── au/com/langdale/cimtoole/
        ├── Convert.java                     ← Converts an RDF file from one syntax to another
        │                                       (Turtle to RDF/XML by default)
        ├── test/
        │   ├── TestUtility.java             ← Base class (extends junit.framework.TestCase) with
        │   │                                   triple pattern and query helpers
        │   ├── WorkspaceTest.java           ← Base class: resets the TestProject in the test
        │   │                                   workspace; provides unzip() and
        │   │                                   waitForJobs()
        │   ├── ProjectTest.java             ← Base class: creates the CIMTool project, extracts
        │   │                                   the test data and imports schemas and profiles
        │   ├── ValidationTest.java          ← Base class for validation tests: imports a model,
        │   │                                   builds the project and checks the diagnostics file
        │   ├── WorkbenchTest.java           ← Base class for UI tests: opens and drives wizard
        │   │                                   dialogs
        │   ├── ProfileEditorSequences.java  ← Sequences of editing steps, the same in CIMUtilTest
        │   ├── ProfileStepResults.java      ← Compares a profile with stored results, the same in
        │   │                                   CIMUtilTest
        │   ├── headless/                    ← Headless test classes (no UI required)
        │   │   ├── SchemaTests.java         ← Validation tests using CPSM profile (no topology)
        │   │   ├── TopologyTests.java       ← Validation tests using CPSM profile (with topology)
        │   │   ├── IncrementalTests.java    ← Tests for incremental model change handling
        │   │   ├── ProfileBuildletConfigUtilsTest.java ← Tests for the custom builder registry
        │   │   ├── ProfileTasks.java        ← Tests for creating and importing profiles
        │   │   ├── TransformTasks.java      ← Tests for XSD, AsciiDoc, simple OWL and legacy RDFS generation
        │   │   ├── CreateProject.java       ← Tests for creating a CIMTool project
        │   │   ├── FullModelProfileModelTest.java ← Tests for the full schema profile pipeline
        │   │   ├── BaseSchemaTests.java     ← Tests for the base CIM schema of a project with
        │   │   │                               several schema files
        │   │   ├── AnnotationImportTests.java ← Tests for copying and applying an XMI schema's
        │   │   │                                 annotation file on import
        │   │   ├── SchemaImportNamespaceTests.java ← Tests for recording an imported schema file's
        │   │   │                                 namespace under its stored name
        │   │   ├── SchemaContributionTests.java ← Tests for which files in the Schema folder
        │   │   │                                 count as schema changes and are merged
        │   │   ├── SchemaSyntaxTests.java   ← Tests for the syntax each RDF schema file is
        │   │   │                               read in
        │   │   ├── GlobalPreferencesRefreshTests.java ← Tests for refreshing .cimtool-global-preferences
        │   │   │                                   at startup
        │   │   ├── NamespaceValidatorTest.java ← Tests for the namespace validator in the user interface
        │   │   ├── ProfilesAsciiDoctorConfigTests.java ← Tests for the Profiles folder
        │   │   │                                   .asciidoctorconfig.adoc file
        │   │   ├── GlobalPreferencesRefreshTests.java ← Tests for the .cimtool-global-preferences export
        │   │   ├── BuilderPreferenceResolutionTests.java ← Tests for builder preference resolution
        │   │   ├── BuilderPreferenceOverrideTests.java ← Tests for storing only genuine overrides
        │   │   ├── BuilderPreferencesBatchTests.java ← Tests for one save per Apply
        │   │   ├── SettingsReadTests.java   ← Tests that reading a setting never writes it
        │   │   ├── DiagramStyleTests.java   ← Tests for the Diagram Style levels and migration
        │   │   ├── UpgradeRegenerationTests.java ← Tests for regeneration after an upgrade
        │   │   ├── UpgradeRegenerationVersionTests.java ← Tests for the version comparison
        │   │   └── NamespacePrefixesTests.java ← Tests for the namespace prefixes added to
        │   │                                   profiles
        │   └── ui/                          ← UI test classes (require Eclipse workbench)
        │       ├── ModelWizards.java        ← Tests for the Import Model wizard
        │       ├── ProfileEditorScreenTest.java ← Edits profiles in the real Profile Editor
        │       ├── ProfileWizards.java      ← Tests for the Import Profile and New Profile wizards
        │       ├── SchemaWizards.java       ← Tests for the Import Schema wizard
        │       ├── RuleWizards.java         ← Tests for the rules wizards
        │       ├── ColorPreferenceLabelTests.java ← Tests for the color value labels
        │       └── CustomBuildersWizards.java ← Opens the Import Transform Builder wizard
        ├── project/
        │   └── SchemaMergeMarkersTest.java ← Tests for the remedy text of the base CIM schema
        │                                   markers; in the markers' package
        ├── properties/
        │   └── BaseSchemaStateTest.java ← Tests for the base CIM schema checkbox on a schema
        │                                 file's Properties page; in the page's package
        └── wizards/
            ├── BaseSchemaChoiceTest.java    ← Tests for the import wizard's base CIM schema
            │                                   checkbox; in the wizard's package because the
            │                                   class is private to it
            └── ImportNamespaceTest.java     ← Tests for the import wizard's Namespace URI
                                                field; in the wizard's package
```



## Dependencies on Other Projects

CIMToolTest is an OSGi fragment of `CIMToolPlugin` and inherits all of its
dependencies implicitly. It additionally declares direct `Require-Bundle`
dependencies on:

| Bundle | Role in tests |
| --- | --- |
| `org.junit` (4.x) | Provides the JUnit 3 API the tests are written in: every test class extends `junit.framework.TestCase` (through `TestUtility`, apart from `ColorPreferenceLabelTests`, `NamespaceValidatorTest` and `UpgradeRegenerationVersionTests`, which extend it directly) and names its test methods `test*` |
| `au.com.langdale.kena` | Kena's model, inference and split model APIs, used directly by the base classes `TestUtility`, `ProjectTest` and `ValidationTest` and by several tests, such as `FullModelProfileModelTest` and `NamespaceValidatorTest` |
| `au.com.langdale.rcputil` | Eclipse UI utilities: `WorkbenchTest` and the UI tests fill in wizard pages through its `Assembly` and `FurnishedWizardPage` classes |
| `org.eclipse.core.resources` | Workspace and project resource APIs used to set up test projects and assert the presence or absence of problem markers |
| `org.eclipse.core.runtime` | OSGi runtime utilities: `IProgressMonitor`, `CoreException`, `IPath` |
| `org.eclipse.ui` | Workbench APIs used by the UI test base classes |



## Test Categories

### Headless Tests

These tests run without a display and exercise the core CIMTool logic:

| Test Class | What it tests |
| --- | --- |
| `SchemaTests` | CIM/XML validation against the CPSM profile without topology constraints: exercises cardinality, type, range, and domain checks across the validation fixture cases |
| `TopologyTests` | CIM/XML validation against the CPSM profile with topology constraints: exercises terminal connectivity, isolated node, and loop detection cases |
| `IncrementalTests` | Incremental model validation: add, remove, duplicate property, missing property, failed precondition, undefined property and undefined class cases applied to `topology_case.xml` |
| `ProfileBuildletConfigUtilsTest` | Listing, adding and removing custom builders through `ProfileBuildletConfigUtils` |
| `ProfileTasks` | Creating a new profile and importing `cpsm2007.owl` |
| `TransformTasks` | XSD generation, XSD generation with custom rules, AsciiDoc generation (which also creates the Profiles folder `.asciidoctorconfig.adoc`), and the simple OWL and legacy RDFS output (its `xml:base`, XML declaration and project copyright, and the prefixes of a namespace prefixes file), using the `MeterReadings.owl` profile from `Part9/` on the CIM100 `.qea` schema ([Issue #423](https://github.com/cimug-org/CIMTool/issues/423), [Issue #424](https://github.com/cimug-org/CIMTool/issues/424)) |
| `CreateProject` | Creating a CIMTool project |
| `BaseSchemaTests` | Choosing the base CIM schema of a project with two XMI schema files: without a flag the two files have no base, and `Info.getSchemaNamespace(IProject)` returns the Schema Namespace preference; the base CIM schema flag chooses the base, and changing the preference changes no base and no marker; two flagged files are marked as errors, with a marker that names the checkbox on a schema file's Properties page, and the markers disappear when one flag is cleared; a profile is not built while there is no base, and is built once the problem is resolved; `Task.setBaseSchema()` moves the flag and clears stray flags, also in the same operation as an import, `Info.writeBaseSchemaFlag()` flags a base chosen without a flag and writes nothing when the base is flagged or there is none, removing one of two flags leaves the other file as the base, loading the settings of a project with no file flagged flags and saves its only schema file, flags nothing when there are several, so their markers stay, and leaves the flags as they are when there are two or one, the Quick Fixes on the markers make a file the base, make one of two flagged files the only base and clear a flag on a schema mapping file, and none makes a file without a namespace or a schema mapping file the base, `Task.removeSchema()` removes a schema file with its companion files and settings, the choice made before parsing counts the files the merge includes, a schema mapping file is not a candidate for the base, and a flagged schema file in a subfolder of the `Schema` folder is not merged; and a build that starts straight after a settings change, before the settings file is saved, builds from the changed settings. Before a test reads the markers, it waits until no job is left that can change them; most of those jobs are found by name, and one test fails if the settings save or the merge is renamed ([Issue #328](https://github.com/cimug-org/CIMTool/issues/328), [Issue #391](https://github.com/cimug-org/CIMTool/issues/391), [Issue #394](https://github.com/cimug-org/CIMTool/issues/394), [Issue #410](https://github.com/cimug-org/CIMTool/issues/410)) |
| `BaseSchemaChoiceTest` | The import wizard's "base CIM schema" checkbox (`BaseSchemaChoice`) for each row of the design, W1 to W9 (first file, new file, re-import of the base or of another file, with and without a base), two flagged files, an unflagged only schema file kept as the base, a project holding only schema mapping files, whose first schema file is its base, the Enterprise Architect project file rules, the hint shown under the checkbox in each case, and the replacement of the project's Enterprise Architect project file by a differently named one. It is in the `au.com.langdale.cimtoole.wizards` package because the class is private to that package, and it needs no workspace ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)) |
| `ImportNamespaceTest` | The import wizard's Namespace URI field (`ImportNamespace`): a re-import starts at the file's own namespace, a re-import of a file without one and a new file start empty, never at the Schema Namespace preference, a value the user typed is kept when the target file changes, a value the page filled in is cleared or replaced, and the messages for an empty and a malformed namespace. It is in the `au.com.langdale.cimtoole.wizards` package because the class is private to that package, and it needs no workspace ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)) |
| `BaseSchemaStateTest` | The base CIM schema checkbox on a schema file's Properties page (`BaseSchemaState`) in each of its states: the base, the only schema file (a schema mapping file not counted), a file beside the Enterprise Architect project file, another base, no base, two Enterprise Architect project files, and a stray flag beside an Enterprise Architect project file or among several flagged files, with the hint, the confirmation and what Apply does in each. It is in the `au.com.langdale.cimtoole.properties` package because the class is private to that package, and it needs no workspace ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)) |
| `SchemaMergeMarkersTest` | The remedy text of the base CIM schema markers names the checkbox on a schema file's Properties page for an ignored flag, several flags or no base, and the `.cimtool-settings` file for a flag on a schema mapping file, and says to use Quick Fix wherever one is offered, but not when the problem names only schema mapping files. It is in the `au.com.langdale.cimtoole.project` package because the method is private to that package, and it needs no workspace ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)) |
| `AnnotationImportTests` | Importing an XMI schema copies the annotation file beside it into the `Schema` folder, with a name that still matches when spaces are replaced, and the annotation is applied when the schema is read; a re-import replaces it; importing an Enterprise Architect project file copies no annotation file, and one placed beside it has no effect, while the project file's own companion files are still copied ([Issue #382](https://github.com/cimug-org/CIMTool/issues/382)) |
| `SchemaImportNamespaceTests` | The namespace entered when a schema file is imported is recorded for the file as it is stored: a name with spaces is stored with underscores and the namespace is recorded under that name, the stored file is read in that namespace rather than the workspace default, and a name without spaces is recorded as before ([Issue #467](https://github.com/cimug-org/CIMTool/issues/467)) |
| `SchemaContributionTests` | Which files in a project's `Schema` folder count as schema changes for the builder: mapping files, primary schema files and N3 files do, while other files there, files in its subfolders and files outside it do not. Adding, changing or removing a mapping file rebuilds the profile artifacts and the merged schema export, only schema files are merged, and the merged schema export written into the folder causes no further rebuild; and a build that starts before the schema is merged again in the background writes an added or changed mapping file into the merged schema export, and builds profiles against the current schema; a mapping file in a subfolder is not merged; the merged schema export of a project with a mapping file takes the base CIM schema's namespace as its default namespace, and that export, imported as the only schema file of a project, is accepted as its base CIM schema with no problem and gives the same ontology ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391), [Issue #394](https://github.com/cimug-org/CIMTool/issues/394), [Issue #410](https://github.com/cimug-org/CIMTool/issues/410)) |
| `SchemaSyntaxTests` | Each RDF schema file is read in the syntax of its extension: a mapping file in RDF/XML or Turtle and an OWL schema file, while `.cimtool-settings` is still read as Turtle ([Issue #394](https://github.com/cimug-org/CIMTool/issues/394)) |
| `FullModelProfileModelTest` | Importing the CGMES CIM17 `.qea` schema and serializing the resulting full schema profile with `FullModelProfileModel` and `ProfileSerializer` |
| `GlobalPreferencesRefreshTests` | Exporting the workspace preferences to each project's `.cimtool-global-preferences`: creating a missing file, refreshing an outdated one, leaving a current one untouched, and `cimtool-cli` reading back what the workbench writes ([Issue #339](https://github.com/cimug-org/CIMTool/issues/339)) |
| `BuilderPreferenceResolutionTests` | The order in which a builder preference resolves: a file's own value, then its project's value, then the workspace value |
| `BuilderPreferenceOverrideTests` | Storing a project or file builder preference only when it differs from the inherited value, including Restore Defaults followed by Apply |
| `BuilderPreferencesBatchTests` | Saving all the builder preference changes of one Apply to `.builder-preferences` once, and only when something changed |
| `SettingsReadTests` | Reading a setting without writing it to `.cimtool-settings` |
| `DiagramStyleTests` | The Profile Real-Time Preview Diagram Style at each level, and moving a project's style from `.cimtool-settings` to `.builder-preferences` |
| `NamespaceValidatorTest` | `Validators.NAMESPACE` in RCPUtil, which checks every namespace entered in the CIMTool user interface, accepts `http:` and `https:` hash and slash namespaces and agrees with `NamespaceUtils` in Kena; needs no workspace ([Issue #377](https://github.com/cimug-org/CIMTool/issues/377)) |
| `ProfilesAsciiDoctorConfigTests` | Creating and updating the `:profilesdir:` definition in the Profiles folder `.asciidoctorconfig.adoc` file ([Issue #291](https://github.com/cimug-org/CIMTool/issues/291)) |
| `UpgradeRegenerationTests` | The per-project version stamp, the rule that decides when a project needs regeneration, stamping by the builder, and regeneration of profile artifacts, including a project with an artifact that cannot be generated ([Issue #310](https://github.com/cimug-org/CIMTool/issues/310), [Issue #452](https://github.com/cimug-org/CIMTool/issues/452)) |
| `UpgradeRegenerationVersionTests` | The version comparison that decides whether regeneration is needed; needs no workspace ([Issue #310](https://github.com/cimug-org/CIMTool/issues/310)) |
| `NamespacePrefixesTests` | The prefixes of a namespace prefixes file added to a profile model when the profile is created, loaded and saved, with a prefix the profile already binds kept; loads the prefixes directly, so needs no schema ([Issue #421](https://github.com/cimug-org/CIMTool/issues/421)) |

### UI Tests

These tests require a running Eclipse workbench and exercise the wizard and preference page UI:

| Test Class | What it tests |
| --- | --- |
| `ModelWizards` | Importing the `base_case.xml` CIM/XML model with the Import Model wizard, waiting for its background job, and checking the diagnostics file and the imported instance ([Issue #328](https://github.com/cimug-org/CIMTool/issues/328)) |
| `ProfileEditorScreenTest` | Editing small profiles in the real Profile Editor: 19 sequences of steps, each step done with the real Outline, lists, buttons, checkboxes and fields, and compared with a stored result, then saved and loaded again. Also that the controls are off, or have no effect, for most of the steps that `ProfileEditorSteps` in CIMUtilTest refuses; those refused because the editor would damage the profile are not done on screen ([Issue #494](https://github.com/cimug-org/CIMTool/issues/494)) |
| `ProfileWizards` | Importing `cpsm2007.owl` with the Import Profile wizard, and creating an empty profile with the New Profile wizard, each pressing Finish with the schema not yet loaded, so that the wizard loads it while it runs |
| `SchemaWizards` | Importing the `iec61970cim17v38_iec61968cim13v13b_iec62325cim03v17a_CIM100.2.qea` schema with the Import Schema wizard, with the namespace chosen by its CIM 17 button, and checking that this namespace is saved for the schema ([Issue #328](https://github.com/cimug-org/CIMTool/issues/328)) |
| `RuleWizards` | Importing, and creating empty and default, rules, incremental rules, XSD rules and HTML rules |
| `ColorPreferenceLabelTests` | The hexadecimal value shown beside each color button on the PlantUML Builder Preferences page, including after Restore Defaults, and the spacing captions beside the spacing fields |
| `CustomBuildersWizards` | Opens the Import Transform Builder wizard, but fills it in with the `cim11v09combined.xmi` schema and checks the size of the imported schema |

`WorkbenchTest` pauses between wizard steps for the number of milliseconds
given in the `CIMTOOL_TEST_DELAY` environment variable, so that a test run can
be followed on screen. Without the variable there is no pause.



## Validation Test Fixtures

The validation tests (`SchemaTests`, `TopologyTests` and `IncrementalTests`)
read their fixtures from the `SmallCases/` folder extracted from
`CIMToolTestFiles.zip`. The `src/ValidationCases/` folder holds a copy of the
same files, plus two copyright templates; no test reads it.

The fixtures are paired Turtle (`.ttl`) and CIM/XML (`.xml`) files, each pair
representing one validation scenario:

- The `.ttl` file is the hand-written source of the instance data
- The `.xml` file is the CIM/XML instance document under test, generated from the `.ttl` file

The expected result of each scenario is asserted in its test method. As the
tests run, `ValidationTest` writes a `TEST_RECORD.txt` file into `SmallCases/`
that lists each test's profile, model and expected result.

Two OWL profile files drive the validation:

- `cpsm2007.owl`: the CPSM profile including topology constraints, used by `TopologyTests` and `IncrementalTests`
- `cpsm2007_no_topol.owl`: the CPSM profile without topology, used by `SchemaTests`

Since CIMTool 1.3.3, validation treats a class as abstract unless it carries
the `concrete` stereotype. The fixtures were written before that change, so
both profiles mark their leaf classes concrete (`uml:hasStereotype
uml:concrete`) in a block at the end of the file, as the profile editor's
"Stereotype leaf classes as Concrete" operation does
([Issue #395](https://github.com/cimug-org/CIMTool/issues/395)). Without the markings every class validates as
abstract, and most validation cases fail.

The `build.sh` script regenerates each `.xml` file from its `.ttl` file by
running `Convert` through `run.sh`. `run.sh` builds its classpath from a
hard-coded workspace path (`/home/projects/CIMTool`) and must be edited
before use.



## Test Data

The `CIMToolTest` project holds its test data in three ZIP archives and the
`BaseSchema/` and `ProfileEditorSteps/` folders in the `CIMToolTestFiles/` folder.

### CIMToolTestFiles.zip and CIMToolTestFiles-CGMES.zip

`CIMToolTestFiles.zip` is the primary test data archive.
`CIMToolTestFiles-CGMES.zip` holds the CGMES CIM17 schema files
(`SAMPLE_SCHEMA_QEA` and its `.namespaces` and `.namespace-prefixes` files),
taken from the [cimug-org/CGMES-CIM17](https://github.com/cimug-org/CGMES-CIM17)
CIMTool project. They are kept as two archives so that each stays below
GitHub's recommended maximum file size of 50 MB. `ProjectTest.setUpTestData()`
loads both automatically via the OSGi classloader on every `setUp()` call and
extracts them into the same folder:

```java
for (String zip : new String[] { SAMPLES_ZIP, SAMPLES_CGMES_ZIP }) {
    InputStream is = Thread.currentThread().getContextClassLoader()
        .getResourceAsStream(SAMPLES_FOLDER + "/" + zip);
    unzip(is, getSamplesFolder());
}
```

The extracted `CIMToolTestFiles` folder is placed beside the test workspace
root. `CIMToolTestFiles.zip` contains:

- `SmallCases/`: the validation fixtures, the two CPSM profiles and a copy of the `cim11v09combined.xmi` schema
- `Part9/`: 26 IEC 61968-9 message profiles, of which `TransformTasks` uses `MeterReadings.owl`
- `cim11v09combined.xmi` and `cim11v09combined.mdl`: the CIM 11 schema (`SAMPLE_SCHEMA_XMI`, the default schema of the tests)
- `iec61970cim17v38_iec61968cim13v13b_iec62325cim03v17a_CIM100.2.qea`: the CIM100 schema used by `TransformTasks` and `SchemaWizards`
- `cpsm2007.owl`: the default profile of the tests (`SAMPLE_PROFILE`)
- `junit-test.xsl`

All tests that extend `ProjectTest` (the majority of the test suite) depend on
both ZIPs being present and correctly bundled.

### ProfileEditorSteps

`ProfileEditorSteps/` holds a small XMI schema, two starting profiles and one
text file for each sequence of steps, with what the editor showed and what
changed in the profile after every step. `ProfileEditorScreenTest` does the
sequences in the real editor, and `ProfileEditorStepsTest` in CIMUtilTest does
them with the helper that other tests edit profiles with. Both compare with the
same files, so a difference between the helper and the editor in one of these
steps makes a test fail. When the Profile Editor is meant to give another
result, the text files are changed in the same commit. The three profiles were
made in the Profile Editor. `RemapperStereotypeTest` and `RemoveClassTest` in
CIMUtilTest read the schema too, and `RemoveClassTest` also `StepsXSD.owl`.

### IOP10Kit.zip

`IOP10Kit.zip` holds an `IOP10Kit/` folder with four CIM/XML models from an
interoperability test (`ABB40BusIOP10_rev7.xml`,
`areva60_cpsm4_20070913_rev6.xml`, `SNC-IEEE-RTS96-CPSM4-v4.xml` and
`GE_wapa262_IOP10.xml`), the CIM 11 schema (`cim11v09combined.xmi` and
`.mdl`) and the `CPSM2007-CIMTool-Profile.owl` profile. As of CIMTool 2.3.1, no
test reads it. The `ABB40BusIOP10_rev7` split model in KenaTest holds the
first of these models in split model form.

### BaseSchema

`BaseSchema/` holds the files that `BaseSchemaTests` imports into its project:
`Base.xmi`, a base CIM schema whose namespace is the Schema Namespace
preference; `European.xmi`, an extension schema; and `MultiSchemaProfile.owl`,
a profile with one class from each. They are copies of the multi-schema project
in CIMUtilTest, and are read directly through the classloader rather than from
a ZIP.



## Known Problems

As of CIMTool 2.3.1, the following problems in the test project itself stop
some tests from passing. They are tracked in
[Issue #328](https://github.com/cimug-org/CIMTool/issues/328).

- *Missing rules files:* `ProjectTest` names `profile.rules` (`SAMPLE_RULES`), `profile.html-xslt` (`SAMPLE_HTML_RULES`), `profile.xsd-xslt` (`SAMPLE_XSD_RULES`) and `alternative.xsd-xslt` (`ALT_XSD_RULES`), which are in neither ZIP. The import tests in `RuleWizards` and `TransformTasks.testCustomXSDGeneration` read them.
- *Test data is not deleted:* `ProjectTest.tearDownTestData()` calls `File.delete()` on the extracted `CIMToolTestFiles` folder, which has no effect on a folder that is not empty. The folder stays beside the test workspace and is overwritten on the next `setUp()`.
- *`CustomBuildersWizards`:* its only test fills in the Import Transform Builder wizard with a schema file, so it does not test importing a transform builder.



## Running the Tests

CIMToolTest is an Eclipse plugin fragment and must be run via the Eclipse
PDE JUnit launcher, not the standard Maven/command-line JUnit runner:

1. In Eclipse, right-click a test class or the project
2. Select **Run As > JUnit Plug-in Test**
3. Eclipse launches a nested workbench instance with the fragment attached to `CIMToolPlugin` and executes the selected tests

> **Note:** UI tests require a display and cannot be run in headless CI
> environments without additional setup (e.g. a virtual framebuffer). Headless
> tests in the `headless/` package still need the OSGi runtime and a workspace,
> but not a workbench: in the JUnit Plug-in Test launch configuration, set
> **Main > Program to Run** to **Run an application** with
> **[No Application] - Headless Mode**.
