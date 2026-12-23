# CIMUtil - Architecture & Sequence Diagram Reference

This document provides a guided architectural overview of the six major subsystems
within `CIMUtil`, each illustrated by a sequence diagram showing the key runtime
interactions between classes. The diagrams are intended to help new developers
quickly build a mental model of how the subsystems fit together and how control
flows through each one.

The six subsystems are not independent - they form a layered pipeline. At the
bottom is the **Kena/Jena Adapter** layer, which all other subsystems use for RDF
graph operations. Above it sits the **XMI Import** subsystem that reads EA project
and XMI files into an `OntModel`. The **EasyRules** compliance engine fires during
and after import. The **Profiles** subsystem operates on the resulting schema model
to build, manipulate, and transform CIM profiles. The **CLI** subsystem provides a
headless entry point into the profiles pipeline. The **Validation** subsystem
applies rule-based inference engines to validate CIM/XML instance documents and
profile consistency.

> **Note:** All sequence diagram SVG files are located in the `readme-images/`
> folder beside this document (`dev-docs/Includes/CIMUtil/readme-images/`). The
> corresponding `.puml` PlantUML source files are also present in
> `readme-images/` and serve as the editable source of truth for each diagram.

The diagram source files and their rendered SVGs are paired as follows:

| PlantUML Source | Rendered SVG |
| --- | --- |
| `readme-images/CIMUtil_XMI_Import_Sequence_Diagram.puml` | `readme-images/CIMUtil_XMI_Import_Sequence_Diagram.svg` |
| `readme-images/CIMUtil_EasyRules_CIM_Modelling_Guide_Compliance_Sequence_Diagram.puml` | `readme-images/CIMUtil_EasyRules_CIM_Modelling_Guide_Compliance_Sequence_Diagram.svg` |
| `readme-images/CIMUtil_Profile_Transformation_Sequence_Diagram.puml` | `readme-images/CIMUtil_Profile_Transformation_Sequence_Diagram.svg` |
| `readme-images/CIMTool_CLI_Profile_Transformation_Sequence_Diagram.puml` | `readme-images/CIMTool_CLI_Profile_Transformation_Sequence_Diagram.svg` |
| `readme-images/CIMUtil_Validation_Sequence_Diagram.puml` | `readme-images/CIMUtil_Validation_Sequence_Diagram.svg` |
| `readme-images/CIMUtil_Kena_Jena_Adapters_Sequence_Diagram.puml` | `readme-images/CIMUtil_Kena_Jena_Adapters_Sequence_Diagram.svg` |



## 1. XMI / EA Project Import

The XMI import subsystem is responsible for reading CIM schema sources - Sparx
Enterprise Architect project files (`.eap`, `.eapx`, `.qea`, `.qeax`) and XMI
exports - and producing a raw `OntModel` that the rest of the pipeline can work
with.

### Key Classes

**`EAProjectParserFactory`**: Selects the concrete parser implementation based on
file extension. `.eap` / `.eapx` files use `EAPParser` (UCanAccess JDBC over MS
Access); `.qea` / `.qeax` files use `QEAParser` (SQLite JDBC).

**`AbstractEAProjectParsor`**: The abstract base for all EA database parsers. Extends
`XMIModel` and implements `EAProjectParser`. Its `parse()` method drives the full
EA database read sequence: `dbInit`, `loadStereotypesCache`,
`initializeDBModelRulesValidator`, `loadTagValuesCaches`, `gatherPackageIDs`,
`parsePackages`, `parseClasses`, `parseAssociations`, `parseAttributes`.

**`XMIModel`**: The low-level OWL graph builder. Receives calls from the
`parseXxx()` methods and emits RDF triples into the Kena `OntModel` being
assembled.

**`CIMInterpreterImpl`**: Post-processes the raw `OntModel` produced by the
EA parser through a four-stage pipeline: Stage 1 (prune and label), Stage 3
(URI translation via `Translator`), Stage 3 post-processing (stereotypes,
attributes, comments), and Stage 4 (optional shadow extension merging via
`ExtensionsTranslator`).

