package network.ike.docs.plugin;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code idoc:asciidoc} run on a small document set with every output on but
 * Prawn, through real AsciidoctorJ and the Koncept extensions
 * (IKE-Network/ike-issues#1440).
 *
 * <p>The central check: the block extensions stay registered for every
 * output of one run. The goal used to unregister every extension after the
 * first output with postprocessors, so later outputs showed decision trees
 * and Koncept trees as listings of their source.
 *
 * <p>The run also holds what a build that passes must report as warnings
 * and never as errors: an include that is not found, the output check that
 * finds it, a reference to an attribute that has no value, and two documents
 * of the same name written into one flat folder (KEC's rulings of
 * 2026-12-05).
 */
class AsciidocMojoOutputsTest {

    private static final String USD = "11111111-0000-4000-8000-00000000aa01";
    private static final String QALY = "11111111-0000-4000-8000-00000000aa02";

    /** A small decision tree in the block grammar of the Koncept extension. */
    private static final String TREE = """
            decision: k:ScanNow[Scan now?] @id=11111111-0000-4000-8000-000000000001
              alternative: k:Scan[scan] @id=11111111-0000-4000-8000-000000000002
                money = [700,700] k:Usd[US dollar] @id=%1$s
                health = [0.002,0.002] k:Qaly[QALY] @id=%2$s
                outcome: k:Clear[clear] @id=11111111-0000-4000-8000-000000000013
              alternative: k:NoScan[no scan] @id=11111111-0000-4000-8000-000000000020
                chance: k:Present[Reopening present?] @id=11111111-0000-4000-8000-000000000021
                  event: k:Yes[reopening] @id=11111111-0000-4000-8000-000000000022
                    p = [0.02,0.02]
                    outcome: k:Untreated[rupture risk] @id=11111111-0000-4000-8000-000000000023
                      money = [27314,27314] k:Usd[US dollar] @id=%1$s
                      health = [1.82093,1.82093] k:Qaly[QALY] @id=%2$s
                  residual: k:No[no reopening] @id=11111111-0000-4000-8000-000000000024
                    outcome: k:Clear3[clear] @id=11111111-0000-4000-8000-000000000025
            """.formatted(USD, QALY);

    private static final String INDEX = """
            = Outputs

            Renderer: {ike-pdf-renderer}.
            ifdef::lab-flag[Lab flag set.]
            ifdef::sectanchors[Anchors on.]

            == A tree of concepts

            [koncept-tree]
            ----
            k:HeartFailure[]
              k:AorticStenosis[Aortic Stenosis]
            ----

            == A decision

            [decision-tree, title="Scan now?"]
            ----
            %s----

            include::_partial.adoc[]

            image::images/figure.svg[A figure]
            """.formatted(TREE);

    /** What a build that passes reports as warnings, never as errors. */
    private static final String MISSING = """
            = Missing things

            Value: {no-such-attribute}.

            ----
            An example of the syntax: {in-a-listing}
            ----

            include::no-such-file.adoc[]
            """;

    @TempDir
    static Path project;

    private static final RecordingLog log = new RecordingLog();

    @BeforeAll
    static void runTheGoal() throws IOException {
        Path src = project.resolve("src/docs/asciidoc");
        write(src.resolve("index.adoc"), INDEX);
        write(src.resolve("chapter.adoc"), "= Chapter\n\nRenderer: {ike-pdf-renderer}.\n");
        write(src.resolve("_partial.adoc"), "Included from a partial.\n");
        write(src.resolve("images/figure.svg"),
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"10\" height=\"10\"/>");
        write(src.resolve("docinfo.html"), "<meta name=\"docinfo\" content=\"source\">");
        write(src.resolve("_drafts/note.txt"), "internal");
        write(src.resolve("missing.adoc"), MISSING);
        write(src.resolve("more/overview.adoc"), "= More\n\nThe earlier overview.\n");
        write(src.resolve("notes/overview.adoc"), "= Notes\n\nThe later overview.\n");

        AsciidocMojo mojo = new AsciidocMojo();
        inject(mojo, "log", log);
        mojo.sourceDirectory = src.toFile();
        mojo.baseDir = src.toFile();
        mojo.outputDirectory = project.resolve("target/generated-docs").toFile();
        mojo.sourceDocumentName = "index.adoc";
        mojo.skipHtml = false;
        mojo.skipHtmlSingle = false;
        mojo.skipPrawn = true;
        mojo.skipPrince = false;
        mojo.skipAh = false;
        mojo.skipWeasyprint = false;
        mojo.skipXep = false;
        mojo.skipFop = false;
        mojo.skipTypst = false;
        mojo.typstRoot = project.toFile();
        mojo.htmlToc = "left";
        mojo.htmlTocLevels = 3;
        mojo.pdfThemeDir = project.resolve("target/ike-doc-resources/theme").toFile();
        mojo.pdfTheme = "ike-default";
        mojo.pdfFontsDir = project.resolve("target/fonts").toFile();
        mojo.diagramServerUrl = "https://kroki.komet.sh";
        mojo.sharedAsciidocDir = project.resolve("target/ike-doc-resources/shared-asciidoc").toFile();
        mojo.requires = List.of();
        mojo.projectVersion = "148";
        mojo.projectName = "Outputs";
        mojo.validate = true;
        mojo.standalone = true;
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("lab-flag", "true");
        attributes.put("sectanchors", "false");
        mojo.attributes = attributes;

        mojo.execute();
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private static String read(String relative) throws IOException {
        return Files.readString(project.resolve("target/generated-docs").resolve(relative));
    }

    private static Path out(String relative) {
        return project.resolve("target/generated-docs").resolve(relative);
    }

    @Test
    void a_build_that_passes_logs_no_error() {
        assertThat(log.errors).isEmpty();
    }

    @Test
    void asciidoctors_errors_and_the_checks_findings_are_warnings() {
        assertThat(log.warnings).anySatisfy(w -> assertThat(w)
                .contains("missing.adoc").contains("include file not found"));
        assertThat(log.warnings).anySatisfy(w -> assertThat(w)
                .startsWith("missing.html:").contains("Unresolved include directive"));
    }

    @Test
    void a_reference_to_an_attribute_without_a_value_is_named_and_kept() throws IOException {
        assertThat(log.warnings).anySatisfy(w -> assertThat(w)
                .startsWith("missing.adoc — ").contains("missing attribute: no-such-attribute"));
        assertThat(log.warnings).as("an example in a listing is not a reference")
                .noneSatisfy(w -> assertThat(w).contains("in-a-listing"));
        assertThat(read("html/missing.html")).contains("Value: {no-such-attribute}.")
                .contains("An example of the syntax: {in-a-listing}");
    }

    @Test
    void a_document_written_over_another_of_the_same_name_is_warned_of() throws IOException {
        assertThat(log.warnings).contains(
                "html: notes/overview.adoc is written over more/overview.adoc, which has the same name");
        assertThat(read("html/overview.html")).contains("The later overview.");
    }

    @Test
    void every_output_writes_its_folder_under_its_documents_names() {
        for (String folder : List.of("html", "pdf-html-prince", "pdf-html-ah", "pdf-html-weasyprint")) {
            assertThat(out(folder + "/index.html")).as(folder).exists();
            assertThat(out(folder + "/chapter.html")).as(folder).exists();
        }
        assertThat(out("html-single/index.html")).exists();
        assertThat(out("html-single/chapter.html")).as("the source document alone").doesNotExist();
        for (String folder : List.of("docbook-xep", "docbook-fop")) {
            assertThat(out(folder + "/index.xml")).as(folder).exists();
            assertThat(out(folder + "/chapter.xml")).as(folder).exists();
        }
        assertThat(out("typst/index.typ")).exists();
        assertThat(out("pdf-prawn")).as("switched off").doesNotExist();
        assertThat(out("html/_partial.html")).as("a partial is not converted").doesNotExist();
    }

    @Test
    void the_block_extensions_render_in_every_html_output() throws IOException {
        for (String folder : List.of("html", "html-single", "pdf-html-prince", "pdf-html-ah",
                "pdf-html-weasyprint")) {
            String html = read(folder + "/index.html");
            assertThat(html).as(folder + ": the decision tree is drawn")
                    .contains("class=\"decision-tree\"");
            assertThat(html).as(folder + ": the Koncept tree is drawn")
                    .contains("class=\"koncept-tree\"");
            assertThat(html).as(folder + ": no block is left as its source")
                    .doesNotContain("decision: k:ScanNow")
                    .doesNotContain("k:AorticStenosis[Aortic Stenosis]");
        }
    }

    @Test
    void each_output_tells_its_renderer() throws IOException {
        assertThat(read("html/index.html")).contains("Renderer: html5.");
        assertThat(read("html-single/index.html")).contains("Renderer: html5.");
        assertThat(read("pdf-html-prince/index.html")).contains("Renderer: prince.");
        assertThat(read("pdf-html-ah/index.html")).contains("Renderer: ah.");
        assertThat(read("pdf-html-weasyprint/index.html")).contains("Renderer: weasyprint.");
        assertThat(read("docbook-xep/index.xml")).contains("Renderer: xep.");
        assertThat(read("docbook-fop/chapter.xml")).contains("Renderer: fop.");
    }

    @Test
    void browser_html_has_the_toc_at_the_left_and_print_html_in_place() throws IOException {
        assertThat(read("html/index.html")).contains("toc-left");
        assertThat(read("pdf-html-prince/index.html")).doesNotContain("toc-left")
                .contains("id=\"toc\"");
    }

    @Test
    void configured_attributes_read_true_as_set_and_false_as_unset() throws IOException {
        String html = read("html/index.html");
        assertThat(html).contains("Lab flag set.");
        assertThat(html).doesNotContain("Anchors on.").doesNotContain("class=\"anchor\"");
    }

    @Test
    void single_file_html_inlines_its_image() throws IOException {
        assertThat(read("html-single/index.html")).contains("data:image/svg+xml;base64,");
        assertThat(read("html/index.html")).contains("src=\"images/figure.svg\"");
    }

    @Test
    void the_resources_are_copied_beside_each_output() {
        for (String folder : List.of("html", "html-single", "pdf-html-prince", "docbook-xep", "typst")) {
            assertThat(out(folder + "/images/figure.svg")).as(folder).exists();
            assertThat(out(folder + "/docinfo.html")).as(folder + ": docinfo stays").doesNotExist();
            assertThat(out(folder + "/_drafts")).as(folder + ": internal stays").doesNotExist();
        }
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
