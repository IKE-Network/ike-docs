package network.ike.docs.koncept;

import network.ike.docs.coloring.HtmlSpans;
import network.ike.docs.coloring.Token;
import network.ike.docs.coloring.Tokenizers;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.Document;
import org.asciidoctor.extension.LocationType;
import org.asciidoctor.syntaxhighlighter.HighlightResult;
import org.asciidoctor.syntaxhighlighter.Highlighter;
import org.asciidoctor.syntaxhighlighter.StylesheetWriter;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/**
 * The {@code ike} source highlighter: colors the source blocks of the HTML with the tokenizers of
 * {@code network.ike.docs.coloring}, the engine Komet colors an IKE Document's text with, in place of
 * CodeRay and Rouge, which ran in JRuby (IKE-Network/ike-issues#1442).
 *
 * <p>A document chooses it with {@code :source-highlighter: ike}. Asciidoctor hands it a block's source with
 * the callouts taken out; it returns the source escaped, each token a span of its kind's class, and no span
 * across a line, so Asciidoctor can put the callouts back at the ends of the lines. A language the engine does
 * not read is escaped and left plain. When the document has a block to color, the stylesheet goes in its
 * head, or, with {@code linkcss}, in a file beside its own stylesheet. Asciidoctor highlights only the HTML
 * family; DocBook and Typst get their listings plain, as before.
 */
public class IkeSourceHighlighter implements Highlighter, StylesheetWriter {

    /** The name a document chooses the highlighter by, which is also the class of its listings. */
    public static final String NAME = "ike";

    /** The file the stylesheet is written to when the document links its stylesheets. */
    public static final String STYLESHEET = "ike-source-coloring.css";

    private final String name;

    /**
     * Whether a block of the document has been highlighted. Asciidoctor asks for the head's stylesheet after it
     * has drawn the body, so a document with no source block gets none, as CodeRay gave it none.
     */
    private boolean highlighted;

    /**
     * Creates the highlighter, as Asciidoctor does for each document that chooses it.
     *
     * @param name    the name the document chose it by
     * @param backend the document's backend
     * @param options the document's options
     */
    public IkeSourceHighlighter(String name, String backend, Map<String, Object> options) {
        this.name = name == null || name.isBlank() ? NAME : name;
    }

    /**
     * Registers the highlighter with an Asciidoctor under its name. A source block with no language comes to it
     * as any other and is left plain: the tree processor that gave such a block an empty language on AsciidoctorJ 3
     * is not needed on the Java implementation of AsciidoctorJ 4 (IKE-Network/ike-issues#1421).
     *
     * @param asciidoctor the Asciidoctor to register with
     */
    public static void register(Asciidoctor asciidoctor) {
        asciidoctor.getSyntaxHighlighterRegistry().register(IkeSourceHighlighter.class, NAME);
    }

    /**
     * The stylesheet of the listings.
     *
     * @return the CSS, scoped to the listings' {@code pre} elements
     */
    public static String stylesheet() {
        return HtmlSpans.stylesheet("pre." + NAME);
    }

    @Override
    public boolean hasDocInfo(LocationType location) {
        return highlighted && location == LocationType.HEADER;
    }

    @Override
    public String getDocinfo(LocationType location, Document document, Map<String, Object> options) {
        if (Boolean.TRUE.equals(options.get("linkcss"))) {
            Object stylesdir = document.getAttribute("stylesdir", "");
            String folder = stylesdir == null ? "" : stylesdir.toString();
            String href = folder.isEmpty() ? STYLESHEET : folder.replaceAll("/+$", "") + "/" + STYLESHEET;
            Object slash = options.get("self_closing_tag_slash");
            return "<link rel=\"stylesheet\" href=\"" + href + "\"" + (slash == null ? "" : slash) + ">";
        }
        return "<style>\n" + HtmlSpans.stylesheet("pre." + name) + "</style>";
    }

    @Override
    public HighlightResult highlight(Block node, String source, String lang, Map<String, Object> options) {
        highlighted = true;
        List<Token> tokens = Tokenizers.forLanguage(lang).map(t -> t.tokens(source)).orElse(List.of());
        return new HighlightResult(HtmlSpans.render(source, tokens));
    }

    @Override
    public boolean isWriteStylesheet(Document document) {
        return highlighted;
    }

    @Override
    public void writeStylesheet(Document document, File toDir) {
        try {
            Files.writeString(toDir.toPath().resolve(STYLESHEET), HtmlSpans.stylesheet("pre." + name), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write " + STYLESHEET + " to " + toDir, e);
        }
    }
}