**`Translator`**: Renames all XMI-internal resource URIs (e.g. `EAID_xxxx` or
`xuid#nnn`) to proper CIM namespace URIs. Runs in two passes to handle both
forward and back-references.

**`CIMInterpreterResult`**: The value object returned by `CIMInterpreterImpl`. Holds
the final translated `OntModel` and the combined list of `RuleViolation` instances
from both the EA database validation phase and the OWL model validation phase.

### Two Import Paths

**Path A - EA Project** (`.eap`, `.eapx`, `.qea`, `.qeax`): The EA database is
read via JDBC. The `AbstractEAProjectParsor` queries the EA internal tables such as `t_package`, `t_object`, `t_connector` and `t_attribute`, with
their tag-value tables (`t_objectproperties`, `t_attributetag`,
`t_connectortag`) and `t_xref`, to build the raw
`OntModel`. `CIMInterpreterImpl` then post-processes it. This is the primary
path for real CIM model work.

**Path B - XMI file** (`.xmi`): The EA database path is bypassed entirely.
`XMIParser` drives a SAX-based parse using the `XMLMode` / `XMLInterpreter`
framework from Kena's `sax` package. `LegacyCIMInterpreterImpl` applies a
simplified post-processing pipeline without the EA-specific namespace resolution.

> **Tip:** Right-click the diagram and select **Open image in new tab** to view it
> at full size with browser zoom support.

![XMI Import Sequence Diagram](readme-images/CIMUtil_XMI_Import_Sequence_Diagram.svg)



## 2. EasyRules - CIM Modelling Guide Compliance

The EasyRules subsystem implements the IEC CIM Modelling Guide compliance checker.
It contains over 100 rules organised into categories matching the IEC standard
document structure. It operates in two distinct phases during import, each firing
against a different data representation.

### Key Classes

**`CIMModellingGuideDBRulesValidator`**: Fires during EA database parsing
(`AbstractEAProjectParsor`). Validates JDBC `ResultSet` rows combined with
`OntResource` facts. Contains four specialised rule engines targeting packages,
classes/enumerations, attributes/enum literals, and associations. Rules at this
phase can also perform optional self-healing corrections when the **self heal on
import** project setting is enabled.

