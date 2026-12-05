# Semantic Linebreak — Claude Standards

## Initial Setup — ALWAYS DO THIS FIRST

Run `mvn validate` before any other work. This unpacks current build
standards into `.claude/standards/`. Do not proceed without this step.

If `mvn validate` fails because `ike-build-standards` is not in the
local repository, install infrastructure modules first:

```bash
mvn install -pl ike-build-standards -f ../pom.xml
```

After validate completes, read and follow these files in `.claude/standards/`:

- MAVEN.md — Maven 4 build standards (always read)
- IKE-MAVEN.md — IKE-specific Maven conventions (always read)
- JAVA.md — Java 25 standards (always read)
- IKE-JAVA.md — IKE-specific Java patterns

## Module Overview

A Maven plugin and command-line tool that puts AsciiDoc prose in the one form
of semantic line breaks (design note `notes/design-2026-12-04-semantic-line-breaks`
in `~/ike-dev`). The rules live in the sibling module `semantic-linebreak-core`,
which Komet uses too; this module adds Asciidoctor (AsciidoctorJ) as the
authority on what is prose and on what a reader sees.

- **Artifact**: `network.ike.docs:semantic-linebreak`
- **Packaging**: Maven plugin (goal `slb:reformat`), with a command-line `main`
- **Parent**: `ike-docs`

## Key Build Commands

```bash
# Build the engine and this plugin, with their tests (from the ike-docs root):
mvn -pl semantic-linebreak-core,semantic-linebreak install

# Run on a file or folder (dry run, then for real):
mvn slb:reformat -Dfile=path/to/folder -DdryRun=true
mvn slb:reformat -Dfile=path/to/folder
```
