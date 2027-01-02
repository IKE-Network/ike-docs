/*
 * Copyright © 2026 Knowledge Graphlet / IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.koncept;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.log.LogHandler;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An include that names a document by its identity, rendered outside Komet
 * (IKE-Network/ike-issues#1313, decision 9): the file whose header names the identity is
 * included, and a document no file there names is one line saying where it is kept.
 */
class DocumentIdIncludeProcessorTest {

    private static final UUID CASE = UUID.fromString("0b7f9a52-3c41-4d0e-9f6a-2a1d5e7c8b90");
    private static final String NOT_SHOWN = "Not shown here: Case for the teaching conference is kept in a knowledge base."
            + " Open this document in Komet to read it.";

    private static Asciidoctor asciidoctor;
    private static final List<LogRecord> LOGGED = new ArrayList<>();

    @BeforeAll
    static void setup() {
        asciidoctor = Asciidoctor.Factory.create();             // the extension registers itself, as in a build
        LogHandler handler = LOGGED::add;
        asciidoctor.registerLogHandler(handler);
    }

    @AfterAll
    static void teardown() {
        if (asciidoctor != null) {
            asciidoctor.close();
        }
    }

    @Test
    void aFileWhoseHeaderNamesTheIdentityIsIncluded(@TempDir Path folder) throws IOException {
        write(folder.resolve("cases/teaching.adoc"), "= Case\n:document-id: " + CASE + "\n\nThe case body.\n");
        Path host = write(folder.resolve("host.adoc"),
                host("include::k:uuid=" + CASE + "[leveloffset=+1,title=\"Case for the teaching conference\"]"));

        String html = convert(host, folder);

        assertTrue(html.contains("The case body."), "the file is found by its identity, in a folder beneath the host's");
        assertFalse(html.contains("Not shown here"), html);
        assertTrue(html.indexOf("Before.") < html.indexOf("The case body.") && html.indexOf("The case body.") < html.indexOf("After."),
                "in the include's place");
    }

    /** Komet's Add Document ID writes the entry under the title, and a topic of the lab has its title below a blank line. */
    @Test
    void aTopicOfTheLabWithItsIdentityUnderItsTitleIsIncluded(@TempDir Path folder) throws IOException {
        write(folder.resolve("topics/teaching.adoc"), topic(":document-id: " + CASE));
        Path host = write(folder.resolve("host.adoc"),
                host("include::k:uuid=" + CASE + "[leveloffset=+1,title=\"Case for the teaching conference\"]"));

        String html = convert(host, folder);

        assertFalse(html.contains("Not shown here"), html);
        assertTrue(html.contains(">A case</h2>"), "the topic's title is a section's heading: " + html);
        assertTrue(html.indexOf("Before.") < html.indexOf("The topic body.") && html.indexOf("The topic body.") < html.indexOf("After."),
                "in the include's place");
    }

    /** A page that explains document IDs shows the entry in a listing, and is not the document the listing names. */
    @Test
    void aTopicWithTheIdentityOnlyInAListingIsNotIncluded(@TempDir Path folder) throws IOException {
        write(folder.resolve("topics/help.adoc"), topic(":topic-status: draft") + "\n----\n= A case\n:document-id: " + CASE + "\n----\n");
        Path host = write(folder.resolve("host.adoc"), host("include::k:uuid=" + CASE + "[title=\"Case for the teaching conference\"]"));

        String html = convert(host, folder);

        assertTrue(html.contains(NOT_SHOWN), html);
        assertFalse(html.contains("The topic body."), html);
    }

    @Test
    void aDocumentNoFileNamesIsOneLineSayingWhereItIsKept(@TempDir Path folder) throws IOException {
        write(folder.resolve("cases/teaching.adoc"), "= Case\n:document-id: " + UUID.randomUUID() + "\n\nAnother case.\n");
        Path host = write(folder.resolve("host.adoc"), host("include::k:uuid=" + CASE + "[title=\"Case for the teaching conference\"]"));

        String html = convert(host, folder);

        assertTrue(html.contains(NOT_SHOWN), html);
        assertTrue(html.contains("not-shown"), "with a role a stylesheet can style");
        assertFalse(html.contains("Another case."), "a file that names another identity is not it");
        assertTrue(html.contains("Before.") && html.contains("After."));
    }

