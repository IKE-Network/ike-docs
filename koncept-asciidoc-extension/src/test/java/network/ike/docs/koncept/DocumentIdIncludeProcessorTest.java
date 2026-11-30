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
