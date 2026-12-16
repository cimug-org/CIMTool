# CIMUtilTest

An Eclipse plugin fragment that provides the JUnit 5 test suite for CIMUtil. It
runs the builders, the command-line interface and the supporting CIMUtil code
headlessly, as plain JUnit tests, without an Eclipse workbench.

The tests run offline. CIMTool is used in utility environments where outbound
network access during a build is a security concern, so a test that depends on
reaching the network, or a builder that tries to, fails instead of reaching the
internet.



## Overview

CIMUtilTest is an Eclipse *plugin fragment* whose `MANIFEST.MF` declares
`Fragment-Host: au.com.langdale.cimutil`, so it attaches to the `CIMUtil` bundle
and sees all of its packages, including the builder stylesheets in `builders/`
that CIMUtil places on its class path. Unlike CIMToolTest, it does not need the
Eclipse platform at run time: the classes it tests, such as
`CLIProfileTransformer`, `CIMToolCLI` and `ProfileSerializer`, are the ones
`cimtool-cli` runs outside Eclipse, so the tests run as plain JUnit tests.

The suite covers two kinds of behavior:

- **Every registered builder**: each builder in `builders.json` and
  `java-builders.json` runs against a sample project built on the CGMES CIM17
  schema, both as the New Project wizard sets a project up and with the merge
  of shadow and mix-in extensions left unchecked.
- **Specific behaviors that users depend on**: copyright notices in generated
  SQL and HTML, the indentation of source listings in AsciiDoc documentation,
  stereotype labels in the documentation builders, the `cimtool-cli` option
  rules, `cimtool-cli` run end to end on a project, stylesheet references that
  resolve without network access, the release version declarations that must
  change together, profiles whose schema classes are undeclared or whose
  hierarchy is cyclic, the namespaces given to packages on schema import, and
  every stylesheet compiling.

Tests that cover a specific behavior are written to fail against the code as it
was before that behavior was introduced or fixed.



## Project Structure

```
CIMUtilTest/
├── META-INF/
│   └── MANIFEST.MF                          ← Fragment of au.com.langdale.cimutil; imports JUnit 5
├── build.properties                         ← Source and bin.includes configuration
├── src/
│   └── au/com/langdale/
│       ├── cimutil/test/                    ← Shared test support
│       │   ├── NoNetwork.java               ← Class annotation that runs a test class offline
│       │   ├── NoNetworkExtension.java      ← JUnit 5 extension behind @NoNetwork
│       │   └── TestProjects.java            ← The minimal and sample projects the tests run against
│       ├── profiles/
│       │   ├── ProfileClassPropertyInfoTest.java
│       │   ├── ProfileClassUnresolvedBaseTest.java
│       │   ├── ProfileSerializerFactoryTest.java
│       │   ├── ProfileSerializerStandardStylesheetTest.java
│       │   ├── ProfilesAsciiDoctorConfigTemplateTest.java
│       │   ├── SchemaMergerTest.java
│       │   └── cl/                          ← Builder and command-line tests
│       │       ├── AllBuildersSmokeTest.java
│       │       ├── AsciiDocBuildersProfilesDirTest.java
│       │       ├── AsciiDocWhitespaceTest.java
│       │       ├── BaseSchemaCLITest.java
│       │       ├── CIMDatatypeUnresolvedSerializationTest.java
│       │       ├── CIMToolCLIEndToEndTest.java
│       │       ├── CLIOptionsTest.java
│       │       ├── CopyrightBuildersTest.java
│       │       ├── CustomStylesheetReferencesTest.java
│       │       ├── CyclicProfileSerializationTest.java
│       │       ├── EnumerationLiteralTypeTest.java
│       │       ├── MergedSchemaCIMDatatypeTest.java
│       │       ├── StereotypeLabelTest.java
│       │       ├── StylesheetsCompileTest.java
│       │       ├── UnresolvedAndCyclicProfileBuildersTest.java
│       │       └── UnresolvedProfileSerializationTest.java
│       ├── release/
│       │   └── ReleaseVersionConsistencyTest.java
│       ├── validation/
│       │   └── ProfileValidatorCycleTest.java
│       └── xmi/test/
│           ├── EAPCharacterSetTest.java
│           ├── EAProjectParserFactoryTest.java
│           ├── PackageNamespaceTest.java
│           └── PackageNamespaceTranslationTest.java
└── test-resources/                          ← On the bundle class path
    ├── character-sets/                      ← A Jet 3.5 .eap file whose descriptions hold non-ASCII characters
    │   └── CharactersetTest.eap
    ├── custom-xslt/                         ← Custom stylesheets with relative xsl:include and xsl:import
    ├── enumeration-project/                 ← One enumeration against a hand-written schema
    │   ├── Profiles/EnumerationProfile.owl
    │   └── Schema/EnumerationSchema.owl
    ├── minimal-project/                     ← One profile class against a hand-written schema
    │   ├── Profiles/MinimalProfile.owl
    │   └── Schema/MinimalSchema.owl
    ├── multi-schema-project/                ← A base CIM schema and an extension schema in XMI
    │   ├── Profiles/MultiSchemaProfile.owl
    │   └── Schema/
    │       ├── Base.xmi
    │       └── European.xmi
    ├── sample-project/                      ← Sample profile against the CGMES CIM17 schema
    │   └── Profiles/SampleProfile.owl
    ├── sample-project-unmerged/             ← The same profile with extensions left unmerged
    │   └── Profiles/SampleProfile.owl
    └── unresolved-project/                  ← Profiles with undeclared schema classes, cycles
        ├── Profiles/                           and associations, and the schemas they need
        │   ├── AssociationsProfile.owl
        │   ├── CIMDatatypeProfile.owl
        │   ├── CyclicProfile.owl
        │   └── UnresolvedProfile.owl
        └── Schema/
            ├── AssociationsSchema.owl
            └── CIMDatatypeSchema.owl
```



