/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.linebreak.asciidoctor;

import network.ike.docs.linebreak.DocumentForm;
import network.ike.docs.linebreak.ProseAuthority;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Asciidoctor as the authority, with the Java implementation of AsciidoctorJ 4 found by the interface's service
 * loader. These tests run on the class path, as ike-docs runs every test; asciidoctorj-java-jpms checks the two jars as
 * modules in a layer, as Komet loads them.
 */
class AsciidoctorProseTest {

    @TempDir
    static Path folder;

    private static AsciidoctorProse asciidoctor;
    private static ProseAuthority authority;

    @BeforeAll
    static void start() {
        asciidoctor = new AsciidoctorProse();
        authority = asciidoctor.in(folder);
    }

    @AfterAll
    static void stop() {
        asciidoctor.close();
    }

    @Test
    void namesParagraphsAndListItemsButNotListings() {
        List<String> lines = List.of(
                "= A document",
                "",
                "A paragraph of two lines,",
                "which the authority names.",
                "",
                "----",
                "a listing, which is not prose",
                "----",
                "",
                "* an item of a list",
                "* another item");
        assertThat(authority.prose(lines)).containsEntry(3, 2).containsEntry(10, 1).containsEntry(11, 1)
                .doesNotContainKey(7);
    }

    @Test
    void lineEndsLeaveTheRenderAsItWasAndWordsDoNot() {
        List<String> before = List.of("= A document", "", "The film wore through in patients, the implant broke up.");
        List<String> rebroken = List.of("= A document", "", "The film wore through in patients,", "the implant broke up.");
        List<String> reworded = List.of("= A document", "", "The film wore through in patients,", "the implant broke down.");
        assertThat(authority.rendersSame(before, rebroken)).isTrue();
        assertThat(authority.rendersSame(before, reworded)).isFalse();
    }

    @Test
    void theEngineOnThisAuthorityPutsProseInTheFormAndLeavesItTheSecondTime() {
        List<String> lines = List.of(
                "= The jaw implant",
                "",
                "In 1983 the FDA cleared an implant for the jaw joint without asking its manufacturer to test how it"
                        + " wore. The film wore through in patients, the implant broke up, and the tissue around the"
                        + " joint reacted to the particles.");
        DocumentForm.Result first = DocumentForm.apply(lines, authority);
        assertThat(first.changed()).isTrue();
        assertThat(first.lines()).contains("In 1983 the FDA cleared an implant for the jaw joint",
                "without asking its manufacturer to test how it wore.", "The film wore through in patients,");
        assertThat(authority.rendersSame(lines, first.lines())).isTrue();
        assertThat(DocumentForm.apply(first.lines(), authority).changed()).isFalse();
    }
}
