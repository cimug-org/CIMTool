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
  SQL and HTML, the RDF output of the Java builders written as CIMTool writes
  it, the indentation of source listings in AsciiDoc documentation,
  stereotype labels in the documentation builders, the `cimtool-cli` option
  rules, `cimtool-cli` run end to end on a project, how `cimtool-cli` reads the builder
  and global preference files, stylesheet references that
  resolve without network access, and the release version declarations that
  must change together.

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
│       │   └── TestProjects.java            ← The projects and profiles the tests run against
│       ├── profiles/
│       │   ├── ByReferenceOnAttributesTest.java
│       │   ├── CopyrightTemplatesTest.java
│       │   ├── ProfileClassByReferenceTest.java
│       │   ├── ProfileClassPropertyInfoTest.java
│       │   ├── ProfileSerializerFactoryTest.java
│       │   ├── ProfileStereotypesTest.java
│       │   ├── ProfilesAsciiDoctorConfigTemplateTest.java
│       │   ├── ReorganizerByReferenceTest.java
│       │   ├── ReorganizerCardinalityTest.java
│       │   ├── ReorganizerStereotypeTest.java
│       │   └── cl/                          ← Builder and command-line tests
│       │       ├── AllBuildersSmokeTest.java
│       │       ├── AsciiDocBuildersProfilesDirTest.java
│       │       ├── AsciiDocSchemaNamespacePrefixTest.java
│       │       ├── AsciiDocWhitespaceTest.java
│       │       ├── CIMToolCLIEndToEndTest.java
│       │       ├── CLIBuilderPreferencesTest.java
│       │       ├── CLIGlobalPreferencesTest.java
│       │       ├── CLINamespacePrefixesTest.java
│       │       ├── CLIOptionsTest.java
│       │       ├── CopyrightBuildersTest.java
│       │       ├── CustomStylesheetReferencesTest.java
│       │       ├── JavaRdfBuildersTest.java
│       │       ├── ProfileSerializerCodeListTest.java
│       │       ├── StereotypeLabelTest.java
│       │       ├── TtlBuilderTest.java
│       │       └── XsdAttributeBuildersTest.java
│       ├── release/
│       │   └── ReleaseVersionConsistencyTest.java
│       └── xmi/
│           └── NamespacePrefixesTest.java
└── test-resources/                          ← On the bundle class path
    ├── custom-xslt/                         ← Custom stylesheets with relative xsl:include and xsl:import
    ├── minimal-project/                     ← One profile class against a hand-written schema
    │   ├── Profiles/MinimalProfile.owl
    │   └── Schema/MinimalSchema.owl
    ├── profile-p1/                          ← ProfileP1 as CIMTool 1.9.7, 2.3.1 and 2.4.0 saved it
    │   ├── ProfileP1-1.9.7.owl
    │   ├── ProfileP1-2.3.1.owl
    │   └── ProfileP1-2.4.0.owl
    ├── sample-project/                      ← Sample profile against the CGMES CIM17 schema
    │   └── Profiles/SampleProfile.owl
    └── sample-project-unmerged/             ← The same profile with extensions left unmerged
        └── Profiles/SampleProfile.owl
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
| `AllBuildersSmokeTest` | Every registered builder runs against both sample projects without an exception, writes non-empty output and makes no network access, and XSD output is well-formed. The registry must hold exactly the builders named in `builders.json` and `java-builders.json`, each XSLT builder with its stylesheet. With extensions left unmerged, the LinkML output lists the shadow parent as a mixin. |
| `AsciiDocBuildersProfilesDirTest` | Each AsciiDoc builder references its PlantUML diagram through `{profilesdir}` and defines the `{docdir}/Profiles` fallback. |
| `AsciiDocSchemaNamespacePrefixTest` | Each AsciiDoc builder labels only extension members with a namespace prefix: with a prefix also bound to the schema's own namespace, such as `cim=`, no member is written with an empty prefix marker or labelled `cim:`, and the European extension row keeps its `eu:` label. |
| `AsciiDocWhitespaceTest` | Each `ASCIIDOC` builder keeps the leading whitespace of every line of a source listing in AsciiDoc documentation. |
| `CIMToolCLIEndToEndTest` | `cimtool-cli` run on a copy of the sample project, in project mode unless stated: project copyright templates in the `html` and `sql-rdfs-ansi92` output, `--xslt` with `--type TEXT` producing plain text, the `.namespaces` file beside the schema being applied, and the `.namespace-prefixes` file beside the schema labelling the European extension attribute in both project mode and single-profile mode. |
| `CLIBuilderPreferencesTest` | The order in which `cimtool-cli` resolves a builder preference: a file's own value, then its project's value, both from `.builder-preferences`, then `.cimtool-global-preferences`, then the shipped default. |
| `CLIGlobalPreferencesTest` | `cimtool-cli` reading `.cimtool-global-preferences` in the form the workbench writes it. |
| `CLINamespacePrefixesTest` | The prefixes of the sample project's `.namespace-prefixes` file reach the builders: the extension rows in the `adoc-inline-rdfs` output carry their `eu:` and `nc:` labels, whichever of `setNamespacePrefixes()` and `setProfile()` is called first, and the `ttl` output declares `eu` and `nc`. A profile's own `xmlns` declarations neither supply prefixes nor override those of the file. |
| `CLIOptionsTest` | Each rule that `CLIOptions` enforces, with the exact error message for each rejected command line. |
| `CopyrightBuildersTest` | The copyright notices that `sql.xsl`, `sql-rdfs-ansi92.xsl` and `html.xsl` write, and their absence when the copyright templates are empty. |
| `CustomStylesheetReferencesTest` | Relative references in a custom `--xslt` stylesheet resolve against the stylesheet's own folder. |
| `JavaRdfBuildersTest` | The six simple OWL and legacy RDFS builders as `cimtool-cli` writes them: each declares an `xml:base`, so its statements do not depend on where the file is read from, and declares the `eu` and `nc` prefixes of the sample project's `.namespace-prefixes` file without binding the empty prefix; the output starts with an XML declaration and carries the copyright with its year filled in; `simple-owl` writes each package once as a top-level element; a prefix is added only when neither it nor its namespace is already bound; and the prefixes change no statement. No class carries the stereotype of an attribute or association. |
| `ProfileSerializerCodeListTest` | The codelist stereotype of a local anonymous enumeration reaches the profile XML on the attribute's `SimpleEnumerated` element; a codelist stereotype on the attribute itself is still written, and one set on both is written once. |
| `StereotypeLabelTest` | The documentation builders label a property row with user stereotypes such as «European», and with none of the structural stereotypes such as «attribute» or «byreference». |
| `TtlBuilderTest` | The `ttl` builder binds the empty prefix to the profile's namespace, so that profile classes and properties are written as `:Name`, writes a profile with no ontology header without it, and removes the binding after the write, so that later builders see the profile model unchanged. |
| `XsdAttributeBuildersTest` | The `xsd` and `xsd-part100-ed2` builders write an attribute whose type is a named or local anonymous enumeration as an `xs:attribute` when it carries the xsdattribute stereotype, also within an attribute group, and keep an attribute without it as an element; `xsd-part100-ed2` writes its `xs:import` before every definition. |
| `ByReferenceOnAttributesTest` | A byreference stereotype left on an attribute whose type is an enumeration or compound does not make the attribute a reference: on the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0, only the association 'EndDeviceInfo' shows the reference icon in the profile editor's outline and carries the byreference stereotype in the legacy RDFS output. |
| `CopyrightTemplatesTest` | `CopyrightTemplates.fillYear()` replaces every `${year}` and `${YEAR}` with the current year, leaves text with no variable unchanged, gives the same text when applied twice, and returns null for null. |
| `ProfileClassByReferenceTest` | The options to set properties by reference give the byreference stereotype to associations only, never to an attribute: the 'Add/Remove' tab's option on the CGMES CIM17 schema's 'EndDevice', whether a property is added on its own or with the class it refers to, and the Repair and Reorganize option 'Stereotype all associations as By Reference' on the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0. |
| `ProfileClassPropertyInfoTest` | `ProfileClass.getPropertyInfo` reports no range, rather than failing, for a property the profile class does not restrict, such as the inverse of an association whose inverse end is not profiled. |
| `ProfileSerializerFactoryTest` | `ProfileSerializer` uses Saxon whatever the context class loader of the thread that creates it. |
| `ProfileStereotypesTest` | Which stereotypes `ProfileStereotypes` reports as editable for each kind of profile element: the root of the profile, a top-level class, enumeration or compound, an anonymous class or enumeration, a named class that an earlier release left with the attribute stereotype, and the association and the enumeration, compound and primitive attributes of the ProfileP1 profiles as CIMTool 1.9.7, 2.3.1 and 2.4.0 saved them, which are classified from the schema whichever release wrote them, including an association added without the class it refers to and a property the schema no longer has; each is checked against every stereotype CIMTool knows. A stereotype CIMTool does not know is not settable, a stereotype of the project's stereotype extensions file is settable on every element, the preserve stereotype is settable on associations only and the xsdelement stereotype on attributes only, a stereotype of the schema cannot be cleared, nor can the base, union, extendedby and extension stereotypes that the schema import acts on be set or cleared on any element, and the byreference stereotype already set on an attribute can be cleared. The two tables in the Javadoc of `ProfileStereotypes`, the categories of stereotype and where a user can set each user stereotype, are checked cell by cell. |
| `ProfilesAsciiDoctorConfigTemplateTest` | The template CIMTool copies to a project's `Profiles/.asciidoctorconfig.adoc`. |
| `ReorganizerByReferenceTest` | The byreference stereotype in the profile each of the three Repair and Reorganize options writes, on the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0: with 'Stereotype all associations as By Reference' checked only associations are set by reference, and with it unchecked an association keeps the byreference stereotype it carries while an attribute whose type is an enumeration or compound loses one an earlier release left on it. |
| `ReorganizerCardinalityTest` | The cardinalities written by the three Repair and Reorganize options. The schema option resets the minimum and maximum of each attribute and association to those of the schema, and keeps the profile's where the schema records none. The profile option keeps the profile's, and the plain option keeps only whether a property is required and single-valued. |
| `ReorganizerStereotypeTest` | The stereotypes a profile class has after each of the three Repair and Reorganize options, and in the simple OWL and legacy RDFS generators' output: the stereotypes of an attribute or association stay on that property and do not reach the class of its type; a class keeps the stereotypes of its schema class, not those of its parent, and those a user can set on it; reorganizing removes any other stereotype an earlier reorganize left on a class; and, in the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0, an association is still treated as an association, and an enumeration attribute is not offered the byreference stereotype, when stereotypes are edited after a reorganize. |
| `ReleaseVersionConsistencyTest` | The version declarations that must change together at each release agree. |
| `NamespacePrefixesTest` | `NamespacePrefixes.addToModel()` adds a prefix only when neither the prefix nor its namespace is already bound in the model, changes nothing when called again or with no prefixes, and adds the prefixes loaded from a namespace prefixes file. |

