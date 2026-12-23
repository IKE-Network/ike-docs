/*
 * Copyright 2026 knowledge.design
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package design.knowledge.stamp.adoc.dialect;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IkeDialectParserTest {

    /** Far longer than any of these parses takes (well under a second), short enough that a hang fails soon. */
    private static final Duration PARSE_LIMIT = Duration.ofSeconds(10);

    /** A lab topic of 829 lines exercising sections, a listing, tables, lists with continuations and an admonition. */
    private static Document lease;

    @BeforeAll
    static void parseFixture() throws IOException {
        try (InputStream in = IkeDialectParserTest.class.getResourceAsStream("/dialect/dev-working-set-lease.adoc")) {
            lease = IkeDialectParser.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        assertEquals(829, lease.lines().size());
    }

    @Test
    void headerYieldsTitleAnchorAndJoinedAttributes() {
        assertEquals("Working-Set Leases — Single Writer Across Machines", lease.title());
        assertEquals("dev-working-set-lease", lease.root().anchor());
        assertEquals(20, lease.root().headingLine());
        assertEquals("dev-working-set-lease", lease.topicId().orElseThrow());
        assertEquals("proposed", lease.attribute("topic-status").orElseThrow());
        String note = lease.attribute("topic-scope-note").orElseThrow();
        assertTrue(note.startsWith("The coordination protocol that gives every openable project root in the synced"), note);
        assertTrue(note.endsWith("released as ike-lease 7."), note);
        assertFalse(note.contains("\\"), "continuation backslashes are joined away");
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 19, 20), lease.root().lines(),
                "the document owns its header comments, attribute lines, anchor and title; blank line 18 belongs to no block");
    }

    @Test
    void everyNonBlankLineIsOwnedByExactlyOneBlock() {
        assertOwnedOnce(lease);
    }

    @Test
    void sectionsNestByLevel() {
        List<Block> top = lease.root().children().stream().filter(b -> b.kind() == Block.Kind.SECTION).toList();
        assertEquals(15, top.size(), "fifteen level-1 sections");
        assertEquals("The missing invariant", top.get(0).title());
        assertEquals(32, top.get(0).headingLine());
        assertEquals(1, top.get(0).level());
        assertEquals("Change Log", top.getLast().title());
        assertEquals(829, top.getLast().lastLine());
        Block materialization = top.get(6);
        assertEquals("Git-state materialization at the open gesture", materialization.title());
        Block firstUnderIt = materialization.children().getFirst();
        assertEquals("dev-working-set-lease-materialization", firstUnderIt.anchor(), "an anchor after a heading anchors the next block");
    }

    @Test
    void listingKeepsItsAttributeLineAndDelimiters() {
        Block listing = find(Block.Kind.LISTING, 137);
        assertEquals("[source,yaml]", listing.parameters());
        assertEquals(137, listing.firstLine());
        assertEquals(149, listing.lastLine());
        assertEquals(13, listing.lines().size(), "attribute line, opening ----, ten lines, closing ----");
        assertTrue(lease.referencesOn(146).isEmpty(), "no references are read inside a listing");
    }

    @Test
    void tableHasTitleParametersAndRows() {
        Block table = find(Block.Kind.TABLE, 177);
        assertEquals("TTL semantics", table.title());
        assertEquals("[cols=\"1,2,2\", options=\"header\"]", table.parameters());
        assertEquals(189, table.lastLine());
        List<Block> rows = table.children();
        assertEquals(3, rows.size());
        assertEquals(List.of(180), rows.get(0).lines());
        assertEquals(List.of(182, 183, 184), rows.get(1).lines());
        assertEquals(List.of(186, 187, 188), rows.get(2).lines());
        assertEquals(Block.Kind.TABLE_ROW, rows.get(0).kind());
    }

    @Test
    void admonitionParagraphTakesItsLabelAsParameters() {
        Block important = find(Block.Kind.ADMONITION, 209);
        assertEquals("[IMPORTANT]", important.parameters());
        assertEquals(209, important.firstLine());
    }

    @Test
    void descriptionListCarriesTermsAndContinuationBlocks() {
        Block list = find(Block.Kind.LIST, 215);
        assertEquals("[description]", list.parameters());
        List<Block> items = list.children();
        assertEquals(4, items.size(), "the four components");
        assertEquals("Lease daemon (per machine)", items.get(0).title());
        assertEquals("IntelliJ plugin (Java)", items.get(1).title());
        assertEquals("Claude Code hook", items.get(2).title());
        assertEquals("SSH", items.get(3).title());
        Block plugin = items.get(1);
        assertTrue(plugin.lines().contains(241), "the + line belongs to the item");
        assertEquals(2, plugin.children().size(), "two paragraphs attached by +");
        assertEquals(Block.Kind.PARAGRAPH, plugin.children().get(0).kind());
        assertEquals(242, plugin.children().get(0).firstLine());
        assertEquals(245, plugin.children().get(0).lastLine());
        assertEquals(254, plugin.lastLine(), "the item ends before the blank line that precedes the next term");
    }

    @Test
    void orderedListHasFourSteps() {
        Block steps = find(Block.Kind.LIST, 291);
        assertEquals("[ordered]", steps.parameters());
        assertEquals(List.of(291, 293, 300, 304), steps.children().stream().map(Block::firstLine).toList());
    }

    @Test
    void inlineReferencesAreFoundOnTheirLines() {
        Reference flow = lease.referencesOn(22).getFirst();
        assertEquals(Reference.Kind.INDEX_TERM, flow.kind());
        assertEquals("working-set lease", flow.target());
        assertEquals("flow", flow.text());
        Reference macro = lease.referencesOn(50).getFirst();
        assertEquals(Reference.Kind.INDEX_TERM, macro.kind());
        assertEquals("multi-machine development, single-writer", macro.target());
        Reference headerXref = lease.referencesOn(11).getFirst();
        assertEquals(Reference.Kind.CROSS_REFERENCE, headerXref.kind());
        assertEquals("dev-workspace-syncthing", headerXref.target());
        assertEquals("xref:dev-workspace-syncthing[]", headerXref.raw());
        List<Reference> shortXrefs = lease.references().stream()
                .filter(r -> r.target().equals("dev-working-set-lease-materialization") && r.raw().startsWith("<<")).toList();
        assertEquals(List.of(225, 245, 459), shortXrefs.stream().map(Reference::line).toList());
        assertEquals(Reference.Kind.CROSS_REFERENCE, shortXrefs.getFirst().kind());
        assertEquals(32, lease.references().size(), "21 index terms and 11 cross references, none from the listing");
        assertEquals(21, lease.references().stream().filter(r -> r.kind() == Reference.Kind.INDEX_TERM).count());
        assertEquals(150, lease.blocks().size(), "15 sections, 48 paragraphs, 14 lists with 51 items, 4 tables with 15 rows, a listing, an admonition, the document");
    }

    @Test
    void bibliographyEntriesTurnMatchingShortReferencesIntoCitations() {
        Document doc = IkeDialectParser.parse("""
                [[arch-refs]]
                = References

                See <<aho1977>> and <<other-topic,that one>>.

                [bibliography]
                - [[[aho1977]]] Aho, A.V. (1977). _Principles_.
                - [[[codd1970]]] Codd, E.F. (1970). A relational model.
                """);
        assertOwnedOnce(doc);
        Block list = doc.blocks().stream().filter(b -> b.kind() == Block.Kind.LIST).findFirst().orElseThrow();
        assertEquals("[bibliography]", list.parameters());
        assertEquals(List.of("aho1977", "codd1970"), list.children().stream().map(Block::anchor).toList());
        assertEquals(Block.Kind.BIBLIOGRAPHY_ENTRY, list.children().getFirst().kind());
        List<Reference> refs = doc.referencesOn(4);
        assertEquals(Reference.Kind.CITATION, refs.get(0).kind());
        assertEquals("aho1977", refs.get(0).target());
        assertEquals(Reference.Kind.CROSS_REFERENCE, refs.get(1).kind());
        assertEquals("other-topic", refs.get(1).target());
        assertEquals("that one", refs.get(1).text());
    }

    @Test
    void listsNestAndContinuationsAttachBlocks() {
        Document doc = IkeDialectParser.parse("""
                = Nesting

                * one
                ** one-a
                * two
                +
                [anf]
                --
                statement
                --

                //-
                . first
                * mixed nested
                . second

                image::pic.svg[Alt text]
                include::other.adoc[leveloffset=+1]
                ifndef::env-site[]
                hidden
                endif::[]
                """);
        assertOwnedOnce(doc);
        List<Block> top = doc.root().children();
        Block bullets = top.get(0);
        assertEquals(Block.Kind.LIST, bullets.kind());
        assertEquals(2, bullets.children().size());
        Block one = bullets.children().get(0);
        assertEquals(1, one.children().size());
        assertEquals(Block.Kind.LIST, one.children().getFirst().kind());
        assertEquals(2, one.children().getFirst().level());
        Block two = bullets.children().get(1);
        assertEquals(Block.Kind.OPEN, two.children().getFirst().kind());
        assertEquals("[anf]", two.children().getFirst().parameters());
        assertEquals("statement", doc.line(two.children().getFirst().children().getFirst().firstLine()));
        assertEquals(Block.Kind.OPAQUE, top.get(1).kind(), "the //- separator line");
        Block steps = top.get(2);
        assertEquals("[ordered]", steps.parameters());
        assertEquals(2, steps.children().size());
        assertEquals(Block.Kind.LIST, steps.children().get(0).children().getFirst().kind(), "a list of another kind nests");
        Block image = doc.blocks().stream().filter(b -> b.kind() == Block.Kind.IMAGE).findFirst().orElseThrow();
        assertEquals("pic.svg", image.title());
        assertEquals("[Alt text]", image.parameters());
        Reference include = doc.references().stream().filter(r -> r.kind() == Reference.Kind.INCLUDE).findFirst().orElseThrow();
        assertEquals("other.adoc", include.target());
        assertEquals("leveloffset=+1", include.text());
        Reference conditional = doc.references().stream().filter(r -> r.kind() == Reference.Kind.CONDITIONAL).findFirst().orElseThrow();
        assertEquals("env-site", conditional.target());
        assertTrue(conditional.negated());
    }

    @Test
    void verbatimAndCommentLinesYieldNoReferencesAndEstimateMarksAreRead() {
        Document doc = IkeDialectParser.parse("""
                = Marks

                // a comment with xref:ignored[] in it
                Around 1,200 patientspass:[<sup class="ours-mark" title="our estimate">†</sup><span class="ours-note">Our estimate, open to revision.</span>] a year.

                ----
                <<not-a-ref>> indexterm:[not, one]
                ----
                A footnote.footnote:[Says who.] See link:https://example.org/x[the site] and https://example.org/y.
                """);
        assertOwnedOnce(doc);
        assertTrue(doc.referencesOn(3).isEmpty());
        assertTrue(doc.referencesOn(7).isEmpty());
        Reference estimate = doc.referencesOn(4).getFirst();
        assertEquals(Reference.Kind.ESTIMATE_MARK, estimate.kind());
        assertEquals("Our estimate, open to revision.", estimate.target());
        List<Reference> last = doc.referencesOn(9);
        assertEquals(List.of(Reference.Kind.FOOTNOTE, Reference.Kind.LINK, Reference.Kind.LINK), last.stream().map(Reference::kind).toList());
        assertEquals("Says who.", last.get(0).target());
        assertEquals("https://example.org/x", last.get(1).target());
        assertEquals("the site", last.get(1).text());
        assertEquals("https://example.org/y", last.get(2).target());
    }

    @Test
    void textWithoutTrailingNewlineAndEmptyTextParse() {
        assertEquals(2, IkeDialectParser.parse("= T\nline").lines().size());
        assertEquals(2, IkeDialectParser.parse("= T\nline\n").lines().size());
        Document empty = IkeDialectParser.parse("");
        assertEquals("", empty.title());
        assertTrue(empty.blocks().size() == 1);
    }

    // ── a heading line where no section can open ─────────────────────────────
    //
    // Asciidoctor 2.0.26 opens sections only at the top level of a document. Inside a delimited block, and in a
    // block attached to a list item by a + line, a line written as a heading is prose: it begins a paragraph, goes
    // on with the paragraph above it, or wraps the list item above it. Under a [discrete] attribute line it is a
    // discrete heading, which opens no section. Each case below was read through Asciidoctor first, and the parser
    // is held to the same reading. The parser once never returned from these texts: a paragraph that began at a
    // heading line owned no line, and was asked for again for ever (IKE-Network/ike-issues#1504).

    @Test
    void headingLineInAnExampleBlockIsAParagraphOfTheBlock() {
        Document doc = parseInTime("""
                = Title

                ====

                == Words in an example.

                ====

                .A title
                Words with a title.
                """);
        assertOwnedOnce(doc);
        assertNoSections(doc);
        List<Block> top = doc.root().children();
        assertEquals(2, top.size(), "the example block and the titled paragraph");
        Block example = top.get(0);
        assertEquals(Block.Kind.EXAMPLE, example.kind());
        assertEquals(List.of(3, 7), example.lines(), "the two fences");
        assertEquals(1, example.children().size());
        Block words = example.children().getFirst();
        assertEquals(Block.Kind.PARAGRAPH, words.kind());
        assertEquals(List.of(5), words.lines());
        assertEquals("", words.title(), "the line is the paragraph's text, not a title");
        assertEquals(0, words.headingLine());
        assertEquals(LineKinds.Kind.PROSE, LineKinds.of(doc).get(4), "line 5 is prose");
        Block titled = top.get(1);
        assertEquals(Block.Kind.PARAGRAPH, titled.kind());
        assertEquals("A title", titled.title());
        assertEquals(List.of(9, 10), titled.lines());
    }

    @ParameterizedTest(name = "{2} {0} is {1}")
    @CsvSource(delimiter = ';', value = {
            "====; EXAMPLE; ''",
            "======; EXAMPLE; ''",
            "****; SIDEBAR; ''",
            "____; QUOTE; ''",
            "--; OPEN; ''",
            "====; ADMONITION; [NOTE]",
            "--; OPEN; [NOTE]",
    })
    void headingLineInABlockThatHoldsBlocksIsAParagraphOfThatBlock(String fence, Block.Kind kind, String attribute) {
        List<String> lines = new ArrayList<>(List.of("= Title", ""));
        if (!attribute.isEmpty()) {
            lines.add(attribute);
        }
        lines.addAll(List.of(fence, "== Words in a block.", "", "After.", fence, "", "Tail."));
        Document doc = parseInTime(lines);
        assertOwnedOnce(doc);
        assertNoSections(doc);
        int heading = lines.indexOf("== Words in a block.") + 1;
        Block block = doc.root().children().getFirst();
        assertEquals(kind, block.kind());
        assertEquals(heading + 3, block.lastLine(), "the block closes at its second fence");
        assertEquals(2, block.children().size(), "the heading line and the paragraph after it");
        Block words = block.children().get(0);
        assertEquals(Block.Kind.PARAGRAPH, words.kind());
        assertEquals(List.of(heading), words.lines());
        assertEquals(List.of(heading + 2), block.children().get(1).lines());
        assertEquals(Block.Kind.PARAGRAPH, doc.root().children().get(1).kind(), "the paragraph after the block");
    }

    @ParameterizedTest(name = "a level {index} heading line")
    @ValueSource(strings = {"= One.", "== Two.", "=== Three.", "==== Four.", "===== Five.", "====== Six."})
    void headingLineOfAnyLevelInABlockIsAParagraph(String heading) {
        Document doc = parseInTime(List.of("= Title", "", "--", heading, "--"));
        assertOwnedOnce(doc);
        assertNoSections(doc);
        Block open = doc.root().children().getFirst();
        assertEquals(Block.Kind.OPEN, open.kind());
        assertEquals(Block.Kind.PARAGRAPH, open.children().getFirst().kind());
        assertEquals(List.of(4), open.children().getFirst().lines());
    }

    @ParameterizedTest(name = "{0} keeps the line in a {1}")
    @CsvSource(delimiter = ';', value = {
            "----; LISTING",
            "....; LITERAL",
            "////; OPAQUE",
            "++++; OPAQUE",
            "|===; TABLE_ROW",
    })
    void headingLineInABlockKeptAsWrittenStaysALineOfThatBlock(String fence, Block.Kind owner) {
        Document doc = parseInTime(List.of("= Title", "", fence, "== Words kept as written.", fence, "", "Tail."));
        assertOwnedOnce(doc);
        assertNoSections(doc);
        Block owning = doc.blocks().stream().filter(b -> b.lines().contains(4)).findFirst().orElseThrow();
        assertEquals(owner, owning.kind());
        assertEquals(5, doc.root().children().getFirst().lastLine(), "the block closes at its second fence");
        assertTrue(doc.blocks().stream().noneMatch(b -> b.kind() == Block.Kind.PARAGRAPH && b.firstLine() < 7),
                "no paragraph is read inside the block");
    }

    @Test
    void headingLinesInNestedExampleBlocksAreParagraphsOfTheirOwnBlock() {
        Document doc = parseInTime("""
                = Title

                ====
                Outer.

                =====
                == Words in the inner example.
                =====

                == Words in the outer example.
                ====

                Tail.
                """);
        assertOwnedOnce(doc);
        assertNoSections(doc);
        Block outer = doc.root().children().get(0);
        assertEquals(Block.Kind.EXAMPLE, outer.kind());
        assertEquals(List.of(3, 11), outer.lines());
        assertEquals(List.of(Block.Kind.PARAGRAPH, Block.Kind.EXAMPLE, Block.Kind.PARAGRAPH),
                outer.children().stream().map(Block::kind).toList());
        Block inner = outer.children().get(1);
        assertEquals(List.of(6, 8), inner.lines());
        assertEquals(1, inner.children().size());
        assertEquals(Block.Kind.PARAGRAPH, inner.children().getFirst().kind());
        assertEquals(List.of(7), inner.children().getFirst().lines());
        assertEquals(List.of(10), outer.children().get(2).lines());
        assertEquals(List.of(13), doc.root().children().get(1).lines());
    }

    @Test
    void headingLineRightUnderProseInABlockGoesOnWithThatParagraph() {
        Document doc = parseInTime("""
                = Title

                ====
                Words.
                == More words on the next line.
                And a third.
                ====
                """);
        assertOwnedOnce(doc);
        assertNoSections(doc);
        Block example = doc.root().children().getFirst();
        assertEquals(1, example.children().size(), "one paragraph of three lines");
        assertEquals(Block.Kind.PARAGRAPH, example.children().getFirst().kind());
        assertEquals(List.of(4, 5, 6), example.children().getFirst().lines());
    }

    @Test
    void headingLineRightUnderAListItemInABlockWrapsThatItem() {
        Document doc = parseInTime("""
                = Title

                ====
                * item one
                == Words after an item.
                * item two

                == Words after a blank line.
                ====
                """);
        assertOwnedOnce(doc);
        assertNoSections(doc);
        Block example = doc.root().children().getFirst();
        assertEquals(List.of(Block.Kind.LIST, Block.Kind.PARAGRAPH), example.children().stream().map(Block::kind).toList());
        List<Block> items = example.children().get(0).children();
        assertEquals(2, items.size());
        assertEquals(List.of(4, 5), items.get(0).lines(), "the heading line is the item's wrapped text");
        assertEquals(List.of(6), items.get(1).lines());
        assertEquals(List.of(8), example.children().get(1).lines(), "after a blank line the list has ended");
    }

    @Test
    void headingLineAfterAListContinuationIsAParagraphOfTheItem() {
        Document inBlock = parseInTime("""
                = Title

                ====
                * item one
                +
                == Words after a plus.
                ====

                Tail.
                """);
        assertOwnedOnce(inBlock);
        assertNoSections(inBlock);
        Block item = inBlock.root().children().getFirst().children().getFirst().children().getFirst();
        assertEquals(Block.Kind.LIST_ITEM, item.kind());
        assertEquals(List.of(4, 5), item.lines());
        assertEquals(1, item.children().size());
        assertEquals(Block.Kind.PARAGRAPH, item.children().getFirst().kind());
        assertEquals(List.of(6), item.children().getFirst().lines());

        Document atTop = parseInTime("""
                = Title

                * item one
                +
                == Words after a plus.

                Tail.
                """);
        assertOwnedOnce(atTop);
        assertNoSections(atTop);
        Block topItem = atTop.root().children().getFirst().children().getFirst();
        assertEquals(List.of(3, 4), topItem.lines());
        assertEquals(1, topItem.children().size());
        assertEquals(Block.Kind.PARAGRAPH, topItem.children().getFirst().kind());
        assertEquals(List.of(5), topItem.children().getFirst().lines(), "a block always owns the line it starts at");
        assertEquals(List.of(7), atTop.root().children().get(1).lines());
    }

    @Test
    void discreteHeadingInABlockIsASectionWithNoChildren() {
        // the form a walkthrough keeps a step together with: an unbreakable open block that begins with its heading
        Document doc = parseInTime("""
                = Title

                == The steps

                [%unbreakable]
                --
                [discrete]
                === Step A. A complication is a finding, due to COVID-19

                *Show.* One of the five complications.
                --

                After the step.
                """);
        assertOwnedOnce(doc);
        Block steps = doc.root().children().getFirst();
        assertEquals("The steps", steps.title());
        assertEquals(List.of(Block.Kind.OPEN, Block.Kind.PARAGRAPH), steps.children().stream().map(Block::kind).toList(),
                "the discrete heading opens no section: the paragraph after the block is still under The steps");
        Block open = steps.children().get(0);
        assertEquals("[%unbreakable]", open.parameters());
        assertEquals(List.of(5, 6, 11), open.lines());
        assertEquals(2, open.children().size());
        Block heading = open.children().get(0);
        assertEquals(Block.Kind.SECTION, heading.kind());
        assertEquals(2, heading.level());
        assertEquals("Step A. A complication is a finding, due to COVID-19", heading.title());
        assertEquals("[discrete]", heading.parameters());
        assertEquals(8, heading.headingLine());
        assertEquals(List.of(7, 8), heading.lines());
        assertTrue(heading.children().isEmpty(), "what follows it belongs to the block, not to the heading");
        assertEquals(Block.Kind.PARAGRAPH, open.children().get(1).kind());
        assertEquals(List.of(10), open.children().get(1).lines());
        List<LineKinds.Kind> kinds = LineKinds.of(doc);
        assertEquals(LineKinds.Kind.BLOCK_ATTRIBUTE, kinds.get(6));
        assertEquals(LineKinds.Kind.HEADING, kinds.get(7), "line 8 is a heading, so its words are a title and not prose");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"[discrete]", "[float]", "[discrete#step-a]", "[discrete.step]", "[discrete%unbreakable]",
            "[discrete,role=step]", "[discrete, role=step]", "[.step]|[discrete]", "[discrete]|[.step]", "[[step-a]]|[discrete]"})
    void discreteHeadingIsReadInEverySpellingAsciidoctorReads(String above) {
        List<String> lines = new ArrayList<>(List.of("= Title", "", "--"));
        lines.addAll(List.of(above.split("\\|")));
        lines.addAll(List.of("=== A step", "--"));
        Document doc = parseInTime(lines);
        assertOwnedOnce(doc);
        Block heading = doc.root().children().getFirst().children().getFirst();
        assertEquals(Block.Kind.SECTION, heading.kind());
        assertEquals("A step", heading.title());
        assertEquals(lines.indexOf("=== A step") + 1, heading.headingLine());
        assertTrue(heading.children().isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"[.step]", "[DISCRETE]", "[source]", "[discretely]"})
    void headingLineUnderAnotherAttributeLineInABlockIsStillProse(String above) {
        Document doc = parseInTime(List.of("= Title", "", "--", above, "=== A step", "--"));
        assertOwnedOnce(doc);
        assertNoSections(doc);
        Block words = doc.root().children().getFirst().children().getFirst();
        assertEquals(Block.Kind.PARAGRAPH, words.kind());
        assertEquals(above, words.parameters());
        assertEquals(List.of(4, 5), words.lines());
    }

    @Test
    void discreteHeadingAfterAListContinuationBelongsToTheItem() {
        Document doc = parseInTime("""
                = Title

                * item one
                +
                [discrete]
                == Discrete after a plus

                Tail.
                """);
        assertOwnedOnce(doc);
        assertEquals(List.of(Block.Kind.LIST, Block.Kind.PARAGRAPH), doc.root().children().stream().map(Block::kind).toList());
        Block item = doc.root().children().getFirst().children().getFirst();
        assertEquals(List.of(3, 4), item.lines());
        assertEquals(1, item.children().size());
        Block heading = item.children().getFirst();
        assertEquals(Block.Kind.SECTION, heading.kind());
        assertEquals(1, heading.level());
        assertEquals("Discrete after a plus", heading.title());
        assertEquals(List.of(5, 6), heading.lines());
        assertTrue(heading.children().isEmpty());
    }

    @Test
    void atTheTopLevelAHeadingLineStillOpensASection() {
        Document underProse = parseInTime("""
                = Title

                Words.
                == A heading right under prose
                More.
                """);
        assertOwnedOnce(underProse);
        assertEquals(List.of(Block.Kind.PARAGRAPH, Block.Kind.SECTION), underProse.root().children().stream().map(Block::kind).toList());
        assertEquals(List.of(3), underProse.root().children().get(0).lines());
        assertEquals(4, underProse.root().children().get(1).headingLine());

        Document underItem = parseInTime("""
                = Title

                * item one
                == A heading right under an item
                More.
                """);
        assertOwnedOnce(underItem);
        assertEquals(List.of(Block.Kind.LIST, Block.Kind.SECTION), underItem.root().children().stream().map(Block::kind).toList());
        assertEquals(List.of(3), underItem.root().children().get(0).children().getFirst().lines());
        assertEquals(4, underItem.root().children().get(1).headingLine());
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    /** Parses under a time limit: a parse that never returns fails its test instead of holding the build. */
    private static Document parseInTime(String text) {
        return assertTimeoutPreemptively(PARSE_LIMIT, () -> IkeDialectParser.parse(text), "the parser did not return");
    }

    private static Document parseInTime(List<String> lines) {
        return assertTimeoutPreemptively(PARSE_LIMIT, () -> IkeDialectParser.parse(lines), "the parser did not return");
    }

    private static void assertNoSections(Document doc) {
        assertTrue(doc.blocks().stream().noneMatch(b -> b.kind() == Block.Kind.SECTION),
                () -> "no section opens: " + doc.blocks().stream().map(Block::toString).toList());
    }

    private static Block find(Block.Kind kind, int firstLine) {
        return lease.blocks().stream().filter(b -> b.kind() == kind && b.firstLine() == firstLine).findFirst()
                .orElseThrow(() -> new AssertionError("no " + kind + " starting at line " + firstLine + " among\n"
                        + String.join("\n", lease.blocks().stream().map(Block::toString).toList())));
    }

    private static void assertOwnedOnce(Document doc) {
        Map<Integer, Integer> owners = new HashMap<>();
        for (Block block : doc.blocks()) {
            for (int line : block.lines()) {
                owners.merge(line, 1, Integer::sum);
            }
        }
        for (int i = 1; i <= doc.lines().size(); i++) {
            int count = owners.getOrDefault(i, 0);
            if (doc.line(i).isBlank()) {
                assertTrue(count <= 1, "blank line " + i + " owned " + count + " times");
            } else {
                assertEquals(1, count, "line " + i + " '" + doc.line(i) + "' owned " + count + " times");
            }
        }
    }
}
