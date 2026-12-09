/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.coloring;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static network.ike.docs.coloring.TokenKind.*;
import static network.ike.docs.coloring.TokenizersTest.kindOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AsciiDocTokenizerTest {

    private static final String DOCUMENT = """
            = The Title
            :toc: left
            :source-language: yaml

            // a line comment
            == A Section

            A paragraph with *strong*, _emphasis_, `mono` and #marked# text,
            a {product} reference, <<other-section>>, https://example.org[a link]
            and k:sctid=258673006[millimeter] in snake_case_names.

            NOTE: An admonition.

            * a list item
            ** a nested one
            . an ordered one
            term:: its definition

            .A block title
            [source,java]
            ----
            public class A { } // <1>
            include::A.java[tag=body]
            int x;
            ----
            <1> The callout.

            ----
            key: value
            ----

            ////
            a comment block
            == not a section
            ////

            [cols="1,2"]
            |===
            |Name |Value
            a|cell
            |===

              an indented literal *not strong*

            image::diagram.svg[A diagram]
            ifdef::backend-html5[]
            """;

    @Test
    void structureOfLines() {
        assertEquals(HEADING, kindOf("asciidoc", DOCUMENT, "= The Title"));
        assertEquals(KEY, kindOf("asciidoc", DOCUMENT, ":toc:"));
        assertEquals(ATTRIBUTE_VALUE, kindOf("asciidoc", DOCUMENT, "left"));
        assertEquals(COMMENT, kindOf("asciidoc", DOCUMENT, "// a line comment"));
        assertEquals(HEADING, kindOf("asciidoc", DOCUMENT, "== A Section"));
        assertEquals(KEYWORD, kindOf("asciidoc", DOCUMENT, "NOTE:"));
        assertEquals(MARKUP, kindOf("asciidoc", DOCUMENT, "**", DOCUMENT.indexOf("a list item")));
        assertEquals(MARKUP, kindOf("asciidoc", DOCUMENT, "::", DOCUMENT.indexOf("term")));
        assertEquals(TITLE, kindOf("asciidoc", DOCUMENT, ".A block title"));
        assertEquals(ANNOTATION, kindOf("asciidoc", DOCUMENT, "[source,java]"));
        assertEquals(BUILTIN, kindOf("asciidoc", DOCUMENT, "image::"));
        assertEquals(LINK, kindOf("asciidoc", DOCUMENT, "diagram.svg"));
        assertEquals(PREPROCESSOR, kindOf("asciidoc", DOCUMENT, "ifdef::"));
    }

    @Test
    void inlineMarkup() {
        assertEquals(STRONG, kindOf("asciidoc", DOCUMENT, "*strong*"));
        assertEquals(EMPHASIS, kindOf("asciidoc", DOCUMENT, "_emphasis_"));
        assertEquals(MONO, kindOf("asciidoc", DOCUMENT, "`mono`"));
        assertEquals(MARK, kindOf("asciidoc", DOCUMENT, "#marked#"));
        assertEquals(VARIABLE, kindOf("asciidoc", DOCUMENT, "{product}"));
        assertEquals(LINK, kindOf("asciidoc", DOCUMENT, "<<other-section>>"));
        assertEquals(LINK, kindOf("asciidoc", DOCUMENT, "https://example.org[a link]"));
        assertEquals(BUILTIN, kindOf("asciidoc", DOCUMENT, "k:"));
        assertEquals(LINK, kindOf("asciidoc", DOCUMENT, "sctid=258673006"));
        assertNull(kindOf("asciidoc", DOCUMENT, "snake_case_names"));
    }

    @Test
    void aSourceBlockIsReadInItsLanguage() {
        assertEquals(MARKUP, kindOf("asciidoc", DOCUMENT, "----"));
        assertEquals(KEYWORD, kindOf("asciidoc", DOCUMENT, "public"));
        assertEquals(TYPE, kindOf("asciidoc", DOCUMENT, "A", DOCUMENT.indexOf("public class ") + 13));
        assertEquals(MARKUP, kindOf("asciidoc", DOCUMENT, "// <1>"));
        assertEquals(PREPROCESSOR, kindOf("asciidoc", DOCUMENT, "include::"));
        assertEquals(LINK, kindOf("asciidoc", DOCUMENT, "A.java"));
        assertEquals(KEYWORD, kindOf("asciidoc", DOCUMENT, "int", DOCUMENT.indexOf("include::")));
        assertEquals(MARKUP, kindOf("asciidoc", DOCUMENT, "<1>", DOCUMENT.indexOf("----\n<1>")));
    }

    @Test
    void aListingWithNoStyleIsReadInTheSourceLanguage() {
        assertEquals(KEY, kindOf("asciidoc", DOCUMENT, "key"));
    }

    @Test
    void aCommentBlockIsAllComment() {
        assertEquals(COMMENT, kindOf("asciidoc", DOCUMENT, "a comment block"));
        assertEquals(COMMENT, kindOf("asciidoc", DOCUMENT, "== not a section"));
    }

    @Test
    void tablesAndLiterals() {
        assertEquals(MARKUP, kindOf("asciidoc", DOCUMENT, "|==="));
        assertEquals(MARKUP, kindOf("asciidoc", DOCUMENT, "a|"));
        assertNull(kindOf("asciidoc", DOCUMENT, "Name"));
        assertNull(kindOf("asciidoc", DOCUMENT, "*not strong*"));
    }

    @Test
    void aDocumentInADocumentIsReadAsAsciiDoc() {
        String text = "[source,asciidoc]\n------\n== Inner\n----\ncode\n----\n------\nafter *bold*\n";
        assertEquals(HEADING, kindOf("asciidoc", text, "== Inner"));
        assertEquals(STRONG, kindOf("asciidoc", text, "*bold*"));
    }

    @Test
    void aSourceParagraphHasNoDelimiters() {
        String text = "[source,java]\npublic int x;\n\npublic prose\n";
        assertEquals(KEYWORD, kindOf("asciidoc", text, "public"));
        assertNull(kindOf("asciidoc", text, "public prose"));
    }

    @Test
    void aDescriptionListTermIsAKey() {
        assertEquals(KEY, kindOf("asciidoc", DOCUMENT, "term", DOCUMENT.indexOf("term::")));
        String text = "The *bold* part:: its definition\n";
        assertEquals(KEY, kindOf("asciidoc", text, "The "));
        assertEquals(STRONG, kindOf("asciidoc", text, "*bold*"));
        assertEquals(KEY, kindOf("asciidoc", text, " part"));
        assertEquals(MARKUP, kindOf("asciidoc", text, "::"));
        assertNull(kindOf("asciidoc", text, "its definition"));
    }

    /** Knowledge blocks as IKE Documents write them, and two blocks that are not. */
    private static final String KNOWLEDGE = """
            [anf,type=performance,id=charnley-1963]
            --
            topic:: candidate[Tissue reaction to wear particles] disp=PENDING
            statement_time:: [1963,1963] k:Year[year] @id=258707000
            --

            [device-record, id=jaw-implant]
            ----
            device: k:JawImplant[Interpositional jaw joint implant] @id=jaw-implant
              material: k:Fep[Fluorinated ethylene propylene film] @id=fep
              states = "A permanent implant."
            ----

            [graphlet-model, id=statin-model]
            ----
            decision: k:StartStatin[Start a statin?] @id=start-statin
              parameter = from k:AscvdRisk10[] @id=risk
            ----

            [no-such-block]
            ----
            decision: k:Plain[plain] from
            ----

            [source,anf]
            ----
            result:: [1,1] k:Presence[presence]
            ----
            """;

    @Test
    void aKnowledgeBlockIsReadInBlockNotation() {
        assertEquals(MARKUP, kindOf("asciidoc", KNOWLEDGE, "--"));
        assertEquals(KEY, kindOf("asciidoc", KNOWLEDGE, "topic"));
        assertEquals(KEYWORD, kindOf("asciidoc", KNOWLEDGE, "candidate"));
        assertEquals(EMPHASIS, kindOf("asciidoc", KNOWLEDGE, "Tissue reaction to wear particles"));
        assertEquals(NUMBER, kindOf("asciidoc", KNOWLEDGE, "[1963,1963]"));
        assertEquals(TYPE, kindOf("asciidoc", KNOWLEDGE, "Year"));
        assertEquals(ANNOTATION, kindOf("asciidoc", KNOWLEDGE, "@id=258707000"));
        assertEquals(KEY, kindOf("asciidoc", KNOWLEDGE, "material"));
        assertEquals(STRING, kindOf("asciidoc", KNOWLEDGE, "\"A permanent implant.\""));
        assertEquals(KEY, kindOf("asciidoc", KNOWLEDGE, "parameter"));
        assertEquals(KEYWORD, kindOf("asciidoc", KNOWLEDGE, "from"));
        assertEquals(KEY, kindOf("asciidoc", KNOWLEDGE, "result"));
    }

    @Test
    void aBlockOfAnotherStyleStaysPlain() {
        int other = KNOWLEDGE.indexOf("[no-such-block]");
        assertNull(kindOf("asciidoc", KNOWLEDGE, "decision", other));
        assertNull(kindOf("asciidoc", KNOWLEDGE, "from", other));
    }

    @Test
    void theDocumentsOfThisRepositoryReadWellFormed() throws IOException {
        Path root = Path.of("..").toAbsolutePath().normalize();
        Tokenizer asciidoc = Tokenizers.forLanguage("asciidoc").orElseThrow();
        List<Path> documents;
        try (Stream<Path> walk = Files.walk(root)) {
            documents = walk.filter(p -> p.toString().endsWith(".adoc"))
                    .filter(p -> !p.toString().contains("/target/"))
                    .limit(400)
                    .toList();
        }
        for (Path document : documents) {
            String text = Files.readString(document);
            TokenizersTest.assertWellFormed(document.toString(), text, asciidoc.tokens(text));
        }
    }
}
