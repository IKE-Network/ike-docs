---
date_published: 2027-01-01
date_modified: 2027-01-01
canonical_url: https://github.com/IKE-Network/ike-docs/dependencies.html
---

# Dependencies (SBOM)

Full transitive dependency graph for `ike-doc-maven-plugin` 160, generated from [bom.json](bom.json)[1] (CycloneDX 1.6) at build time. Same SBOM source as the SPDX-grouped [licenses.html](licenses.html)[2] and the curated [built-with.html](built-with.html)[3] — three views of the same data.

## [#summary](#summary)Summary

| Total components | 28 |
| --- | --- |
| Distinct license expressions | 3 |

## [#components](#components)Components

Sorted by group, artifact, version. Click [bom.json](bom.json)[1] for the raw machine-readable form (Dependency-Track, Trivy, Snyk, GitHub dep-graph all ingest it directly).

| Group | Artifact | Version | License | Type |
| --- | --- | --- | --- | --- |
| `com.googlecode.javaewah` | `JavaEWAH` | `1.2.3` | `Apache-2.0` | library |
| `com.sparrowwallet` | `toucan` | `0.9.0` | `Apache-2.0` | library |
| `commons-codec` | `commons-codec` | `1.17.1` | `Apache-2.0` | library |
| `io.github.java-diff-utils` | `java-diff-utils` | `4.12` | `Apache-2.0` | library |
| `network.ike` | `ike-base-parent` | `15` | `Apache-2.0` | library |
| `network.ike.docs` | `bpmn-core` | `160` | `Apache-2.0` | library |
| `network.ike.docs` | `ike-doc-resources` | `160` | `Apache-2.0` | library |
| `network.ike.docs` | `koncept-asciidoc-extension` | `160` | `Apache-2.0` | library |
| `network.ike.docs` | `koncept-core` | `160` | `Apache-2.0` | library |
| `network.ike.docs` | `source-coloring-core` | `160` | `Apache-2.0` | library |
| `network.ike.docs` | `typst-asciidoc-converter` | `160` | `Apache-2.0` | library |
| `network.ike.tooling` | `ike-build-standards` | `289` | `Apache-2.0` | library |
| `network.ike.tooling` | `ike-build-standards` | `289` | `Apache-2.0` | library |
| `network.ike.tooling` | `ike-build-standards` | `289` | `Apache-2.0` | library |
| `network.ike.tooling` | `ike-maven-plugin-support` | `289` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-annotations` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-core` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-di` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-model` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-plugin` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-settings` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-toolchain` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-api-xml` | `4.0.0-rc-5` | `Apache-2.0` | library |
| `org.asciidoctor` | `asciidoctorj-api` | `4.0.0-alpha-ike-1` | `Apache-2.0` | library |
| `org.asciidoctor` | `asciidoctorj-java` | `4.0.0-alpha-ike-1` | `Apache-2.0` | library |
| `org.eclipse.jgit` | `org.eclipse.jgit` | `7.1.0.202411261347-r` | `BSD-3-Clause` | library |
| `org.slf4j` | `slf4j-api` | `1.7.36` | `MIT` | library |
| `org.yaml` | `snakeyaml` | `2.3` | `Apache-2.0` | library |

## [#download](#download)Download

- [Software Bill of Materials (CycloneDX, JSON)](bom.json)[1] — raw machine-readable form. Includes purls, hashes, and dependency-graph edges that this page summarizes.
- [bom.xml](bom.xml)[4] — same content in XML.
- As a Maven artifact: pull `ike-doc-maven-plugin:​160` with `<classifier>cyclonedx</classifier><type>json</type>` from Nexus / Maven Central.

## [#see-also](#see-also)See also

- [Licenses (SPDX)](licenses.html)[2] — same components grouped by license expression.
- [Built With](built-with.html)[3] — curated narrative + per-license summary.
- [ike-issues#341](https://github.com/IKE-Network/ike-issues/issues/341)[5] — the issue that introduced this page.