    @Test
    void anIncludeWithNoTitleStillSaysWhereTheDocumentIsKept(@TempDir Path folder) throws IOException {
        Path host = write(folder.resolve("host.adoc"), host("include::k:uuid=" + CASE + "[]"));

        assertTrue(convert(host, folder).contains("Not shown here: the included document is kept in a knowledge base."));
    }

    @Test
    void theIncludesOtherAttributesAreHonoredAsForAnyInclude(@TempDir Path folder) throws IOException {
        write(folder.resolve("teaching.adoc"), """
                = Case
                :document-id: %s

                // tag::brief[]
                The brief.
                // end::brief[]

                The rest of the case.
                """.formatted(CASE));
        Path tagged = write(folder.resolve("tagged.adoc"),
                host("include::k:uuid=" + CASE + "[tag=brief,title=\"Case for the teaching conference\"]"));
        String brief = convert(tagged, folder);
        assertTrue(brief.contains("The brief."), brief);
        assertFalse(brief.contains("The rest of the case."), "only the tagged passage");

        Path offset = write(folder.resolve("offset.adoc"), host("include::k:uuid=" + CASE + "[leveloffset=+1]"));
        String sectioned = convert(offset, folder);
        assertTrue(sectioned.contains("<h2") && sectioned.contains(">Case</h2>"), "the title is a section's heading: " + sectioned);
    }

    @Test
    void twoFilesThatNameOneIdentityAreNotChosenBetween(@TempDir Path folder) throws IOException {
        write(folder.resolve("a/teaching.adoc"), "= Case A\n:document-id: " + CASE + "\n\nCase A body.\n");
        write(folder.resolve("b/teaching.adoc"), "= Case B\n:document-id: " + CASE + "\n\nCase B body.\n");
        Path host = write(folder.resolve("host.adoc"), host("include::k:uuid=" + CASE + "[title=\"Case for the teaching conference\"]"));
        LOGGED.clear();
        java.util.logging.Logger console = java.util.logging.Logger.getLogger("asciidoctor");
        java.util.logging.Level level = console.getLevel();
        console.setLevel(java.util.logging.Level.OFF);             // the ERROR is the one this test asks for
        String html;
        try {
            html = convert(host, folder);
        } finally {
            console.setLevel(level);
        }

        assertTrue(html.contains(NOT_SHOWN), html);
        assertFalse(html.contains("Case A body.") || html.contains("Case B body."));
        assertTrue(LOGGED.stream().anyMatch(r -> r.getSeverity() == Severity.ERROR && r.getMessage().contains("more than one file")),
                "the render says why");
    }

    @Test
    void theHeaderIsReadAsKometReadsIt() {
        assertEquals(CASE, DocumentIdIncludeProcessor.declared(List.of("= Title", ":toc: left", ":document-id:  " + CASE + " ")).orElseThrow());
        assertTrue(DocumentIdIncludeProcessor.declared(List.of("= Title", "", ":document-id: " + CASE)).isEmpty(), "after the header, it is text");
        assertTrue(DocumentIdIncludeProcessor.declared(List.of("= Title", ":document-id: not-a-uuid")).isEmpty());
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("title", "Case, for teaching");
        attributes.put("leveloffset", "+1");
        attributes.put("tag", "brief");
        attributes.put("1", "positional");
        assertEquals("leveloffset=+1,tag=brief", DocumentIdIncludeProcessor.attributeList(attributes), "the title is the placeholder's alone");
    }

