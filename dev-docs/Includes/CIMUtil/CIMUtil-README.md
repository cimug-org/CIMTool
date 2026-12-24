# CIMUtil

The core library plugin for CIMTool. It provides all model processing logic:
XMI/EA project import, CIM profile manipulation, XSLT-based artefact generation,
CIM/XML validation, CIM Modelling Guide compliance checking, and the standalone
CLI entry point. It contains no Eclipse UI code of its own.

This is the most substantive of the in-repository plugins from a pure Java
perspective. The Eclipse UI in `CIMToolPlugin` and the standalone CLI in
`cimtool-cli` are both shells around the logic that lives here.



## Overview

CIMUtil (`au.com.langdale.cimutil`) serves two distinct roles:

1. **Eclipse plugin**: required by `CIMToolPlugin` and `com.cimphony.cimtoole` at runtime. Exports its packages via OSGi so they are available to other bundles in the Eclipse workbench.

2. **Standalone library**: its compiled `cimutil.jar` is extracted from the PDE product export and installed into the `cimtool-cli` local Maven repository by `install-jars.bat`, where Maven Shade packages it into the CLI uber JAR.

The key functional areas are:

- **XMI / EA project import**: parses Sparx Enterprise Architect `.eap`, `.eapx`, `.qea`, and `.qeax` project files (via UCanAccess / SQLite JDBC) and XMI exports into an RDF ontology graph via Kena
- **Profile model**: the CIM profile object model (`ProfileClass`, `ProfileModel`, `HierarchyModel`) and profile manipulation operations (reorganize, refactor, rename, remap, repair)
- **Builders**: 31 XSLT builders registered in `builders/builders.json`, executed by Saxon, and 8 Java builders registered in `builders/java-builders.json`, which together generate diverse output artefacts (XSD, RDFS, OWL, JSON Schema, HTML, RTF, SQL, Java, Scala, C#, Avro, LinkML, PlantUML, AsciiDoc, and more) from a CIM profile
- **Validation**: CIM/XML and Turtle instance document validation against a profile using a Jena rules engine
- **CIM Modelling Guide compliance**: an Easy Rules engine with more than 130 rule classes covering 70 numbered rules of the IEC CIM Modelling Guidelines, used to generate the audit/compliance report
- **CLI entry point**: `CIMToolCLI` and supporting classes in `profiles.cl` provide a headless command-line interface for profile transformation



## Project Structure

```
CIMUtil/
├── META-INF/
│   └── MANIFEST.MF                    ← OSGi bundle manifest — exports, lib classpath, dependencies
├── build.properties                   ← PDE build configuration — source JAR, bin.includes
├── lib/                               ← Vendored third-party JARs (see Dependencies section)
├── builders/                          ← XSLT stylesheets and supporting resources
│   ├── builders.json                  ← Builder registry — maps builder IDs to XSLT styles and output extensions
│   ├── java-builders.json             ← Registry of the Java builders (JAVA type), run by Java generator classes
│   ├── includes/                      ← Reserved for shared XSLT includes (holds only a readme.txt)
│   ├── adoc-themes/                   ← AsciiDoc theme files for report generation
│   ├── profiles/                      ← asciidoctorconfig.adoc template copied to a project's Profiles folder
│   ├── *.xsl                          ← Builder stylesheets: the 31 registered builders and work-in-progress stylesheets
│   ├── default-copyright-template-*.txt ← Default copyright header templates
│   └── empty-copyright-template.txt   ← Empty copyright template, used when no copyright is wanted
├── import-reports/                    ← AsciiDoc templates for the CIM Modelling Guide
│   │                                     audit/compliance report, copied into Schema/.import-reports
│   ├── asciidoc/
│   │   ├── images/                    ← Images used by the rule documentation
│   │   ├── includes/                  ← Per-category rule documentation includes
│   │   ├── styles/                    ← CSS stylesheets for rendered reports
│   │   └── themes/                    ← AsciiDoc PDF themes and logos
│   ├── puml/                          ← sparx-ea-style.puml, copied to a project's Schema folder
│   └── schema/                        ← asciidoctorconfig.adoc template, copied to a project's Schema folder
└── src/
    └── au/com/langdale/
        ├── cim/                       ← CIM vocabulary constants (CIM, CIMS)
        ├── colors/util/               ← Color utilities and NodeTraits — used by icon cache in CIMToolPlugin
        ├── easyrules/                 ← CIM Modelling Guide compliance rule engine
        │   ├── engine/               ← Rule validators (model-level, DB-level, combined)
        │   └── rules/                ← More than 130 rule classes organised by category:
        │       ├── associations/     ← Association rules (Rule065–Rule198)
        │       ├── attributes/       ← Attribute rules (Rule049–Rule195)
        │       ├── classes/          ← Class rules (Rule038–Rule187)
        │       ├── common/           ← Base rule infrastructure
        │       ├── descriptions/     ← Description/documentation rules (Rule104)
        │       ├── enumerations/     ← Enumeration rules (Rule084–Rule205)
        │       ├── extensions/       ← Shadow class placement rules and the extension rules registry
        │       ├── inheritance/      ← Inheritance rules (Rule115–Rule119)
        │       ├── metadata/         ← Rule metadata annotations (severity, category, type)
        │       ├── namespaces/       ← Namespace rules (Rule143–Rule146)
        │       ├── packages/         ← Package rules (Rule025–Rule182)
        │       └── utils/            ← Utility helpers (British spelling, PlantUML, CIM rules)
        ├── jena/                     ← Jena/Kena tree model abstractions (UMLTreeModel, MappingTree) and ModelWriter, the RDF writer CIMTool and the CLI share
        ├── logging/                  ← Schema import logging interface and implementations
        ├── preferences/              ← Global preferences API (shared between GUI and CLI)
        ├── profiles/                 ← Core profile model and transform engine
        │   ├── ProfileClass.java     ← Profile class representation
        │   ├── ProfileModel.java     ← Profile OWL model wrapper
        │   ├── HierarchyModel.java   ← Profile class hierarchy
        │   ├── OWLGenerator.java     ← OWL/RDF output generator
        │   ├── RDFSGenerator.java    ← RDFS output generator
        │   ├── SchemaGenerator.java  ← XSD schema generator base
        │   ├── SchemaMerger.java     ← Chooses the base CIM schema and merges the schema files
        │   ├── SchemaFiles.java      ← The files in Schema that the merged schema includes, and how each is read
        │   ├── ProfileSerializer.java ← Profile serialization
        │   ├── CopyrightTemplates.java ← Copyright template year substitution
        │   ├── ProfileReorganizer.java / Reorganizer.java ← Profile structure operations
        │   ├── ProfileStereotypes.java ← Which stereotypes a user can set on a profile element
        │   ├── Refactory.java / Renamer.java / Remapper.java ← Profile refactoring operations
        │   ├── ProfileFixes.java     ← Profile repair utilities
        │   ├── SpreadsheetParser.java ← Excel spreadsheet import
        │   ├── EAGuidUtils.java      ← EA GUID handling utilities
        │   └── cl/                   ← CLI entry point and headless transform infrastructure
        │       ├── CIMToolCLI.java   ← Main entry point for the standalone CLI
        │       ├── CLIOptions.java   ← Command-line argument parsing
        │       ├── CLIProfileTransformer.java ← Headless profile transform orchestration
        │       ├── CLISchemaParser.java ← Headless schema parsing
        │       ├── CLISettings.java  ← CLI project settings adapter
        │       ├── CLIBuilderPreferences.java ← Builder preferences read from .builder-preferences, with project and global fallback
        │       ├── CLIGlobalPreferences.java / CLIGlobalPreferenceDefaults.java ← Global preferences and their defaults
        │       └── builders/         ← CLI builder registry and configuration serialization
        ├── saxon/functions/          ← Saxon extension functions (NewUUIDFunction, UUIDFromKeyFunction)
        ├── validation/               ← CIM/XML and Turtle validation engine
        │   ├── ProfileValidator.java ← Validates instance documents against a profile
        │   ├── ConsistencyChecker.java ← Cross-reference consistency checks
        │   ├── DiagnosisModel.java   ← Validation result RDF model
        │   ├── ModelValidator.java / SplitValidator.java ← Single/split model validators
        │   ├── RepairMan.java        ← Automated profile repair
        │   └── ValidatorUtil.java    ← Shared validation helpers
        └── xmi/                      ← XMI and EA project import
            ├── EAPParser.java        ← Sparx EA .eap / .eapx file parser (via UCanAccess JDBC)
            ├── EAPJackcessOpener.java ← Opens an .eap / .eapx file for UCanAccess; reads Jet 3.5 text as Windows-1252
            ├── QEAParser.java        ← Sparx EA .qea / .qeax (SQLite) file parser
            ├── EAProjectParser.java / EAProjectParserFactory.java ← EA project parser facade; the one list of
            │                         EA project file extensions (EXTENSIONS, isEAProject)
            ├── XMIParser.java / XMIModel.java ← XMI file parser
            ├── CIMInterpreter*.java  ← CIM-specific XMI interpretation
            ├── UMLInterpreter.java   ← Generic UML XMI interpretation
            ├── Translator.java / LegacyTranslator.java ← XMI-to-RDF translation
            ├── StereotypeExtensions.java ← EA stereotype handling
            ├── NamespaceResolver.java / NamespacePrefixes.java ← Namespace management
            ├── SlashNamespaces.java  ← Reads a namespace ending in "/#" as one ending in "/"
            └── XSDTypeUtils.java / XSDFacets.java ← XSD type mapping utilities
```



## Dependencies on Other Projects

CIMUtil has a single OSGi `Require-Bundle` dependency on another in-repository plugin:

| Bundle | What CIMUtil uses from it |
| --- | --- |
| `au.com.langdale.kena` | The `OntModel`, `ModelFactory`, `Resource`, and related RDF/OWL graph APIs used throughout profile processing, XMI import, and validation |

### Vendored Third-Party Libraries

> **Note: Keeping vendored libraries in sync:** Adding, removing, or upgrading any library listed in this section must be mirrored in the same change across this project's `META-INF/MANIFEST.MF` (`Bundle-ClassPath`), `build.properties`, and `.classpath`, as well as the repository-wide reference chain. See the [Vendored Library Change Checklist](../CIMToolProduct/CIMToolProduct-README.md#maintaining-vendored-third-party-libraries) in the CIMToolProduct documentation.

The following JARs are declared in `Bundle-ClassPath` in `MANIFEST.MF` and included in the plugin bundle:

| Library | Version | Purpose |
| --- | --- | --- |
| Saxon HE | 10.8 | XSLT 2.0 / 3.0 processor: executes all builder stylesheets |
| Apache POI | 3.9 | Excel `.xls` spreadsheet reading for `SpreadsheetParser` |
| UCanAccess | 4.0.4 | JDBC bridge for reading Sparx EA `.eap` and `.eapx` Access database files |
| HSQLDB | 2.3.6 | In-memory SQL engine used internally by UCanAccess |
| Jackcess | 2.2.3 | Low-level MS Access file reader used by UCanAccess |
| SQLite JDBC | 3.45.2.0 | JDBC driver for reading Sparx EA `.qea` and `.qeax` SQLite files |
| Gson | 2.8.6 | JSON parsing of the builder registries `builders.json` and `java-builders.json` |
| Easy Rules Core + Support | 4.1.0 | Rule engine framework for CIM Modelling Guide compliance rules |
| commons-lang | 2.6 | Runtime dependency of Jackcess, which UCanAccess uses to read Sparx EA `.eap` and `.eapx` files. It is not used directly by CIMTool code. |
| commons-logging | 1.1.3 | Logging facade used by vendored dependencies |
| SLF4J API | 2.x (platform) | Logging facade used by Saxon-HE and other vendored dependencies. Resolved via `Import-Package` rather than vendored: `MANIFEST.MF` declares `org.slf4j`, `org.slf4j.event`, `org.slf4j.helpers`, and `org.slf4j.spi`, wiring these calls to the platform SLF4J 2.x bundle. Saxon's SLF4J log events route through the platform bundle into the Logback pipeline. |
| xml-resolver | 1.2 | Optional Saxon dependency that supports XML catalogs through Saxon's own command-line `-catalog` option. CIMTool calls Saxon through its Java API and configures no catalog, so the library is never loaded at run time. |

Three additional Easy Rules extension JARs are physically present in `lib/` but are intentionally excluded from `Bundle-ClassPath` and from the table above: `easy-rules-jexl-4.1.0.jar`, `easy-rules-mvel-4.1.0.jar`, and `easy-rules-spel-4.1.0.jar`. These provide JEXL, MVEL, and Spring EL expression language support for Easy Rules and are retained for planned future use. None of the current compliance rule implementations use these expression languages.



## Builder Stylesheets

The `builders/` directory contains the 31 XSLT builders registered in `builders.json`. Each transforms a CIM profile's internal XML representation into a specific output artefact format, and Saxon HE 10.8 executes every one of them. The 8 Java builders registered in `java-builders.json` produce OWL, RDFS, Turtle and canonical profile XML through Java generator classes rather than stylesheets, and are not listed below. Stylesheets in `builders/` that are not registered are works in progress. For detailed documentation on individual builders, their NTE (Name/Type/Extension) settings, and usage guidance see the [CIMTool Builders Library](https://cimtool-builders.ucaiug.io/).

| Stylesheet | Output Extension | Description |
| --- | --- | --- |
| `xsd.xsl` | `.xsd` | Generates an XSD schema compliant with [IEC 62361-100:2016](https://webstore.iec.ch/publication/25114) (CIM Profiles to XML Schema Mapping). The generated schemas are also compatible with [IEC 61968-100:2013](https://webstore.iec.ch/publication/6198) (Implementation Profiles Ed 1.0) used for enterprise integration via JMS and web services. |
| `xsd-part100-ed2.xsl` | `.part100-ed2.xsd` | Generates an XSD schema also compliant with IEC 62361-100:2016, but uniquely targeting [IEC 61968-100:2022](https://webstore.iec.ch/publication/67766) (Implementation Profiles Ed 2.0), which is not backwards compatible with Ed 1.0. Use this builder when your integration infrastructure is based on the newer 2022 standard. |
| `rdfs-2020.xsl` | `.rdfs-2020.rdfs` | Generates an RDFS schema reflecting the RDFS2020 de facto agreements on extensions to [IEC 61970-501:2006](https://webstore.iec.ch/publication/6215). This is the current recommended RDFS format for profiles targeting modern CGMES and IEC TC57 toolchains. |
| `html.xsl` | `.html` | Generates a standalone HTML file containing complete documentation for all classes, attributes, and associations defined in a profile. Suitable for publishing as a human-readable profile reference without any additional tooling. |
| `profile-doc-rtf.xsl` | `.rtf` | Generates a Microsoft Word compatible RTF (Rich Text Format) document containing complete documentation for all classes, attributes, and associations in a profile. The output can be opened directly in Microsoft Word for further editing or distribution. |
| `json-schema-draft-07.xsl` | `.draft-07.schema.json` | Generates a JSON Schema compliant with the draft [IEC 62361-104](https://webstore.iec.ch/publication/67199) standard (CIM Profiles to JSON Schema Mapping). Targets JSON Schema draft-07 specification. Suitable for use with JSON Schema validators and code generation tools that support draft-07. |
| `json-schema-draft-2020-12.xsl` | `.draft-2020-12.schema.json` | Generates a JSON Schema compliant with the draft IEC 62361-104 standard targeting the JSON Schema draft-2020-12 specification. Use this builder when your toolchain supports the newer 2020-12 vocabulary. |
| `apache-avro-schema-beta.xsl` | `.beta.avsc` | Beta release. Generates an Apache Avro schema for a profile, enabling compact binary serialization of CIM instance data in high-throughput data pipeline contexts. Suitable for use with Kafka, Spark, and other Avro-compatible data platforms. |
| `linkml.xsl` | `.linkml.yaml` | Generates a [LinkML](https://linkml.io/) schema for a profile in YAML format. LinkML is a semantic modelling language being explored in IEC 61970-501 Ed 2.0 as a potential semantic representation for the CIM. The generated schema includes `ea_guid` for direct traceability to Sparx EA UML elements. |
| `jpa.xsl` | `.java` | Legacy generator for generating a Java source file containing JPA (Java Persistence API) entity classes compatible with JPA 2.2 and earlier. The generated entities are designed to correlate directly to the SQL database schema produced by the `sql.xsl` generator. The defined classes can be used in Java applications for persisting CIM profile instances to a relational database via any JPA 2.2 compliant ORM provider. The legacy generator does not support CIM Compound classes and has been retained for backwards compatibility. |
| `jpa-rdfs.xsl` | `.jpa-rdfs.java` | Generates a Java source file containing JPA (Java Persistence API) entity classes compatible with JPA 3.1. The generated entities are designed to correlate directly to the SQL database schema produced by the `sql-rdfs-ansi92.xsl` generator. The defined classes can be used in Java applications for persisting CIM profile instances to a relational database via any JPA 3.1 compliant ORM provider. Supports CIM Compound classes and is the recommended replacement for the legacy `jpa.xsl` builder. |
| `csharp-ef-rdfs.xsl` | `.csharp-ef-rdfs.cs` | Generates C# source code containing Entity Framework Core entity classes for a profile. The generated entities are designed to correlate directly to the SQL database schema produced by the `sql-rdfs-ansi92.xsl` generator. Entity relationships and constraints are defined using the Entity Framework Core Fluent API, enabling precise control over table mappings, foreign keys, and cascade behaviours. The generated classes support LINQ-based querying of CIM profile instances via Entity Framework Core. |
| `scala.xsl` | `.scala` | Generates a Scala source file defining a vocabulary for a profile. The output contains Scala classes and objects representative of those in the profile and may be used in applications implemented in Scala, including those running on the JVM alongside Java code. |
| `sql.xsl` | `.sql` | Legacy generator for generating an ANSI SQL-92 compliant DDL script from a profile that is defined with the full class hierarchy and without anonymous or inline definitions. The legacy generator does not support CIM Compound classes and has been retained for backwards compatibility. |
| `sql-rdfs-ansi92.xsl` | `.rdfs-ansi92.sql` | Generates an ANSI SQL-92 compliant DDL script from a profile that is defined with the full class hierarchy and without anonymous or inline definitions. |
| `cimantic-graphs.xsl` | `.cimantic-graphs.py` | Generates a specialized Python dataclass schema for use with the [CIMantic Graphs](https://github.com/PNNL-CIMug/cimantic-graphs) open source library for creating, parsing, and editing CIM power system models using in-memory knowledge graphs. |
| `cimantic-graphs-init.xsl` | `.__init__.py` | Companion builder to `cimantic-graphs.xsl`: generates the Python `__init__.py` file required for library imports to work correctly. Both builders must be enabled together for the CIMantic Graphs output to be usable as a Python package. |
| `puml-rdfs-t2b.xsl` / `puml-rdfs-l2r.xsl` | `.rdfs-t2b.puml` / `.rdfs-l2r.puml` | Generates a PlantUML class diagram representing the profile classes and relationships derived from an RDFS schema. Two layout variants are provided: top-to-bottom (`t2b`) and left-to-right (`l2r`). |
| `puml-xsd-t2b.xsl` / `puml-xsd-l2r.xsl` | `.xsd-t2b.puml` / `.xsd-l2r.puml` | Generates a PlantUML class diagram representing the profile classes and relationships derived from an XSD schema. Two layout variants are provided: top-to-bottom (`t2b`) and left-to-right (`l2r`). |
| `puml-json-t2b.xsl` / `puml-json-l2r.xsl` | `.json-t2b.puml` / `.json-l2r.puml` | Generates a PlantUML class diagram representing the profile classes and relationships derived from a JSON Schema. Two layout variants are provided: top-to-bottom (`t2b`) and left-to-right (`l2r`). |
| `adoc-article-xsd.xsl` / `adoc-inline-xsd.xsl` | `.article-xsd.adoc` / `.inline-xsd.adoc` | Generates AsciiDoc documentation for a profile derived from an XSD schema. Two structural variants are provided: `article` (standalone AsciiDoc document) and `inline` (content fragment for inclusion in a larger document). ¹ |
| `adoc-article-rdfs.xsl` / `adoc-inline-rdfs.xsl` | `.article-rdfs.adoc` / `.inline-rdfs.adoc` | Generates AsciiDoc documentation for a profile derived from an RDFS schema. Two structural variants are provided: `article` (standalone AsciiDoc document) and `inline` (content fragment for inclusion in a larger document). ¹ |
| `adoc-article-json.xsl` / `adoc-inline-json.xsl` | `.article-json.adoc` / `.inline-json.adoc` | Generates AsciiDoc documentation for a profile derived from a JSON Schema. Two structural variants are provided: `article` (standalone AsciiDoc document) and `inline` (content fragment for inclusion in a larger document). ¹ |
| `adoc-article-rdfs-mappings.xsl` / `adoc-inline-rdfs-mappings.xsl` | `.article-rdfs-mappings.adoc` / `.inline-rdfs-mappings.adoc` | Generates AsciiDoc documentation describing the RDFS mappings for a profile: classes, attributes, associations, and their corresponding RDFS/RDF URI mappings. Two structural variants are provided: `article` and `inline`. ¹ |

¹ The `article` and `inline` variants differ in their intended embedding context. An **article** builder generates a complete, standalone AsciiDoc document that includes a document title (`=`), preamble, and full section structure that can be processed independently by Asciidoctor to produce a self-contained HTML, PDF, or other output format. An **inline** builder generates only the body content of the documentation as a fragment without a document header or title, designed to be pulled into a larger parent document using AsciiDoc's `include::` directive. Use the `article` variant when the profile documentation is the primary deliverable; use the `inline` variant when embedding profile documentation within a larger technical specification or report.






## CIM Modelling Guide Rule Engine

The `easyrules/` package implements the CIM Modelling Guide compliance checker using the Easy Rules framework. Rules are organised into categories matching the IEC CIM Modelling Guidelines document structure:

- **Packages**: naming, uniqueness, visibility (Rules 025–182)
- **Classes**: naming, datatypes, abstract classes (Rules 038–187)
- **Attributes**: naming, types, multiplicity, scope (Rules 049–195)
- **Associations**: naming, roles, cardinality, directionality (Rules 065–198)
- **Enumerations**: structure, literal naming, stereotypes (Rules 084–205)
- **Descriptions**: documentation requirements (Rule 104)
- **Inheritance**: multiple inheritance, datatype inheritance (Rules 115–119)
- **Namespaces**: namespace URI and prefix requirements (Rules 143–146)
- **Extensions**: shadow class placement and user-defined extension rules

Each rule class implements the Easy Rules `Rule` interface and is annotated with `@RuleMetadata` declaring its rule number, severity, category, and type. In all there are more than 130 rule classes covering 70 numbered rules, together with checks that carry no rule number, such as a missing association domain or range. Extension rule variants, whose class names contain `Extension`, apply the same checks to user-defined CIM extension classes and packages.

The compliance check runs when an EA project schema is imported through the New Project or Import Schema wizard with the import report option checked. The results are written as an AsciiDoc report named after the schema file (`<schema>.adoc`) beside the schema in the project's `Schema/` folder. The includes, styles, themes and images that the report uses are copied from `import-reports/` into `Schema/.import-reports/`.



## Merging Schema Files

`SchemaMerger` in `profiles/` merges a project's schema files into the single
schema that profiles are built against, and makes the project's base CIM schema
its ontology. Both the `cimtool-cli` merge and the CIMTool
plug-in's schema cache use it.

`SchemaFiles` defines which files directly in a project's `Schema` folder the
merged schema includes: XMI files, Enterprise Architect project files, OWL and
N3 files, and schema mapping files (`.mapping-owl` and `.mapping-ttl`), together
with any extensions the caller adds, such as those of the parsers registered
with the plug-in. Other files placed in the folder, such as an exported
`.merged-owl` or the companion files of a schema, are not merged. Nor are files
in folders beneath it, such as the import reports. `SchemaFiles.list()` returns
the files in the order in which they are merged, by name, and
`SchemaFiles.syntax()` gives the RDF syntax of OWL, N3 and mapping files, so
that the plug-in and `cimtool-cli` read each file the same way.

The base CIM schema is the project's Enterprise Architect project file (`.eap`,
`.eapx`, `.qea` or `.qeax`), since a project can have only one and it is always
the base; otherwise the one schema file flagged with `tool:canonical_schema` in
`.cimtool-settings`; otherwise the only schema file. Otherwise there is no base,
which is an error. No namespace selects the base, and the Schema Namespace
preference plays no part: it is only the default namespace used when nothing
else is provided. A schema mapping file is never the base. It is left out of
every rule, and a flag on one is ignored with a warning of its own type
(`IGNORED_MAPPING_BASE_FLAG`), since its remedy differs. Two Enterprise Architect
project files are an error. A flag on another file beside an Enterprise Architect project file
is ignored with a warning. When there is no base, or the base's ontology header
cannot be used, `SchemaMerger` reports the problem with the files involved, and
the merged schema has no ontology.

`SchemaMerger.selectBase()` makes the same choice from the files' names and
settings alone, without their models, for callers that do not need the merged
schema. Its result also lists the candidates (every file except the schema
mapping files), the Enterprise Architect project files among them and the
flagged ones. Callers that present the choice, such as the Import Schema
wizard, take every count and candidate from it rather than applying the rules
themselves, so that a change to a rule reaches them all.

`SchemaMerger.BASE_SCHEMA_PROPERTY_LABEL` is the label of the base CIM schema
checkbox on a schema file's Properties page in CIMTool. The remedy text of
CIMTool's markers and of `cimtool-cli` names it, so it is defined once, here.

The merged schema combines every schema file's model with one additional graph,
in which the base's ontology header imports the header of every other schema
file. `OntModel.getValidOntology()`, which returns the one header that no other
header imports, therefore returns the base. The schema files' own `owl:imports`
statements are hidden from the merged schema: in OWL a dependent ontology
imports the one it depends on, so an extension file that imports the base would
otherwise point the opposite way to the imports added for the merge. Nothing is
written to the schema files' models, which are cached and shared.

A base file normally declares one ontology header. It may declare several, as
a merged schema file written by CIMTool does when renamed to `.owl` and imported
as another project's schema: the base is then used when exactly one of its
headers is imported by none of the others through the file's own `owl:imports`,
the same test `getValidOntology()` applies to the merged schema. That header is
the project's ontology, and since the base's own imports are hidden like every
file's, the additional graph imports the base's other headers too. Headers that
are not connected to one root, or that import each other in a cycle, are
reported as `BASE_SCHEMA_HEADERS`, and the project has no base.



## CLI Entry Point

The `profiles/cl/` package provides the standalone command-line interface used by `cimtool-cli`:

| Class | Role |
| --- | --- |
| `CIMToolCLI` | Main entry point: lowers UCanAccess and HSQLDB logging to SEVERE, runs the command, and exits with its exit code |
| `CLIOptions` | Parses and validates the command-line options (`--project-dir`, `--profile`, `--builder`, `--xslt`, `--type`, `--output`, `--output-ext`, `--copyright-multi-line`, `--copyright-single-line`, `--copyright-defaults`, `--copyright-none`, `--list-builders`, `--version` and `--help`); see the cimtool-cli documentation for their meaning |
| `CLIProfileTransformer` | Orchestrates the headless transform pipeline: loads schema, loads profile, adds the namespace prefixes it is given to the profile model, runs the selected builder stylesheet via Saxon, or the selected Java builder, writing its RDF output through `ModelWriter` as CIMTool does and adding the namespace prefixes to the OWL and RDFS generators' output |
| `CLISchemaParser` | Headless schema parser for `.xmi` files, Sparx EA project files (wrapping `EAPParser` and `QEAParser`), and OWL, N3 and schema mapping files, which it reads as RDF in the syntax `SchemaFiles` gives. It also loads the `.namespaces`, `.namespace-prefixes`, `.annotation` and `.stereotype-extensions` files beside the schema, and returns the prefixes of the `.namespace-prefixes` file from `getNamespacePrefixes()`. It does not read Ecore schema files, which `isEcoreSchema()` identifies so that the CLI can report them |
| `CLISettings` | Adapts the CLI project directory structure to the `Settings` interface expected by the profile model, and lists the project's schema files by scanning its `Schema` folder with `SchemaFiles`, Ecore files included |
| `CLIBuilderPreferences` | Resolves a profile's builder preferences: its own value in `.builder-preferences`, then the project's value there, then `.cimtool-global-preferences`, then the built-in default from `CLIGlobalPreferenceDefaults` |
| `CLIGlobalPreferences` | Reads a project's `.cimtool-global-preferences`, the global builder preferences that the desktop application writes into the project, with defaults from `CLIGlobalPreferenceDefaults` |

The following sequence diagram documents the full CLI transform pipeline architecture.

![CIMTool CLI Profile Transformation Sequence Diagram](readme-images/CIMTool_CLI_Profile_Transformation_Sequence_Diagram.svg)

## Architecture and Sequence Diagrams

The [CIMUtil - Architecture & Sequence Diagram Reference](CIMUtil-Sequence-Diagrams.md)
describes the six subsystems that CIMUtil and Kena provide, each with a sequence
diagram: XMI and EA project import, CIM Modelling Guide compliance (EasyRules),
the profile model and transform pipeline, the command-line interface, validation,
and the Kena/Jena adapter layer. The PlantUML sources (`.puml`) and the rendered
SVGs are in `dev-docs/Includes/CIMUtil/readme-images/`.



## Relationship to Other Projects

- **Kena**: CIMUtil's single OSGi dependency. All RDF graph operations use the Kena `OntModel` API rather than calling Apache Jena directly.
- **CIMToolPlugin**: the Eclipse UI shell around CIMUtil's logic. The builder system, profile editors, import wizards, and validation views all delegate to CIMUtil classes. CIMToolPlugin does not duplicate any model processing.
- **com.cimphony.cimtoole**: contributes to CIMToolPlugin's `au.com.langdale.cimtoole.profile_buildlet` extension point to add Ecore output support, and uses CIMUtil's profile model and Kena graph API directly.
- **cimtool-cli**: packages `cimutil.jar` into a standalone uber JAR. At runtime the CLI uses `CIMToolCLI` as its entry point and `CLIProfileTransformer` for all transform operations.
- **CIMToolTest**: tests CIMUtil's validation engine, Kena integration, profile tasks, and transform pipeline via the `headless/` test package.
- **CIMUtilTest**: a fragment of CIMUtil that tests its builders, its command-line interface and its supporting classes headlessly, as plain JUnit 5 tests run offline.
