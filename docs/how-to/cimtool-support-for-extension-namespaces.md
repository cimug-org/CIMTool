# CIMTool Support for Extension Namespaces

**CIMTool** supports multiple extension namespaces in the information model and in either of the profile namespace approaches described here: [Profiles and Namespaces](namespaces-in-cimtool.md#profiles-and-namespaces)

## Information Model Namespaces

The information model can be supplied to **CIMTool** as an XMI file (`.xmi`) exported from Sparx EA, directly as a Sparx EA project file (`.eap`, `.eapx`, `.qea`, or `.qeax`), or as an OWL file (`.owl`). The schema format chosen for import determines which mechanisms are available for defining extension namespaces in your project. What follows outlines those options for XMI and EA project files. An OWL file needs neither, because each class and property in it is written with its full URI.

### Default Namespace (Common to Both Formats)

A default namespace is assigned to each schema file at the time it is imported to **CIMTool**. This is specified via a field in the import wizard. The default namespace for each schema file can be subsequently changed in the file properties dialog.

The default namespace is used as follows:

- OWL classes and properties representing UML classes, attributes and associations are named in the default namespace if no other namespace is specified.

## Option 1: Using an XMI Schema

When your project uses an XMI file (`.xmi`) as its schema, the `baseuri` tagged value is the mechanism for assigning URI namespaces to extension elements.

### UML Tag: `baseuri`

**CIMTool** recognises a UML tag with name `baseuri` which is expected to have a namespace URI as its value. The `baseuri` tag can be attached to any **package**, **class**, **association** or **attribute** using the UML editor.

- When attached to a class, association or attribute, `baseuri` specifies the namespace of the resulting OWL class or properties.
- When attached to a package, `baseuri` specifies the namespace of all OWL classes and properties resulting from that package or its sub-packages recursively, except where a sub-package, class, association or attribute has its own `baseuri` tag.

Generally, it is sufficient to tag the top-level packages in a UML model to obtain the correct namespaces throughout.

An example of a `baseuri` tag on a class in Sparx EA:

![EA Tag Example](../images/EnterpriseArchitectTagValue.png)

#### Annotation File

In the edge case where you are working with an XMI file provided by an external party that lacks `baseuri` tagged values, **CIMTool** provides a stopgap mechanism via an annotation file. There is no editor or other GUI for managing namespace information in the annotation file, which is intended solely for situations where you do not control the XMI file and cannot add `baseuri` tags to it directly.

Keep the annotation file in the same folder as the XMI file, with the same name and the extension `.annotation` in place of `.xmi`. For example, `European_Extensions.xmi` pairs with `European_Extensions.annotation`. When you import or re-import the XMI file, **CIMTool** copies the annotation file into the project's `Schema` folder along with it. If the XMI file name contains spaces, **CIMTool** replaces them with underscores in both file names, so the two names still match.

A re-import replaces the project's copy of the annotation file, so make your changes to the original beside the XMI file; changes made only to the project's copy are lost on re-import. Edit the file with the Eclipse text editor, or, if you use another editor, refresh the project (F5) afterwards.

An example file that can be used as a template can be found here:

[example.annotation](example.annotation)

The file is written in RDF Turtle. Start it with these two lines, then add one statement for each package:

```
@prefix uml: <http://langdale.com.au/2005/UML#> .
@prefix package: <#Package_> .

package:Extensions     uml:baseuri "http://www.ucaiug.org/CIM100/extensions#" .
```

Each statement has the same effect as a `baseuri` tagged value on that package. Write the two prefix lines exactly as shown. A statement that names a package **CIMTool** can't match is ignored without any message.

!!! note

    Only packages can be given namespaces this way. The namespace applies to everything in the package and its sub-packages. A sub-package, class, attribute or association with its own `baseuri` tagged value keeps that value.

    These statements are combined with any `baseuri` tagged values already in the XMI file. The result of giving one package two different namespaces is undefined.

## Option 2: Using a Sparx EA Project File Schema

When your project uses a Sparx EA project file (`.eap`, `.eapx`, `.qea`, or `.qeax`) directly as its schema, two approaches are available for assigning URI namespaces to extension elements. These two approaches are **mutually exclusive**, with **CIMTool** determining which is in effect based solely on whether a `.namespaces` file is present in the project's `Schema` folder.

### Approach 1: UML Tag: `baseuri`

**CIMTool** recognises a UML tag with name `baseuri` which is expected to have a namespace URI as its value. The `baseuri` tag can be attached to any **package**, **class**, **association** or **attribute** using the UML editor.

- When attached to a class, association or attribute, `baseuri` specifies the namespace of the resulting OWL class or properties.
- When attached to a package, `baseuri` specifies the namespace of all OWL classes and properties resulting from that package or its sub-packages recursively, except where a sub-package, class, association or attribute has its own `baseuri` tag.

Generally, it is sufficient to tag the top-level packages in a UML model to obtain the correct namespaces throughout.

An example of a `baseuri` tag on a class in Sparx EA:

![EA Tag Example](../images/EnterpriseArchitectTagValue.png)

!!! note

    The `baseuri` approach is superseded if a `.namespaces` stereotype-to-namespace mappings file is present in the project's `Schema` folder. See [Approach 2](#approach-2-stereotype-to-namespace-mappings-file) below.

### Approach 2: Stereotype-to-Namespace Mappings File

**CIMTool** 2.3.0 introduces support for a stereotype-to-namespace mappings file as an alternative to `baseuri` tagged values for EA project file schemas. This approach brings **CIMTool** into alignment with the stereotype-based namespace assignment supported in **CimConteXtor/CimSyntaxGen**.

By convention, the mappings file must be named identically to the EA project file used as the project's schema but with a `.namespaces` file extension, and must be co-located with the EA project file on the file system. For example:

```
C:\
├── CDPSM-CIM17
│   ├── .settings
│   ├── Documentation
│   ├── Incremental
│   ├── Instances
│   ├── Profiles
│   └── Schema
│       ├── CDPSM-68968-13-ed2.qea
│       └── CDPSM-68968-13-ed2.namespaces   ← automatically imported alongside the .qea file
├── .cimtool-settings
├── .project
└── ...
```

The screenshot below shows an example of both files as they appear in the **CIMTool** Project Explorer, the `.namespaces` file alongside its corresponding `.qea` EA project file (identified by the Sparx EA icon):

![CIMTool Project Explorer showing .namespaces file alongside EA project file schema](../images/CIMToolProjectExplorerNamespacesFile.png)

!!! warning "Naming convention and file location are required for correct import"

    The `.namespaces` file must be created manually; **CIMTool** doesn't create or manage it. It must be named exactly the same as the EA project file it defines mappings for (with a `.namespaces` extension in place of `.qea`, `.eap`, etc.) and kept in the same folder as that EA project file before import. When **CIMTool** imports a schema, whether importing a new schema or re-importing an existing one, it automatically detects that file and copies it into the project's `Schema` folder alongside the EA project file.

    When present in the project's `Schema` folder, all `baseuri` tagged values defined in the UML are ignored and the stereotype-to-namespace mappings in the file take effect instead. **CIMTool** reads the file when it loads the project's schema, so adding, changing or deleting it takes effect only when the schema is next loaded: when you re-import the EA project file, or when you restart **CIMTool**, which reloads every project's schema. Refreshing the project (F5) is not enough. Make your changes to the original beside the EA project file and re-import, because a re-import replaces the project's copy. To go back to honoring `baseuri` tagged values, delete the `.namespaces` file from the `Schema` folder and from beside the EA project file, then re-import the EA project file or restart **CIMTool**.

#### Namespace Resolution Precedence

When a `.namespaces` file is in effect, **CIMTool** resolves the namespace for each UML element according to the following precedence rules.

**For attributes:**

1. A stereotype specified directly on the attribute takes precedence over all others at any level.
2. If the attribute has no stereotype, **CIMTool** honors any stereotype defined on the class containing the attribute.
3. If the class has no stereotype, **CIMTool** checks for a stereotype on the package containing the class.
4. If no stereotype is found on the containing package, **CIMTool** walks up the package hierarchy until it finds one. If none is found, the attribute is assigned the schema file's default namespace (e.g. `http://iec.ch/TC57/CIM100#`).

**For classes:**

1. A stereotype specified directly on the class takes precedence over all others at any level.
2. If the class has no stereotype, **CIMTool** honors any stereotype defined on the package containing the class.
3. If no stereotype is found on the containing package, **CIMTool** walks up the package hierarchy until it finds one. If none is found, the class is assigned the schema file's default namespace (e.g. `http://iec.ch/TC57/CIM100#`).

**For associations:**

1. A stereotype specified directly on the association takes precedence over all others at any level.
2. If the association has no stereotype, **CIMTool** uses the resolved namespaces of the two connected classes (as determined by the class rules above) to infer the association's namespace:
    - If one class is a normative CIM class and the other is a stereotyped extension class, the extension namespace takes precedence for the association.
    - If both classes are extension classes each in a distinct namespace, the association is considered unresolvable without an explicit stereotype. Because extensions to the CIM are always framed as relative to the CIM, the recommended approach is to declare an explicit stereotype on the association reflecting its intended namespace.

!!! tip "Best practice: model extension associations between two shadow classes"

    When your model uses the `<<ShadowExtension>>` stereotype on a class, or the `<<MixIn>>` stereotype on its generalization, to mark it as a shadow class, it is safest practice to model extension associations between **two** shadow classes rather than between a shadow class and a normative CIM class directly.

    An association between a shadow class and a normative CIM class is not invalid, and **CIMTool** processes and namespaces it correctly. When you model one, always draw it from the shadow class to the normative CIM class. In Sparx EA, an association belongs to the package of the class it is drawn from. Drawn from the shadow class, it belongs to the extension package, with the rest of your extensions. Drawn the other way, it belongs to the normative CIM package, so it is left out whenever the extension package is exported or moved on its own, for example as XMI or when the extensions are carried forward to a new CIM version, and nothing reports that it is missing.

    Drawing the association between two shadow classes removes that risk. Both ends are in the extension package, so it owns the association whichever way it is drawn, and the normative CIM package is never touched. This matters most in model upgrades and migrations, where a dropped association may not come to light until the migration to a new CIM version is complete.

    The [CIM Modeling Guide Section 6.1.2](https://cim-mg.ucaiug.io/latest/section6-cim-uml-extension-rules-and-recommendations/#custom-cim-extensions) addresses this directly:

    > *"Note that the introduction of an association from a new extension class to an existing standard CIM class requires nothing special, just make the association as it is implicitly owned by the depending extension class's package. It is more clear to put both ends of the association into the extension package as the namespace for both association ends will follow CIM package containment rules which rely upon package dependency."*

    > *"If both classes are already extension classes, the association should be added between the two extension classes for better modularity."*

    This guidance is further reflected in **Rule204** of the CIM Modeling Guide ([Section 6.6](https://cim-mg.ucaiug.io/latest/section6-cim-uml-extension-rules-and-recommendations/#association-extension-rules)): *"Associations between CIM extension classes and high-level standard CIM classes should be minimized."*

#### Case Sensitivity

!!! note

    **Stereotype names** in the mappings file are case-insensitive. The entries `NC`, `nc`, and `Nc` are all treated as equivalent, so you may use whichever form matches how the stereotype appears in your UML model.

    **Namespace URIs** are case-sensitive. Verify that each URI in the mappings file exactly matches the case used in your UML model. For example, `http://iec.ch/TC57/CIM100#` and `http://iec.ch/TC57/cim100#` are treated as distinct namespaces.

#### Example Mappings File

An example file with inline documentation and a comprehensive set of mappings can be used as a template:

[example.namespaces](example.namespaces)

The `.namespaces` file uses a simple `<stereotype>=<namespace URI>` format with one mapping per line. Lines that start with `#` are comments, and blank lines are ignored, so you can document the file and group its mappings. For example:

```
# Stereotype-to-namespace mappings for CIM17-2_CGMES31v01_PROF-20v02_NC23v66_MS10v01_DES10v01.qea.
# One mapping per line: <stereotype>=<namespace URI>.
# Lines that start with # are comments.

# CGMES European extensions
European=http://iec.ch/TC57/CIM100-European#

# ENTSO-E Network Codes and their metadata
NC=http://entsoe.eu/ns/nc#
eumd=http://entsoe.eu/ns/Metadata-European#
```

## Profile Namespaces

Each profile is assigned a namespace at the time the profile is created. There is a namespace field provided in the profile import wizard. The namespace can also be edited in the profile properties dialog. (This is obtained by right clicking on the profile definition in the project explorer.)

The profile namespace policy determines how this value will be used. The policy is set on the **CIMTool** preferences page by the Preserve schema namespaces in profiles checkbox. (This is obtained from the main menu by selecting Window > Preferences... > CIMTool.)

### Same Namespace Policy

This policy is obtained when Preserve schema namespaces in profiles is selected. It is the default.

- Each class and property defined in simple-owl and legacy-rdfs output will have the same namespace as the schema (i.e. information model) class or property it derives from.
- If these are the only outputs of interest then the profile namespace is not exposed and a default value can be accepted when the profile is created.

### Separate Namespace Policy

This policy is obtained when Preserve schema namespaces in profiles is not selected.

- Each class and property defined in simple-owl and legacy-rdfs output will have the profile namespace.
- A meaningful value should be assigned when the profile is created.

### Common Behaviour

The following behaviour is independent of the namespace policy:

- XML Schema output will use the profile namespace as the target namespace. A meaningful profile namespace should be selected if the aim is to generate XSDs.
- The profile namespace is also used for the abstract profile (or contextual model). This file (with extension `.owl`) is not normally an output but, internally, **CIMTool** relies on the profile namespace to keep the abstract profile separate from the information model. It is important to assign a profile namespace that is not used in the information model.
