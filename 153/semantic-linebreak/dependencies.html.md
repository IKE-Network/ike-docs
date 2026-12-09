---
date_published: 2026-12-08
date_modified: 2026-12-08
canonical_url: https://github.com/IKE-Network/ike-docs/dependencies.html
---

# Dependencies (SBOM)

Full transitive dependency graph for `semantic-linebreak` 153, generated from [bom.json](bom.json)[1] (CycloneDX 1.6) at build time. Same SBOM source as the SPDX-grouped [licenses.html](licenses.html)[2] and the curated [built-with.html](built-with.html)[3] — three views of the same data.

## [#summary](#summary)Summary

| Total components | 18 |
| --- | --- |
| Distinct license expressions | 2 |

## [#components](#components)Components

Sorted by group, artifact, version. Click [bom.json](bom.json)[1] for the raw machine-readable form (Dependency-Track, Trivy, Snyk, GitHub dep-graph all ingest it directly).

| Group | Artifact | Version | License | Type |
| --- | --- | --- | --- | --- |
| `network.ike` | `ike-base-parent` | `15` | `Apache-2.0` | library |
| `network.ike.docs` | `semantic-linebreak-asciidoctor` | `153` | `Apache-2.0` | library |
| `network.ike.docs` | `semantic-linebreak-core` | `153` | `Apache-2.0` | library |
| `network.ike.tooling` | `ike-build-standards` | `286` | `Apache-2.0` | library |
| `network.ike.tooling` | `ike-build-standards` | `286` | `Apache-2.0` | library |
| `network.ike.tooling` | `ike-build-standards` | `286` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-artifact` | `3.9.9` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-model` | `3.9.9` | `Apache-2.0` | library |
| `org.apache.maven` | `maven-plugin-api` | `3.9.9` | `Apache-2.0` | library |
| `org.apache.maven.plugin-tools` | `maven-plugin-annotations` | `3.15.1` | `Apache-2.0` | library |
| `org.asciidoctor` | `asciidoctorj-api` | `4.0.0-alpha-ike-1` | `Apache-2.0` | library |
| `org.asciidoctor` | `asciidoctorj-java` | `4.0.0-alpha-ike-1` | `Apache-2.0` | library |
| `org.codehaus.plexus` | `plexus-classworlds` | `2.8.0` | `Apache-2.0` | library |
| `org.codehaus.plexus` | `plexus-component-annotations` | `2.1.0` | `Apache-2.0` | library |
| `org.codehaus.plexus` | `plexus-utils` | `3.5.1` | `Apache-2.0` | library |
| `org.codehaus.plexus` | `plexus-xml` | `3.0.1` | `Apache-2.0` | library |
| `org.eclipse.sisu` | `org.eclipse.sisu.inject` | `0.9.0.M3` | `EPL-2.0` | library |
| `org.eclipse.sisu` | `org.eclipse.sisu.plexus` | `0.9.0.M3` | `EPL-2.0` | library |

## [#download](#download)Download

- [Software Bill of Materials (CycloneDX, JSON)](bom.json)[1] — raw machine-readable form. Includes purls, hashes, and dependency-graph edges that this page summarizes.
- [bom.xml](bom.xml)[4] — same content in XML.
- As a Maven artifact: pull `semantic-linebreak:​153` with `<classifier>cyclonedx</classifier><type>json</type>` from Nexus / Maven Central.

## [#see-also](#see-also)See also

- [Licenses (SPDX)](licenses.html)[2] — same components grouped by license expression.
- [Built With](built-with.html)[3] — curated narrative + per-license summary.
- [ike-issues#341](https://github.com/IKE-Network/ike-issues/issues/341)[5] — the issue that introduced this page.
