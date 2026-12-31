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
  and global preference files, stylesheet references that resolve without network
  access, the release version declarations that must change together, profiles
  whose schema classes are undeclared or whose hierarchy is cyclic, the namespaces
  given to packages on schema import, and every stylesheet compiling.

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
│       │   ├── EditingGuardTest.java        ← No test edits a profile without ProfileEditorSteps
│       │   ├── NoNetwork.java               ← Class annotation that runs a test class offline
│       │   ├── NoNetworkExtension.java      ← JUnit 5 extension behind @NoNetwork
│       │   ├── ProfileEditorSequences.java  ← Sequences of editing steps, the same in CIMToolTest
│       │   ├── ProfileEditorSteps.java      ← Edits a profile as a user does in the Profile Editor
│       │   ├── ProfileEditorStepsTest.java  ← Tests of ProfileEditorSteps
│       │   ├── ProfileStepResults.java      ← Compares a profile with stored results, the same in CIMToolTest
│       │   ├── ProfileStepResultsTest.java  ← Tests of ProfileStepResults
│       │   ├── RemoveClassTest.java         ← Removing a class from a profile
│       │   └── TestProjects.java            ← The projects and profiles the tests run against
│       ├── profiles/
│       │   ├── ByReferenceOnAttributesTest.java
│       │   ├── CopyrightTemplatesTest.java
│       │   ├── ProfileClassByReferenceTest.java
│       │   ├── ProfileClassPropertyInfoTest.java
│       │   ├── ProfileClassUnresolvedBaseTest.java
│       │   ├── ProfileSerializerFactoryTest.java
│       │   ├── ProfileSerializerStandardStylesheetTest.java
│       │   ├── ProfileStereotypesTest.java
│       │   ├── ProfilesAsciiDoctorConfigTemplateTest.java
│       │   ├── RemapperStereotypeTest.java
│       │   ├── ReorganizerByReferenceTest.java
│       │   ├── ReorganizerCardinalityTest.java
│       │   ├── ReorganizerStereotypeTest.java
│       │   ├── SchemaFilesTest.java
│       │   ├── SchemaMergerTest.java
│       │   └── cl/                          ← Builder and command-line tests
│       │       ├── AllBuildersSmokeTest.java
│       │       ├── AsciiDocBuildersProfilesDirTest.java
│       │       ├── AsciiDocSchemaNamespacePrefixTest.java
│       │       ├── AsciiDocWhitespaceTest.java
│       │       ├── BaseSchemaCLITest.java
│       │       ├── CIMDatatypeUnresolvedSerializationTest.java
│       │       ├── CIMToolCLIEndToEndTest.java
│       │       ├── CLIBuilderPreferencesTest.java
│       │       ├── CLIGlobalPreferencesTest.java
│       │       ├── CLIMappingSchemaTest.java
│       │       ├── CLINamespacePrefixesTest.java
│       │       ├── CLIOptionsTest.java
│       │       ├── CLISchemaDiscoveryTest.java
│       │       ├── CopyrightBuildersTest.java
│       │       ├── CustomStylesheetReferencesTest.java
│       │       ├── CyclicProfileSerializationTest.java
│       │       ├── EnumerationLiteralTypeTest.java
│       │       ├── JavaRdfBuildersTest.java
│       │       ├── MergedSchemaCIMDatatypeTest.java
│       │       ├── ProfileSerializerCodeListTest.java
│       │       ├── StereotypeLabelTest.java
│       │       ├── StylesheetsCompileTest.java
│       │       ├── TtlBuilderTest.java
│       │       ├── UnresolvedAndCyclicProfileBuildersTest.java
│       │       ├── UnresolvedProfileSerializationTest.java
│       │       └── XsdAttributeBuildersTest.java
│       ├── release/
│       │   └── ReleaseVersionConsistencyTest.java
│       ├── validation/
│       │   └── ProfileValidatorCycleTest.java
│       └── xmi/
│           ├── NamespacePrefixesTest.java
│           └── test/
│               ├── EAPCharacterSetTest.java
│               ├── EAProjectParserFactoryTest.java
│               ├── PackageNamespaceTest.java
│               └── PackageNamespaceTranslationTest.java
└── test-resources/                          ← On the bundle class path
    ├── character-sets/                      ← A Jet 3.5 .eap file whose descriptions hold non-ASCII characters
    │   └── CharactersetTest.eap
    ├── custom-xslt/                         ← Custom stylesheets with relative xsl:include and xsl:import
    ├── enumeration-project/                 ← One enumeration against a hand-written schema
    │   ├── Profiles/EnumerationProfile.owl
    │   └── Schema/EnumerationSchema.owl
    ├── mapping-project/                     ← A schema mapping file and a profile that uses it, as CIMTool built them
    │   ├── Profiles/
    │   │   ├── TestProfile.legacy-rdfs
    │   │   └── TestProfile.owl
    │   └── Schema/European_Mappings.mapping-owl
    ├── minimal-project/                     ← One profile class against a hand-written schema
    │   ├── Profiles/MinimalProfile.owl
    │   └── Schema/MinimalSchema.owl
    ├── multi-schema-project/                ← A base CIM schema and an extension schema in XMI
    │   ├── Profiles/MultiSchemaProfile.owl
    │   └── Schema/
    │       ├── Base.xmi
    │       └── European.xmi
    ├── profile-p1/                          ← ProfileP1 as CIMTool 1.9.7, 2.3.1 and 2.4.0 saved it
    │   ├── ProfileP1-1.9.7.owl
    │   ├── ProfileP1-2.3.1.owl
    │   └── ProfileP1-2.4.0.owl
    ├── remove-class/                        ← Profiles with a class to remove, and four damaged by CIMTool 2.3.1
    │   ├── CGMES-DiagramLayout.owl
    │   ├── EmptyBeforeLocal-2.3.1.owl
    │   ├── EmptyFirst-2.3.1.owl
    │   ├── EmptyMiddle-2.3.1.owl
    │   └── EmptyOnly-2.3.1.owl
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
[Test Projects](#test-projects). `ProfileEditorStepsTest` reads its schema,
profiles and results, `RemoveClassTest` its schema and XSD profile, and
`RemapperStereotypeTest` its schema, from
`CIMToolTest/CIMToolTestFiles/ProfileEditorSteps`.



## Test Classes

| Class | Covers |
| --- | --- |
| `AllBuildersSmokeTest` | Every registered builder runs against both sample projects without an exception, writes non-empty output and makes no network access, and XSD output is well-formed. The registry must hold exactly the builders named in `builders.json` and `java-builders.json`, each XSLT builder with its stylesheet. With extensions left unmerged, the LinkML output lists the shadow parent as a mixin ([Issue #292](https://github.com/cimug-org/CIMTool/issues/292), [Issue #297](https://github.com/cimug-org/CIMTool/issues/297), [Issue #311](https://github.com/cimug-org/CIMTool/issues/311), [Issue #318](https://github.com/cimug-org/CIMTool/issues/318)). |
| `AsciiDocBuildersProfilesDirTest` | Each AsciiDoc builder references its PlantUML diagram through `{profilesdir}` and defines the `{docdir}/Profiles` fallback ([Issue #291](https://github.com/cimug-org/CIMTool/issues/291)). |
| `AsciiDocSchemaNamespacePrefixTest` | Each AsciiDoc builder labels only extension members with a namespace prefix: with a prefix also bound to the schema's own namespace, such as `cim=`, no member is written with an empty prefix marker or labelled `cim:`, and the European extension row keeps its `eu:` label ([Issue #427](https://github.com/cimug-org/CIMTool/issues/427)). |
| `AsciiDocWhitespaceTest` | Each `ASCIIDOC` builder keeps the leading whitespace of every line of a source listing in AsciiDoc documentation ([Issue #288](https://github.com/cimug-org/CIMTool/issues/288)). |
| `BaseSchemaCLITest` | `cimtool-cli` on a project with two XMI schema files: the profile XML's `ontologyURI` is the base CIM ontology when the base is flagged, and with no base (even when one file has the project's Schema Namespace preference), or two flagged, nothing is generated, the CLI says why and how to fix it, naming the checkbox on a schema file's Properties page, and exits with code 2 ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `CIMDatatypeUnresolvedSerializationTest` | The `unit` and `multiplier` elements that the profile XML holds for a CIMDatatype carry `unresolved` beside their `baseClass`, saying whether the schema declares `UnitSymbol` or `UnitMultiplier` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `CIMToolCLIEndToEndTest` | `cimtool-cli` run on a copy of the sample project, in project mode unless stated: project copyright templates in the `html` and `sql-rdfs-ansi92` output, `--xslt` with `--type TEXT` producing plain text, the `.namespaces` file beside the schema being applied, and the `.namespace-prefixes` file beside the schema labelling the European extension attribute in both project mode and single-profile mode ([Issue #287](https://github.com/cimug-org/CIMTool/issues/287), [Issue #421](https://github.com/cimug-org/CIMTool/issues/421)). |
| `CLIBuilderPreferencesTest` | The order in which `cimtool-cli` resolves a builder preference: a file's own value, then its project's value, both from `.builder-preferences`, then `.cimtool-global-preferences`, then the shipped default. |
| `CLIGlobalPreferencesTest` | `cimtool-cli` reading `.cimtool-global-preferences` in the form the workbench writes it. |
| `CLIMappingSchemaTest` | `cimtool-cli` reads OWL and schema mapping files, and builds a profile that uses a mapped property with the same `legacy-rdfs` output as CIMTool, with the mapping file in RDF/XML and in Turtle ([Issue #394](https://github.com/cimug-org/CIMTool/issues/394)). |
| `CLINamespacePrefixesTest` | The prefixes of the sample project's `.namespace-prefixes` file reach the builders: the extension rows in the `adoc-inline-rdfs` output carry their `eu:` and `nc:` labels, whichever of `setNamespacePrefixes()` and `setProfile()` is called first, and the `ttl` output declares `eu` and `nc`. A profile's own `xmlns` declarations neither supply prefixes nor override those of the file ([Issue #421](https://github.com/cimug-org/CIMTool/issues/421)). |
| `CLIOptionsTest` | Each rule that `CLIOptions` enforces, with the exact error message for each rejected command line ([Issue #287](https://github.com/cimug-org/CIMTool/issues/287)). |
| `CLISchemaDiscoveryTest` | `cimtool-cli` finds the schema files in the `Schema` folder rather than in `.cimtool-settings`, does not merge a schema file in a subfolder, reads a file with its own namespace, otherwise with the Schema Namespace preference or its default, reports each Ecore schema file and builds from the rest, and stops when there is no schema file it reads ([Issue #394](https://github.com/cimug-org/CIMTool/issues/394)). |
| `CopyrightBuildersTest` | The copyright notices that `sql.xsl`, `sql-rdfs-ansi92.xsl` and `html.xsl` write, and their absence when the copyright templates are empty ([Issue #272](https://github.com/cimug-org/CIMTool/issues/272)). |
| `CustomStylesheetReferencesTest` | Relative references in a custom `--xslt` stylesheet resolve against the stylesheet's own folder ([Issue #311](https://github.com/cimug-org/CIMTool/issues/311)). |
| `CyclicProfileSerializationTest` | For a profile whose classes name each other as superclasses, the profile XML leaves out the `SuperType` elements that close the cycle, and a class leading into the cycle keeps its `SuperType` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `EnumerationLiteralTypeTest` | The `rdfs-2020` builder gives every enumeration literal its enumeration as its `rdf:type`, including a literal whose name, preceded by a dot, also occurs in the namespace, such as `UnitMultiplier.c` in `http://iec.ch/TC57/CIM100#`, and a literal in a different namespace from its enumeration, as a literal added by an extension is ([Issue #451](https://github.com/cimug-org/CIMTool/issues/451)). |
| `JavaRdfBuildersTest` | The six simple OWL and legacy RDFS builders as `cimtool-cli` writes them: each declares an `xml:base`, so its statements do not depend on where the file is read from, and declares the `eu` and `nc` prefixes of the sample project's `.namespace-prefixes` file without binding the empty prefix; the output starts with an XML declaration and carries the copyright with its year filled in; `simple-owl` writes each package once as a top-level element; a prefix is added only when neither it nor its namespace is already bound; and the prefixes change no statement. No class carries the stereotype of an attribute or association ([Issue #423](https://github.com/cimug-org/CIMTool/issues/423), [Issue #424](https://github.com/cimug-org/CIMTool/issues/424), [Issue #458](https://github.com/cimug-org/CIMTool/issues/458)). |
| `MergedSchemaCIMDatatypeTest` | With two `.owl` schema files merged by `SchemaMerger`, one an extension that imports the base, the `unit` and `multiplier` elements of a CIMDatatype name the base's `UnitSymbol` and `UnitMultiplier` and are resolved ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `ProfileSerializerCodeListTest` | The codelist stereotype of a local anonymous enumeration reaches the profile XML on the attribute's `SimpleEnumerated` element; a codelist stereotype on the attribute itself is still written, and one set on both is written once ([Issue #462](https://github.com/cimug-org/CIMTool/issues/462)). |
| `StereotypeLabelTest` | The documentation builders label a property row with user stereotypes such as «European», and with none of the structural stereotypes such as «attribute» or «byreference». |
| `StylesheetsCompileTest` | Every stylesheet in `CIMUtil/builders` compiles, whether or not it is registered as a builder, apart from those still in development ([Issue #388](https://github.com/cimug-org/CIMTool/issues/388)). |
| `TtlBuilderTest` | The `ttl` builder binds the empty prefix to the profile's namespace, so that profile classes and properties are written as `:Name`, writes a profile with no ontology header without it, and removes the binding after the write, so that later builders see the profile model unchanged ([Issue #422](https://github.com/cimug-org/CIMTool/issues/422)). |
| `UnresolvedAndCyclicProfileBuildersTest` | Every registered builder, and an unregistered stylesheet that follows the supertype chain, finishes within two minutes and writes non-empty output for a profile whose schema classes the schema does not declare and for a profile with a cyclic hierarchy ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `UnresolvedProfileSerializationTest` | For a profile class whose schema class the schema does not declare, the profile XML gives as `baseClass` the schema class the profile names rather than `owl:Thing`, and writes `unresolved` beside every `baseClass` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `XsdAttributeBuildersTest` | The `xsd` and `xsd-part100-ed2` builders write an attribute whose type is a named or local anonymous enumeration as an `xs:attribute` when it carries the xsdattribute stereotype, also within an attribute group, and keep an attribute without it as an element; `xsd-part100-ed2` writes its `xs:import` before every definition ([Issue #462](https://github.com/cimug-org/CIMTool/issues/462)). |
| `ByReferenceOnAttributesTest` | A byreference stereotype left on an attribute whose type is an enumeration or compound does not make the attribute a reference: on the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0, only the association 'EndDeviceInfo' shows the reference icon in the profile editor's outline and carries the byreference stereotype in the legacy RDFS output ([Issue #462](https://github.com/cimug-org/CIMTool/issues/462)). |
| `CopyrightTemplatesTest` | `CopyrightTemplates.fillYear()` replaces every `${year}` and `${YEAR}` with the current year, leaves text with no variable unchanged, gives the same text when applied twice, and returns null for null ([Issue #423](https://github.com/cimug-org/CIMTool/issues/423)). |
| `EditingGuardTest` | No test edits a profile without `ProfileEditorSteps`: the compiled classes of this project are searched for calls to the editing methods of CIMUtil and for options the Profile Editor does not have, and the sources of CIMToolTest for those of the names that are not common in other code. The one exception, `ProfileClassUnresolvedBaseTest`, is named in the test ([Issue #494](https://github.com/cimug-org/CIMTool/issues/494)). |
| `ProfileEditorStepsTest` | With `ProfileEditorSteps`, the 19 sequences of editing steps in `ProfileEditorSequences` give the stored results after every step: the profile, what the lists offer, the Restriction tab and the Outline. A step the Profile Editor does not offer is refused with a message that names it, and leaves the profile as it was. The classes held in both test projects are the same ([Issue #494](https://github.com/cimug-org/CIMTool/issues/494)). |
| `ProfileStepResultsTest` | `ProfileStepResults` notices a missing, extra or changed statement, a different language or datatype, a step without a change and a stored step that was not done ([Issue #494](https://github.com/cimug-org/CIMTool/issues/494)). |
| `RemoveClassTest` | Removing a class from a profile takes only that class out of the associations and attributes that refer to it, on the Add/Remove tab and by a repair in the Profile Repair Editor. In XSD profiles, the other classes of a choice stay, local classes included. In an RDFS profile, an association that loses its only class does not refer to the superclass instead. One that is stored with a list of classes keeps its inverse cardinality, and the `rdfs-2020` output has it. Classes that CIMTool 2.3.1 hid by such a removal are shown again ([Issue #495](https://github.com/cimug-org/CIMTool/issues/495)). |
| `ProfileClassByReferenceTest` | The options to set properties by reference give the byreference stereotype to associations only, never to an attribute: the 'Add/Remove' tab's option on properties of the CGMES CIM17 schema's 'Asset' and 'EndDevice', whether a property is added on its own or with the class it refers to, and the Repair and Reorganize option 'Stereotype all associations as By Reference' on the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0 ([Issue #462](https://github.com/cimug-org/CIMTool/issues/462)). |
| `ProfileClassPropertyInfoTest` | `ProfileClass.getPropertyInfo` reports no range, rather than failing, for a property the profile class does not restrict, such as the inverse of an association whose inverse end is not profiled ([Issue #342](https://github.com/cimug-org/CIMTool/issues/342)). |
| `ProfileClassUnresolvedBaseTest` | `ProfileClass.getUnresolvedBase` reports the schema class a profile class names when the schema does not declare it, while `ProfileClass.getBaseClass` still returns `owl:Thing` ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `ProfileSerializerFactoryTest` | `ProfileSerializer` uses Saxon whatever the context class loader of the thread that creates it ([Issue #314](https://github.com/cimug-org/CIMTool/issues/314)). |
| `ProfileSerializerStandardStylesheetTest` | `ProfileSerializer` names the builder when the standard set has no stylesheet for it, and still finds a stylesheet that exists ([Issue #452](https://github.com/cimug-org/CIMTool/issues/452)). |
| `ProfileStereotypesTest` | Which stereotypes `ProfileStereotypes` reports as editable for each kind of profile element: the root of the profile, a top-level class, enumeration or compound, an anonymous class or enumeration, a named class that an earlier release left with the attribute stereotype, and the association and the enumeration, compound and primitive attributes of the ProfileP1 profiles as CIMTool 1.9.7, 2.3.1 and 2.4.0 saved them, which are classified from the schema whichever release wrote them, including an association added without the class it refers to and a property the schema no longer has; each is checked against every stereotype CIMTool knows. A stereotype CIMTool does not know is not settable, a stereotype of the project's stereotype extensions file is settable on every element, the preserve stereotype is settable on associations only and the xsdelement stereotype on attributes only, a stereotype of the schema cannot be cleared, nor can the base, union, extendedby and extension stereotypes that the schema import acts on be set or cleared on any element, and the byreference stereotype already set on an attribute can be cleared. The two tables in the Javadoc of `ProfileStereotypes`, the categories of stereotype and where a user can set each user stereotype, are checked cell by cell ([Issue #458](https://github.com/cimug-org/CIMTool/issues/458), [Issue #462](https://github.com/cimug-org/CIMTool/issues/462)). |
| `ProfilesAsciiDoctorConfigTemplateTest` | The template CIMTool copies to a project's `Profiles/.asciidoctorconfig.adoc` ([Issue #291](https://github.com/cimug-org/CIMTool/issues/291)). |
| `RemapperStereotypeTest` | 'Repair and remap profile to schema' keeps the stereotypes set in an XSD profile, each on the element it was set on: a profile with the stereotypes concrete, xsdattributegroup, hideondiagrams, codelist, xsdattribute, xsdelement, preserve and byreference is remapped from the CIM 16 to the CIM 17 namespace ([Issue #494](https://github.com/cimug-org/CIMTool/issues/494)). |
| `ReorganizerByReferenceTest` | The byreference stereotype in the profile each of the three Repair and Reorganize options writes, on the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0: with 'Stereotype all associations as By Reference' checked only associations are set by reference, and with it unchecked an association keeps the byreference stereotype it carries while an attribute whose type is an enumeration or compound loses one an earlier release left on it ([Issue #462](https://github.com/cimug-org/CIMTool/issues/462)). |
| `ReorganizerCardinalityTest` | The cardinalities written by the three Repair and Reorganize options. The schema option resets the minimum and maximum of each attribute and association to those of the schema, and keeps the profile's where the schema records none. The profile option keeps the profile's, and the plain option keeps only whether a property is required and single-valued ([Issue #459](https://github.com/cimug-org/CIMTool/issues/459)). |
| `ReorganizerStereotypeTest` | The stereotypes a profile class has after each of the three Repair and Reorganize options, and in the simple OWL and legacy RDFS generators' output: the stereotypes of an attribute or association stay on that property and do not reach the class of its type; a class keeps the stereotypes of its schema class, not those of its parent, and those a user can set on it; reorganizing removes any other stereotype an earlier reorganize left on a class; and, in the ProfileP1 profiles of CIMTool 1.9.7, 2.3.1 and 2.4.0, an association is still treated as an association, and an enumeration attribute is not offered the byreference stereotype, when stereotypes are edited after a reorganize ([Issue #458](https://github.com/cimug-org/CIMTool/issues/458), [Issue #462](https://github.com/cimug-org/CIMTool/issues/462)). |
| `SchemaFilesTest` | Which files in a project's `Schema` folder the merged schema includes: every schema extension, ignoring case, and any extra extension; not the files the merge leaves out; not files in its subfolders; files ordered by name; mapping files recognized by their extension; and the RDF syntax of each OWL, N3 and mapping file ([Issue #394](https://github.com/cimug-org/CIMTool/issues/394)). |
| `SchemaMergerTest` | `SchemaMerger` chooses the base CIM schema (the Enterprise Architect project file, the file flagged as the base, or the only file, and never by a namespace), reports each case in which there is none, including two Enterprise Architect project files, warns of a flag that an Enterprise Architect project file overrides, chooses the base from names and settings alone with `selectBase()`, lists the candidates, the Enterprise Architect project files and the flagged files in its result with the mapping files excluded, has the base import every other schema file's ontology, accepts a base file with several ontology headers when exactly one of them is imported by none of the others, directly or through a chain, and reports headers that are unconnected or import each other in a cycle, hides the schema files' own `owl:imports`, writes nothing to the files' models, never chooses a schema mapping file as the base, ignoring a flag on one with a warning of its own type, and chooses no base by the namespace of the CIM or the default of the Schema Namespace preference ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `ReleaseVersionConsistencyTest` | The version declarations that must change together at each release agree ([Issue #310](https://github.com/cimug-org/CIMTool/issues/310)). |
| `ProfileValidatorCycleTest` | `ProfileValidator` reports each superclass statement on a cycle in the profile hierarchy, with a repair that removes it, and reports neither a class leading into the cycle nor self and mutual associations ([Issue #387](https://github.com/cimug-org/CIMTool/issues/387)). |
| `NamespacePrefixesTest` | `NamespacePrefixes.addToModel()` adds a prefix only when neither the prefix nor its namespace is already bound in the model, changes nothing when called again or with no prefixes, and adds the prefixes loaded from a namespace prefixes file ([Issue #421](https://github.com/cimug-org/CIMTool/issues/421)). |
| `EAPCharacterSetTest` | The descriptions read from a Jet 3.5 `.eap` file keep their non-ASCII characters whatever the JVM default character set. `EAPJackcessOpener` reads such a file as Windows-1252, the Jackcess system property takes precedence when it is set, and a Jet 4.0 file keeps its own character set ([Issue #450](https://github.com/cimug-org/CIMTool/issues/450)). |
| `EAProjectParserFactoryTest` | `EAProjectParserFactory.isEAProject` recognises the Enterprise Architect project file extensions in `EXTENSIONS`, ignoring case, and every listed extension has a parser in `createParser`. The plug-in, the command line and `SchemaMerger` all use this one definition ([Issue #391](https://github.com/cimug-org/CIMTool/issues/391)). |
| `PackageNamespaceTest` | `Translator.packageNamespace` and `Translator.schemaOntologyUri`, which build package namespaces and the schema ontology IRI during schema import ([Issue #377](https://github.com/cimug-org/CIMTool/issues/377)). |
| `PackageNamespaceTranslationTest` | The namespaces `Translator` gives packages and classes that have no baseuri or stereotype namespace of their own, the search of ancestor packages for a stereotype namespace, and that `ResourceNamespaceResolver` agrees with `Translator` ([Issue #381](https://github.com/cimug-org/CIMTool/issues/381), [Issue #385](https://github.com/cimug-org/CIMTool/issues/385)). |

Tests that run every builder, or every builder of a type, take the builders
from the registry, so a newly registered builder is covered without a change to
the tests. Stylesheets in `CIMUtil/builders` that are not registered are works
in progress, so they are not run against the test projects. `StylesheetsCompileTest`
still compiles each of them, apart from those listed as in development, so that
one cannot stop compiling unnoticed.



## Test Projects

`TestProjects` provides the projects the tests run against:

| Project | Contents | Used for |
| --- | --- | --- |
| Minimal project | `test-resources/minimal-project`: one profile class and one attribute against a hand-written schema of the same size | Tests that only need a builder to run, since it loads in a fraction of a second |
| Enumeration project | `test-resources/enumeration-project`: one enumeration, `UnitMultiplier`, with the literals `c`, `k` and `m` and the literal `custom` in an extension namespace, against a hand-written schema of the same size | Tests of how a builder writes enumerations and their literals |
| Sample project | `test-resources/sample-project/Profiles/SampleProfile.owl` against the CGMES CIM17 schema | Tests that need real CIM classes, stereotypes and documentation |
| Unmerged sample project | `test-resources/sample-project-unmerged/Profiles/SampleProfile.owl` against the same schema | Builders on a project whose shadow and mix-in extensions were left unmerged |
| ProfileP1 | `test-resources/profile-p1`: one small profile as CIMTool 1.9.7, 2.3.1 and 2.4.0 saved it, against the sample project's CGMES CIM17 schema | Tests that must hold for every release's form of a profile, such as the stereotypes the profile editor offers |
| Remove-class profiles | `test-resources/remove-class`: `CGMES-DiagramLayout.owl`, an RDFS profile copied unchanged from [cimug-org/CGMES-CIM17](https://github.com/cimug-org/CGMES-CIM17) (Apache License 2.0), against the sample project's CGMES CIM17 schema, and four profiles whose lists of associated classes CIMTool 2.3.1 damaged: `EmptyOnly`, made from it, and `EmptyFirst`, `EmptyMiddle` and `EmptyBeforeLocal`, XSD profiles against the Steps schema | Tests that remove a class, or open a profile damaged by an earlier release |
| Steps schema | `CIMToolTest/CIMToolTestFiles/ProfileEditorSteps/Steps.xmi`: a small XMI schema with names from the CIM, imported with the namespace that a test gives; no profile | Tests that edit a profile step by step |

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

`test-resources/mapping-project` holds a project created and built in CIMTool
for the tests of [Issue #394](https://github.com/cimug-org/CIMTool/issues/394): a mapping file created with the New Mappings wizard,
holding one Functional Property added in the Mapping Editor, a profile that
uses the property, and CIMTool's `legacy-rdfs` output for that profile. The
tests add the two XMI schema files of `multi-schema-project`.

Tests that need the repository, such as the sample projects and
`ReleaseVersionConsistencyTest`, find it by walking up from the working folder,
and are skipped when run outside a repository checkout.



## Editing Profiles in Tests

`ProfileEditorSteps` edits a profile as a user does in the Profile Editor. A
test selects an item in the Outline and does the steps that the Add/Remove,
Restriction, Description and Stereotypes tabs offer for it:

```java
ProfileEditorSteps editor = new ProfileEditorSteps(profile, schema);
editor.selectRoot().add(CIM + "EndDevice", Option.CONCRETE);
editor.select("EndDevice").add(CIM + "EndDevice.kind", Option.REQUIRED);
editor.save();
```

A step the editor does not offer fails the test. The rules of the editor's
lists and controls are in the plug-in, which these tests cannot use, so the
helper repeats them. `ProfileEditorScreenTest` in CIMToolTest does the same
sequences of steps in the real editor, and both tests compare with the results
in `CIMToolTest/CIMToolTestFiles/ProfileEditorSteps/Results`. A change to the
Profile Editor therefore includes a review of the helper. When the editor is
meant to give another result, the stored result is changed, and both tests have
to pass with it. The class comment of `ProfileEditorSteps` lists what it does not
cover.

**RDFS, or XSD and JSON Schema.** A profile is designed for one target, and the
two ways of profiling are never mixed. A test names the target of its profile.
An RDFS profile has one profile class for each schema class, one class for each
association, no local class, and inherited members only on the superclass.
Choices, local classes, several profile classes for one schema class and
inherited members on a class are for XSD and JSON Schema profiles. The helper
does not refuse choices, local classes or several profile classes in an RDFS
profile, because the editor does not. It does not cover inherited members on a
class, for any target.

`EditingGuardTest` fails when a test calls the editing methods of CIMUtil
directly, because such a test can make a profile that no user can make. It does
not see every way, for example a profile written as text, statements added one
by one, or a stored profile file. A new test takes such a profile from the
editor or from a release of CIMTool, and says from which.

`ProfileEditorSequences` and `ProfileStepResults` are in both test projects,
because neither can use the other's classes. They are changed together.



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

The tests need no Eclipse runtime. Do not use a JUnit Plug-in Test launch: a test
of `EditingGuardTest` fails in one, because it does not find the compiled test
classes. The working folder must be inside the repository checkout, which is the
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