Tests that run every builder, or every builder of a type, take the builders
from the registry, so a newly registered builder is covered without a change to
the tests. Stylesheets in `CIMUtil/builders` that are not registered are works
in progress and are intentionally not tested.



## Test Projects

`TestProjects` provides the projects the tests run against:

| Project | Contents | Used for |
| --- | --- | --- |
| Minimal project | `test-resources/minimal-project`: one profile class and one attribute against a hand-written schema of the same size | Tests that only need a builder to run, since it loads in a fraction of a second |
| Sample project | `test-resources/sample-project/Profiles/SampleProfile.owl` against the CGMES CIM17 schema | Tests that need real CIM classes, stereotypes and documentation |
| Unmerged sample project | `test-resources/sample-project-unmerged/Profiles/SampleProfile.owl` against the same schema | Builders on a project whose shadow and mix-in extensions were left unmerged |
| ProfileP1 | `test-resources/profile-p1`: one small profile as CIMTool 1.9.7, 2.3.1 and 2.4.0 saved it, against the sample project's CGMES CIM17 schema | Tests that must hold for every release's form of a profile, such as the stereotypes the profile editor offers |

The sample projects are assembled in a temporary folder. The schema
`CIM17-2_CGMES31v01_PROF-20v02_NC23v66_MS10v01_DES10v01.qea`, with its
`.namespaces` and `.namespace-prefixes` files, is extracted from
`CIMToolTest/CIMToolTestFiles/CIMToolTestFiles-CGMES.zip`, so no second copy of
the schema is kept in the repository. The files are those of the
[cimug-org/CGMES-CIM17](https://github.com/cimug-org/CGMES-CIM17) CIMTool
project. Because parsing the schema takes several seconds, each sample project
is assembled and its schema parsed once per test run, and tests treat both as
read-only. The transformers `TestProjects` returns for the sample projects receive
the prefixes of the `.namespace-prefixes` file, as `cimtool-cli` passes them, so
their builder output carries the same namespace prefix labels as CIMTool's.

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
`@NoNetwork`. In particular, no stylesheet may be loaded with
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
  and the classes in `au.com.langdale.profiles` and
  `au.com.langdale.profiles.cl`.
- **cimtool-cli**: packages CIMUtil's `CIMToolCLI` as the command-line tool
  that `CIMToolCLIEndToEndTest` and `CLIOptionsTest` exercise.
- **CIMToolTest**: holds `CIMToolTestFiles-CGMES.zip`, from which the sample
  projects take the CGMES schema. CIMToolTest covers the CIMToolPlugin side of
  CIMTool and runs as a JUnit Plug-in Test.
- **CIMToolProduct** and **cimtool-cli**: `ReleaseVersionConsistencyTest`
  checks the version declarations listed in their developer documentation.
