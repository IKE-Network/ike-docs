/*
 * Copyright © 2026 IKE Network (support@ike.network)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.koncept;

import network.ike.docs.bpmn.BpmnText;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The {@code [bpmn]} block in a build (IKE-Network/ike-issues#1520): a small diagram of a book
 * loan, whose Catalogue pool and whose Shelve the book sub-process each name another process.
 * The documents here are converted by an Asciidoctor that registers the extension as a build
 * does, and the findings are what its log receives.
 */
class BpmnBlockRenderingTest {

    /** The lines between the fences: eight of the process, and eight of the layout. */
    static final String LOAN = """
            process: k:Loan[Book loan] @id=loan
              main pool library: Library
                start asked: Asked
                  then shelve
                subprocess shelve: Shelve the book
                  process = k:Shelving[] @id=shelving
                  then done
                end done: Done
              pool catalogue: Catalogue
                process = k:Catalogue[Catalogue search] @id=catalogue
                sends to asked
            layout:
              library at 0,100 size 400x120
              catalogue at 0,0 size 400x60
              asked at 60,142
              shelve at 150,120
              done at 320,142
              asked then shelve: 96,160 150,160
              shelve then done: 250,160 320,160
              catalogue sends to asked: 78,60 78,142
            """;

    /** The block as a topic writes it. */
    static final String BLOCK = """
            [bpmn, id=loan, alt="A reader asks for a book, and the book is shelved again."]
            .How a book is lent
            ----
            %s----
            """.formatted(LOAN);

    /** The two texts the diagram links to, each with a cross reference back. */
    static final String TARGETS = """

            [[catalogue]]
            == Catalogue search

            The xref:loan[loan] begins here.

            [[shelving]]
            == Shelving

            See <<loan>>.
            """;

    private static Asciidoctor asciidoctor;
    private static final List<LogRecord> LOGGED = new CopyOnWriteArrayList<>();

    @BeforeAll
    static void setup() {
        asciidoctor = Asciidoctor.Factory.create();             // the extension registers itself, as in a build
        asciidoctor.registerLogHandler(LOGGED::add);
        asciidoctor.getConverterRegistry().register(DecisionTreeBlockRenderingTest.PassthroughConverter.class);
    }

    @AfterAll
    static void teardown() {
        if (asciidoctor != null) {
            asciidoctor.close();
        }
    }

    @BeforeEach
    void forget() {
        LOGGED.clear();
    }

    private static String html(String source) {
        return asciidoctor.convert(source, Options.builder().safe(SafeMode.UNSAFE).build());
    }

    private static String to(String backend, String source) {
        return asciidoctor.convert(source, Options.builder().safe(SafeMode.UNSAFE).backend(backend).build());
    }