## Dependencies on Other Projects

CIMUtilTest is an OSGi fragment of `CIMUtil` and inherits all of its
dependencies, including `au.com.langdale.kena` and the libraries vendored in
CIMUtil, such as Saxon. It declares no `Require-Bundle` of its own, and imports
only JUnit 5:

| Import | Role in tests |
| --- | --- |
| `org.junit.jupiter.api`, `org.junit.jupiter.api.function`, `org.junit.jupiter.api.io` | JUnit 5 test framework: `@Test`, assertions, `@TempDir` |
| `org.junit.jupiter.api.extension` | The extension API behind `@NoNetwork` |
| `org.junit.jupiter.params`, `org.junit.jupiter.params.provider` | Parameterized tests, used to run a test once per builder |

Each import is restricted to `[5.9.0,6.0.0)`, the JUnit 5 release line shipped
with the Eclipse 2023-06 target platform.

The sample projects also read the CGMES CIM17 schema from
`CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip`, as described in
[Test Projects](#test-projects).



## Test Classes

| Class | Covers |
| --- | --- |
| `AllBuildersSmokeTest` | Every registered builder runs against both sample projects without an exception, writes non-empty output and makes no network access, and XSD output is well-formed. The registry must hold exactly the builders named in `builders.json` and `java-builders.json`, each XSLT builder with its stylesheet. With extensions left unmerged, the LinkML output lists the shadow parent as a mixin ([Issue #318](https://github.com/cimug-org/CIMTool/issues/318)). |
| `AsciiDocBuildersProfilesDirTest` | Each AsciiDoc builder references its PlantUML diagram through `{profilesdir}` and defines the `{docdir}/Profiles` fallback ([Issue #291](https://github.com/cimug-org/CIMTool/issues/291)). |
| `AsciiDocWhitespaceTest` | Each `ASCIIDOC` builder keeps the leading whitespace of every line of a source listing in AsciiDoc documentation ([Issue #288](https://github.com/cimug-org/CIMTool/issues/288)). |
| `BaseSchemaCLITest` | `cimtool-cli` on a project with two XMI schema files: the profile XML's `ontologyURI` is the base CIM ontology whether the base is flagged or found by the Schema Namespace, and with no base, or two flagged, nothing is generated, the CLI says why and how to fix it, and exits with code 2 ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `CIMDatatypeUnresolvedSerializationTest` | The `unit` and `multiplier` elements that the profile XML holds for a CIMDatatype carry `unresolved` beside their `baseClass`, saying whether the schema declares `UnitSymbol` or `UnitMultiplier` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `CIMToolCLIEndToEndTest` | `cimtool-cli` run in project mode on a copy of the sample project: project copyright templates in the `html` and `sql-rdfs-ansi92` output, `--xslt` with `--type TEXT` producing plain text, and the `.namespaces` file beside the schema being applied ([Issue #287](https://github.com/cimug-org/CIMTool/issues/287)). |
| `CLIOptionsTest` | Each rule that `CLIOptions` enforces, with the exact error message for each rejected command line ([Issue #287](https://github.com/cimug-org/CIMTool/issues/287)). |
| `CopyrightBuildersTest` | The copyright notices that `sql.xsl`, `sql-rdfs-ansi92.xsl` and `html.xsl` write, and their absence when the copyright templates are empty ([Issue #272](https://github.com/cimug-org/CIMTool/issues/272)). |
| `CustomStylesheetReferencesTest` | Relative references in a custom `--xslt` stylesheet resolve against the stylesheet's own folder ([Issue #311](https://github.com/cimug-org/CIMTool/issues/311)). |
| `CyclicProfileSerializationTest` | For a profile whose classes name each other as superclasses, the profile XML leaves out the `SuperType` elements that close the cycle, and a class leading into the cycle keeps its `SuperType` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `EnumerationLiteralTypeTest` | The `rdfs-2020` builder gives every enumeration literal its enumeration as its `rdf:type`, including a literal whose name, preceded by a dot, also occurs in the namespace, such as `UnitMultiplier.c` in `http://iec.ch/TC57/CIM100#`, and a literal in a different namespace from its enumeration, as a literal added by an extension is ([Issue #451](https://github.com/cimug-org/CIMTool/issues/451)). |
| `MergedSchemaCIMDatatypeTest` | With two `.owl` schema files merged by `SchemaMerger`, one an extension that imports the base, the `unit` and `multiplier` elements of a CIMDatatype name the base's `UnitSymbol` and `UnitMultiplier` and are resolved ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `StereotypeLabelTest` | The documentation builders label a property row with user stereotypes such as «European», and with none of the structural stereotypes such as «attribute» or «byreference». |
| `StylesheetsCompileTest` | Every stylesheet in `CIMUtil/builders` compiles, whether or not it is registered as a builder, apart from those still in development ([Issue #388](https://github.com/cimug-org/CIMTool/issues/388)). |
| `UnresolvedAndCyclicProfileBuildersTest` | Every registered builder, and an unregistered stylesheet that follows the supertype chain, finishes within two minutes and writes non-empty output for a profile whose schema classes the schema does not declare and for a profile with a cyclic hierarchy ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `UnresolvedProfileSerializationTest` | For a profile class whose schema class the schema does not declare, the profile XML gives as `baseClass` the schema class the profile names rather than `owl:Thing`, and writes `unresolved` beside every `baseClass` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `ProfileClassPropertyInfoTest` | `ProfileClass.getPropertyInfo` reports no range, rather than failing, for a property the profile class does not restrict, such as the inverse of an association whose inverse end is not profiled ([Issue #342](https://github.com/cimug-org/CIMTool/issues/342)) |
| `ProfileClassUnresolvedBaseTest` | `ProfileClass.getUnresolvedBase` reports the schema class a profile class names when the schema does not declare it, while `ProfileClass.getBaseClass` still returns `owl:Thing` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `ProfileSerializerFactoryTest` | `ProfileSerializer` uses Saxon whatever the context class loader of the thread that creates it ([Issue #314](https://github.com/cimug-org/CIMTool/issues/314)). |
| `ProfileSerializerStandardStylesheetTest` | `ProfileSerializer` names the builder when the standard set has no stylesheet for it, and still finds a stylesheet that exists ([Issue #452](https://github.com/cimug-org/CIMTool/issues/452)). |
| `ProfilesAsciiDoctorConfigTemplateTest` | The template CIMTool copies to a project's `Profiles/.asciidoctorconfig.adoc` ([Issue #291](https://github.com/cimug-org/CIMTool/issues/291)). |
| `SchemaMergerTest` | `SchemaMerger` chooses the base CIM schema (the Enterprise Architect project file, the file flagged as the base, the only file, or the one file with the Schema Namespace), reports each case in which there is none, including two Enterprise Architect project files, warns of a flag that an Enterprise Architect project file overrides, chooses the base from names and settings alone with `selectBase()`, has the base import every other schema file's ontology, hides the schema files' own `owl:imports`, and writes nothing to the files' models ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `ReleaseVersionConsistencyTest` | The version declarations that must change together at each release agree ([Issue #310](https://github.com/cimug-org/CIMTool/issues/310)). |
| `ProfileValidatorCycleTest` | `ProfileValidator` reports each superclass statement on a cycle in the profile hierarchy, with a repair that removes it, and reports neither a class leading into the cycle nor self and mutual associations ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `EAPCharacterSetTest` | The descriptions read from a Jet 3.5 `.eap` file keep their non-ASCII characters whatever the JVM default character set. `EAPJackcessOpener` reads such a file as Windows-1252, the Jackcess system property takes precedence when it is set, and a Jet 4.0 file keeps its own character set ([Issue #450](https://github.com/cimug-org/CIMTool/issues/450)). |
| `EAProjectParserFactoryTest` | `EAProjectParserFactory.isEAProject` recognises the Enterprise Architect project file extensions in `EXTENSIONS`, ignoring case, and every listed extension has a parser in `createParser`. The plug-in, the command line and `SchemaMerger` all use this one definition ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `PackageNamespaceTest` | `Translator.packageNamespace` and `Translator.schemaOntologyUri`, which build package namespaces and the schema ontology IRI during schema import ([Issue #377](https://github.com/cimug-org/CIMTool/issues/377)). |
| `PackageNamespaceTranslationTest` | The namespaces `Translator` gives packages and classes that have no baseuri or stereotype namespace of their own ([Issue #385](https://github.com/cimug-org/CIMTool/issues/385)), the search of ancestor packages for a stereotype namespace ([Issue #381](https://github.com/cimug-org/CIMTool/issues/381)), and that `ResourceNamespaceResolver` agrees with `Translator`. |

Tests that run every builder, or every builder of a type, take the builders
from the registry, so a newly registered builder is covered without a change to
the tests. Stylesheets in `CIMUtil/builders` that are not registered are works
in progress, so they are not run against the test projects. `StylesheetsCompileTest`
still compiles each of them, apart from those listed as in development, so that
one cannot stop compiling unnoticed.



## Test Projects

`TestProjects` provides the projects the builder and command-line tests run
against:

| Project | Contents | Used for |
| --- | --- | --- |
| Minimal project | `test-resources/minimal-project`: one profile class and one attribute against a hand-written schema of the same size | Tests that only need a builder to run, since it loads in a fraction of a second |
| Enumeration project | `test-resources/enumeration-project`: one enumeration, `UnitMultiplier`, with the literals `c`, `k` and `m` and the literal `custom` in an extension namespace, against a hand-written schema of the same size | Tests of how a builder writes enumerations and their literals |
| Sample project | `test-resources/sample-project/Profiles/SampleProfile.owl` against the CGMES CIM17 schema | Tests that need real CIM classes, stereotypes and documentation |
| Unmerged sample project | `test-resources/sample-project-unmerged/Profiles/SampleProfile.owl` against the same schema | Builders on a project whose shadow and mix-in extensions were left unmerged |

The sample projects are assembled in a temporary folder. The schema
`CIM17-2_CGMES31v01_PROF-20v02_NC23v66_MS10v01_DES10v01.qea`, with its
`.namespaces` and `.namespace-prefixes` files, is extracted from
`CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip`, so no second copy of
the schema is kept in the repository. The files are those of the
[cimug-org/CGMES-CIM17](https://github.com/cimug-org/CGMES-CIM17) CIMTool
project. Because parsing the schema takes several seconds, each sample project
is assembled and its schema parsed once per test run, and tests treat both as
read-only.

The `.cimtool-settings` of each sample project mirrors what the New Project
wizard writes for an EA project schema with its defaults: shadow and mix-in
extensions merged, self-healing enabled, and the CIM 17 (CIM100) namespace. The
unmerged sample project differs only in leaving the merge option unchecked,
which is a mistake users make with an EA project schema and one the builders
must not fail on.

The sample profile is defined on the real CGMES classes, with single
inheritance down to a concrete class, and holds the cases the tests rely on:

- an enumeration, attributes and associations;
- an attribute from the European extension merged into `IdentifiedObject`, and
  an association from the NC extension merged into `Equipment`;
- properties carrying only structural stereotypes, such as «attribute»,
  «byreference», «enumeration» and «ofAggregate»;
- AsciiDoc documentation on `IdentifiedObject` containing an indented Python
  listing.

As the CIMTool profile editor does, each property's range carries the
stereotypes of the schema property it restricts. In the unmerged profile, the
NC shadow class `ExtEquipment` is a second parent of `Equipment` and holds the
association, and the European attribute is not merged.

The profiles in `test-resources/unresolved-project` are built for the
profile XML, validation and builder tests of
[Issue #387](https://github.com/cimug-org/CIMTool/issues/387). `UnresolvedProfile.owl` and
`CyclicProfile.owl` are defined against the minimal project's schema, and
`CIMDatatypeProfile.owl` and `AssociationsProfile.owl` against the schemas
beside them. Each test copies the files it needs into a temporary folder.

`test-resources/multi-schema-project` holds two XMI schema files, `Base.xmi` and
`European.xmi`, and a profile with one class from each, for the tests of
[Issue #391](https://github.com/cimug-org/CIMTool/issues/391). The tests write the project's `.cimtool-settings`
themselves, to set each file's namespace and which file is flagged as the base.

Tests that need the repository, such as the sample projects and
`ReleaseVersionConsistencyTest`, find it by walking up from the working folder,
and are skipped when run outside a repository checkout.



## Offline Testing

`@NoNetwork` is a class annotation that runs a test class with HTTP and HTTPS
routed through an unreachable proxy on `127.0.0.1`, and with no hosts exempted
from the proxy. The settings are applied before the class's first test,
including any `@BeforeAll` method, and restored after its last. A builder whose
stylesheet tries to fetch an include or import over the network therefore fails
the test with a connection error rather than reaching the internet.

Every test class that runs builders or the command-line interface carries
`@NoNetwork`, as does `StylesheetsCompileTest`, since compiling a stylesheet
resolves its `xsl:include` and `xsl:import` references. In particular, no stylesheet may be loaded with
`http://langdale.com.au/2005/xsdgen` as its base URI, since relative references
would then be fetched from that host.



## Running the Tests

CIMUtilTest runs as plain JUnit tests:

1. In Eclipse, right-click a test class or the `CIMUtilTest` project
2. Select **Run As > JUnit Test**

The tests need no Eclipse runtime, so a JUnit Plug-in Test launch is not
needed. The working folder must be inside the repository checkout, which is the
default for a JUnit launch in Eclipse, since the tests find the repository from
it. The full suite takes under a minute, most of it spent parsing the CGMES
schema. The tests pass with Java assertions enabled (`-ea`), which Eclipse JUnit launches turn on by default.



## Relationship to Other Projects

- **CIMUtil**: the host bundle. The tests cover its builder stylesheets in
  `builders/`, its builder registries `builders.json` and `java-builders.json`,
  and the classes in `au.com.langdale.profiles`,
  `au.com.langdale.profiles.cl`, `au.com.langdale.validation` and
  `au.com.langdale.xmi`.
- **cimtool-cli**: packages CIMUtil's `CIMToolCLI` as the command-line tool
  that `CIMToolCLIEndToEndTest` and `CLIOptionsTest` exercise.
- **CIMToolTest**: holds `CIMToolTestFiles-CGMES.zip`, from which the sample
  projects take the CGMES schema. CIMToolTest covers the CIMToolPlugin side of
  CIMTool and runs as a JUnit Plug-in Test.
- **KenaTest**: the test suite for Kena, which CIMUtil's profile model, schema
  import and validation are built on. CIMUtilTest tests Kena only through
  CIMUtil.
- **CIMToolProduct** and **cimtool-cli**: `ReleaseVersionConsistencyTest`
  checks the version declarations listed in their developer documentation.
