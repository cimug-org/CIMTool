# Release Notes
This section contains CIMTool release notes and can be used for quick reference of what has changed in each version. Note that these notes are the same
as those available on GitHub [here](https://github.com/cimug-org/CIMTool/releases), but contain more versions since this log pre-dates 
GitHub being the version control system for CIMTool.

### Release 2.4.0 [TBD]

Enhancement [Issue #382](https://github.com/cimug-org/CIMTool/issues/382):
When an XMI schema is imported with the **Import Schema** or **New Project** wizard, an annotation file (`.annotation`) with the same name beside it is now copied into the project's `Schema` folder along with it, and a re-import replaces the project's copy. If the XMI file name contains spaces, they are replaced with underscores in both file names, so the two still match. Annotation files are no longer read for Enterprise Architect project files (`.eap`, `.eapx`, `.qea`, `.qeax`), in **CIMTool** or in `cimtool-cli`; assign an EA project file's namespaces in the model, with `baseuri` tagged values or a `.namespaces` file. The example annotation file now uses the relative package prefix `@prefix package: <#Package_> .`, which works whatever the schema's default namespace is.

Enhancement [Issue #405](https://github.com/cimug-org/CIMTool/issues/405):
Generated **PlantUML** files (`.puml`) now open in the **Text Editor** by default. They previously opened in the **PlantUML Editor (Asciidoctor)**, which drew the diagram a second time beside the **PlantUML Svg** view, using an older **PlantUML** release, and could raise a Windows Firewall prompt on a new installation. The other editor is still available for a file through **Open With**. A default set for all `.puml` files under **File Associations** in the preferences does not survive a restart.

Enhancement [Issue #411](https://github.com/cimug-org/CIMTool/issues/411):
The **CIMTool** preference and property pages now follow one hierarchy of three levels: workspace, project and file. A project's **Properties > CIMTool** page holds the project's settings, and a new **PlantUML Builder Preferences** page beneath it holds the project's **PlantUML** builder preferences. Profiles (`.owl`) and generated **PlantUML** (`.puml`) files have the same **PlantUML Builder Preferences** page for settings of their own, and their **CIMTool** page now shows the file's location. A builder preference that a file does not set now takes the project's value before the workspace value, in the desktop builders and in `cimtool-cli` alike. A project or file stores only the values that differ from what it would inherit, so it keeps following later changes at a higher level, and **Restore Defaults** on a project or file page returns each value to the inherited one. The workspace **CIMTool** page adds the default mapping namespace and label, and the **PlantUML Builder Preferences** pages add an **Errors Color**. Reading a setting no longer writes it into `.cimtool-settings`, and a project's **Diagram Style** moves from `.cimtool-settings` into `.builder-preferences` when the project is first used with this release. The filter in the Preferences and Properties dialogs now finds the **CIMTool** pages by the settings they hold, such as spacing, theme or mapping. `cimtool-cli` now reads the workspace preferences that **CIMTool** exports into `.cimtool-global-preferences`; it previously ignored them and used the built-in defaults.

Enhancement [Issue #424](https://github.com/cimug-org/CIMTool/issues/424):
The `simple-owl`, `simple-flat-owl` and `legacy-rdfs` builders and their `-augmented` variants now declare the prefixes of the schema's `*.namespace-prefixes` file in place of generated prefixes such as `j.0`, in both **CIMTool** and `cimtool-cli`.

Defect [Issue #322](https://github.com/cimug-org/CIMTool/issues/322):
The **Import Profile** and **New Profile** wizards could fail with the error "Attempted to beginRule: ..., does not match outer scope rule: ..." when the project's schema had not yet been loaded, and the profile was not created. The wizards now complete whether or not the schema has been loaded.

Defect [Issue #381](https://github.com/cimug-org/CIMTool/issues/381):
With a stereotype-to-namespace mappings file (`.namespaces`), an extension package could be given the schema's default namespace when the mapped stereotype was on a package more than one level above it, although its classes were given the right namespace. Such packages now take the namespace of the nearest package above them that has a mapped stereotype. In the CGMES 3.1 model, this corrects the URIs of 24 packages. The URIs of classes, attributes and associations do not change, but generated output that includes package URIs can.

Defect [Issue #387](https://github.com/cimug-org/CIMTool/issues/387):
When a profile referred to classes that the project's schema no longer defines, for example after a schema change, the real-time preview failed and several builders failed or never finished. All builders now complete on such a profile, and the missing classes are still reported in the profile's `.repair` file. A profile whose classes name each other as superclasses in a circle no longer stops the builders either, and is reported in the `.repair` file with a repair. In the profile XML passed to the XSLT builders, a class missing from the schema now keeps the URI the profile gives it rather than `owl:Thing`, and a new `unresolved` attribute, `true` or `false`, accompanies every `baseClass`, so that custom builders can recognize it.

Defect [Issue #391](https://github.com/cimug-org/CIMTool/issues/391):
Profile XML no longer has an empty `ontologyURI` when a project's schema files declare more than one ontology. Each project now has one base CIM schema, recorded per file and chosen in the **Import Schema** wizard, on a schema file's **Properties** page or with a **Quick Fix** on the problem marker. A base schema file may declare several ontology headers when exactly one of them is imported by none of the others, so a merged schema exported by **CIMTool** can be used as another project's base. A project from an earlier release with several schema files and no Enterprise Architect project file shows a "No base CIM schema is identified" error until a base is chosen once.

Defect [Issue #394](https://github.com/cimug-org/CIMTool/issues/394):
`cimtool-cli` read only the XMI and Enterprise Architect project files listed in `.cimtool-settings`, so its output could differ from **CIMTool**'s, or the run could stop with an error. It now finds the schema files in the project's `Schema` folder, as **CIMTool** does, and also reads OWL (`.owl`), N3 (`.n3`) and schema mapping (`.mapping-owl`, `.mapping-ttl`) files. It does not read Ecore files, and prints a warning for each one. In both tools, only schema files directly in the `Schema` folder are now merged. **CIMTool** previously also merged files in its subfolders and some other files, such as an exported `.merged-owl`. A project that keeps schema files in a subfolder of `Schema` should move them into `Schema` itself.

Defect [Issue #408](https://github.com/cimug-org/CIMTool/issues/408):
The **CIMTool Browsing** perspective showed an empty area in place of the **Project Explorer** and **Properties** views, and a profile opened from it appeared in a very narrow editor. The two views are shown again on the left, with the **Project Model** and **Documentation** views on the right, and a profile's editor opens between them at a usable width. In a workspace that has already used the perspective, choose **Window > Perspective > Reset Perspective...** to get the corrected layout.

Defect [Issue #409](https://github.com/cimug-org/CIMTool/issues/409):
Removing the CIM nature from a project with **Add/Remove CIM Nature** left **CIMTool**'s builder listed in the project's `.project` file. The entry is now removed along with the nature.

Defect [Issue #410](https://github.com/cimug-org/CIMTool/issues/410):
Saving a schema mapping file (`.mapping-owl` or `.mapping-ttl`) updated the project's views but did not rebuild the profiles' generated artifacts or the merged schema output (`.merged-owl`), which stayed out of date until something else forced a rebuild. Changing, adding or removing a mapping file now rebuilds them, as a change to any other schema file does.

Defect [Issue #412](https://github.com/cimug-org/CIMTool/issues/412):
The project list in the **CIMTool** wizards offered every open project in the workspace, including projects that are not **CIMTool** projects, such as a plain Java project. The list now offers only open **CIMTool** projects, and a wizard opened from a resource in another project starts with no project selected.

Defect [Issue #416](https://github.com/cimug-org/CIMTool/issues/416):
Selecting one of several **CIMTool** wizards in the "Import", "New" or "Export" dialog left the dialog's header blank. Every **CIMTool** wizard now shows a one-line description of what it does.

Defect [Issue #417](https://github.com/cimug-org/CIMTool/issues/417):
Radio buttons in **CIMTool**'s wizards, such as the namespace choices in the "Import Schema" dialog, could lose their circles when the Alt key was pressed, for example to take a screenshot, until the mouse passed over them. They now stay drawn. The footnote in the "Import Schema" and "Import Schema from Registry" dialogs now names the correct menu, **Window > Preferences > CIMTool**. This also resolves [Issue #418](https://github.com/cimug-org/CIMTool/issues/418).

Defect [Issue #421](https://github.com/cimug-org/CIMTool/issues/421):
`cimtool-cli` now applies the schema's `*.namespace-prefixes` file to profiles in the same way as **CIMTool**, so the AsciiDoc builders label extension attributes, classes and associations with their namespace prefixes, and the same inputs give the same output in both tools.

Defect [Issue #422](https://github.com/cimug-org/CIMTool/issues/422):
`cimtool-cli`'s `ttl` builder now binds the empty prefix to the profile's namespace, as **CIMTool** does, so profile classes and properties are written as `:Name` and the same inputs give the same output in both tools.

Defect [Issue #423](https://github.com/cimug-org/CIMTool/issues/423):
`cimtool-cli` now writes the output of the `simple-owl`, `simple-flat-owl` and `legacy-rdfs` builders and their `-augmented` variants as **CIMTool** does, declaring an `xml:base` so that their URIs no longer resolve against the output file's location, and with the XML declaration and the project's copyright.

Defect [Issue #427](https://github.com/cimug-org/CIMTool/issues/427):
The AsciiDoc builders no longer write a stray `##` before every member of the schema's own namespace when the project's `*.namespace-prefixes` file binds a prefix to it, such as `cim=`.

Defect [Issue #445](https://github.com/cimug-org/CIMTool/issues/445):
When a package was exported from Enterprise Architect as XMI, **CIMTool** ignored a `baseuri` tagged value on the exported package itself, so the contents of the package were given the namespace chosen at import. The `baseuri` now applies to everything in the package that has no `baseuri` of its own, as it does when the same model is imported as an Enterprise Architect project file. Re-importing such an XMI file can therefore change the URIs of its classes, attributes and associations.

Defect [Issue #450](https://github.com/cimug-org/CIMTool/issues/450):
When a project's schema was an `.eap` file in the Jet 3.5 format, every non-ASCII character in the descriptions read from it, such as `²`, the degree sign, the micro sign and typographic quotation marks, was replaced by the Unicode replacement character (U+FFFD) in the profile's generated artifacts. **CIMTool** and `cimtool-cli` now read the text of these files as Windows-1252, so descriptions appear as they are stored in the model. A model saved under a different code page can be read by setting the Java system property `com.healthmarketscience.jackcess.charset.VERSION_3` to that character set.

Defect [Issue #451](https://github.com/cimug-org/CIMTool/issues/451):
The `rdfs-2020` builder wrote the wrong `rdf:type` for some enumeration literals. A literal whose name, preceded by a dot, also occurs in the namespace was given a truncated type, so `UnitMultiplier.c` in `http://iec.ch/TC57/CIM100#` was typed `http://iec`. A literal that an extension adds to an existing enumeration was typed in the extension's namespace, naming an enumeration that does not exist. Every enumeration literal is now given the enumeration that owns it as its type.

Defect [Issue #452](https://github.com/cimug-org/CIMTool/issues/452):
One artifact that could not be generated ended the build of its project, leaving every later artifact out of date, and after an upgrade caused the whole project to be regenerated, and the same error logged, at every start. **CIMTool** now generates every artifact that can be generated and reports each one that cannot, once, with its cause. A project is marked as regenerated once every artifact has been attempted. When a builder's stylesheet cannot be found, the error names the builder.

Defect [Issue #458](https://github.com/cimug-org/CIMTool/issues/458):
The **Repair and Reorganize** options copied the stereotypes of attributes and associations onto the profile classes they refer to, so that an enumeration, for example, was also given «Attribute». The `simple-owl`, `simple-flat-owl` and `legacy-rdfs` builders and their `-augmented` variants did the same in their output. A profile class is now given only stereotypes of its own, and reorganizing a profile again removes those that an earlier reorganization left behind.

Defect [Issue #459](https://github.com/cimug-org/CIMTool/issues/459):
The two **Repair and Reorganize** options that deal with cardinalities did not apply them in every case. The option that overrides them now sets both the minimum and the maximum of every attribute and association to the schema's values. It previously left some of the profile's values in place, such as a minimum of 1 on a property that is optional in the schema. The option that keeps the profile's cardinalities now also keeps the minimum and maximum set on an attribute that can have more than one value. Where the schema records no cardinality, the profile's value is kept and a warning is logged.

Defect [Issue #462](https://github.com/cimug-org/CIMTool/issues/462):
The **Stereotypes** tab offered stereotypes on elements they do not apply to, such as «ByReference» on attributes, and the wrong ones for reorganized associations and anonymous classes. **CIMTool** now offers each stereotype only on the kind of element it applies to, deciding whether a property is an attribute or an association from the schema, so profiles written by any release are handled alike. Stereotypes that come from the schema, or that the schema import acts on, are shown as [Not Modifiable], and a stereotype an earlier release left where it does not belong can still be cleared. «ByReference» now applies to associations only, on the **Stereotypes** tab, for the **By Reference** checkbox on the **Restriction** tab, for the **Add/Remove** option, and for the **Repair and Reorganize** option, now labelled **Stereotype all associations as By Reference**, which also removes a «ByReference» left on an attribute. An attribute still carrying «ByReference» no longer shows the Reference icon, and the legacy RDFS builder no longer writes it. «Preserve» can be set only on associations and «XSDelement» only on attributes. «CodeList» set on an attribute's local anonymous enumeration is now carried onto the attribute in the profile XML, the XSD builders write an attribute restricted to such an enumeration and stereotyped «XSDattribute» as an `xs:attribute`, and `xsd-part100-ed2` writes its `xs:import` statements in the corrected order.

Defect [Issue #467](https://github.com/cimug-org/CIMTool/issues/467):
Importing a schema file whose name contains spaces recorded the namespace entered in the wizard under the original name, while the file was stored with underscores in place of the spaces, so the stored file was read in the workspace default namespace. **CIMTool** now records the namespace for the file as it is stored. In a project already affected, re-import the schema file to correct it.

Defect [Issue #480](https://github.com/cimug-org/CIMTool/issues/480):
When a schema file already in the project is re-imported with the **Import Schema** wizard, the **Namespace URI** field now starts at that file's recorded namespace rather than the **Schema Namespace** preference, so finishing the wizard without changing it no longer replaces the file's namespace.


### Release 2.3.1 [09-Nov-2026]

!!! warning "Windows ZIP repackaged 04-Dec-2026"

    The Windows ZIP first published with this release on 10-Nov-2026 was missing the bundled Java runtime, so **CIMTool** could fail to start unless a suitable Java was already installed on the computer. The corrected ZIP is published as [Release 2.3.1-r2](https://github.com/cimug-org/CIMTool/releases/tag/2.3.1-r2), because a published release's files cannot be replaced. **CIMTool** itself is unchanged and still reports version 2.3.1, and `cimtool-cli.jar` is the same file. If you downloaded 2.3.1 before 04-Dec-2026, please [download it again](download-latest.md). The repackaged ZIP's SHA-256 checksum is `b23aea719c3b7b47ca7286c38b4813b307b3297a559d3b28fa5567376c8ba47a`.

**CIMTool 2.3.1** is a patch release with defect fixes, a security fix, enhancements to copyright notices and AsciiDoc documentation generation, and the automatic regeneration of profile artifacts after an upgrade.

Enhancement [Issue #272](https://github.com/cimug-org/CIMTool/issues/272):
The SQL builders (`sql` and `sql-rdfs-ansi92`) and the `html` builder now include the project's copyright notice. The SQL builders begin the generated `.sql` file with the project's multi-line copyright template as SQL comments, and the `html` builder ends the page with the single-line copyright template as a footer. Projects without copyright templates produce the same output as before.

Enhancement [Issue #291](https://github.com/cimug-org/CIMTool/issues/291):
The eight **AsciiDoc** builders now reference their **PlantUML** diagrams through the `{profilesdir}` attribute (for example `plantuml::{profilesdir}/MyProfile.rdfs-t2b.puml[...]`) rather than through a `./Profiles/...` path fixed relative to the project root, so generated articles and fragments can be included from documents anywhere in a project. **CIMTool** maintains a `Profiles/.asciidoctorconfig.adoc` file defining `:profilesdir: {asciidoctorconfigdir}`, so generated documents also render on their own in the AsciiDoc editor. The file is created when a project is created or imported and whenever an AsciiDoc builder runs, and an existing `profilesdir` definition in it is never changed. Each generated document falls back to `{docdir}/Profiles` when `profilesdir` is not defined, so existing master documents continue to work. See [Using CIMTool Documentation Features](how-to/using-cimtool-documentation-features.md#configuration-files).

Enhancement [Issue #310](https://github.com/cimug-org/CIMTool/issues/310):
When a new **CIMTool** release opens a workspace last built by an earlier release, **CIMTool** now regenerates each project's profile artifacts once, so the builder improvements in the new release reach existing projects without a manual rebuild. Regeneration runs in a background job at startup, and also when a project is opened, added or imported later. It re-runs only the builders enabled on each profile and does not rebuild the schema. The release that last regenerated a project is recorded in the workspace rather than in the project, so a project shared through Git is regenerated in each workspace that opens it.

Security [Issue #311](https://github.com/cimug-org/CIMTool/issues/311):
`cimtool-cli.jar` resolved relative `xsl:include`, `xsl:import` and `document()` references in a custom `--xslt` stylesheet against the URI `http://langdale.com.au/2005/xsdgen` rather than against the stylesheet's own folder. The CLI therefore attempted outbound network access to resolve them, a concern in the air-gapped and proxy-restricted environments common at utilities, and the transform failed. Relative references now resolve against the stylesheet file, with no network access. The bundled builders were not affected.

Defect [Issue #287](https://github.com/cimug-org/CIMTool/issues/287):
`cimtool-cli.jar` generated unusable output with the `sql` and `sql-rdfs-ansi92` builders, wrapping the SQL statements in `<item>` XML tags, and ignored the copyright templates configured in the project. Both are corrected, and a project's copyright templates are now used automatically. The CLI's option rules are also stricter: a custom `--xslt` stylesheet that matches no bundled builder requires `--type` and `--output-ext`, and copyright template files must be supplied as a pair. The new `--copyright-none` option generates artifacts without a copyright. Pipeline scripts written for 2.3.0 should be reviewed against [Changes in 2.3.1](schemaops/cimtool-cli.md#changes-in-231).

Defect [Issue #288](https://github.com/cimug-org/CIMTool/issues/288):
Leading whitespace authored on the **"Documentation"** tab, such as the indentation of the lines of a `[source,python]` listing, was stripped from generated `.adoc` artifacts by the indentation post-processing stage, so every line rendered flush left. The AsciiDoc builders now use a post-processing stage that indents the generated document while preserving the whitespace authored on the **"Documentation"** tab.

Defect [Issue #292](https://github.com/cimug-org/CIMTool/issues/292):
**CIMTool** could fail to launch in a fresh environment because of two problems in how builder stylesheets were loaded. Stylesheets were compiled with `http://langdale.com.au/2005/xsdgen` as their base URI, which caused a network fetch to a domain that does not exist. An installation or workspace path containing spaces caused a `URISyntaxException` that prevented the builders configuration and the logging configuration files from being created. Stylesheets are now loaded without network access, and paths containing spaces are supported.

Defect [Issue #297](https://github.com/cimug-org/CIMTool/issues/297):
With **CIMTool** installed in a folder whose path contains spaces, the real-time preview diagram was never shown and many builders, including the RDFS builders, produced no output. This is corrected by the path handling fixed for [Issue #292](https://github.com/cimug-org/CIMTool/issues/292).

Defect [Issue #314](https://github.com/cimug-org/CIMTool/issues/314):
A build could fail with a `ClassCastException` in `ProfileSerializer` when it ran on a thread whose context class loader cannot see the Saxon XSLT library bundled with **CIMTool**, and the remaining artifacts of that build were not produced. The failure was seen in the test environment and could occur when **CIMTool** is installed into a larger Eclipse installation. `ProfileSerializer` now creates Saxon directly.

Defect [Issue #318](https://github.com/cimug-org/CIMTool/issues/318):
The `linkml` and `apache-avro-schema-beta` builders failed with an XPath error, producing no output, when the project's schema was imported with **During import merge shadow/mixin extensions into the CIM classes that inherit from them** unchecked, because a shadow class then remains a second parent of the class it extends. Both builders now handle a class with more than one parent.

Defect [Issue #334](https://github.com/cimug-org/CIMTool/issues/334):
The six **PlantUML** builders failed with an XPath error, producing no diagram, when a profile class had more than one parent class, as happens when the schema is imported with the shadow/mixin merge option unchecked. Users then saw exceptions and error dialogs while the real-time preview was built. The builders now handle more than one parent, and the JSON and XSD **PlantUML** builders draw an inheritance arrow to each parent, as the RDFS builders already did.

Defect [Issue #335](https://github.com/cimug-org/CIMTool/issues/335):
The documentation builders (the eight **AsciiDoc** builders and `profile-doc-rtf`) showed **CIMTool**'s internal stereotypes, such as `compositeOf`, `aggregateOf` and `hideondiagrams`, beside attribute and association names as though they had been authored in the model. These stereotypes are now left out, as they already were for classes.

Defect [Issue #339](https://github.com/cimug-org/CIMTool/issues/339):
A project's `.cimtool-global-preferences` file holds the **CIMTool** workspace preferences that `cimtool-cli` uses, so that the CLI generates the same output as the desktop application. **CIMTool** refreshed the file when a project was opened or imported, or when changes were applied on the preference pages, but not for projects that were already open when **CIMTool** started, so such a project could keep the preferences of another workspace. The file is now refreshed for every open project when **CIMTool** starts, and is written only when its content changes, so an up-to-date file is left untouched.

Defect [Issue #354](https://github.com/cimug-org/CIMTool/issues/354):
On Windows, a custom builder that was imported and then removed in the same session could leave its `.xsl` file in **CIMTool**'s configuration area until **CIMTool** was restarted, because **CIMTool** did not close the files it wrote and read there when setting up, importing and removing builders. These files are now always closed, so removing a builder deletes its `.xsl` file.

Cleanup [Issue #319](https://github.com/cimug-org/CIMTool/issues/319):
The `rdfs-501ed2-beta` builder, which generated an RDFS schema targeting a draft of IEC 61970-501 Ed 2.0, has been removed.


### Release 2.3.0 [08-Jun-2026]

**CIMTool 2.3.0** is a release with significant enhancements focused on documentation generation, usability enhancements, real-time preview, diagram customization, enhanced profiling capabilities, and important defect fixes.

Enhancement [Issue #24](https://github.com/cimug-org/CIMTool/issues/24):
Eight new **AsciiDoc** builders have been introduced to provide flexible documentation generation options. These builders support both standalone article documents and inline content for integration into larger documentation systems, with variants for RDFS, XSD, and JSON schema types, and options to include or exclude profile mapping columns.

| Builder Name | Document Type | Schema Type | Mappings Column | Description |
|---|---|---|---|---|
| adoc-article-rdfs.xsl | Standalone | RDFS | No | Generates a complete AsciiDoc article document for RDFS profiles without mapping information |
| adoc-article-rdfs-mappings.xsl | Standalone | RDFS | Yes | Generates a complete AsciiDoc article document for RDFS profiles with mapping information |
| adoc-article-xsd.xsl | Standalone | XSD | No | Generates a complete AsciiDoc article document for XSD profiles without mapping information |
| adoc-article-json.xsl | Standalone | JSON | No | Generates a complete AsciiDoc article document for JSON Schema profiles without mapping information |
| adoc-inline-rdfs.xsl | Inline | RDFS | No | Generates inline AsciiDoc content for RDFS profiles to be included in larger documents |
| adoc-inline-rdfs-mappings.xsl | Inline | RDFS | Yes | Generates inline AsciiDoc content for RDFS profiles with mapping information |
| adoc-inline-xsd.xsl | Inline | XSD | No | Generates inline AsciiDoc content for XSD profiles to be included in larger documents |
| adoc-inline-json.xsl | Inline | JSON | No | Generates inline AsciiDoc content for JSON Schema profiles to be included in larger documents |

Enhancement [Issue #172](https://github.com/cimug-org/CIMTool/issues/172):
**CIMTool** now provides user-configurable preferences for **PlantUML** diagram generation through the Preferences dialog. Users can customize layout direction (left-to-right or top-to-bottom), control relationship label positioning, and configure various visual aspects of generated UML class diagrams. These preferences apply globally to all **PlantUML** diagram builders, giving users fine-grained control over diagram appearance while maintaining consistency across profile documentation.

Enhancement [Issue #173](https://github.com/cimug-org/CIMTool/issues/173):
**CIMTool's** user interface now features intelligent Dark Mode support with dynamic font color selection. The system analyzes the relative luminance of background colors and automatically selects appropriate foreground colors (black or white) to ensure optimal readability. This enhancement applies throughout the application, providing a comfortable viewing experience in both light and dark theme configurations without compromising text legibility.

Enhancement [Issue #176](https://github.com/cimug-org/CIMTool/issues/176):
Two new **PlantUML** builders have been introduced specifically for XSD profiles: `puml-xsd-l2r.xsl` (left-to-right layout) and `puml-xsd-t2b.xsl` (top-to-bottom layout). The original **PlantUML** builders (previously named `puml-l2r.xsl` and `puml-t2b.xsl`) have been renamed to `puml-rdfs-l2r.xsl` and `puml-rdfs-t2b.xsl` to clarify their purpose for RDFS profiles. Together these builders enable comprehensive diagram generation for both RDFS and XSD profile types, supporting visualization needs across different schema formats.

Enhancement [Issue #184](https://github.com/cimug-org/CIMTool/issues/184):
The **AsciiDoctor Eclipse Plugin** has been added to **CIMTool**, providing syntax highlighting, live preview, and editing capabilities for AsciiDoc documents. This integration streamlines the workflow for users creating profile documentation, allowing them to edit generated AsciiDoc content directly within **CIMTool** without switching to external editors. The editor supports standard AsciiDoc features and enhances the overall documentation development experience.

Enhancement [Issue #185](https://github.com/cimug-org/CIMTool/issues/185):
**Pandoc** has been embedded within **CIMTool**.  This addition was architectural prep for future features for generating Word documents from AsciiDoc documents (using the intermediary DocBook5 format.

Enhancement [Issue #188](https://github.com/cimug-org/CIMTool/issues/188):
The **CIMantic Graphs** builders (`cimantic-graphs.xsl` and `cimantic-graphs-init.xsl`) have been updated with the latest changes provided by **PNNL**, adding support for `Identity.identifier`.

Enhancement [Issue #195](https://github.com/cimug-org/CIMTool/issues/195):
The artefact builders have been decoupled from the Eclipse desktop application so they can be run standalone and maintained independently. A new command-line interface, **cimtool-cli**, packages the **CIMTool** transform engine into a self-contained executable JAR that runs profile transformations and generates artefacts headlessly, without launching the Eclipse workbench, enabling **CIMTool** builders to be incorporated into automated and continuous-integration pipelines.

Enhancement [Issue #202](https://github.com/cimug-org/CIMTool/issues/202):
A new C# Entity Framework builder (`csharp-ef-rdfs.xsl`) has been added to **CIMTool's** builder library. This builder generates C# entity classes for Microsoft's Entity Framework Core, an open-source object-relational mapper (ORM) for .NET that lets developers work with a database through C# objects rather than writing raw SQL. Entity relationships and constraints are configured using the Entity Framework Core **Fluent API**, giving precise control over table mappings, foreign keys, and cascade behaviours, and the generated classes support LINQ-based querying of CIM profile instances.

Enhancement [Issue #203](https://github.com/cimug-org/CIMTool/issues/203):
**CIMTool** now supports per-diagram **PlantUML** configuration overrides through `.pumlconfig` files. While global preferences control default diagram generation behavior, users can place diagram-specific configuration files in the same directory as the profile to override settings for individual diagrams. This allows fine-tuned control over layout, styling, and rendering options on a per-diagram basis, supporting complex documentation scenarios where different diagrams require different visual treatments.

Enhancement [Issue #204](https://github.com/cimug-org/CIMTool/issues/204):
**CIMTool** now supports shadow class (also called "mix-in") extensions when profiling directly from Enterprise Architect project files (`.eap`, `.qea`, `.qeax`). Shadow classes are a lightweight EA extension mechanism that lets modelers add attributes to existing classes without modifying the original class definition. **CIMTool** now recognizes these extensions during profiling and includes them according to the profile's configuration, enabling extension-modeling workflows where organizations can layer additional attributes onto standard CIM classes while maintaining clear separation between normative and extended content.

Enhancement [Issue #207](https://github.com/cimug-org/CIMTool/issues/207):
The intermediary XML format that **CIMTool** generates as input to its XSLT builders has been enhanced with `PrimitiveType` and `CompoundType` elements, providing richer semantic information about CIM datatypes. Builders, including custom user-defined XSLT builders, can now distinguish simple primitives (such as String or Integer) from compound types (such as EmailAddress), enabling more accurate, type-aware code generation and documentation.

Enhancement [Issue #217](https://github.com/cimug-org/CIMTool/issues/217):
The SQL builder (`sql.xsl`) has been significantly enhanced to support `<<Compound>>` types with dedicated tables and proper foreign key relationships. When generating database schemas, the builder now creates separate tables for compound types (such as ActivePower, Voltage, etc.) and establishes foreign key constraints from classes that use these compounds. For example, a class with an ActivePower attribute will have a foreign key to the ActivePower compound table. Additionally, foreign key indexes are automatically generated to optimize query performance. This enhancement enables full relational database representation of CIM profiles with proper normalization of compound types.

Example SQL DDL for compound type:
```sql
CREATE TABLE "TelephoneNumber"
(
    "id" VARCHAR(36) PRIMARY KEY,
    "areaCode" VARCHAR(255),
    "cityCode" VARCHAR(255),
    "countryCode" VARCHAR(255),
    "dialOut" VARCHAR(255),
    "extension" VARCHAR(255),
    "internationalPrefix" VARCHAR(255),
    "ituPhone" VARCHAR(255),
    "localNumber" VARCHAR(255)
);

CREATE INDEX "idx_TelephoneNumber_id" ON "TelephoneNumber"("id");
```

Enhancement [Issue #220](https://github.com/cimug-org/CIMTool/issues/220):
**CIMTool** previously relied solely on UML `baseuri` tagged values to specify namespaces for extensions, while **CimConteXtor/CimSyntaxGen** used stereotype-based namespace mappings. To improve alignment between profiling tools, **CIMTool** now supports `*.namespaces` mapping files that associate UML stereotypes with namespaces. When present in the `../Schema` directory (e.g., `CDPSM-68968-13-ed2.namespaces`), these files override `baseuri` tagged values and apply namespace precedence rules for packages, classes, attributes, and associations. This functionality brings **CIMTool** into closer alignment with **CimConteXtor/CimSyntaxGen** and supports industry conventions for modeling CIM extensions.

Enhancement [Issue #221](https://github.com/cimug-org/CIMTool/issues/221):
**CIMTool** now includes self-healing capabilities during schema import that automatically detect and correct common modeling issues. When importing schemas, the system identifies problems such as missing stereotypes, incorrect multiplicities, malformed associations, and other structural issues that could prevent proper profile generation. Rather than failing the import or generating invalid profiles, **CIMTool** applies corrective transformations to normalize the schema, logs the corrections made, and proceeds with import. This feature significantly improves usability when working with schemas from various sources and reduces the manual cleanup effort required before profiling.

Enhancement [Issue #223](https://github.com/cimug-org/CIMTool/issues/223):
The "Add/Remove" tab in **CIMTool** has been enhanced with two new bulk operation checkboxes. The first allows users to add associations from both source and target sides concurrently, addressing long-standing requests from users who generate source code requiring both association end definitions. The second checkbox enables setting selected associations to 'By Reference' without navigating to the "Restrictions" tab for each association individually. These enhancements significantly reduce the number of mouse clicks required when building profiles and improve overall profiling efficiency.

Enhancement [Issue #225](https://github.com/cimug-org/CIMTool/issues/225):
**CIMTool** now integrates the [Easy Rules](https://github.com/j-easy/easy-rules) engine to provide a structured, scalable approach for enforcing modeling standards defined in the [CIM Modeling Guide](https://cim-mg.ucaiug.io/latest/). Rather than embedding validation logic as hardcoded checks throughout the codebase, the rules engine externalizes validation policies into modular, maintainable components. Easy Rules' lightweight, annotation-based API supports multiple rule expression formats (Java annotations, MVEL, JEXL, SpEL) and enables rule composition with priorities and conditions. This integration allows domain experts to define or modify validation rules without deep code changes, providing flexibility as CIM standards evolve.

Enhancement [Issue #243](https://github.com/cimug-org/CIMTool/issues/243):
**CIMTool's** user interface constraints for property cardinalities have been relaxed to support more flexible profiling scenarios. The UI previously enforced strict cardinality patterns, but now allows users to specify cardinalities such as 0..n, 1..n, and other patterns required for advanced profiling use cases. This enhancement accommodates modeling scenarios where variable cardinalities are essential, particularly when profiling for code generation frameworks that need flexible collection handling or when modeling optional repeated elements.

Enhancement [Issue #246](https://github.com/cimug-org/CIMTool/issues/246):
**CIMTool** now supports profiling `<<Compound>>` classes as anonymous inner type definitions, similar to existing enumeration support. Additionally, compounds can now be duplicated when the "Allow multiple profiles per class" checkbox is enabled. The UI has been updated to display compounds in both the right-hand pane and the multiple profiles panel. The internal XML format now includes a new `a:SimpleCompound` element representing anonymous compound definitions. All relevant builders (including PlantUML XSD builders) have been updated to support this new element type, with corresponding documentation updates to the CIMTool Builders companion site.

Enhancement [Issue #247](https://github.com/cimug-org/CIMTool/issues/247):
**CIMTool** and its XSD schema builders now support generating CIM properties as XSD attributes (in addition to the default XSD elements) and XSD attribute groups. A property can be tagged with the new `XSDattribute` stereotype on the "Stereotypes" tab, enabled for properties whose type is an enumeration or a CIM primitive, to emit it as an XSD attribute, while the new `XSDattributeGroup` stereotype on a class emits its properties as a named XSD attribute group. The `xsd.xsl` and `xsd-part100-ed2.xsl` builders and the XSD **PlantUML** diagram builders have been updated accordingly. This capability was driven by collaboration with **WG 61850** toward automating generation of **IEC 61850-6** SCL XSD schemas.

Enhancement [Issue #250](https://github.com/cimug-org/CIMTool/issues/250):
The XSD and JSON schema builders now support generating **CodeLists** as defined in **IEC 62361-100** (XSD) and **IEC 62361-104** (JSON Schema). A new `CodeList` stereotype, assignable to an enumeration on the "Stereotypes" tab, instructs the `xsd.xsl`, `xsd-part100-ed2.xsl`, `json-schema-draft-07.xsl`, and `json-schema-draft-2020-12.xsl` builders to emit a CodeList in preference to a standard enumeration. The **PlantUML** diagram builders have been updated to visualize CodeList-tagged enumerations.

Enhancement [Issue #252](https://github.com/cimug-org/CIMTool/issues/252):
**CIMTool** now provides a real-time **Profile Preview** that renders a live **PlantUML** class diagram of the OWL profile currently being edited. As changes are made, the preview updates automatically, giving modelers immediate visual feedback on profile structure and relationships. The preview supports pan and zoom and is bundled to work in air-gapped environments without external network access.

Enhancement [Issue #253](https://github.com/cimug-org/CIMTool/issues/253):
**CIMTool's** Windows release binaries are now signed with an Extended Validation (EV) code-signing certificate. EV-signed executables are trusted by Microsoft Windows SmartScreen and satisfy enterprise software-installation policies, eliminating the "unknown publisher" warnings users previously encountered when installing **CIMTool**.

Security [Issue #200](https://github.com/cimug-org/CIMTool/issues/200):
As a proactive security-hardening measure, the vulnerable Apache Log4j 1.2.13 library has been removed from the **Kena** plugin and replaced with the `log4j-over-slf4j` bridge, which routes all legacy Log4j API calls into **CIMTool's** existing SLF4J/Logback logging pipeline. Because no Log4j 1.x implementation remains on the classpath, **CIMTool** is no longer exposed to the known Log4j 1.x vulnerabilities [CVE-2019-17571](https://nvd.nist.gov/vuln/detail/CVE-2019-17571), [CVE-2022-23302](https://nvd.nist.gov/vuln/detail/CVE-2022-23302), [CVE-2022-23303](https://nvd.nist.gov/vuln/detail/CVE-2022-23303), and [CVE-2022-23305](https://nvd.nist.gov/vuln/detail/CVE-2022-23305). This is particularly relevant for utility and critical-infrastructure organizations whose security policies require dependency scanning.

Defect [Issue #170](https://github.com/cimug-org/CIMTool/issues/170):
The `.owl` profile builder was generating non-portable profiles when exporting from **CIMTool** projects using Enterprise Architect schema files (`.eap`, `.qea`, `.qeax`, `.feap`). The issue stemmed from incorrect `ea_guid` generation in the intermediary XML format, where **CIMTool** was generating new random GUIDs rather than using the native EA GUIDs from the source schema. This caused profile elements to have different identifiers than their corresponding schema elements, breaking portability. The fix ensures that when EA project files are used as schemas, **CIMTool** extracts and preserves the native `{EA-GUID}` values, making `.owl` profiles fully portable across projects that share the same EA-based CIM schema.

Defect [Issue #171](https://github.com/cimug-org/CIMTool/issues/171):
The RDFS2020 builder has been updated to generate "unflattened" CIMDatatypes in RDFS schemas. Previously, the builder generated "flattened" representations where value, unit, and multiplier attributes were not explicitly defined within the RDFS. The updated builder now generates the complete, unflattened representation with all compound datatype components properly defined, bringing **CIMTool's** RDFS2020 output into full alignment with **CimConteXtor** and industry standards for representing CIM datatypes in RDFS format.

Defect [Issue #214](https://github.com/cimug-org/CIMTool/issues/214):
**CIMTool** was applying AsciiDoc formatting (headers, bold text, italics) globally across all builders, causing unexpected formatting in non-documentation builders like SQL, Java, and C# generators. This resulted in AsciiDoc markup appearing in generated code and schema files. A new "Documentation" tab has been added to the Profile Summary interface, consolidating all documentation-specific builders in one location. Non-documentation builders no longer process AsciiDoc formatting directives, ensuring clean output for code generation and schema builders while maintaining rich formatting for documentation builders.

Defect [Issue #240](https://github.com/cimug-org/CIMTool/issues/240):
The "Import Schema" dialog's radio button choices for CIM16 (2012), CIM 17 (CIM100), and CIM 18 (CIM101) previously generated Namespace URIs containing references to `iec.ch/TC57`. Following guidance from UCA, these have been replaced with `ucaiug.org` references to properly reflect the community ownership of these specifications. This correction ensures that **CIMTool**-generated artifacts use appropriate namespace URIs aligned with UCAIug governance.

Defect [Issue #241](https://github.com/cimug-org/CIMTool/issues/241):
The SQL builder was generating DDL with inconsistent quoting in CHECK constraints. Column names were quoted (e.g., `"isStrandFill"`), but the same identifiers within CHECK constraint expressions were unquoted, causing PostgreSQL to interpret them as case-insensitive and resulting in errors. The `sql.xsl` builder has been corrected to consistently quote all column references within CHECK constraints, ensuring proper case-sensitive identifier matching across all database systems that support quoted identifiers.

Defect [Issue #244](https://github.com/cimug-org/CIMTool/issues/244):
The `profile-doc-rtf.xsl` Word document builder had two critical issues affecting output quality. First, the builder was consuming carriage return/line feed characters from UML documentation, causing separate paragraphs to concatenate incorrectly in type definitions and table cells. Second, legacy `.eap` and `.xmi` schemas containing non-ASCII symbols (such as the degree symbol °) were not properly encoded, resulting in corrupted documentation. The builder has been corrected to preserve paragraph breaks and properly handle character encoding for all symbols, ensuring accurate documentation generation from any CIM schema version.

Defect [Issue #249](https://github.com/cimug-org/CIMTool/issues/249):
When a base CIM XMI and an extension XMI were imported together, extension attributes and associations added to a base CIM class were incorrectly tagged with the CIM namespace rather than the extension namespace, both in the profile properties shown in **CIMTool** and in generated artefacts such as XSD. (SimpleType definitions were already tagged correctly.) This has been corrected so that all extension elements carry the extension namespace.


### Release 2.2.0 [01-Oct-2024]

**CIMTool 2.2.0** is a minor release with both enhancements and important defect fixes.

Enhancement [Issue #116](https://github.com/cimug-org/CIMTool/issues/116):
With the recent introduction of UUID and URI in CIM18 **CIMTool** was updated to support the new domain types. 

Enhancement [Issue #141](https://github.com/cimug-org/CIMTool/issues/141):
**CIMTool** was updated to support Sparx EA IDs within the intermediary internal XML representation that it generates and makes available for use by custom XSLT transform builders.  This update is related to R&D work being done within the standards community as part of potential use of LinkML as a semantic representation.  As a result the LinkML builder introduced in **CIMTool** 2.1.0 has been updated to include **ea_guid** in its generated output.  This can be used for more direct traceability to the UML elements (classes, attributes, associations, etc.) as natively identified within a Sparx EA UML model.  Note that ongoing work on the **IEC 61970-501 Ed 2.0** draft standard is currently exploring LinkML as a semantics representation for the CIM.

Enhancement [Issue #142](https://github.com/cimug-org/CIMTool/issues/142):
An alpha of a new **CIMTool** builder is introduced that generates IEC 61970-501 Ed 2.0 draft spec RDFS. This is for experimentation purposes only and will be updated across releases to reflect the latest development of Ed 2.0 of the 501 standard.

Enhancement [Issue #143](https://github.com/cimug-org/CIMTool/issues/143):
Introduced in this release is support for the generation of UML class diagrams for graphical representation of your profiles in **CIMTool**. PlantUML is used as the internal representation due to its ability to meet a wide variety of requirements within the CIM and IEC standards community.  Amongst these requirements has included research into leveraging [AsciiDoc](https://asciidoc.org/) for DevOps based standards publication generation.  In addition, [PlantUML](https://en.wikipedia.org/wiki/PlantUML) diagrams can be included in [Draw.io](https://www.drawio.com/) (newly named Diagrams.net) diagrams.  **PlantUML** can easily be integrated into [AsciiDoc](https://asciidoc.org/), [Markdown](https://www.markdownguide.org/), or in online contexts that leverage PlantML plugins to integrate diagrams.. This initial release includes PNG and SVG export capabilities of PlantUML diagrams along with real-time visualization of invalid or incomplete elements in your profile as you build it. Visit the [CIMTool website](https://cimtool.ucaiug.io/) for forthcoming instructional videos on how to utilize new features. The use of PlantUML class diagrams for validating a profile will be included.

![image](https://github.com/user-attachments/assets/894b180a-7080-436c-9d1c-bb9632c3e7cc)

Defect [Issue #154](https://github.com/cimug-org/CIMTool/issues/154):
The **CIMTool** RDFS2020 builder made available in the 2.0.0 release required additional development to both fix areas not in proper alignment with that generated by [CimConteXtor](https://www.cimcontextor.net/index.php/en/products/cimcontextor/cimcontextor). It should be noted that the builder currently generates RDFS2020 schema's with "flattened" CIMDatatypes (i.e. value, unit, multiplier attributes note defined within the generated RDFS). The final development for generating the "unflattened" CIMDatatypes (i.e. that explicitly define value, unit, multiplier, etc.) will be in a future release.

Defect [Issue #156](https://github.com/cimug-org/CIMTool/issues/156):
A post **CIMTool** 2.1.0 release task was to extensively test and address known issues related to profiling custom extensions using the newly supported 64-bit EA 16.x .qea, .qeax, and '.feap' project file types introduced in 2.1.0. This was decided to allow for 2.1.0 to be released to end users that only needed to profile using normative CIM without extensions. The outcome of this effort allows for profiling using a single EA project file (e.g. `.qea` or `.eap`) as your schema via the use of the `baseuri` tagged value for specifying the namespaces for your extensions with the `.eap`/`.qea` project file.  The resulting behavior when profiling using these new schema formats is designed to mirror the same behavior observed when using `baseuri` with multiple `.xmi` files to model extensions.

Enhancement [Issue #155](https://github.com/cimug-org/CIMTool/issues/155):
A new radio button has been added to the namespace list on the "Import Schema" dialog. The option allows selection of the existing namespace schema to be selected when re-importing a new version of the same named schema.  When selected the namespace field auto-populate with the existing namespace. This solves a usability issue for end users who are working against base CIM with custom extensions and who need iteratively to re-import schema changes as their model evolves. It eliminates end users exiting the dialog in order to copy the namespace in the preferences screen to be able to paste a custom namespace into the field.

![image](https://github.com/user-attachments/assets/7bbaae28-17c7-4077-8113-2422ca29a1d0)

NOTE:  This release does not yet address the issues as reported in the 2.0.1 release notes.  Fixes for custom extensions in RDFS XSLT builders is now targeted for the 2.3.0 release.


### Release 2.1.0 [09-Aug-2024]

CIMTool 2.1.0 is a minor release with some useful enhancements and an important defect fix.

Enhancement [Issue #108](https://github.com/cimug-org/CIMTool/issues/108):
**CIMTool** did not yet support the new .qea and .qeax (64-bit) EA project file format introduced in the 64-bit Sparx EA 16.x releases.  This enhancement allows these EA project file types to be imported directly as your CIM schema.

Enhancement [Issue #114](https://github.com/cimug-org/CIMTool/issues/114):
**CIMTool** did not yet support the .eapx and .feap (32-bit) EA project file formats available in the 32-bit Sparx EA 15.x releases. The .feap format is an embedded Firebird database that works across both EA 15.x 32-bit and EA 16.x 64-bit release of the product. This specific type of EA project file is the only file format that can be opened in both 32-bit Sparx EA 15.x and 64-bit EA 16.x releases without conversion.  Note that this enhancement intersects the work identified in [Issue #108](https://github.com/cimug-org/CIMTool/issues/108).

Enhancement [Issue #118](https://github.com/cimug-org/CIMTool/issues/118):
This issues introduces a new builder to generate a [LinkML](https://linkml.io) representation of a CIMTool profile and is useful for a wide variety of downstream processing. The output from this builder can be leverage LinkML's core python toolchain which includes functionality like generators to convert schemas to other modeling languages and data converters and validators for working with data that conforms to LinkML (including RDF, JSON, and TSV). The following offer some useful background as to what LinkML is and how it can be leveraged: [LinkML FAQ](https://linkml.io/linkml/faq/modeling.html) and [LinkML Documentation](https://linkml.io/linkml/)

Enhancement [Issue #133](https://github.com/cimug-org/CIMTool/issues/133):
PNNL has contributed two new XSLT custom builders (see: [cimantic-graphs](https://cimtool-builders.ucaiug.io/custom-builders/cimantic-graphs/builder.html)) that generate python-based code for working with semantic graphs. These have been added as OOTB builders. Thanks to Alex Anderson for his contribution to the CIM community.

Defect [Issue #131](https://github.com/cimug-org/CIMTool/issues/131):
Aggregation relationships between classes were not appearing in either the "Project Model" view or the "Add/Remove" tab in **CIMTool** (only associations and generalizations were visible). Thanks to Walter Concert for catching and reporting the issue.

NOTE:  This release does not yet address the issues as reported in the 2.0.1 release notes.  Fixes for custom extensions in RDFS XSLT builders are now targeted for the 2.2.0 release.

### Release 2.0.1 [12-May-2024]

CIMTool 2.0.1 is a patch release and should be utilized in place of CIMTool 2.0.0 until release 2.1.0 is finalized and made public.

Defect Issue #115:
During development of the CIMTool 2.1.0 release, issues in the generated output of the RDFS XSLT builders introduced in CIMTool 2.0.0 have been identified. Specifically, during the testing of the modeling of extensions for new .qea and .feap EA project files support. In the short term a 2.0.1 patch release must be issued that re-introduced the original builders until the fix is addressed in CIMTool 2.1.0.

### Release 2.0.0 [06-Mar-2024]

CIMTool 2.0.0 is a major release and establishes a new 2.x release line for the next generation of features and functionality within CIMTool.

Enhancement [Issue #91](https://github.com/cimug-org/CIMTool/issues/91):
Migration of CIM Tool from the Eclipse 3.x to the Eclipse 4.x platform (e4) was done. This migration introduces no new functionality but instead addresses the need to re-baseline CIMTool to e4.  This new 2.x release line of CIMTool will serve as the basis for future functionality, enhancements, and roadmap planning.  Initial benefits of this release include:

- CIMTool can now execute using the latest version of Java - i.e. Java 20 
- UI rendering and responsiveness is much faster in the e4 platform when executing large profiling tasks
- Much more significant heap space - 4GB max configured OOTB
- Rebranding (i.e. new icons and splash screen have been introduced to reflect the new 2.0.0 release line)


Defect [Issue #75](https://github.com/cimug-org/CIMTool/issues/75):
This fix addresses a Java memory error when importing and display large ```.xmi``` files.


### Release 1.12.0 [21-Feb-2024]

CIMTool 1.12.0 is a minor release with some UI enhancements in usability and select defect fixes.

Defect [Issue #26](https://github.com/cimug-org/CIMTool/issues/26):
CIMTool's *.legacy-rdfs-augmented profile builder does not correctly generate the multiplicity of the secondary (i.e. inverse association) within the profile that it produces. This was discovered as part of the IEC 61970-452 published profile whereby the multiplicity for the Terminal.TieFlow inverse association 0..2 should have been generated as 0..2 but instead was generated as 0..n.

Defect [Issue #77](https://github.com/cimug-org/CIMTool/issues/77):
This fix addresses a regression issue introduced in the 1.11.0 release of CIMTool. In that release the modifications to the XSLT builder for generating XSDs the CIMTool feature for allowing multiple profiles per class no longer properly generated two distinct ComplexType(s) in the XSD.

Enhancement [Issue #78](https://github.com/cimug-org/CIMTool/issues/78):
A new builder was introduced to bring CIMTool RDFS-based profiles into alignment with the latest agreed upon RDFS2020 extensions/changes.

Defect [Issue #79](https://github.com/cimug-org/CIMTool/issues/79):
CIMTool's Stereotypes tab and UI does not correctly display all stereotypes imported from XMI/EAP schemas.

Enhancement [Issue #80](https://github.com/cimug-org/CIMTool/issues/80):
CIMTool currently only supports the generation of the older RDFS profile format (e.g. ```*.legacy-rdfs``` & ```*.legacy-rdfs-augmented```) and is not current with regard to the latest extensions/additions that were agreed upon and implemented within **CimConteXtor** / **CimSyntaxGen** tooling as the new "RDFS2020" profile format. A ```*.legacy-cimcontextor.rdfs``` RDFS is introduced here that produces a variant that is a cross between CIMTool's existing ```*.legacy-rdfs-augmented``` builder and the new ```*.rdfs-2020.rdfs``` builder associated with [Issue #78](https://github.com/cimug-org/CIMTool/issues/78).

Enhancement [Issue #81](https://github.com/cimug-org/CIMTool/issues/81):
**CIMTool** requires enhancements to support specifying when a top-level concrete class is to utilize an rdf:ID (local) or rdf:about (global) identifier within the profile. The introduction of the ```<<Description>>``` stereotype on a concrete class is used to flags this distinction in CimConteXtor. To represent the equivalent within CIMTool a new http://langdale.com.au/2005/UML#description stereotype has been introduced that can be assigned by an end user via one of the following methods:
2.0.0

* The "Stereotypes" tab:
![3024742.0.08eae4f-f495-474e-817a-de3e0b720465](https://github.com/cimug-org/CIMTool/assets/3385173/de317690-fb4d-4209-8ff2-8919f4047b5d)


* The "Restrictions" tab:
![302474342-2c1856d8-f3f5-4ecd-82e9-f7fd0d46b25b](https://github.com/cimug-org/CIMTool/assets/3385173/668ccaa7-5e9c-4e09-8568-e93b816ab412)


Enhancement [Issue #82](https://github.com/cimug-org/CIMTool/issues/82):
Currently, when the "Add" buttons are used to add selected class(s) or properties of a class to the profiles CIMTool defaults the cardinality on all member attributes to 1. Additionally, when selecting/adding a class to the profile that is intended to be concrete extra navigation to the "Restriction" tab is required to set it to "concrete". To provide enhanced usability and save time, the following updates have been made to the "Add/Remove" tab:

* A new checkbox labeled: "Set selected classes to concrete when added to the profile" was introduced. When the checkbox is in the checked state then the group of selected classes added to the profile will automatically be set as "concrete" in the profile.
* A new checkbox labeled: "Set selected properties to required when added to the profile" was introduced. When the checkbox is in the unchecked state then all attributes within a selected class or all attributes directly selected will default to a min cardinality of 0.

![image](https://github.com/cimug-org/CIMTool/assets/3385173/18678b9d-9732-4370-b6a5-01ec8651bbbe)


### Release 1.11.1 [14-Feb-2023]

CIMTool 1.11.1 is a minor release with some UI enhancements in usability and select defect fixes.

Defect [Issue #58](https://github.com/cimug-org/CIMTool/issues/58):
The CIMTool builders were updated to produce target artifacts (RDFS, OWL, etc.) that now have RDF/XML elements ordered in a consistent and deterministic manner. This was needed so that CIMTool projects hosted in a GitHub repository could have file-based comparisons performed using GitHub's built in features.

Enhancement [Issue #57](https://github.com/cimug-org/CIMTool/issues/57):  
Based on user feedback the "Import Copyright Templates" wizard needed to be enhanced to allow an end user to select an option for using the default UCAIug copyright headers for an existing project.  This without having to import them from the file system.  This feature already existed within the "New Project" wizard but needed to be added to the copyright templates wizard.

The enhancements made to the existing "Import Copyright Templates" wizard screen are shown in the below table (click on the images to present a larger view):

Import Copyright Templates (OLD) | Import Copyright Templates (NEW)
---------|---------
[![image](https://user-images.githubusercontent.com/63370413/210397916-1f3843a3-81a3-4634-8089-cc2162eec974.png)](https://user-images.githubusercontent.com/63370413/210397916-1f3843a3-81a3-4634-8089-cc2162eec974.png) | [![image](https://user-images.githubusercontent.com/63370413/210398294-4830020f-d3f6-41ab-87cc-e22ee4d66ec0.png)](https://user-images.githubusercontent.com/63370413/210398294-4830020f-d3f6-41ab-87cc-e22ee4d66ec0.png)


### Release 1.11.0 [28-Sep-2022]

CIMTool 1.11.0 is a minor release with some UI enhancements in usability and select defect fixes.

Defect [Issue #47](https://github.com/cimug-org/CIMTool/issues/47):
Custom copyrights were not being imported properly in the "New Project Wizard" for the custom copyright template option.

Defect [Issue #48](https://github.com/cimug-org/CIMTool/issues/48):
Copyright headers fail to update in OWL profiles on import of new headers in the "Import" Wizard.

Enhancement [Issue #49](https://github.com/cimug-org/CIMTool/issues/49):
Screens introduced in release 1.10.0 to the "Import" and "New CIMTool Project" wizards have been redesigned.  

In the "New CIMTool Project" wizard the previous Steps 2 and 3 have been consolidated into the single screen shown below (click on the image to present a larger view).  This removes ambiguity and improves usability for end users when creating projects.

[![image](https://user-images.githubusercontent.com/63370413/192774583-ee1e34b5-d9d7-4d8f-af73-cffd0f7011c0.png)](https://user-images.githubusercontent.com/63370413/192774583-ee1e34b5-d9d7-4d8f-af73-cffd0f7011c0.png)

<br/>On the "Import" wizard previously there were two separate import copyright template options; one for muiltline and another for single-line templates.  This has been consolidated into a single screen.

Updated CIMTool Import Options | Import Copyright Templates
---------|---------
[![image](https://user-images.githubusercontent.com/63370413/192775777-ae2e1ecf-1929-4c5d-a690-0931b6ed47c1.png)](https://user-images.githubusercontent.com/63370413/192775777-ae2e1ecf-1929-4c5d-a690-0931b6ed47c1.png) | [![image](https://user-images.githubusercontent.com/63370413/192775913-1ee4b0d4-37a5-414f-bbec-691a10abd996.png)](https://user-images.githubusercontent.com/63370413/192775913-1ee4b0d4-37a5-414f-bbec-691a10abd996.png)

### Release 1.10.1 [02-Sep-2022]

This is a patch release for CIMTool 1.10.0

Enhancement [Issue #39](https://github.com/cimug-org/CIMTool/issues/39):
During preparation for the new CIMTool-Builders-Library repository it was discovered that the new profile-doc-rtf.xsl builder entry in the `.builders` file that was introduced in the 1.10.0 release was incorrectly defined.  This has been corrected.

Enhancement [Issue #40](https://github.com/cimug-org/CIMTool/issues/40):
Within the CIMCheck sub project it was discovered that when the upgrade to ICU4J-71.1 occurred during the 1.10.0.RC2 release that the `.xml` build script and html files for the project were not updated to reflect the needed changes for the classpath for CIMCheck. This has been corrected as part of this 1.10.1 patch release.

### Release 1.10.0 [26-Aug-2022]

This is the production release of CIMTool 1.10.0

Enhancement [Issue #3](https://github.com/cimug-org/CIMTool/issues/3):
As of release 1.10.0.RC1 CIMTool's internal XSLT transform builders "engine" has be made public to end users with new screens added to import custom profile builders.  The internal XSLT processor in CIMTool was the [Apache Xalan](https://xalan.apache.org/) project.  However, Apache Xalan is a W3C XSLT 1.0 compliant XSLT processor.  To support the much richer feature set defined in the [XSLT 3.0 specification](https://www.w3.org/TR/xslt-30/) the XSLT engine has been replaced by [Saxon HE 10.8](https://saxonica.com/html/documentation10/about/index.html).  Saxon is XSLT 1.0, 2.0, and 3.0 compliant.

Enhancement [Issue #27](https://github.com/cimug-org/CIMTool/issues/27):
A new builder for auto-generation of profile documentation has been added to the set shipped OOTB.  This builder produces a Microsoft Word compatible RTF (Rich Text Format) document when selected in the **Profile Summary Tab**.  Click on the images to present a larger view.

<style>
table th,td:first-of-type {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
table th,td:nth-of-type(2) {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
</style>

Profile Summary Tab | Example RTF Word Document
---------|---------
[![name](https://user-images.githubusercontent.com/63370413/186780037-89c8c350-ed90-4675-a519-71912190294c.png)](https://user-images.githubusercontent.com/63370413/186780037-89c8c350-ed90-4675-a519-71912190294c.png) | [![image](https://user-images.githubusercontent.com/63370413/186780526-4a1a7c74-1db9-4a89-8ba5-014f7e161525.png)](https://user-images.githubusercontent.com/63370413/186780526-4a1a7c74-1db9-4a89-8ba5-014f7e161525.png)

Enhancement [Issue #30](https://github.com/cimug-org/CIMTool/issues/30):
The new copyright templates are are now also applied to the headers of the profile definitions themselves (i.e. *.owl files).

Enhancement [Issue #28](https://github.com/cimug-org/CIMTool/issues/28):
Additional screens have been added to the "New CIMTool Project" wizard used when creating a new CIMTool project.  These screens now appear as Steps 2 and 3 in the create project process.  Below provides an overview of the Wizard (click on the images to present a larger view).

<style>
table th,td:first-of-type {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
table th,td:nth-of-type(2) {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
</style>

Step 1 | Step 2 (NEW)
---------|---------
[![image](https://user-images.githubusercontent.com/63370413/186713683-c43e3652-9dad-4edc-950d-23e3d4db27ad.png)](https://user-images.githubusercontent.com/63370413/186713683-c43e3652-9dad-4edc-950d-23e3d4db27ad.png) | [![image](https://user-images.githubusercontent.com/63370413/186733017-b375b0c9-bd81-4d0e-9c9f-d86afbced39d.png)](https://user-images.githubusercontent.com/63370413/186733017-b375b0c9-bd81-4d0e-9c9f-d86afbced39d.png)

Step 3 (NEW) | Step 4
---------|---------
[![image](https://user-images.githubusercontent.com/63370413/186733107-0e243805-bcad-47b7-b8a6-9ed2e849c8a8.png)](https://user-images.githubusercontent.com/63370413/186733107-0e243805-bcad-47b7-b8a6-9ed2e849c8a8.png) | [![image](https://user-images.githubusercontent.com/63370413/186713737-c6626f7f-416e-480d-babf-e1d74f447013.png)](https://user-images.githubusercontent.com/63370413/186713737-c6626f7f-416e-480d-babf-e1d74f447013.png)

### Release 1.10.0.RC3 [28-Jul-2022]

This is the third release candidate for CIMTool 1.10.0

Fix [Issue #21](https://github.com/cimug-org/CIMTool/issues/21):
Eliminated superfluous namespaces that are being generated by the **IEC 62361-100** compliant XSD schema builder that ships with CIMTool.

Enhancement [Issue #23](https://github.com/cimug-org/CIMTool/issues/23):
CIMTool's internal message model definition has been extended with the addition of two new attributes for **Choice** elements that can be used by CIMTool builders. The purpose of the new attributes is to make easily available to XSLT-based builders the topmost class in a type hierarchy for a union defined in a profile.  

Enhancement [Issue #20](https://github.com/cimug-org/CIMTool/issues/20):
All builders that generate RDFS and OWL profiles were updated to utilize the new custom copyright template capabilities.

Enhancement [Issue #22](https://github.com/cimug-org/CIMTool/issues/22):
Custom copyright templates are now supported in CIMTool.  A copyright template is defined as an external file containing the text of either a multi-line or single-line copyright to be used by builders for inclusion in the artifacts that they generated (e.g. XSD schema, RDFS, or JSON schema profiles).  A template must include a ${year} substitution variable which is recognized by CIMTool and substituted with the current year at the time a builder is executed.  A UCAIug Apache 2.0 copyright template is bundled out-of-the-box with CIMTool and used as the default copyright template if an alternate is not set after a project is created.  Both multi-line and single-line copyright templates are supported and can be imported/assigned using new import screens introduced in this release and shown below.  

<style>
table th,td:first-of-type {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
table th,td:nth-of-type(2) {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
</style>

New CIMTool Import Options | Copyright Template Import  
---------|---------
[![image](https://user-images.githubusercontent.com/63370413/181117286-66fab28c-62ed-4d1e-8e2d-3a55b9fba6d9.png)](https://user-images.githubusercontent.com/63370413/181117286-66fab28c-62ed-4d1e-8e2d-3a55b9fba6d9.png) | [![image](https://user-images.githubusercontent.com/63370413/181117058-c073879f-594f-4791-baa8-b286fb1d603f.png)](https://user-images.githubusercontent.com/63370413/181117058-c073879f-594f-4791-baa8-b286fb1d603f.png)

### Release 1.10.0.RC2 [20-Jun-2022]

This is the second release candidate for CIMTool 1.10.0

Feature [Issue #16](https://github.com/cimug-org/CIMTool/issues/16):
Support for the new IEC 62361-104 draft standard for JSON schema profiles has been updated from that introduced in the RC1 release.  The builder now reflects the most recent changes to the JSON draft specification.  However, this does not yet include namespace support for custom extensions to be included in the published standard.  Updates to the builder for namespace support is planned for RC3.

Feature [Issue #7](https://github.com/cimug-org/CIMTool/issues/7):
A new out-of-the-box builder has been introduced to generate XSD profiles that are compliant with the newly published 2nd Edition of the **IEC 61968-100** international standard.

Feature [Issue #15](https://github.com/cimug-org/CIMTool/issues/15):
XSD and JSON schema builders in CIMTool have been updated to include an official UCAIug Apache 2.0 copyright header in their output.

Fix [Issue #14](https://github.com/cimug-org/CIMTool/issues/14):
CIMTool failed on startup when using the latest releases of the Java 8 JRE/JDK.  It was determined that at some point in the release history of these JRE/JDKs that the ICU4J project utilized for internationalization support was upgraded in the JRE/JDK. Therefore, the ICU4J jar file originally included in the release of CIMTool has been upgraded to the latest release of jar file for the ICU4J project.

Fix [Issue #6](https://github.com/cimug-org/CIMTool/issues/6):
Fix for a regression issue in the xsd.xsl builder.

### Release 1.10.0.RC1 [06-May-2020]

This is the first release candidate for CIMTool 1.10.0

Feature: The RC1 release introduces support for the new IEC 62361-104 draft standard for JSON schema profiles. This RC does not include the variant of namespace support that will be included in the published standard. That is planned for RC2.

Enhancement: CIMTool supports a variety of different types of builders that generate profile artifacts. Examples include XSD schemas, JPA Java source code, RDBMS DDL scripts, RDFS profiles, etc. The ability to create custom profile builders has been available via CIMTool Eclipse plugin extension points, but such an approach requires an understanding of Eclipse plugin development. Internally, CIMTool supports a category of builders based on XSLT transforms. This release exposes this functionality by providing a configuration-based approach to adding custom XSLT transform-based builders that will automatically appear within CIMTool's "Profile Summary" tab. This enhancement allows for the use of tools such as Altova's XMLSpy to create and test XSLT 1.0 transforms and then import and manage them in CIMTool.

CIMug's goal for this enhancement is to create a repository of custom XSLT transforms contributed by the community and, in turn, beneficial to the CIM community at large.

Launch paths to the new UI screens (click on the images to present a larger view):

<style>
table th,td:first-of-type {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
table th,td:nth-of-type(2) {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
</style>

From the Select Import Wizards Screen... | ...Launches the Import XSLT Builder Screen
---------|---------
[![image](https://user-images.githubusercontent.com/63370413/186978949-cf9cdbfe-e1e4-43ae-b8b6-91e212426a98.png)](https://user-images.githubusercontent.com/63370413/186978949-cf9cdbfe-e1e4-43ae-b8b6-91e212426a98.png) | [![image](https://user-images.githubusercontent.com/63370413/186978126-ec4fca57-53a1-4e16-a998-d3519371ebcc.png)](https://user-images.githubusercontent.com/63370413/186978126-ec4fca57-53a1-4e16-a998-d3519371ebcc.png)


<style>
table th,td:first-of-type {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
table th,td:nth-of-type(2) {
    width: 40%;
    text-align:center;
    border-style : hidden!important;
    vertical-align: top;
}
</style>

From the Profile Summary Tab... | ...Launches the Manage XSLT Transform Builders Screen
---------|---------
[![image](https://user-images.githubusercontent.com/63370413/186978387-015e3f32-7683-4623-bb8a-017e97102db6.png)](https://user-images.githubusercontent.com/63370413/186978387-015e3f32-7683-4623-bb8a-017e97102db6.png) |[![image](https://user-images.githubusercontent.com/63370413/186977635-d138d7e7-2a0f-4389-b49d-487151cb638a.png)](https://user-images.githubusercontent.com/63370413/186977635-d138d7e7-2a0f-4389-b49d-487151cb638a.png)

### Release 1.9.7 [09-Dec-2013]
correction: .eap files are closed after parsing and can now be deleted from a project.

### Release 1.9.6 [10-Sep-2013]
enhancement: platform updated to eclipse Indigo.

enhancement: direct import of EA project files. This is now the default option on the import file selector. The capability is provided by a new release of the jackcess library with MS Jet3 compatitbility.

enhancement: convenience button for the CIM 16 namespace.

correction: help facility restored.

### Release 1.9.5
This is one of a series of beta testing releases. See the blurb, New and Notable for 1.9. This release adds:

- Map primitive 'duration' to xs:duration. (Note: we already map decimal, date, time, dateTime to XSD types of the same name.)
- Mappings of AbsoluteDate and AbsoluteTime removed. (Can't remove other oddball mappings such as AbsoluteDateTime because that would affect legacy schema generation.)

### Release 1.9.4
This release was not generally made available pending resolution of CIM data and time type issues.

This is one of a series of beta testing releases. See the blurb, New and Notable for 1.9. This release adds:

- Hard coded translation of CIM datatypes AbsoluteDate and AbsoluteTime to xs:date and xs:time. This is to get around a (hopefully temporary) problem in the CIM where these identifiers were used instead of the XSD ones.

### Release 1.9.3
This is one of a series of beta testing releases. See the blurb, New and Notable for 1.9. This release adds:

enhancement: profile repair and remapping to the CIM will ignore case when searching for a CIM term if an exact match can't be found.

Java SE 1.6 is now the minimum requirement for the JVM

correction: a bug interpreting .eap files caused namespaces to be incorrectly assigned in some cases.

enhancement: recognise ontology headers in annotations files. The given namespace overrides the default namespace for their schema (or CIM). This also triggers an improved package URI generation scheme.

correction: change the heap memory maximum to 1GB (from 2GB) allowing the product version of CIMTool to run on more systems.

enhancement: cosmetic changes to startup.

enhancement: added schema mapping wizard to 'new' menu.

### Release 1.9.2 [09-Jan-2011]
This is one of a series of beta testing releases. See the blurb, New and Notable for 1.9. This release adds:

enhancement: tree views in the user interface retain their state accross refreshes including save profile and navigation away from a node and back again. This makes it easier to keep your place in the model during profile building.

Updated Ecore functionality to enable registered EPackages to be used for the base schema. Updates to the Ecore generation to ensure profiled Ecore matches the package hierarchy of the base if the base is also Ecore. Removed unused legacy merged schema generation

### Release 1.9.1
This is a beta testing release to trial a number of major changes. See the blurb, New and Notable for 1.9. In summary:

- Generalised profile editing.
- Schema mapping and extension editor.
- Ecore model support.
- Recognise new CIMDatatype stereotype.

### Release 1.8.3 [10-Aug-2010]
correction: improved backwards compatibility with version 1.7 for profile (.owl) files. A profile can be round-tripped from 1.7 to 1.8.2 and back repeatedly. In 1.8.2 this caused errors in the profile editor.

enhancement: basic validation for the new standard headers in CIM/XML documents. This reduces the number of spurious validation errors.

### Release 1.8.2 [05-Jun-2010]
The release corrects the following defect in 1.8.1:

correction: a defect in handling of attributes (datatype properties) caused spurious validation errors and incorrectly generated XML schema.

### Release 1.8.1 [06-Feb-2010]
This release incorporates changes to make CIMTool compatible with commonly used ontology editors. It has been tested with Protege 4 and Top Braid 3.2.

enhancement: namespaces for OWL files are not longer stored as properties in the CIMTool project they are embedded in the files as part of the ontology header. This change affects the user interface for profile properties as well as several wizards and the Detail tab of the profile editor for the root element of the profile.

enhancement: the ontology header is now compliant and includes the profile description, label, and (implicitly) namespace. the .owl header includes an import for the merged information schema.

enhancement: CIM datatypes are now modeled using equivalentClass axioms. Anonymous classes in their profile are linked by equivalentClass or subClass to their respective information model classes.

### Release 1.7.3
correction: profile validation rules for the case where a member of a child class is lifted into a parent caused spurious diagnostics. This affected the EndDeviceAssett profile in the IEC 61968 part 9 profiles.

### Release 1.7.2 [10-Nov-2009]
correction: Older Rose based CIM versions sometimes have invalid, top level datatype definitions. Attempts in release 1.4.1 to deal with these in some older EDF CIM versions broke compatibility with some older Siemens models. They are now interpreted even more flexibly in the light of other definitions to obtain a valid overall model.

### Release 1.7.1 [10-Nov-2009]
correction: the inverse properties that are added the profile for the "augmented" OWL and RDFS artifacts are incorrect when the range and domain are related by inheritance.

### Release 1.6.9 [19-Oct-2009]
enhancement: new .simple-flat-owl format which corresponds to the simple-owl format in version 1.6.3

### Release 1.6.8 [30-Sep-2009]
enhancement: new options on the profile add/remove page control whether super or sub class members are available. It is now possible to redefine or separately define a member in subclasses.

### Release 1.6.7
correction: ensure artifact generation runs to completion even when a profile contains severe errors.

### Release 1.6.6 [27-Sep-2009]
correction: a problem introduced in 1.6.5 that prevented importing Enterprise Architect Jet4 projects

### Release 1.6.5 [26-Sep-2009]
enhancement: additional help

correction: corrected problem introduced in 1.6.4 with the new simple-owl format that also affected validation

note: deployment now contains separate plugins for the main supporting libraries

### Release 1.6.4 [26-Sep-2009]
new feature: profile searching and enhanced CIM searches. The search wizard is now available on the profile outline as well as the add/remove page and the project model view. The wizard now shows all matching classes, properties or other items in a list with context and allows the user to navigate to a specific hit.

enhancement: the Project Model View and the Documentation view now track selections made in the profile editor add/remove page and profile outline. This makes it much easier to choose items to add to a profile. It also works well with the new profile search wizard to explore a profile.

enhancement: the format of the simple-owl and simple-owl-augmented files has been changed to eliminate all nodeID attributes. Restriction elements are nested directly in Class elements to which they apply. Some URI's have been shortened due better choice of the base namespace.

### Release 1.6.3 [26-Sep-2009]
enhancement: more robust import of Enterprise Architect project databases, ignoring errors such as disconnected attributes.

### Release 1.6.2 [26-Sep-2009]
new feature: the Documentation View continuously shows documentation from the CIM for the current selection. To see this view, enter the CIMTool perspective using Window > Open Perspective and reset it using Window > Reset Perspective.

new feature: the Browsing Perspective is designed for browsing the CIM. To use it, choose Window > Open Perspective > CIMTool > Browsing and select a project in the Project Explorer View. Use the Project Model View and its Jump and Search buttons (top right of view) to browse. This perspective is sometimes easier to use than a standard UML editor, especially if the UML diagrams are not complete.

enhancement: addition profile checking rules and actions in the repair assistant. These detect and repair several profile problems discovered in the wild. A rule that caused a false alarm in the 61968-9 profiles has been rectified.

enhancement: the Project Model View now has a Jump button (next to Search) that moves the selection to the opposite end of an association or subclass-superclass relationship.

correction: Resource names containing spaces caused processing of the project to stall.

### Release 1.6.1 [26-Sep-2009]
new feature: Profile Repair Assistant.

The Profile Repair Assistant helps correct errors in profiles, especially those which arise when the profile is paired with an updated CIM.

Each time a profile is saved or a the CIM schema is changed, the profile is checked against a set of rules. If any errors are detected, a repair file appears as a red icon adjacent to the profile in the project explorer.

Opening the repair file causes the repair assistant to run, which displays the errors and offers suggested repair actions. Any desired repairs can be checked and are applied when the save button is pressed.

new feature: directly import Enterprise Architect project files

The create project and import schema wizards now offer the option to directly import an Enterprise Architect project file. This eliminates the need to create an XMI file for import to CIMTool and speeds up the round trip when the CIM or an extension is edited concurrently with a profile.

The feature is limited to EA project files in the Jet4 format. This requires the project to be converted to Jet4 and the "use Jet4" option in EA to be enabled.

new feature: cardinality for concrete profile classes.

It is mow possible to set the minimum and maximum cardinality of a a top-level, concrete class. This is reflected in generated XML schemas by the cardinality of the corresponding first-level element defintions.

new feature: preliminary support for compound datatypes.

The <<Compound>> stereotype is now recognised and compound classes are displayed and documented differently to normal classes.

enhancement: namespaces and other settings are stored in the project, enabling projects to be exported and imported between projects without loss of information or functionality.

enhancement: commonly used namespaces are offered by the schema import and project creation wizards.

enhancement: profile namespace checked against schema namespaces in the import profile and new profile wizards. conflicts between the profile namespaces and a schema namespace are prevented.

enhancement: improved software update system (better support of the P2 provisioning system)

enhancement: now based on eclipse 3.5 (Galileo)

correction: the namespace field in the import schema wizard was ignored.

correction: cases where the build system failed to trigger a build or triggered the same build twice corrected.

correction: the bases of an anonymous profile class could not be changed on the hierarchy page of the profile editor.

### Release 1.5.5 [12-May-2009]
new feature: CIMTool can now generate java class definitions with JPA annotations. These classes can be used in a java program to implement the objects of a CIM profile.

The JPA (Java Persistance API) annotations map the classes to relational database tables. Thus the CIM profile objects can be loaded from and saved to a database with a minimum of effort. The JPA feature has been tested with a Hibernate and Oracle combination. See http://hibernate.org

The database can be created using the DDL feature released in version 1.4.4.

To use these features, check the SQL and java builder options on the summary page of your CIM profile. SQL and java artifacts will be created. The database structure is described in the CIMTool help.

correction: a regression in version 1.5.4 affecting mRID fields in SQL artifacts was fixed.

### Release 1.5.4 [12-May-2009]
enhancement: A description can be added to a profile and edited on the profile editor detail tab. It will appear in the HTML documentation and as an annotation to any XML schema.

enhancement: The profile envelope name is now preserved when profiles or projects containing profiles are exported and imported. It, and the description, are stored within the profile OWL file and it is edited on the detail tab instead of the property dialog box.

### Release 1.5.3 [09-Mar-2009]
enhancement: HTML profile documentation changed to more closely follow the part 301 format. Inherited members are shown for each class, grouped by superclass.

### Release 1.5.2 [01-Feb-2009]
enhancement: accept comments encoded in as 'description' tags from some XMI documents generated by EA

correction: the outline and add/remove display was not updating following the assignment of a type to an element (ie a profile property).

### Release 1.5.1 [21-Jan-2009]
enhancement: updated CIMTool help

correction: the remap profile to schema function failed for some profiles

package with eclipse 3.4 platform for windows (no JDT hence lighter download)

Development Releases 1.4.*
Caveat: Releases 1.4.* are development releases. They contain internal changes in preparation for the a new guided profile update feature. While they pass the CIMTool test suite and unstructured testing, there could nevertheless be regressions.

The 1.4.* releases can be only obtained from an eclipse update site at: http://files.cimtool.org/development

Stable releases are preferred and these are available in a number of forms detailed here: http://wiki.cimtool.org/Download.html

### Development Release 1.4.4 [21-Jan-2009]
new feature: CIMTool can now generate a database schema from a CIM profile. This is done by selecting the "SQL" option in the profile editor. An SQL92 DDL artifact is generated. This has been tested for compatibility with Oracle 10g.

The generated code includes tables and fields for classes and properties and comments are copied through for clarity. Constraint definitions are generated for mandatory/optional cardinality, enumeration membership, association type and class inheritance.

Class inheritance has been implemented using the PK-PK join approach.

correction: the comparison functions were not configured correctly in the previous release and would yield no results.

correction: a regression causing the cardinality of some associations extracted from xmi to be incorrect.

correction: a regression in the "make leaf classes concrete" function caused all classes to be marked as not concrete.

correction: an infinite loop when generating artifacts from some profiles containing a circular association.

correction: the eclipse platform sometimes reported errors when a profile was deleted.

### Development Release 1.4.3 [21-Jan-2009]
enhancement: comparisons of profiles to profiles or schema to schema are now much faster and require much less memory. These operations now use CIMTool's cache for the inputs.

enhancement: Repair and remap profile function now corrects the namespace of enumeration values

enhancement: enumerations can now be added directly to the profile (previsously they were added only as a side effect of property definition)

correction: a regression prevented restriction of the range of a property to a subclass.

correction: enumeration restrictions were not carried into the generated OWL and RDFS artifacts and were not validated in instance documents.

### Development Release 1.4.2 [21-Jan-2009]
new feature: profile consistency checking and problem display. CIMTool will check each profile against the project schema during the build phase. Inconsistencies are recorded in a diagnostic file which can be viewed with CIMTool's diagnostic editor (also used for instance validation).

When consistency errors exist error markers appear on the profile resource (in the Project Explorer view) and the affected profile elements in the profile outline view. A entry is also added to the eclipse problems view.

This is a first release of this feature and only the most common inconsistencies are detected. Some further improvements in the checking algorithm and the user interface may be expected.

Note: to check profiles a project build must be triggered. A trigger is generated if the schema (CIM and extensions) or a profile is updated.

new feature: support for the <<extendedBy> and <<extension>> stereotypes defined by EDF Research. These stereotypes are used to define CIM extensions. CIMTool displays extensions marked with these stereotypes using distinctive icons and. In profile editing, extension class members can be added directly to the profile of the extended CIM class.

enhancement: support for the Siemens PowerCC namespace tags. These tags associate a namespace prefix such as 'ext' with each individual class, association or attribute. To use this information you must declare each prefix in the annotation file with a statement like this:

<http://www.ercot.com/CIM11R0/2008/2.0/extension#> uml:uriHasPrefix "etx" .

enhancements to support some older versions of CIM and EDF models:

do not accept top level datatype definitions in an XMI file as written. Flexibly assign a type to these identifiers based on related definitions found elsewhere in the model.

accept 'units' as well as 'unit' for the units attribute of a datatype

correction: the baseuri tag was not recognised in some XMI files.

corrections: various regressions introduced in the 1.4.1 development release.

### Development Release 1.4.1 [21-Jan-2009]
First release with internal changes to the ontology API needed for future features.

new feature: Schema comparison using the eclipse compare functionality. Each project has at least one schema file (generally a .xmi file) in the Schema folder. To compare two schemas, select them in the Navigator, right click and choose Compare With > Each Other. To compare a schema with a recent version select it, right click and choose Compare With > Local History.

new feature: Integrated help. To access CIMTool help and documentation within eclipse, choose Help > Help Contents from the main menu. Look for the topic "Common CIMTool Tasks" in the table of contents. In the release, the included help consists of the most useful material from the http://cimtool.org web site.

### Release 1.3.3 [11-Sep-2008]
new feature: "Add package name to default schema namespaces" preference causes unique RDF namespaces to be generated from the UML package hierarchy.

new feature: CIM/XML profiles can now have more than one restriction, in different contexts, on the same property. This was previously only supported for XSD profiles.

The simple-owl format now preserves all property restrictions and the validation rules have been reworked to enforce them.

The standard CIM/XML RDFS format cannot support this and CIMTool rolls up the restrictions into a single, consistent property definition.

correction: when rolling up restrictions to base classes for RDFS, they are always relaxed. this prevents restrictions from incorrectly affecting sibling classes.

correction: use the concrete stereotype in validation instead of treating the leaf classes as concrete. The "Stereotype leaf classes as concrete" operation can be used to obtain the previous behaviour.

enhancement: stereotypes assigned in the profile editor are copied into the generated RDFS and simple-OWL.

enhancement: build target flags and stereotypes defined in a profile are preserved in the "Reorganize per RDFS Rules" operation.

enhancement: the property sheet view for diagnostic nodes has been improved.

enhancement: tested with eclipse 3.4 (Ganymede)

### Release 1.3.2 [11-Sep-2008]
correction: allow unnamed schema properties to be profiled

new feature: sawsdl semantic annotations in generated XML Schema see: http://www.w3.org/TR/sawsdl/

enhancement: generated HTML profile documentation reworked with better ordering and formating of information.

enhancement: package names added to properties sheet and generated profile documentation.

### Release 1.3.1 [11-Sep-2008]
new feature: Property sheet view shows details of the selected profile or schema definition. This view has been added to the CIMTool perspective. From the menu choose Window > Reset Perspective to update your perspective. The property sheet replaces some of the fields on the profile editor detail page.

new feature: Profile comparisons using the eclipse compare functionality. To compare two profiles, select them in the Navigator, right click and choose Compare With > Each Other. To compare a profile with a recent version select it, right click and choose Compare With > Local History.

enhancement: preserve association documentation from EA UML 1.4 (Rose compatible) XMI export files. It is now possible to use EA models with CIMTool using those XMI export settings.

new feature: simple-owl-augmented and legacy-rdfs-augmented targets can be built from a profile. The new targets provide both a forward and inverse property for each property defined in the profile. They replace the old nested-simple-owl and nested-legacy-rdfs build targets. Build new build targets can be selected on the profile editor summary page.

### Release 1.2.5 [18-Jul-2008]
new feature: add a class hierarchy page to the profile editor

new feature: allow more than one named profile per information model class

correction to search feature: failed to display matches in some cases

### Release 1.2.4 [10-Jul-2008]
change schema tree icons to reflect UML aggregation and composition

the 'make leaf classes concrete' option in the profile editor now does exactly that and ignores other

capture aggregation annotations from Unisys XMI input

support for non-standard primitive to XSD part II mappings

### Release 1.2.3 [03-Jul-2008]
Fix regression: ProjectModelView not responding to selection or double click

### Release 1.2.2
Fix a jena ConversionException when remapping profile to new CIM namespace.

Add missing wizard for new incremental validation rules.

Correct title in import schema wizard.

### Release 1.2.1
Released under LGPL.

Remove a Java 6 dependency.

### Release 1.1.7
Added AbsoluteDateTime to the built-in list of fundamental types. It is mapped to an xsd:datetime

Fixed a regression that prevented the Import Incremental Model wizard from being completed.

Fixed a regression in the Validation View in the Validation Perspective. The view action buttons were missing.

### Release 1.1.6
Fixed a bug in the backwards compatibility code for the 1.1.5 profile format change. The symptom was a failure to generate XML schemas from profile created in earlier versions.

A bug in the handling of the unit attribute of datatype definitions has been corrected.Unit and multiplier values should now be captured in the whole-of-schema OWL output as annotation properties. (Although there don't seem to be many multiplier values defined in the CIM so far.) To see this output choose File|Export|CIMTool|Export Merged Schema from the menus.

The schema search wizard has been added to the profile editor.Look for a search button on the top right of the Add/Remove page. Classes can found by typing in a few characters of their name or the name of one of their properties and selecting the desired match.

### Release 1.1.5
The form of the generated XML schema has been changed in the case where a property is defined with more than one range type. In this case no element is generated for the property and an xsd:choice of element representing the types appears.

A new stereotype "Preserve" has been defined. When assigned to a property it causes the property element to be generated wrapping the type elements. This can be used to avoid ambiguities that the above schema generation rule might cause.

A schema search wizard has been added for testing. It is accessed from the project model view toolbar.

### Release 1.1.4
Numerical cardinality values other than 0, 1 and unbounded are now supported.

The Add/Remove tab now has fields for entering the min and max cardinality of a property as well as check boxes for the common options. As before, cardinality values that would exceed those defined in the CIM for the given property are not allowed.

Cardinality values are carried through the generated XML schema. In the generated RDFS or simple-owl any cardinality greater than one is treated as unbounded because those formats do not allow for arbitrary values.

### Release 1.1.3
Completed performance enhancements, improving the display refresh behavior in the profile editor.

### Release 1.1.2
Numerous regressions that crept into 1.1.1 have been corrected.

Performance of the profile editor has been improved. There may be some minor display refresh problems introduced by this work, but the editor is much more pleasant to use.

A merged schema export wizard has been added. This allows you to export OWL for the schema (as opposed to a profile) to a file in the workspace, which will then be maintained up-to-date- by the build system, or to a file in the filesystem. Only the direct rdfs:subClassOf axioms are included, as requested.

Enumerated values in generated XSD have simple names (with no class prefix).

When a range is added to a profile property it is no longer shown with label "Unamed". It is named after the schema class. (Range profiles are new feature that allow the range defined in the schema to be narrowed to a union of its subclasses.)

A stereotype page has been added to the profile editor. Stereotypes can be added and removed from profile classes and properties. These are transmitted to the generated profile artifacts and can be used in custom profile generation rules. The list of available stereotypes is drawn from the UML and from a stereotype definition file and from a built-in list.

The By Reference and Concrete flags are now represented as stereotypes and can be assigned on the stereotype page. By Reference flags in old profiles are automatically converted to stereotypes upon editing.

The concrete flag was formerly computed and is now a manually assigned stereotype. However, the concrete stereotype can be compute for all classes in the profile by the new "Repair and Reorganise" wizard.

A "Repair and Reorganise" wizard is available from the Summary page of the profile editor. This provides a check list of global profile transformations and will apply the selected ones in the appropriate order.

The order is:

1. Stereotype all properties as By Reference
2. Stereotype leaf classes as Concrete
3. Repair and remap profile to schema
4. Reorganise profile per RDFS rules

The remap operation is usefull if namespaces in the schema have been changed. It updates the profile to reference a new schema finding the best match for each class and property. It performs a number of other repairs as well.

The reorganise operation we present before. Warning: RDFS rules are incompatible with the new property range profiles and these will be lost if this operation is performed.

Changes 2008-02-15
CIM/XML validator passes the full test suite, available at http://files.cimtool.org/Validation-Cases-2008-02-15.zip

Includes incremental CIM/XML validation.

User interface improvements.

Changes 2008-01-31
CIMTool has expanded namespace support described here: http://wiki.cimtool.org/CIMToolNamespaceSupport.html

There is support for multiple extension model namespaces.

Optionally, those namespaces can be carried through to profile artifacts (legacy-rdfs and simple-owl). This corresponds to the current practice on the ERCOT project.

The pros and cons of the latter practice are discussed here: http://wiki.cimtool.org/Namespaces.html

For a discussion of CIM extension model techniques using CIMTool see the UISOL Distributech presentation.

The CIM/XML validation function has been further developed.

Basic topology validation tests are now included and the profile conformance tests have been expanded.

Memory footprint is down and speed is up. It is now possible to validate giant models such ERCOT in about the same time again it takes to parse their XML. That is about 5 minutes parse plus 5 minutes validation on my box. The models used for IOP testing only take seconds.

A simplified user interface for validating models has been added. It is implemented as an eclipse 'perspective' with fixed layout and new views, actions and wizards for streamlining this task. From the menu select Window > Show Perspective > Validation.

A validation result browser has been implemented. This groups messages by class and property and is linked to the Project Model View.

Repetitive validation messages involving with the same description and the same class or property are now suppressed by default. This behaviour is controlled by a preference. Check Window > Preferences > CIMTool > Limit validation output.

The validation rule language has been improved and simplified. It is still rather technical to write these rules, but this is a step towards practical per-project validation rules.

Changes in the profile editor have been made.

A simplification has been made in the logic for detecting a concrete class. This affects XML schema generation.

Note that ''concrete'' classes are rendered in XML Schema as top level elements while other classes become complexTypes. A class is concrete if it is not ''nested'' in another class anywhere in the profile except with the ''by reference'' flag.

This change has the potential to change the XML Schema generated from existing profiles where a class was used both by reference and not in the same profile. That is an unlikely scenario.

The icon for a ''by reference'' association has been changed to an arrow. The icon for a ''nested'' association is a class box.

The ''Reorganize Profile'' function (found on the Summary tab) now has an option to convert all associations to ''by reference''. This is mainly useful for CIM/XML profiles where that as the correct way to model associations.

The ''Remap Profile'' has been temporarily withdrawn. A more reliable way to adjust a profile when the information model namespace(s) change is being developed.