**`CIMModellingGuideRulesValidator`**: Fires after `CIMInterpreterImpl` has
completed Stage 3 post-processing, before shadow extension merging. Validates the
fully translated OWL `OntModel`. Holds ten specialised rule engines, one per
model element category (packages, normative classes, extension classes, shadow
classes, attributes, associations, enumerations, element descriptions,
inheritance and namespaces), and an eleventh engine, `allRulesEngine`, with its
own combined rule set. As of 2.3.1, `validate()` runs the ten category engines,
then runs `allRulesEngine` over every resource, and returns only
`allRulesEngine`'s violations; it also prints the statistics of both engines'
`DefaultRuleListener` instances to standard output. The two rule sets differ, so
Rule 198 violations are not reported. See [Issue #331](https://github.com/cimug-org/CIMTool/issues/331).

**`DBBaseRule` / `OntResourceBaseRule`**: Abstract base classes for the two rule
families. Both extend `BaseRule` which provides access to `@RuleMetadata`
annotations, placeholder value resolution for error message templates, and
AsciiDoc styling helpers for the generated compliance report.

**`RuleViolation`**: The immutable value object produced by every fired rule.
Carries the rule ID, composite rule ID, type, category, error message, resource
URI, package hierarchy, severity, and a map of placeholder values used to
render the message into the compliance report.

### Two-Phase Validation Sequence

**Phase 1 (DB Validation)**: `AbstractEAProjectParsor.parse()` fires
`CIMModellingGuideDBRulesValidator` as each EA element is read from the database.
Violations are accumulated on the parser and returned via `getRuleViolations()`.

**Phase 2 (OWL Validation)**: `CIMInterpreterImpl.postProcess()` fires
`CIMModellingGuideRulesValidator` against the translated `OntModel`.

**Phase 3 (Merge)**: `Task.parseEAProject()` merges DB violations from Phase 1 into
the `CIMInterpreterResult` alongside OWL violations from Phase 2. The combined
list is passed to `CIMModellingGuideViolationsReportGenerator.generateReport()` to
produce the AsciiDoc compliance report written to the project's `/Schema` folder.

> **Tip:** Right-click the diagram and select **Open image in new tab** to view it
> at full size with browser zoom support.

![EasyRules Compliance Sequence Diagram](readme-images/CIMUtil_EasyRules_CIM_Modelling_Guide_Compliance_Sequence_Diagram.svg)



## 3. Profiles - Profile Model and XSLT Transform Pipeline

The profiles subsystem provides the CIM profile domain object model and the
two pipelines for generating output artefacts from a profile: the XSLT transform
pipeline, used by the 31 XSLT builders registered in `builders.json`, and the
Java builders registered in `java-builders.json`, which use no stylesheet. Six
of the eight Java builders use the direct `SchemaGenerator` path (`OWLGenerator`
or `RDFSGenerator`) for OWL and RDFS output; `ttl` writes the profile model
directly, and `xml` serializes it with `ProfileSerializer` and no builder
stylesheet. Every Java builder's RDF output is written through `ModelWriter`, as
in CIMTool, and the schema's namespace prefixes are added to the OWL and RDFS
generators' output before it is written.

### Key Classes

**`ProfileModel`**: The root model object that holds the profile `OntModel` and the
background schema `OntModel`. Constructs a `Refactory` internally and exposes the
profile tree as a hierarchy of typed node classes (`CatalogNode`, `EnvelopeNode`,
`MessageNode`, `ElementNode`, etc.) for serialization.

**`Refactory`**: The central profile editing facade. Wraps both the profile and
background `OntModel` instances and provides all operations for adding, removing,
and reorganising classes and properties in the profile. Acts as the bridge between
the raw OWL graph and the `ProfileClass` domain object layer.

**`ProfileClass`**: Wraps an `OntResource` and exposes the profile-level view of a
CIM class: `getBaseClass()`, `getProperties()`, `getPropertyInfo()` (cardinality,
type), `getSuperClasses()` / `getSubClasses()`, `isRestrictedEnum()`, `isUnion()`.
Central to both the XSLT and `SchemaGenerator` pipelines.

**`ProfileSerializer`**: Extends `AbstractReader` - it *is* the SAX `XMLReader`
that Saxon uses as its input source. When Saxon calls `parse()` during the XSLT
transformation, `ProfileSerializer` walks the `ProfileModel` tree and emits SAX
events that the XSLT stylesheet processes to produce the output format.

**`SchemaGenerator`**: Abstract base for the direct RDFS/OWL output path
(`OWLGenerator`, `RDFSGenerator`). Traverses `ProfileClass` objects directly via
`scanProfiles()` / `scanProperties()` and emits OWL/RDFS triples into a result
`OntModel`, bypassing the SAX + XSLT pipeline entirely.

**`Reorganizer` / `ProfileReorganizer` / `SchemaReorganizer`**: Apply a structural
normalisation pass over the profile `OntModel` so that it conforms to the
IEC 61970-501 rules, each base class or property being represented by at most
one profile class or property. No builder runs them: they run when the user
chooses **Repair and Reorganize** in the profile editor (`RefactorWizard`), and
`ProfileReorganizer` also runs when a profile is imported from a spreadsheet
(`SpreadsheetParser`).

### XSLT Transform Pipeline

The primary artefact generation pipeline works as follows:

1. `ProfileBuildlets` loads the `.owl` profile file and the background schema into `OntModel` instances.
2. A `ProfileModel` is constructed and given both models (`Task.getMessageModel()`). Once both are set it builds a `Refactory` over the profile model and the merge of the two (`Composition.merge`).
3. A `ProfileSerializer` is configured with base URI, copyright text, builder parameters, namespace prefixes, and the compiled XSLT stylesheet, loaded with no base URI. For `TEXT` builders the `indent` stylesheet is chained after it, and for `ASCIIDOC` builders `indent-asciidoc`.
4. `ProfileSerializer.write(outputStream)` is called. It runs the chained stylesheets in turn; Saxon drives the first by calling `parse()` on the serializer as its SAX source.
5. `ProfileSerializer.emit()` walks the `ProfileModel` node tree, reading `ProfileClass` properties and cardinalities, firing SAX events that the XSLT processes to produce the output file.

> **Tip:** Right-click the diagram and select **Open image in new tab** to view it
> at full size with browser zoom support.

![Profile Transformation Sequence Diagram](readme-images/CIMUtil_Profile_Transformation_Sequence_Diagram.svg)



## 4. CLI - Command-Line Profile Transformation

The CLI subsystem provides a headless entry point into the profiles transform
pipeline, enabling CIMTool profile transformations to run outside Eclipse - for
example in CI/CD pipelines or batch processing scripts. It is packaged as a
standalone uber JAR by the `cimtool-cli` Maven project.

### Key Classes

**`CIMToolCLI`**: Main entry point. Suppresses verbose UCanAccess / HSQLDB logging,
delegates to `run()`, and calls `System.exit()` with the result code.

**`CLIOptions`**: Parses and validates all command-line arguments. Supports
`--project-dir`, `--profile`, `--output`, `--builder` / `--xslt` (with `--type`
and `--output-ext`), the `--copyright-*` options, `--list-builders`, `--version`
and `--help`, as listed in the cimtool-cli developer documentation.
`isProjectMode()` returns `true` when `--profile` is omitted, in which case
every `.owl` file in `<project-dir>/Profiles` is transformed.

**`CLISettings`**: Adapts the CLI project directory structure to the `Settings`
interface expected by the profile model. Loads `.cimtool-settings` (Turtle format)
and extracts schema file paths from their URI representations.

**`CLIBuilderPreferences`**: Loads `.builder-preferences` (Turtle format) and
exposes builder-specific XSLT parameter maps used by `ProfileSerializer`. A preference
that a profile does not set resolves from the project's own value, then from
`.cimtool-global-preferences`, then from the built-in default.

**`CLISchemaParser`**: Headless schema parser wrapping `EAPParser` / `QEAParser` for
use outside the Eclipse workspace. Returns a parsed `OntModel` that is merged into
the background schema model passed to `CLIProfileTransformer`. For an EA project
file it also loads the companion files beside it, and `getNamespacePrefixes()`
returns the prefixes of its `.namespace-prefixes` file.

**`CLIProfileTransformer`**: Orchestrates the headless transform pipeline. Loads the
profile `.owl` file, adds the namespace prefixes passed to `setNamespacePrefixes()`
to the profile model with `NamespacePrefixes.addToModel()`, merges schema models,
configures `ProfileModel` and
`ProfileSerializer`, loads the XSLT stylesheet, and writes the output file. Supports
three transform modes: explicit `--builder`, explicit `--xslt`, and
flagged-builder mode (builders marked in the profile OWL via
`Buildlet#ext rdf:type Message#Flag`).

> **Tip:** Right-click the diagram and select **Open image in new tab** to view it
> at full size with browser zoom support.

![CLI Profile Transformation Sequence Diagram](readme-images/CIMTool_CLI_Profile_Transformation_Sequence_Diagram.svg)



## 5. Validation - CIM/XML Instance and Profile Consistency Validation

The validation subsystem provides three distinct pipelines for validating CIM
data: single-file CIM/XML instance validation, partitioned split-model validation,
and profile-against-schema consistency checking. All three run rules in
CIMTool's custom rule language; the two instance-data paths also share a
schema-driven rule-expansion step.

### Key Classes

**`ValidatorUtil`**: Abstract base of `ModelValidator` and `SplitValidator`. Provides
`openStandardRules(name)` to load bundled `.rules` files from the classpath, and
the two-phase `expandRules(schema, ruleText, registry)` method that parses raw
rule text and expands generic templates into schema-specific backward-chaining
rules (`brules`) using the schema `OntModel`.

**`RuleParser`**: Parses CIMTool's triple-pattern rule language into `Rule` objects.
Resolves the CIM topology namespace prefix from the schema before parsing.

**`SimpleReasoner` / `SimpleInfGraph`**: CIMTool's custom Jena `Reasoner`
implementation. Distinct from Jena's built-in OWL/RDFS reasoners. `bind(graph)`
produces a `SimpleInfGraph` whose `prepare()` fires Stage 1 forward-chaining:
schema triples expand generic rule templates into concrete schema-specific rules.
The resulting `brules` are then applied to instance data.

**`ModelValidator`**: Validates a single CIM/XML or Turtle instance document. Reads
the document into a Jena `InfModel` backed by `SimpleReasoner`, calls `prepare()`
to fire the expanded rules against the instance triples, then iterates the
deductions graph for `LOG.Problem` triples and logs each as an Eclipse `IMarker`
(or stderr in CLI mode).

**`SplitValidator`**: Validates a partitioned CIM/XML dataset. Uses `SplitReader` to
stream triples part-by-part and `Extractor` to apply the `brules` without loading
the full dataset into memory. Supports additional topology-specific options via
`ProxyRegistry` and `ValidationBuiltins`.

**`ProfileValidator`**: Checks a CIM profile for consistency with its background
schema. Wraps the schema in a `TransitiveReasoner` for inheritance-aware checking,
then applies profile-validation rules via `Extractor`. Produces a deductions graph
of `LOG.Problem` triples.

**`DiagnosisModel` / `RepairMan`**: `DiagnosisModel` wraps the deductions graph as a
JFace tree model for the Eclipse `DiagnosisEditor` and `RepairEditor` views. It
groups `LOG.Problem` nodes by the instance resource they apply to via
`LOG.hasProblems`. `RepairMan` holds `RepairAction` entries that can apply
automatic fixes to the profile OWL model when the user accepts a repair suggestion.

### Three Validation Paths

Paths A and B share Phase 1 (rule expansion), which runs in the validator's constructor. Path C parses `profile.rules` with `RuleParser` directly, in `ProfileValidator.buildRules()`:

**Path A - Single-File CIM/XML**: `ValidationBuildlet` -> `ModelValidator`. Uses
standard Jena `InfModel` + `prepare()` over a single input file. Bundled rule
set: `cimtool-simple.rules`.

**Path B - Split Model**: `SplitValidationBuildlet` or
`IncrementalValidationBuildlet` -> `SplitValidator`. Streams the partitioned
dataset via `SplitReader` through `Extractor`. Bundled rule sets:
`cimtool-split.rules` / `cimtool-inc.rules`.

**Path C - Profile Consistency**: `ConsistencyChecks.ProfileChecker` ->
`ProfileValidator`. Applies profile-validation rules against the profile graph
using a transitively-reasoned schema. Results are written to a `.repair` file and
displayed in the `RepairEditor`.

> **Tip:** Right-click the diagram and select **Open image in new tab** to view it
> at full size with browser zoom support.

![Validation Sequence Diagram](readme-images/CIMUtil_Validation_Sequence_Diagram.svg)



## 6. Kena / Jena Adapters

The Kena layer is the foundational RDF infrastructure on which all other
subsystems are built. It wraps Apache Jena 2.6.3 behind a stable, simplified API
that is purpose-built for CIMTool's use cases. Most RDF graph operations in
CIMTool go through the Kena API, but not all: as of 2.3.1, 64 source files in
CIMUtil and 14 in CIMToolPlugin also import Apache Jena (`com.hp.hpl.jena`)
directly, for example `ModelValidator` (`createInfModel`), `ProfileValidator`
(`TransitiveReasoner`), `SchemaGenerator` and `CLIProfileTransformer`.

### Design Rationale

The Kena API (`au.com.langdale.kena`) is a deliberate simplification of the Apache
Jena API. Key design decisions:

- `OntModel` is **not** a subclass of `com.hp.hpl.jena.ontology.OntModel` - it wraps a Jena `Graph` directly and exposes only the operations CIMTool needs.
- All iterators (`ResIterator`, `NodeIterator`) are typed Java iterators rather than Jena's `ExtendedIterator`, making them simpler to compose with the `filters/` package.
- `Resource`, `Property`, and `OntResource` are thin typed wrappers over Jena's `Node` and `FrontsNode` - they provide a stable API that does not change if Jena is upgraded.
- `OntResource` holds no cached state. Every property access (`hasProperty`, `getLabel`, `getDomain`, `getRange`) issues a fresh `graph.find()` or `graph.contains()` directly against the underlying `Graph`.

This design keeps Jena's API out of most of the code that works with the CIM
model. Because CIMUtil and CIMToolPlugin also call Jena directly, upgrading
Apache Jena is not confined to Kena's implementation.

### Key Classes

**`ModelFactory`**: Factory methods for creating `OntModel` instances.
`createMem()` produces a plain in-memory graph. `createTransInf()` wraps the
graph in a Jena `TransitiveReasoner` `InfGraph` for rdfs:subClassOf /
rdfs:subPropertyOf transitive closure queries.

**`OntModel`**: The central graph model. Wraps a Jena `Graph` directly. All query
methods (`listSubjectsWithProperty`, `listObjectsOfProperty`, etc.) delegate to
`graph.find()` and compose the results through the `filters/` package to produce
typed `OntResource` iterators.

**`OntResource` / `Resource` / `Property`**: Typed wrappers over Jena `Node`.
`OntResource` carries a reference to its owning `OntModel` so it can issue
property access queries back against the graph.

**`Composition`**: Graph composition utilities. `merge(a, b)` creates a
`MultiUnion` of both graphs' raw underlying `Graph` instances (recursively
decomposing any existing `InfGraph` or `MultiUnion` layers to prevent hierarchy
growth) and wraps the result in a `TransitiveReasoner`. `simpleMerge()` does the
same without the inferencer.

