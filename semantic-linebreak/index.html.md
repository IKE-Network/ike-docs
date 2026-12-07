---
date_published: 2026-12-06
date_modified: 2026-12-06
canonical_url: https://github.com/IKE-Network/ike-docs/index.html
---

# Semantic Linebreak

Semantic Linebreak puts the prose of AsciiDoc files in one form of semantic line breaks. Each line is one conceptual chunk, so the history of a line in git, and in Komet, is the history of that chunk.

The rules are written once, in the module `semantic-linebreak-core`, and Komet uses the same rules for the text that enters an IKE Document.

## [#the-form](#the-form)The form

A *passage* is the text of a paragraph, of a list item, or of an admonition.

1. Each sentence starts a line.
2. A line ends after every comma, semicolon, colon and dash, whatever the length of the sentence. A piece of one word joins its neighbour, and the comma between the day and the year of a date ends no line.
3. A line ends before each of these words: `and`, `or`, `nor`, `with`, `without`, `but`, `because`, `although`, `though`, `unless`, `until`, `whereas`, `while`, `if`, `when`, `where`, `whether`, `rather`, `which`, `who` and `whose`.
4. A piece still longer than 72 columns breaks before a word.
5. A footnote stays where it is, and its text follows the same rules. A hidden index term between spaces has a line of its own. A hard line break stays.
6. No line ends inside inline code, a link, a cross reference, an attribute reference, or square brackets other than a footnote’s. No line begins with a mark AsciiDoc reads as structure.

The lines of a passage come from its words alone. A line end the rules do not call for is removed, and a second run changes nothing.

For example,

```
Patient is a 58-year old female with a history of hypertension and pre-diabetes.
She is currently taking lisinopril, 20 mg oral tablet, once daily for blood pressure control, which she has been on for the past 2 years with good adherence and tolerability.
```

becomes

```
Patient is a 58-year old female
with a history of hypertension
and pre-diabetes.
She is currently taking lisinopril,
20 mg oral tablet,
once daily for blood pressure control,
which she has been on for the past 2 years
with good adherence
and tolerability.
```

## [#what-is-prose](#what-is-prose)What is prose

Asciidoctor decides. The tool changes a passage only when three things hold.

- Asciidoctor names it as a paragraph, a list item’s text, an admonition paragraph or a description, and its text is exactly the file’s lines from its first line on. A paragraph with a comment line or a conditional inside it is therefore left as it is.
- The IKE dialect reader takes the same lines for one passage of prose. It gives what Asciidoctor cannot: where the passage ends, and where its inline elements are.
- The passage is not inside a listing, a literal, a verse, a passthrough, a table, a structured block such as an ANF statement, or a paragraph marked `[%hardbreaks]`, and it is not a reference entry.

After the change, Asciidoctor renders the file again, and a change after which the file renders differently is given back. So what a reader sees never changes.

## [#usage](#usage)Usage

```
# a file or a folder; a folder is walked for *.adoc files, skipping target folders
mvn slb:reformat -Dfile=src/docs/asciidoc/

# write nothing; report what would change
mvn slb:reformat -Dfile=src/docs/asciidoc/ -DdryRun=true
```

`file` defaults to `src/docs/asciidoc`. In a documentation build the goal puts any passage that is not in the form into it, and carries on. In a repository whose documents have not yet been put in the form, `dryRun` reports the count and writes nothing.

The same runs from the command line, from the root of `ike-docs`:

```
mvn exec:java -pl semantic-linebreak -Dexec.args="[--dry-run] [--verbose] <file.adoc or folder> ..."
```

| Parameter | Meaning |
| --- | --- |
| `file` | A file or a folder. Default `src/docs/asciidoc`. |
| `outputFile` | For a single file: write the result here, and leave the file as it is. |
| `dryRun` | Write nothing; report what would change. |
| `verbose` | Report each passage that changes. |
| `slb.skip` | Skip the goal. |

## [#putting-existing-documents-in-the-form](#putting-existing-documents-in-the-form)Putting existing documents in the form

Put a repository’s documents in the form as a commit of its own that changes nothing else, and list that commit in the repository’s `.git-blame-ignore-revs`, so that line blame and Komet’s line attribution pass over it.
