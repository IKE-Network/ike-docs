package network.ike.docs.plugin;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The AsciiDoc attributes of one {@code idoc:asciidoc} output, built the way
 * {@code asciidoctor-maven-plugin} 3.2.0 built them for ike-platform's
 * {@code doc-pipeline} profile, so a document renders the same through either
 * (IKE-Network/ike-issues#1440).
 *
 * <p>Four layers, each overriding the one before:
 * <ol>
 *   <li>the shared attributes the profile set for every output;</li>
 *   <li>every project property, its dots turned into dashes;</li>
 *   <li>the attributes configured in the POM, where an empty value or
 *       {@code true} sets an attribute and {@code false} unsets it;</li>
 *   <li>the output's own attributes.</li>
 * </ol>
 * A {@code null} value unsets the attribute in Asciidoctor.
 */
final class AsciidocAttributeSet {

    private AsciidocAttributeSet() {
    }

    /**
     * What the attributes are built from.
     *
     * @param projectVersion    the project's version
     * @param projectName       the project's name
     * @param sourceDirectory   the AsciiDoc source directory
     * @param outputDirectory   the root of the outputs
     * @param sharedDocinfoDir  the shared docinfo directory
     * @param diagramServerUrl  the Kroki server
     * @param htmlToc           the table of contents of the browser HTML outputs
     * @param tocLevels         the table of contents depth of the HTML outputs
     * @param pdfThemeDir       the Prawn theme directory
     * @param pdfTheme          the Prawn theme name
     * @param pdfFontsDir       the Prawn font directory
     * @param typstRoot         the root {@code typst compile} is given
     * @param projectProperties the project's properties
     * @param configured        the attributes configured in the POM, or null
     */
    record Settings(String projectVersion,
                    String projectName,
                    File sourceDirectory,
                    File outputDirectory,
                    File sharedDocinfoDir,
                    String diagramServerUrl,
                    String htmlToc,
                    int tocLevels,
                    File pdfThemeDir,
                    String pdfTheme,
                    File pdfFontsDir,
                    File typstRoot,
                    Map<String, String> projectProperties,
                    Map<String, String> configured) {
    }

    /**
     * The attributes of one output, in the order they were applied.
     *
     * @param output   the output
     * @param settings what they are built from
     * @return attribute name to value; a null value unsets the attribute
     */
    static Map<String, Object> forOutput(DocOutput output, Settings settings) {
        Map<String, Object> attributes = new LinkedHashMap<>(shared(settings));
        attributes.putAll(fromProperties(settings.projectProperties()));
        attributes.putAll(fromConfiguration(settings.configured()));
        attributes.putAll(ofOutput(output, settings));
        return attributes;
    }

    /**
     * The attributes ike-platform's profile set for every output.
     *
     * @param s what they are built from
     * @return attribute name to value
     */
    static Map<String, Object> shared(Settings s) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("project-version", s.projectVersion());
        a.put("project-name", s.projectName());
        a.put("generated", new File(s.outputDirectory().getAbsoluteFile().getParentFile(),
                "generated-sources/asciidoc").getPath());
        a.put("resources", new File(s.sourceDirectory().getAbsoluteFile().getParentFile(),
                "resources").getPath());
        a.put("docinfodir", s.sharedDocinfoDir().getAbsolutePath());
        a.put("source-highlighter", "coderay");
        a.put("coderay-linenums-mode", "table");
        a.put("icons", "font");
        a.put("sectanchors", "");
        a.put("idprefix", "");
        a.put("idseparator", "-");
        a.put("docinfo", "shared");
        a.put("diagram-server-url", s.diagramServerUrl());
        a.put("diagram-server-type", "kroki_io");
        a.put("diagram-format", "svg");
        a.put("diagram-svg-type", "inline");
        a.put("allow-uri-read", "");
        // Not the profile's: Asciidoctor names each reference to an attribute
        // that has no value, which the output checks no longer look for. The
        // reference is still written as it stands, as under the default,
        // skip. Soft-set (the trailing @), so a document may choose its own.
        a.put("attribute-missing", "warn@");
        return a;
    }

    /**
     * Every project property as an attribute, named with its dots turned into
     * dashes, its value unchanged: {@code pdf.source.document} is
     * {@code {pdf-source-document}}.
     *
     * @param properties the project's properties, or null
     * @return attribute name to value
     */
    static Map<String, Object> fromProperties(Map<String, String> properties) {
        Map<String, Object> a = new LinkedHashMap<>();
        if (properties != null) {
            properties.forEach((name, value) -> a.put(name.replace('.', '-'), value));
        }
        return a;
    }

    /**
     * The attributes configured in the POM. Maven reads an empty element as
     * null; null and {@code true} set the attribute (an empty value),
     * {@code false} unsets it, anything else is the value.
     *
     * @param configured the configured attributes, or null
     * @return attribute name to value; a null value unsets the attribute
     */
    static Map<String, Object> fromConfiguration(Map<String, String> configured) {
        Map<String, Object> a = new LinkedHashMap<>();
        if (configured != null) {
            configured.forEach((name, value) -> {
                if (value == null || "true".equals(value)) {
                    a.put(name, "");
                } else if ("false".equals(value)) {
                    a.put(name, null);
                } else {
                    a.put(name, value);
                }
            });
        }
        return a;
    }

    /**
     * The attributes of one output alone.
     *
     * @param output the output
     * @param s      what they are built from
     * @return attribute name to value; a null value unsets the attribute
     */
    static Map<String, Object> ofOutput(DocOutput output, Settings s) {
        Map<String, Object> a = new LinkedHashMap<>();
        switch (output.backend()) {
            case HTML -> {
                a.put("toc", output.printHtml() ? "auto" : s.htmlToc());
                a.put("toclevels", String.valueOf(s.tocLevels()));
                a.put("linkcss", null);
                if (output == DocOutput.HTML_SINGLE) {
                    a.put("data-uri", "");
                }
            }
            case PDF -> {
                a.put("pdf-themesdir", s.pdfThemeDir().getAbsolutePath());
                a.put("pdf-theme", s.pdfTheme());
                a.put("pdf-fontsdir", s.pdfFontsDir().getAbsolutePath());
                a.put("allow-uri-read", "");
                a.put("media", "prepress");
                a.put("optimize", "");
            }
            case DOCBOOK -> {
                a.put("doctype", "book");
                a.put("allow-uri-read", "");
            }
            case TYPST -> a.put("typst-root", s.typstRoot().getAbsolutePath());
        }
        a.put("ike-pdf-renderer", output.renderer());
        return a;
    }
}
