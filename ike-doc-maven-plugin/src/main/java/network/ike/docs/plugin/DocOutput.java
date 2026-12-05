package network.ike.docs.plugin;

import network.ike.docs.koncept.EmptyParagraphPostprocessor;
import network.ike.docs.koncept.KonceptGlossaryProcessor;
import org.asciidoctor.extension.Postprocessor;

import java.util.List;

/**
 * The outputs {@code idoc:asciidoc} writes, one AsciiDoc conversion each.
 *
 * <p>The first eight are the eight {@code asciidoctor-maven-plugin}
 * executions of ike-platform's {@code doc-pipeline} profile, with the same
 * folder names under the output directory, so every step after the
 * conversion reads what it read before (IKE-Network/ike-issues#1440).
 * {@link #TYPST} is this goal's own.
 */
enum DocOutput {

    /** HTML, every document. */
    HTML("html", Backend.HTML, false, "html5"),
    /** HTML of the source document alone, with images inlined. */
    HTML_SINGLE("html-single", Backend.HTML, true, "html5"),
    /** PDF by Prawn, the source document alone. */
    PRAWN("pdf-prawn", Backend.PDF, true, "prawn"),
    /** HTML for Prince to print. */
    PRINT_HTML_PRINCE("pdf-html-prince", Backend.HTML, false, "prince"),
    /** HTML for Antenna House to print. */
    PRINT_HTML_AH("pdf-html-ah", Backend.HTML, false, "ah"),
    /** HTML for WeasyPrint to print. */
    PRINT_HTML_WEASYPRINT("pdf-html-weasyprint", Backend.HTML, false, "weasyprint"),
    /** DocBook for the XSL-FO path to XEP. */
    DOCBOOK_XEP("docbook-xep", Backend.DOCBOOK, false, "xep"),
    /** DocBook for the XSL-FO path to FOP. */
    DOCBOOK_FOP("docbook-fop", Backend.DOCBOOK, false, "fop"),
    /** Typst source for {@code typst compile}. */
    TYPST("typst", Backend.TYPST, false, "typst");

    private final String folder;
    private final Backend backend;
    private final boolean sourceDocumentOnly;
    private final String renderer;

    DocOutput(String folder, Backend backend, boolean sourceDocumentOnly, String renderer) {
        this.folder = folder;
        this.backend = backend;
        this.sourceDocumentOnly = sourceDocumentOnly;
        this.renderer = renderer;
    }

    /**
     * The folder under the output directory this output is written to.
     *
     * @return the folder name
     */
    String folder() {
        return folder;
    }

    /**
     * The Asciidoctor backend that writes this output.
     *
     * @return the backend
     */
    Backend backend() {
        return backend;
    }

    /**
     * Whether this output converts only the source document (when one is
     * named) rather than every document of the source directory.
     *
     * @return true for the single-document outputs
     */
    boolean sourceDocumentOnly() {
        return sourceDocumentOnly;
    }

    /**
     * The value of the {@code ike-pdf-renderer} attribute, which documents and
     * stylesheets read to tell the outputs apart.
     *
     * @return the renderer name
     */
    String renderer() {
        return renderer;
    }

    /**
     * Whether this output is HTML read by a print renderer rather than by a
     * browser.
     *
     * @return true for the three print HTML outputs
     */
    boolean printHtml() {
        return this == PRINT_HTML_PRINCE || this == PRINT_HTML_AH || this == PRINT_HTML_WEASYPRINT;
    }

    /**
     * The postprocessors this output runs. Prawn runs none: a postprocessor
     * on its backend fails in JRuby. Typst keeps the glossary alone, as
     * before this goal took over the profile's outputs.
     *
     * @return the postprocessor classes, in registration order
     */
    List<Class<? extends Postprocessor>> postprocessors() {
        return switch (this) {
            case PRAWN -> List.of();
            case TYPST -> List.of(KonceptGlossaryProcessor.class);
            default -> List.of(KonceptGlossaryProcessor.class, EmptyParagraphPostprocessor.class);
        };
    }
}
