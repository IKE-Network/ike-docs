package network.ike.docs.plugin;

import network.ike.docs.koncept.EmptyParagraphPostprocessor;
import network.ike.docs.koncept.KonceptGlossaryProcessor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The outputs of {@code idoc:asciidoc} are the eight of ike-platform's
 * {@code doc-pipeline} profile, in its folders and order, plus Typst
 * (IKE-Network/ike-issues#1440).
 */
class DocOutputTest {

    @Test
    void the_folders_are_the_profiles_in_its_order() {
        assertThat(Arrays.stream(DocOutput.values()).map(DocOutput::folder))
                .containsExactly("html", "html-single", "pdf-prawn",
                        "pdf-html-prince", "pdf-html-ah", "pdf-html-weasyprint",
                        "docbook-xep", "docbook-fop", "typst");
    }

    @Test
    void each_output_names_its_renderer() {
        assertThat(Arrays.stream(DocOutput.values()).map(DocOutput::renderer))
                .containsExactly("html5", "html5", "prawn", "prince", "ah", "weasyprint",
                        "xep", "fop", "typst");
    }

    @Test
    void only_html_single_and_prawn_convert_the_source_document_alone() {
        assertThat(Arrays.stream(DocOutput.values()).filter(DocOutput::sourceDocumentOnly))
                .containsExactly(DocOutput.HTML_SINGLE, DocOutput.PRAWN);
    }

    @Test
    void prawn_runs_no_postprocessor_and_typst_the_glossary_alone() {
        assertThat(DocOutput.PRAWN.postprocessors()).isEmpty();
        assertThat(DocOutput.TYPST.postprocessors()).containsExactly(KonceptGlossaryProcessor.class);
        for (DocOutput output : DocOutput.values()) {
            if (output != DocOutput.PRAWN && output != DocOutput.TYPST) {
                assertThat(output.postprocessors())
                        .as(output.folder())
                        .containsExactly(KonceptGlossaryProcessor.class,
                                EmptyParagraphPostprocessor.class);
            }
        }
    }

    @Test
    void the_print_html_outputs_are_the_three_for_print_renderers() {
        assertThat(Arrays.stream(DocOutput.values()).filter(DocOutput::printHtml))
                .containsExactly(DocOutput.PRINT_HTML_PRINCE, DocOutput.PRINT_HTML_AH,
                        DocOutput.PRINT_HTML_WEASYPRINT);
    }
}
