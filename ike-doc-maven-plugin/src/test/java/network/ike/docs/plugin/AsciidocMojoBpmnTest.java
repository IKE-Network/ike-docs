package network.ike.docs.plugin;

import org.apache.maven.api.plugin.MojoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@code idoc:asciidoc} on a document with a {@code [bpmn]} block, through
 * real AsciidoctorJ and the Koncept extensions
 * (IKE-Network/ike-issues#1520): the block is drawn in every output, and a
 * link from the diagram to an anchor that nothing has is a warning, which
 * fails a strict build once the outputs are written (KEC, 2026-12-29).
 */
class AsciidocMojoBpmnTest {

    /** A diagram whose Catalogue pool names another process by its anchor. */
    private static final String LOAN = """
            = Library

            The loan is drawn here.

            [bpmn, id=loan]
            .How a book is lent
            ----
            process: k:Loan[Book loan] @id=loan
              main pool library: Library
                start asked: Asked
                  then done
                end done: Done
              pool catalogue: Catalogue
                process = k:Catalogue[Catalogue search] @id=catalogue
                sends to asked
            layout:
              library at 0,100 size 400x120
              catalogue at 0,0 size 400x60
              asked at 60,142
              done at 320,142
              asked then done: 96,160 320,160
              catalogue sends to asked: 78,60 78,142
            ----

            include::_catalogue.adoc[]
            """;

    private static final String CATALOGUE = """
            [[catalogue]]
            == Catalogue search

            The xref:loan[loan] begins with a search.
            """;

    /** The text of the catalogue without its anchor, so the diagram's link leads to nothing. */
    private static final String NO_ANCHOR = "== Catalogue search\n\nThe xref:loan[loan] begins with a search.\n";

    /** The text of the catalogue without its cross reference back to the diagram. */
    private static final String NO_WAY_BACK = "[[catalogue]]\n== Catalogue search\n\nA search of the catalogue.\n";

    @TempDir
    Path project;

    private final RecordingLog log = new RecordingLog();

    private AsciidocMojo mojo(String catalogue) throws IOException {
        Path src = project.resolve("src/docs/asciidoc");
        Files.createDirectories(src);
        Files.writeString(src.resolve("index.adoc"), LOAN);
        Files.writeString(src.resolve("_catalogue.adoc"), catalogue);

        AsciidocMojo mojo = new AsciidocMojo();
        inject(mojo, "log", log);
        mojo.sourceDirectory = src.toFile();
        mojo.baseDir = src.toFile();
        mojo.outputDirectory = project.resolve("target/generated-docs").toFile();
        mojo.sourceDocumentName = "index.adoc";
        mojo.skipHtml = false;
        mojo.skipHtmlSingle = true;
        mojo.skipPrince = false;
        mojo.skipAh = true;
        mojo.skipWeasyprint = true;
        mojo.skipXep = true;
        mojo.skipFop = true;
        mojo.skipTypst = false;
        mojo.typstRoot = project.toFile();
        mojo.htmlToc = "left";
        mojo.htmlTocLevels = 3;
        mojo.diagramServerUrl = "https://kroki.komet.sh";
        mojo.sharedAsciidocDir = project.resolve("target/ike-doc-resources/shared-asciidoc").toFile();
        mojo.projectVersion = "157";
        mojo.projectName = "Library";
        mojo.validate = true;
        mojo.standalone = true;
        return mojo;
    }

    private String read(String relative) throws IOException {
        return Files.readString(project.resolve("target/generated-docs").resolve(relative));
    }

    @Test
    void the_block_is_drawn_in_every_output_with_its_link() throws IOException {
        mojo(CATALOGUE).execute();

        assertThat(log.errors).isEmpty();
        assertThat(log.warnings).noneSatisfy(w -> assertThat(w).contains("bpmn:"));
        for (String page : new String[] {"html/index.html", "pdf-html-prince/index.html"}) {
            String html = read(page);
            assertThat(html).as(page).contains("<div id=\"loan\" class=\"imageblock bpmn-diagram\">")
                    .contains("<a href=\"#catalogue\" xlink:href=\"#catalogue\">")
                    .contains("How a book is lent</div>")
                    .contains("id=\"catalogue\"")
                    .doesNotContain("main pool library");
        }
        String typst = read("typst/index.typ");
        assertThat(typst).contains("#ike-drawing[\n// bpmn-diagram\n#box(width: ")
                .contains("link(label(\"catalogue\"), ")
                .contains("caption: [How a book is lent]")
                .contains("<loan>")
                .contains("<catalogue>");
    }

    @Test
    void a_link_to_an_anchor_that_nothing_has_is_a_warning_and_the_build_passes() throws IOException {
        AsciidocMojo mojo = mojo(NO_ANCHOR);

        mojo.execute();

        assertThat(log.errors).isEmpty();
        assertThat(log.warnings).filteredOn(w -> w.contains("bpmn:")).singleElement().asString()
                .contains("index.adoc")
                .contains("bpmn: the diagram loan links to the process catalogue,"
                        + " and nothing has the anchor catalogue");
        assertThat(log.infos).contains("ike:asciidoc: 1 fatal finding, which would fail a strict build");
        assertThat(read("html/index.html")).as("the page is written, with no link that leads nowhere")
                .contains("<div id=\"loan\" class=\"imageblock bpmn-diagram\">")
                .doesNotContain("#catalogue\"");
    }

    @Test
    void in_a_strict_build_a_link_to_an_anchor_that_nothing_has_fails_the_build_after_the_outputs_are_written()
            throws IOException {
        AsciidocMojo mojo = mojo(NO_ANCHOR);
        mojo.strict = true;

        assertThatThrownBy(mojo::execute).isInstanceOf(MojoException.class)
                .hasMessageContaining("1 fatal finding")
                .hasMessageContaining("(strict mode)")
                .hasMessageContaining("index.adoc")
                .hasMessageContaining("bpmn: the diagram loan links to the process catalogue,"
                        + " and nothing has the anchor catalogue");

        assertThat(log.errors).hasSize(1);
        assertThat(read("html/index.html")).as("the page is written, with no link that leads nowhere")
                .contains("<div id=\"loan\" class=\"imageblock bpmn-diagram\">")
                .doesNotContain("#catalogue\"");
        assertThat(read("typst/index.typ")).doesNotContain("label(\"catalogue\")");
    }

    @Test
    void a_link_to_a_text_with_no_cross_reference_back_is_a_warning_that_names_the_file() throws IOException {
        mojo(NO_WAY_BACK).execute();

        assertThat(log.errors).isEmpty();
        assertThat(log.warnings).filteredOn(w -> w.contains("bpmn:")).singleElement().asString()
                .contains("_catalogue.adoc")
                .contains("has no cross reference back: xref:loan[");
    }

    @Test
    void in_a_strict_build_a_link_to_a_text_with_no_cross_reference_back_fails_the_build() throws IOException {
        AsciidocMojo mojo = mojo(NO_WAY_BACK);
        mojo.strict = true;

        assertThatThrownBy(mojo::execute).isInstanceOf(MojoException.class)
                .hasMessageContaining("_catalogue.adoc")
                .hasMessageContaining("has no cross reference back: xref:loan[");
    }

    private static void inject(Object target, String field, Object value) {
        try {
            java.lang.reflect.Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot set " + field, e);
        }
    }
}
