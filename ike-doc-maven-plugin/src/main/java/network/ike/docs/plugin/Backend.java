package network.ike.docs.plugin;

/**
 * AsciiDoc output backends supported by the {@link AsciidocMojo}.
 *
 * <p>Each backend maps to an AsciidoctorJ backend name. Which folder an
 * output is written to is {@link DocOutput}'s.
 */
public enum Backend {

    /** HTML5 — website and CSS-to-PDF renderer input. */
    HTML("html5"),

    /** DocBook 5 — intermediate XML for XEP/FOP XSL-FO pipelines. */
    DOCBOOK("docbook5"),

    /**
     * Typst — {@code .typ} source for the Typst print target, compiled by
     * {@code typst compile} ({@link RenderPdfMojo.RendererType#TYPST}).
     * Converter: {@code network.ike.docs.typst.asciidoc.TypstConverter}
     * (IKE-Network/ike-issues#1307).
     */
    TYPST("typst");

    private final String asciidoctorName;

    Backend(String asciidoctorName) {
        this.asciidoctorName = asciidoctorName;
    }

    /**
     * The backend name as AsciidoctorJ expects it.
     *
     * @return the AsciidoctorJ backend identifier (e.g., "html5", "docbook5")
     */
    public String asciidoctorName() {
        return asciidoctorName;
    }

    /**
     * Parse a backend name (case-insensitive).
     *
     * @param name one of: html, docbook, typst
     * @return the matching backend
     * @throws IllegalArgumentException if name is not recognized
     */
    public static Backend parse(String name) {
        return switch (name.strip().toLowerCase()) {
            case "html", "html5" -> HTML;
            case "docbook", "docbook5" -> DOCBOOK;
            case "typst" -> TYPST;
            default -> throw new IllegalArgumentException(
                    "Unknown backend: " + name
                            + ". Valid values: html, docbook, typst");
        };
    }
}