    private static List<LogRecord> logged(Severity severity) {
        return LOGGED.stream().filter(record -> record.getSeverity() == severity
                && record.getMessage().contains("bpmn:")).toList();
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + part.length())) {
            count++;
        }
        return count;
    }

    @Test
    void theDiagramOfTheseTestsIsSound() {
        BpmnText.Parsed parsed = BpmnText.read(LOAN);

        assertTrue(parsed.sound(), () -> "problems: " + parsed.problems());
    }

    @Test
    void theBlockIsDrawnInThePageWithItsAnchorItsCaptionAndItsLinks() {
        String html = html(BLOCK + TARGETS);

        assertTrue(html.contains("<div id=\"loan\" class=\"imageblock bpmn-diagram\">\n<div class=\"content\">\n<svg "), html);
        assertEquals(1, count(html, "id=\"loan\""), "the anchor is written once");
        assertTrue(html.contains("<div class=\"title\">Figure 1. How a book is lent</div>"), html);
        assertEquals(1, count(html, "<a href=\"#catalogue\" xlink:href=\"#catalogue\">"), html);
        assertEquals(1, count(html, "<a href=\"#shelving\" xlink:href=\"#shelving\">"), html);
        assertTrue(html.contains(">Shelve the book</text>"), html);
        assertTrue(html.contains(" role=\"group\" aria-label=\"How a book is lent\""), "a name for a reader who does not see it");
        assertTrue(html.contains("<desc>A reader asks for a book, and the book is shelved again.</desc>"), html);
        assertFalse(html.contains("main pool library"), "the text is drawn, and not shown");
        assertEquals(List.of(), LOGGED.stream().filter(record -> record.getMessage().contains("bpmn:"))
                .map(LogRecord::getMessage).toList(), "nothing is wrong");
    }

    @Test
    void aCrossReferenceToTheBlockLeadsToItAndIsCalledByItsTitle() {
        String html = html(BLOCK + TARGETS);

        assertTrue(html.contains("<a href=\"#loan\">loan</a>"), html);
        assertTrue(html.contains("See <a href=\"#loan\">How a book is lent</a>."), html);
    }

    @Test
    void aBlockWithNoIdTakesTheAnchorOfItsProcessLine() {
        String html = html("[bpmn]\n----\n" + LOAN + "----\n" + TARGETS.replace("See <<loan>>.", "See xref:loan[the loan]."));

        assertTrue(html.contains("<div id=\"loan\" class=\"imageblock bpmn-diagram\">"), html);
        assertTrue(html.contains("See <a href=\"#loan\">the loan</a>."), html);
        assertFalse(html.contains("class=\"title\">Figure"), "a block with no title has no caption");
        assertTrue(html.contains(" role=\"group\" aria-label=\"Book loan\""), "and is called by its process");
        assertEquals(List.of(), logged(Severity.FATAL));
    }

    @Test
    void aSecondTitledBlockIsTheNextFigureAndADocumentCanLeaveTheWordOut() {
        String second = BLOCK.replace("id=loan", "id=again").replace("@id=loan", "@id=again");

        String numbered = html(BLOCK + "\n" + second + TARGETS + "\nAnd xref:again[again] from both.\n");
        String bare = html(":figure-caption!:\n\n" + BLOCK + TARGETS);

        assertTrue(numbered.contains("<div class=\"title\">Figure 1. How a book is lent</div>"), numbered);
        assertTrue(numbered.contains("<div class=\"title\">Figure 2. How a book is lent</div>"), numbered);
        assertTrue(bare.contains("<div class=\"title\">How a book is lent</div>"), bare);
    }

    @Test
    void aLinkToAnAnchorThatNothingHasIsFatalAndIsNotDrawnAsALink() {
        String html = html(BLOCK + TARGETS.substring(0, TARGETS.indexOf("[[shelving]]")));

        List<LogRecord> fatal = logged(Severity.FATAL);
        assertEquals(1, fatal.size(), () -> "fatal findings: " + fatal.stream().map(LogRecord::getMessage).toList());
        assertEquals("bpmn: the diagram loan links to the process shelving, and nothing has the anchor shelving",
                fatal.getFirst().getMessage());
        assertFalse(html.contains("#shelving"), "no link leads nowhere");
        assertTrue(html.contains(">Shelve the book</text>"), "the sub-process is still drawn");
        assertEquals(1, count(html, "<a href=\"#catalogue\""), "and the other link stays");
        assertEquals(1, count(html, "id=\"loan\""), html);
        assertTrue(html.contains("<div class=\"title\">Figure 1. How a book is lent</div>"), "the caption is not counted twice");
    }

    @Test
    void aLinkToATextWithNoCrossReferenceBackIsFatal() {
        html(BLOCK + TARGETS.replace("See <<loan>>.", "Books go back to the stacks."));

        // the document was not read from a file, so its whole text is where the reference is looked for
        assertEquals(List.of(), logged(Severity.FATAL), "the text of the document refers back, under Catalogue search");

        LOGGED.clear();
        html(BLOCK + TARGETS.replace("See <<loan>>.", "Books go back.").replace("The xref:loan[loan] begins here.", "Search."));

        List<String> fatal = logged(Severity.FATAL).stream().map(LogRecord::getMessage).toList();
        assertEquals(List.of(
                "bpmn: the diagram loan links to shelving, and the text with that anchor has no cross reference back: xref:loan[…]",
                "bpmn: the diagram loan links to catalogue, and the text with that anchor has no cross reference back: xref:loan[…]"),
                fatal, "in the order of the diagram's text");
    }

    @Test
    void theCrossReferenceBackIsLookedForInTheFileThatHoldsTheAnchor(@TempDir Path folder) throws IOException {
        Files.writeString(folder.resolve("loan.adoc"), BLOCK);
        Files.writeString(folder.resolve("catalogue.adoc"), "[[catalogue]]\n== Catalogue search\n\nThe xref:loan[loan] begins here.\n");
        Files.writeString(folder.resolve("shelving.adoc"), "[[shelving]]\n== Shelving\n\nBooks go back to the stacks.\n");
        Path host = folder.resolve("host.adoc");
        Files.writeString(host, "= Library\n\nThe xref:loan[loan] is drawn below.\n\ninclude::loan.adoc[]\n\n"
                + "include::catalogue.adoc[]\n\ninclude::shelving.adoc[]\n");

        asciidoctor.convertFile(host.toFile(), Options.builder().safe(SafeMode.UNSAFE).toFile(false).build());

        List<LogRecord> fatal = logged(Severity.FATAL);
        assertEquals(1, fatal.size(), () -> "fatal findings: " + fatal.stream().map(LogRecord::getMessage).toList());
        assertTrue(fatal.getFirst().getMessage().contains("links to shelving"), fatal.getFirst().getMessage());
        assertTrue(fatal.getFirst().getCursor().getFile().endsWith("shelving.adoc"),
                "the finding names the file that lacks the reference: " + fatal.getFirst().getCursor().getFile());

        LOGGED.clear();
        Files.writeString(folder.resolve("shelving.adoc"), "[[shelving]]\n== Shelving\n\nBooks go back, after the <<loan,loan>>.\n");
        asciidoctor.convertFile(host.toFile(), Options.builder().safe(SafeMode.UNSAFE).toFile(false).build());

        assertEquals(List.of(), logged(Severity.FATAL).stream().map(LogRecord::getMessage).toList());
    }

    @Test
    void aTopicConvertedAloneDrawsALinkToAnotherTopicAsANameAndSaysSoForInformation(@TempDir Path folder) throws IOException {
        Path loan = folder.resolve("loan.adoc");
        Files.writeString(loan, "= The loan\n\n" + BLOCK);
        Files.writeString(folder.resolve("catalogue.adoc"), "[[catalogue]]\n== Catalogue search\n\nThe xref:loan[loan] begins here.\n");
        Files.writeString(folder.resolve("shelving.adoc"), "= Shelving\n\n[bpmn]\n----\nprocess: k:Shelving[Shelving] @id=shelving\n"
                + "  main pool stacks: Stacks\n----\n\nAfter the <<loan,loan>>.\n");

        String html = asciidoctor.convertFile(loan.toFile(), Options.builder().safe(SafeMode.UNSAFE).toFile(false).build());

        assertEquals(List.of(), logged(Severity.FATAL).stream().map(LogRecord::getMessage).toList(),
                "the anchors are in the files beside the topic");
        assertEquals(List.of(
                "bpmn: the diagram loan links to the process shelving, which shelving.adoc shows and this document leaves out;"
                        + " the name is drawn without a link",
                "bpmn: the diagram loan links to the process catalogue, which catalogue.adoc shows and this document leaves out;"
                        + " the name is drawn without a link"),
                logged(Severity.INFO).stream().map(LogRecord::getMessage).toList());
        assertFalse(html.contains("<a href=\"#"), "no link leads out of the page:\n" + html);
        assertTrue(html.contains(">Shelve the book</text>") && html.contains(">Catalogue</text>"), "the names are drawn");
    }

    @Test
    void aTopicConvertedAloneStillFailsForALinkToNothingAndForAFileWithNoWayBack(@TempDir Path folder) throws IOException {
        Path loan = folder.resolve("ikm/loan.adoc");
        Files.createDirectories(folder.resolve("ikm"));
        Files.createDirectories(folder.resolve("dex"));
        Files.writeString(loan, "= The loan\n\n" + BLOCK);
        Files.writeString(folder.resolve("dex/catalogue.adoc"), "[#catalogue.lead]\n== Catalogue search\n\nA search of the catalogue.\n");
        // the build's folder of every topic holds each package as a link to its source folder
        Path union = Files.createDirectories(folder.resolve("target/generated-sources/adoc"));
        Files.createSymbolicLink(union.resolve("ikm"), folder.resolve("ikm"));
        Files.createSymbolicLink(union.resolve("dex"), folder.resolve("dex"));

        asciidoctor.convertFile(loan.toFile(), Options.builder().safe(SafeMode.UNSAFE).toFile(false)
                .attributes(org.asciidoctor.Attributes.builder().attribute("adoc", union.toString()).build()).build());

        List<LogRecord> fatal = logged(Severity.FATAL);
        assertEquals(List.of(
                "bpmn: the diagram loan links to the process shelving, and nothing has the anchor shelving",
                "bpmn: the diagram loan links to catalogue, and the text with that anchor has no cross reference back: xref:loan[…]"),
                fatal.stream().map(LogRecord::getMessage).toList());
        assertTrue(fatal.get(1).getCursor().getFile().endsWith("catalogue.adoc"),
                "the library is the folder the attribute adoc names, with the folders it links to: "
                        + fatal.get(1).getCursor().getFile());
    }

    @Test
    void whatIsWrongWithTheTextIsAWarningThatNamesItsLineAndTheRestIsDrawn(@TempDir Path folder) throws IOException {
        Path topic = folder.resolve("loan.adoc");
        Files.writeString(topic, "= Library\n\nA paragraph.\n\n" + BLOCK.replace("then done\n", "then nowhere\n") + TARGETS);

        String html = asciidoctor.convertFile(topic.toFile(), Options.builder().safe(SafeMode.UNSAFE).toFile(false).build());

        List<LogRecord> warnings = logged(Severity.WARN);
        assertFalse(warnings.isEmpty(), "a flow that reaches nothing is said");
        LogRecord first = warnings.getFirst();
        assertTrue(first.getMessage().contains("nowhere"), first.getMessage());
        assertTrue(first.getCursor().getFile().endsWith("loan.adoc"), first.getCursor().getFile());
        List<String> lines = Files.readAllLines(topic);
        assertEquals("      then nowhere", lines.get(first.getCursor().getLineNumber() - 1), "the line the warning names");
        assertTrue(html.contains("<div id=\"loan\" class=\"imageblock bpmn-diagram\">"), "the block is drawn all the same");
    }

    @Test
    void whereTheFileIsNotKnownAWarningGivesTheLineInsideTheBlock() {
        html(BLOCK.replace("then done\n", "then nowhere\n") + TARGETS);

        assertTrue(logged(Severity.WARN).stream().anyMatch(record -> record.getMessage().equals(
                "bpmn: line 7 of the block: The arrow from \u201cShelve the book\u201d goes to a step that is not there: nowhere.")),
                () -> LOGGED.stream().map(LogRecord::getMessage).toList().toString());
    }

    @Test
    void aBlockWithNoProcessLineIsWrittenAsText() {
        String html = html("[bpmn]\n----\nlayout:\n  a at 0,0 size 10x10\n----\n");

        assertTrue(html.contains("<pre>layout:\n  a at 0,0 size 10x10</pre>"), html);
        assertFalse(html.contains("<svg"), html);
        assertEquals(1, logged(Severity.ERROR).size(), () -> LOGGED.stream().map(LogRecord::getMessage).toList().toString());
        assertTrue(logged(Severity.WARN).stream().anyMatch(record -> record.getMessage().equals(
                "bpmn: The text has no line that begins with process:.")), "and what is wrong is said");
    }

    @Test
    void aBlockWhoseIdIsNotItsProcessAnchorIsWarnedOf() {
        html(BLOCK.replace("[bpmn, id=loan,", "[bpmn, id=lending,") + TARGETS.replace("xref:loan[", "xref:lending[")
                .replace("<<loan>>", "<<lending>>"));

        assertTrue(logged(Severity.WARN).stream().anyMatch(record -> record.getMessage().equals(
                "bpmn: the block's id is lending and its process line says @id=loan; a link from another diagram leads to loan")),
                () -> LOGGED.stream().map(LogRecord::getMessage).toList().toString());
    }

    @Test
    void onTheTypstBackendTheBlockIsDrawingCodeWithLinksToLabels() {
        String typst = to("typst", BLOCK + TARGETS);

        assertTrue(typst.contains("pass[bpmn-diagram typst drawing][How a book is lent]\n// bpmn-diagram\n#box(width: ")
                || typst.contains("pass[typst drawing bpmn-diagram][How a book is lent]\n// bpmn-diagram\n#box(width: "), typst);
        assertTrue(typst.contains("link(label(\"catalogue\"), "), typst);
        assertTrue(typst.contains("link(label(\"shelving\"), "), typst);
        assertFalse(typst.contains("<svg"), "no SVG stands in for the drawing");
    }

    @Test
    void onTheTypstBackendALinkToAMissingAnchorIsLeftOutSoTheDocumentCompiles() {
        String typst = to("typst", BLOCK + TARGETS.substring(0, TARGETS.indexOf("[[shelving]]")));

        assertEquals(1, logged(Severity.FATAL).size());
        assertFalse(typst.contains("label(\"shelving\")"), typst);
        assertTrue(typst.contains("link(label(\"catalogue\"), "), typst);
        assertTrue(typst.contains("\"Shelve the book\""), "the sub-process is still drawn");
    }

    @Test
    void whereTheConverterPlacesFilesTheBlockIsAPictureOfAnSvgFile() throws IOException {
        String docbook = to("docbook5", BLOCK + TARGETS);

        assertTrue(docbook.contains("<figure xml:id=\"loan\""), docbook);
        assertTrue(docbook.contains("<title>How a book is lent</title>"), docbook);
        java.util.regex.Matcher file = java.util.regex.Pattern.compile("fileref=\"([^\"]+bpmn-diagram-[0-9a-f]+\\.svg)\"").matcher(docbook);
        assertTrue(file.find(), docbook);
        String svg = Files.readString(Path.of(file.group(1)));
        assertTrue(svg.startsWith("<svg "), svg.substring(0, 40));
        assertTrue(docbook.contains("A reader asks for a book, and the book is shelved again."), "the alt text is the picture's");
    }
}