**`IO`**: RDF serialization and deserialization. `read()` has two paths: the custom
`RDFParser` / `GraphInjector` path for `RDF_XML_WITH_NODEIDS` syntax (which
preserves blank node identifiers for split model I/O), and the standard Jena
delegation path for all other syntaxes (Turtle, RDF/XML, N3).

**`filters/` package**: Iterator filter implementations that sit between raw Jena
`Triple` iterators and typed `OntResource` iterators. `Subjects` / `Objects`
extract the subject or object `Node` from each `Triple`. `UniqueSubjects` /
`UniqueObjects` additionally de-duplicate via a `HashSet`. `Wrapper` is the
final filter that converts `Node` instances into bound `OntResource` instances
by calling `model.createResource(node)`.

### Jena Patches

The `com/hp/hpl/jena/` source files in Kena's `src/` directory are targeted
patches to specific Jena internal classes. PDE compiles these into `kena.jar`,
which takes precedence over the vendored `jena-2.6.3.jar` on the classpath. They
fix specific bugs and add behaviour - including RDF reification support and quoted
statement handling - not available in the vendored Jena version.

> **Tip:** Right-click the diagram and select **Open image in new tab** to view it
> at full size with browser zoom support.

![Kena Jena Adapters Sequence Diagram](readme-images/CIMUtil_Kena_Jena_Adapters_Sequence_Diagram.svg)
