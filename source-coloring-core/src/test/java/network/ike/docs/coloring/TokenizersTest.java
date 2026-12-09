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

import java.util.List;
import java.util.Random;
import java.util.Set;

import static network.ike.docs.coloring.TokenKind.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenizersTest {

    /** The kind of the token that covers the first place a phrase stands in a text, or null when it is plain. */
    static TokenKind kindOf(String language, String text, String phrase) {
        return kindOf(language, text, phrase, 0);
    }

    static TokenKind kindOf(String language, String text, String phrase, int after) {
        return kindOf(Tokenizers.forLanguage(language).orElseThrow(), text, phrase, after);
    }

    static TokenKind kindOf(Tokenizer tokenizer, String text, String phrase, int after) {
        List<Token> tokens = tokenizer.tokens(text);
        int at = text.indexOf(phrase, after);
        if (at < 0) {
            throw new AssertionError("no " + phrase + " in the text");
        }
        for (Token token : tokens) {
            if (token.start() <= at && at + phrase.length() <= token.end()) {
                return token.kind();
            }
        }
        return null;
    }

    @Test
    void namesAreMatchedInAnyCaseAndPlainLanguagesHaveNone() {
        assertTrue(Tokenizers.forLanguage("Java").isPresent());
        assertTrue(Tokenizers.forLanguage(" yml ").isPresent());
        assertEquals("shell", Tokenizers.forLanguage("bash").orElseThrow().language());
        assertFalse(Tokenizers.forLanguage("text").isPresent());
        assertFalse(Tokenizers.forLanguage(null).isPresent());
    }

    @Test
    void java() {
        String code = """
                @Override
                public static String name(int count) {
                    // a comment
                    /* a block
                       comment */
                    String s = "a \\"quoted\\" string";
                    long n = 0x1F + 2.5e3;
                    return null;
                }
                """;
        assertEquals(ANNOTATION, kindOf("java", code, "@Override"));
        assertEquals(KEYWORD, kindOf("java", code, "public"));
        assertEquals(KEYWORD, kindOf("java", code, "int"));
        assertEquals(TYPE, kindOf("java", code, "String"));
        assertEquals(COMMENT, kindOf("java", code, "// a comment"));
        assertEquals(COMMENT, kindOf("java", code, "comment */"));
        assertEquals(STRING, kindOf("java", code, "\"a \\\"quoted\\\" string\""));
        assertEquals(NUMBER, kindOf("java", code, "0x1F"));
        assertEquals(NUMBER, kindOf("java", code, "2.5e3"));
        assertEquals(CONSTANT, kindOf("java", code, "null"));
        assertNull(kindOf("java", code, "count"));
    }

    @Test
    void javaTextBlock() {
        String code = "String s = \"\"\"\n    inside \"quotes\"\n    \"\"\";\nint x;";
        assertEquals(STRING, kindOf("java", code, "inside"));
        assertEquals(KEYWORD, kindOf("java", code, "int"));
    }

    @Test
    void xml() {
        String code = """
                <?xml version="1.0"?>
                <!-- a comment -->
                <dependency scope="test">a &amp; b<![CDATA[ x < y ]]></dependency>
                """;
        assertEquals(PREPROCESSOR, kindOf("xml", code, "<?xml version=\"1.0\"?>"));
        assertEquals(COMMENT, kindOf("xml", code, "a comment"));
        assertEquals(TAG, kindOf("xml", code, "<dependency"));
        assertEquals(ATTRIBUTE_NAME, kindOf("xml", code, "scope"));
        assertEquals(ATTRIBUTE_VALUE, kindOf("xml", code, "\"test\""));
        assertEquals(ESCAPE, kindOf("xml", code, "&amp;"));
        assertEquals(TAG, kindOf("xml", code, "</dependency"));
        assertNull(kindOf("xml", code, "x < y"));
    }

    @Test
    void yaml() {
        String code = """
                # settings
                name: ike-docs
                - key: "quoted"
                  count: 42
                  on: true
                url: http://example.org:8080/x
                """;
        assertEquals(COMMENT, kindOf("yaml", code, "# settings"));
        assertEquals(KEY, kindOf("yaml", code, "name"));
        assertEquals(KEY, kindOf("yaml", code, "key"));
        assertEquals(STRING, kindOf("yaml", code, "\"quoted\""));
        assertEquals(NUMBER, kindOf("yaml", code, "42"));
        assertEquals(CONSTANT, kindOf("yaml", code, "true"));
        assertEquals(KEY, kindOf("yaml", code, "url"));
        assertNull(kindOf("yaml", code, "ike-docs"));
    }

    @Test
    void sql() {
        String code = "-- rows\nSELECT name, count(*) FROM concept c WHERE c.kind = 'x''y' AND id > 10;";
        assertEquals(COMMENT, kindOf("sql", code, "-- rows"));
        assertEquals(KEYWORD, kindOf("sql", code, "SELECT"));
        assertEquals(BUILTIN, kindOf("sql", code, "count"));
        assertEquals(STRING, kindOf("sql", code, "'x''y'"));
        assertEquals(NUMBER, kindOf("sql", code, "10"));
        assertNull(kindOf("sql", code, "concept"));
    }

    @Test
    void shellColorsBuiltinsOnlyWhereACommandStands() {
        String code = "$ echo \"$HOME/x\" # say where\nmvn test -Dx=1 && cd target\nif [ -f x ]; then exit 1; fi";
        assertEquals(PROMPT, kindOf("bash", code, "$"));
        assertEquals(BUILTIN, kindOf("bash", code, "echo"));
        assertEquals(VARIABLE, kindOf("bash", code, "$HOME"));
        assertEquals(STRING, kindOf("bash", code, "/x\""));
        assertEquals(COMMENT, kindOf("bash", code, "# say where"));
        assertNull(kindOf("bash", code, "test"));
        assertEquals(BUILTIN, kindOf("bash", code, "cd"));
        assertEquals(KEYWORD, kindOf("bash", code, "if"));
        assertEquals(KEYWORD, kindOf("bash", code, "then"));
    }

    @Test
    void consoleLeavesOutputPlain() {
        String code = "$ ls -l \\\n  target\nexit status 0\n% echo done";
        assertEquals(PROMPT, kindOf("console", code, "$"));
        assertNull(kindOf("console", code, "exit"));
        assertEquals(BUILTIN, kindOf("console", code, "echo"));
    }

    @Test
    void cql() {
        String code = """
                library Example version '1.0'
                valueset "Diabetes": 'urn:oid:2.16'
                define "In Demographic":
                  exists [Condition: "Diabetes"] C where C.onset before @2024-01-01 // early
                """;
        assertEquals(KEYWORD, kindOf("cql", code, "library"));
        assertEquals(STRING, kindOf("cql", code, "'1.0'"));
        assertEquals(VARIABLE, kindOf("cql", code, "\"Diabetes\""));
        assertEquals(FUNCTION, kindOf("cql", code, "\"In Demographic\""));
        assertEquals(TYPE, kindOf("cql", code, "Condition"));
        assertEquals(CONSTANT, kindOf("cql", code, "@2024-01-01"));
        assertEquals(COMMENT, kindOf("cql", code, "// early"));
    }

    @Test
    void cssPythonJsonAndTheRest() {
        assertEquals(TYPE, kindOf("css", ".note p { color: #fff; }", ".note"));
        assertEquals(ATTRIBUTE_NAME, kindOf("css", ".note p { color: #fff; }", "color"));
        assertEquals(NUMBER, kindOf("css", ".note p { color: #fff; }", "#fff"));
        assertEquals(FUNCTION, kindOf("python", "def name(x):\n    return None", "name"));
        assertEquals(CONSTANT, kindOf("python", "def name(x):\n    return None", "None"));
        assertEquals(STRING, kindOf("python", "s = '''a\nb'''", "b"));
        assertEquals(KEY, kindOf("json", "{\"a\": \"b\", \"n\": 1}", "\"a\""));
        assertEquals(STRING, kindOf("json", "{\"a\": \"b\", \"n\": 1}", "\"b\""));
        assertEquals(KEY, kindOf("properties", "# c\nike.version = 3\n", "ike.version"));
        assertEquals(COMMENT, kindOf("properties", "# c\nike.version = 3\n", "# c"));
        assertEquals(TYPE, kindOf("protobuf", "message A { string name = 1; }", "string"));
        assertEquals(INSERTED, kindOf("diff", "--- a/x\n+++ b/x\n@@ -1 +1 @@\n-old\n+new\n", "+new"));
        assertEquals(DELETED, kindOf("diff", "--- a/x\n+++ b/x\n@@ -1 +1 @@\n-old\n+new\n", "-old"));
        assertEquals(META, kindOf("diff", "--- a/x\n+++ b/x\n@@ -1 +1 @@\n-old\n+new\n", "@@ -1 +1 @@"));
    }

    @Test
    void descriptionLogic() {
        String code = "Concept: \"millimeter\" (SCTID: 258673006)\n  SubClassOf: Unit of measure\n  Has dimension: Length\n";
        assertEquals(KEYWORD, kindOf("description-logic", code, "Concept:"));
        assertEquals(STRING, kindOf("description-logic", code, "\"millimeter\""));
        assertEquals(KEY, kindOf("description-logic", code, "SCTID"));
        assertEquals(NUMBER, kindOf("description-logic", code, "258673006"));
        assertEquals(KEYWORD, kindOf("description-logic", code, "SubClassOf:"));
        assertEquals(KEY, kindOf("description-logic", code, "Has dimension:"));
    }

    @Test
    void blockNotation() {
        String block = """
                topic:: candidate[Tissue reaction to wear particles] disp=PENDING
                statement_time:: [1963,1963] k:Year[year] @id=258707000
                decision: k:StartStatin[Start a statin?] @id=<LOINC 79423-0>
                  parameter = from k:sctid=50043002[] basis=cited domain (0,inf]
                  statement = anf:fda-2021-taqpath
                  source = "FDA 2021"
                """;
        assertEquals(KEY, kindOf("block-notation", block, "topic"));
        assertEquals(MARKUP, kindOf("block-notation", block, "::"));
        assertEquals(KEYWORD, kindOf("block-notation", block, "candidate"));
        assertEquals(EMPHASIS, kindOf("block-notation", block, "Tissue reaction to wear particles"));
        assertEquals(ATTRIBUTE_NAME, kindOf("block-notation", block, "disp"));
        assertEquals(ATTRIBUTE_VALUE, kindOf("block-notation", block, "PENDING"));
        assertEquals(NUMBER, kindOf("block-notation", block, "[1963,1963]"));
        assertEquals(BUILTIN, kindOf("block-notation", block, "k:"));
        assertEquals(TYPE, kindOf("block-notation", block, "Year"));
        assertNull(kindOf("block-notation", block, "[year]"));
        assertEquals(ANNOTATION, kindOf("block-notation", block, "@id=258707000"));
        assertEquals(ANNOTATION, kindOf("block-notation", block, "@id=<LOINC 79423-0>"));
        assertEquals(KEY, kindOf("block-notation", block, "decision"));
        assertEquals(KEY, kindOf("block-notation", block, "parameter"));
        assertEquals(KEYWORD, kindOf("block-notation", block, "from"));
        assertEquals(TYPE, kindOf("block-notation", block, "sctid=50043002"));
        assertEquals(ATTRIBUTE_NAME, kindOf("block-notation", block, "basis"));
        assertEquals(ATTRIBUTE_VALUE, kindOf("block-notation", block, "cited"));
        assertEquals(KEYWORD, kindOf("block-notation", block, "domain"));
        assertEquals(NUMBER, kindOf("block-notation", block, "(0,inf]"));
        assertEquals(LINK, kindOf("block-notation", block, "anf:fda-2021-taqpath"));
        assertEquals(STRING, kindOf("block-notation", block, "\"FDA 2021\""));
        assertEquals("block-notation", Tokenizers.forLanguage("anf").orElseThrow().language());
    }

    @Test
    void aKnowledgeBaseExtendsTheDefaultNotation() {
        BlockNotation fromKnowledgeBase = new BlockNotation(Set.of("Trial-Arm"), Set.of("versus"));
        BlockNotation extended = BlockNotation.DEFAULT.extendedBy(fromKnowledgeBase);
        assertTrue(extended.reads("anf"));
        assertTrue(extended.reads("trial-arm"));
        assertTrue(extended.joiningWords().containsAll(Set.of("from", "versus")));
        assertFalse(BlockNotation.DEFAULT.reads("trial-arm"));

        String text = "[trial-arm]\n----\narm: k:Statin[statin] versus k:Placebo[placebo]\n----\n";
        Tokenizer withKnowledgeBase = Tokenizers.asciiDoc(extended);
        assertEquals(KEY, kindOf(withKnowledgeBase, text, "arm", text.indexOf("arm:")));
        assertEquals(KEYWORD, kindOf(withKnowledgeBase, text, "versus", 0));
        assertNull(kindOf("asciidoc", text, "arm", text.indexOf("arm:")));
        assertNull(kindOf("asciidoc", text, "versus"));
    }

    @Test
    void everyTokenizerKeepsItsTokensInOrderAndInsideLines() {
        Random random = new Random(1442);
        String alphabet = "abcXYZ019 \t\n\"'`/*#<>{}[]()=:;,.-+_!?&|%$@\\=\r";
        for (String name : Tokenizers.names()) {
            Tokenizer tokenizer = Tokenizers.forLanguage(name).orElseThrow();
            for (int round = 0; round < 200; round++) {
                StringBuilder text = new StringBuilder();
                int length = random.nextInt(200);
                for (int i = 0; i < length; i++) {
                    text.append(alphabet.charAt(random.nextInt(alphabet.length())));
                }
                assertWellFormed(name, text.toString(), tokenizer.tokens(text));
            }
        }
    }

    static void assertWellFormed(String name, String text, List<Token> tokens) {
        int last = 0;
        for (Token token : tokens) {
            assertTrue(token.start() >= last, () -> name + ": out of order or overlapping at " + token + " in " + text);
            assertTrue(token.end() <= text.length(), () -> name + ": past the end " + token);
            for (int i = token.start(); i < token.end(); i++) {
                char c = text.charAt(i);
                assertTrue(c != '\n' && c != '\r', () -> name + ": a line end in " + token + " of " + text);
            }
            last = token.end();
        }
    }

    @Test
    void tokensByLineAreAtOffsetsInTheirLines() {
        String text = "/* one\ntwo */ x\n\nint";
        List<Token> tokens = Tokenizers.forLanguage("java").orElseThrow().tokens(text);
        List<List<Token>> lines = Tokens.byLine(text, tokens);
        assertEquals(4, lines.size());
        assertEquals(List.of(new Token(0, 6, COMMENT)), lines.get(0));
        assertEquals(List.of(new Token(0, 6, COMMENT)), lines.get(1));
        assertEquals(List.of(), lines.get(2));
        assertEquals(List.of(new Token(0, 3, KEYWORD)), lines.get(3));
    }

    @Test
    void htmlEscapesAndNeverCrossesALine() {
        String text = "/* a < b\n & c */";
        String html = HtmlSpans.render(text, Tokenizers.forLanguage("java").orElseThrow().tokens(text));
        assertEquals("<span class=\"tk-comment\">/* a &lt; b</span>\n<span class=\"tk-comment\"> &amp; c */</span>", html);
        String css = HtmlSpans.stylesheet("pre.ike");
        assertTrue(css.contains("pre.ike{background:#f7f7f8}"));
        assertTrue(css.contains("pre.ike .tk-comment{color:#999988;font-style:italic;}"));
        assertTrue(css.contains("pre.ike .tk-attribute-name{color:#000080;}"));
    }
}
