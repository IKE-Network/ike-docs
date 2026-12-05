package network.ike.docs.plugin;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The attributes of each output are those {@code asciidoctor-maven-plugin}
 * built for ike-platform's {@code doc-pipeline} profile
 * (IKE-Network/ike-issues#1440).
 */
class AsciidocAttributeSetTest {

    private static AsciidocAttributeSet.Settings settings(Map<String, String> properties,
                                                          Map<String, String> configured) {
        return new AsciidocAttributeSet.Settings("148", "A document",
                new File("/doc/src/docs/asciidoc"), new File("/doc/target/generated-docs"),
                new File("/doc/target/ike-doc-resources/shared-asciidoc"),
                "https://kroki.example", "left", 3,
                new File("/doc/target/ike-doc-resources/theme"), "ike-default",
                new File("/doc/target/fonts"), new File("/doc"), properties, configured);
    }

    @Test
    void a_configured_true_or_empty_value_sets_and_false_unsets() {
        Map<String, String> configured = new LinkedHashMap<>();
        configured.put("sectanchors", "true");
        configured.put("data-uri", null);
        configured.put("linkcss", "false");
        configured.put("toc", "right");

        Map<String, Object> attributes = AsciidocAttributeSet.fromConfiguration(configured);

        assertThat(attributes).containsEntry("sectanchors", "")
                .containsEntry("data-uri", "")
                .containsEntry("toc", "right")
                .containsKey("linkcss");
        assertThat(attributes.get("linkcss")).as("false unsets the attribute").isNull();
    }

    @Test
    void a_project_property_is_an_attribute_with_dashes_for_dots() {
        assertThat(AsciidocAttributeSet.fromProperties(Map.of("pdf.source.document", "index")))
                .containsExactly(Map.entry("pdf-source-document", "index"));
    }

    @Test
    void the_shared_attributes_are_the_profiles() {
        Map<String, Object> shared = AsciidocAttributeSet.shared(settings(Map.of(), null));

        assertThat(shared).containsEntry("project-version", "148")
                .containsEntry("project-name", "A document")
                .containsEntry("generated", new File("/doc/target/generated-sources/asciidoc").getPath())
                .containsEntry("resources", new File("/doc/src/docs/resources").getPath())
                .containsEntry("docinfodir", new File("/doc/target/ike-doc-resources/shared-asciidoc").getAbsolutePath())
                .containsEntry("docinfo", "shared")
                .containsEntry("source-highlighter", "coderay")
                .containsEntry("coderay-linenums-mode", "table")
                .containsEntry("icons", "font")
                .containsEntry("sectanchors", "")
                .containsEntry("idprefix", "")
                .containsEntry("idseparator", "-")
                .containsEntry("diagram-server-url", "https://kroki.example")
                .containsEntry("diagram-server-type", "kroki_io")
                .containsEntry("diagram-format", "svg")
                .containsEntry("diagram-svg-type", "inline")
                .containsEntry("allow-uri-read", "")
                .doesNotContainKeys("plantuml-preprocess", "preprocess");
    }

    @Test
    void asciidoctor_names_a_reference_to_an_attribute_without_a_value() {
        assertThat(AsciidocAttributeSet.shared(settings(Map.of(), null)))
                .as("soft-set, so a document may choose its own")
                .containsEntry("attribute-missing", "warn@");
    }

    @Test
    void properties_override_shared_and_configured_override_properties() {
        Map<String, String> properties = new HashMap<>();
        properties.put("icons", "image");
        properties.put("idseparator", "_");
        Map<String, String> configured = Map.of("idseparator", ".");

        Map<String, Object> attributes = AsciidocAttributeSet.forOutput(DocOutput.HTML,
                settings(properties, configured));

        assertThat(attributes).containsEntry("icons", "image")
                .containsEntry("idseparator", ".");
    }

    @Test
    void the_output_has_the_last_word() {
        Map<String, Object> attributes = AsciidocAttributeSet.forOutput(DocOutput.PRINT_HTML_PRINCE,
                settings(Map.of(), Map.of("toc", "left", "ike-pdf-renderer", "html5")));

        assertThat(attributes).containsEntry("toc", "auto")
                .containsEntry("ike-pdf-renderer", "prince");
    }

    @Test
    void the_html_outputs() {
        AsciidocAttributeSet.Settings s = settings(Map.of(), null);

        Map<String, Object> html = AsciidocAttributeSet.ofOutput(DocOutput.HTML, s);
        assertThat(html).containsEntry("toc", "left").containsEntry("toclevels", "3")
                .containsEntry("ike-pdf-renderer", "html5").doesNotContainKey("data-uri");
        assertThat(html).containsKey("linkcss");
        assertThat(html.get("linkcss")).as("linkcss is unset").isNull();

        assertThat(AsciidocAttributeSet.ofOutput(DocOutput.HTML_SINGLE, s))
                .containsEntry("toc", "left").containsEntry("data-uri", "");

        for (DocOutput print : new DocOutput[]{DocOutput.PRINT_HTML_PRINCE,
                DocOutput.PRINT_HTML_AH, DocOutput.PRINT_HTML_WEASYPRINT}) {
            assertThat(AsciidocAttributeSet.ofOutput(print, s)).as(print.folder())
                    .containsEntry("toc", "auto").containsEntry("toclevels", "3")
                    .containsEntry("ike-pdf-renderer", print.renderer())
                    .doesNotContainKey("data-uri");
        }
    }

    @Test
    void the_prawn_output() {
        assertThat(AsciidocAttributeSet.ofOutput(DocOutput.PRAWN, settings(Map.of(), null)))
                .containsEntry("pdf-themesdir", new File("/doc/target/ike-doc-resources/theme").getAbsolutePath())
                .containsEntry("pdf-theme", "ike-default")
                .containsEntry("pdf-fontsdir", new File("/doc/target/fonts").getAbsolutePath())
                .containsEntry("allow-uri-read", "")
                .containsEntry("media", "prepress")
                .containsEntry("optimize", "")
                .containsEntry("ike-pdf-renderer", "prawn")
                .doesNotContainKey("toc");
    }

    @Test
    void the_docbook_outputs() {
        AsciidocAttributeSet.Settings s = settings(Map.of(), null);
        assertThat(AsciidocAttributeSet.ofOutput(DocOutput.DOCBOOK_XEP, s))
                .containsEntry("doctype", "book").containsEntry("allow-uri-read", "")
                .containsEntry("ike-pdf-renderer", "xep");
        assertThat(AsciidocAttributeSet.ofOutput(DocOutput.DOCBOOK_FOP, s))
                .containsEntry("doctype", "book").containsEntry("ike-pdf-renderer", "fop");
    }
}
