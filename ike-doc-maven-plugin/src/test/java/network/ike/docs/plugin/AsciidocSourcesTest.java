package network.ike.docs.plugin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Documents and resources of a source directory, by the rules
 * {@code asciidoctor-maven-plugin} applied (IKE-Network/ike-issues#1440).
 */
class AsciidocSourcesTest {

    @TempDir
    Path root;

    private void file(String relative) throws IOException {
        Path p = root.resolve(relative);
        Files.createDirectories(p.getParent());
        Files.writeString(p, relative);
    }

    private void tree() throws IOException {
        file("index.adoc");
        file("chapters/one.asciidoc");
        file("notes.ad");
        file("aside.asc");
        file("_partial.adoc");
        file("_includes/shared.adoc");
        file(".hidden/draft.adoc");
        file("images/figure.svg");
        file("_drafts/figure.png");
        file(".DS_Store");
        file("docinfo.html");
        file("index-docinfo-footer.html");
        file("docinfo-header.xml");
        file("knowledge-discipline.docx");
    }

    private String rel(Path p) {
        return root.relativize(p).toString().replace('\\', '/');
    }

    @Test
    void documents_have_the_four_extensions_and_are_neither_internal_nor_hidden() throws IOException {
        tree();
        assertThat(AsciidocSources.documents(root).stream().map(this::rel))
                .containsExactly("aside.asc", "chapters/one.asciidoc", "index.adoc", "notes.ad");
    }

    @Test
    void resources_are_the_other_visible_files_except_docinfo() throws IOException {
        tree();
        assertThat(AsciidocSources.resources(root).stream().map(this::rel))
                .containsExactly("images/figure.svg", "knowledge-discipline.docx");
    }

    @Test
    void resources_are_copied_at_their_relative_paths(@TempDir Path out) throws IOException {
        tree();
        Files.createDirectories(out.resolve("images"));
        Files.writeString(out.resolve("images/figure.svg"), "an older copy");

        assertThat(AsciidocSources.copyResources(root, out)).isEqualTo(2);

        assertThat(out.resolve("images/figure.svg")).hasContent("images/figure.svg");
        assertThat(out.resolve("knowledge-discipline.docx")).exists();
        assertThat(out.resolve("docinfo.html")).doesNotExist();
        assertThat(out.resolve("_drafts")).doesNotExist();
        assertThat(out.resolve("index.adoc")).doesNotExist();
    }

    @Test
    void a_document_of_the_same_name_as_an_earlier_one_is_written_over_it() {
        Path a = root.resolve("arch/overview.adoc");
        Path b = root.resolve("dev/overview.asciidoc");
        Path c = root.resolve("index.adoc");
        Path d = root.resolve("rda/overview.adoc");

        assertThat(AsciidocSources.overwrites(java.util.List.of(a, b, c, d))).containsExactly(
                new AsciidocSources.Overwrite(a, b),
                new AsciidocSources.Overwrite(b, d));
        assertThat(AsciidocSources.overwrites(java.util.List.of(a, c))).isEmpty();
    }

    @Test
    void a_missing_directory_has_nothing() {
        assertThat(AsciidocSources.documents(root.resolve("absent"))).isEmpty();
        assertThat(AsciidocSources.resources(root.resolve("absent"))).isEmpty();
    }
}