    @Test
    void aTitleBelowABlankLineIsInTheHeader() {
        String entry = ":document-id: " + CASE;
        assertEquals(Optional.of(CASE), declared(topic(entry)), "under the title");
        assertEquals(Optional.of(CASE), declared(topic(":topic-id: a-case\n" + entry + "\n:topic-status: draft")), "among other entries there");
        assertEquals(Optional.of(CASE), declared("// a-case\n:topic-id: a-case\n" + entry + "\n\n[[a-case]]\n= A case\n\nText."), "above the title");
        assertEquals(Optional.of(CASE), declared("\n\n= A case\n" + entry), "blank lines first");
        assertEquals(Optional.of(CASE), declared("[[a-case]]\n[role=case]\n\n= A case\nAda Lovelace <ada@example.org>\nv1.0, 2026-12-31\n" + entry),
                "below the author and revision lines");
        assertEquals(Optional.of(CASE), declared("ifdef::web[]\n:toc:\nendif::[]\nifndef::web[:toc: left]\n\n= A case\n" + entry), "conditions above the title");
        assertEquals(Optional.of(CASE), declared("include::settings.adoc[]\n\n= A case\n" + entry), "an include above the title");
        assertEquals(Optional.of(CASE), declared("////\nA note.\n\n= Not the title\n\n////\n\n= A case\n" + entry), "a comment block above the title");
        assertEquals(Optional.of(CASE), declared("\uFEFF= A case\n" + entry), "a file that begins with a byte order mark");
        assertEquals(Optional.of(CASE), declared("\uFEFF" + entry + "\n\nText."), "the same, with the entry first");
        assertEquals(Optional.of(CASE), declared(":toc:\n\n" + entry + "\n\nText."), "a file without a title");
    }

    @Test
    void aHeaderOfAnyLengthIsRead() {
        StringBuilder header = new StringBuilder("// a-case\n");
        for (int i = 0; i < 70; i++) {
            header.append(":a").append(i).append(": ").append(i).append('\n');
        }
        assertEquals(Optional.of(CASE), declared(header + "\n= A case\n:document-id: " + CASE));
    }

    @Test
    void whatIsNoEntryOfTheHeaderNamesNothing() {
        String entry = ":document-id: " + CASE;
        assertEquals(Optional.empty(), declared(topic(":topic-status: draft") + "\n" + entry), "in the body");
        assertEquals(Optional.empty(), declared(topic(":topic-status: draft") + "\n----\n" + entry + "\n----"), "in a listing");
        assertEquals(Optional.empty(), declared("----\n" + entry + "\n----\n\n= A case"), "in a listing above the title");
        assertEquals(Optional.empty(), declared("== Section\n" + entry), "under a section of a file without a title");
        assertEquals(Optional.empty(), declared(":toc:\n\nText.\n" + entry), "in a paragraph of a file without a title");
        assertEquals(Optional.empty(), declared("// " + entry + "\n\n= A case"), "in a comment");
        assertEquals(Optional.empty(), declared("////\n" + entry + "\n\n" + entry + "\n////\n\n= A case"), "in a comment block");
        assertEquals(Optional.empty(), declared("= A case\n////\n\n" + entry + "\n////\n:toc:"), "in a comment block under the title");
        assertEquals(Optional.empty(), declared("/////\n////\n" + entry + "\n/////\n\n= A case"), "a block ends at a line as long as its first");
        assertEquals(Optional.empty(), declared(":note: as in \\\n" + entry + "\n\n= A case"), "in the value of another entry");
        assertEquals(Optional.empty(), declared(topic(":document-id: not-a-uuid\n" + entry)), "the first entry is the one that counts");
    }

    /** A topic as the lab writes one: comments and entries, a blank line, then the anchor and the title, with a line under it. */
    private static String topic(String underTheTitle) {
        return """
                // a-case
                // Topic: A case
                // Status: draft
                :topic-id: a-case
                :topic-type: concept
                :topic-keywords: case, teaching conference, \\
                  document ID

                [[a-case]]
                = A case
                %s

                The topic body.
                """.formatted(underTheTitle);
    }

    private static Optional<UUID> declared(String text) {
        return DocumentIdIncludeProcessor.declared(text.lines().toList());
    }

    private static String host(String include) {
        return "= Host\n\nBefore.\n\n" + include + "\n\nAfter.\n";
    }

    private static Path write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }

    private static String convert(Path file, Path baseDir) {
        return asciidoctor.convertFile(file.toFile(), Options.builder()
                .safe(SafeMode.UNSAFE)
                .baseDir(baseDir.toFile())
                .toFile(false)
                .standalone(false)
                .backend("html5")
                .build());
    }
}
