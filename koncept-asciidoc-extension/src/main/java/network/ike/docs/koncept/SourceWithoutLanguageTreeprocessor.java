package network.ike.docs.koncept;

import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.extension.Treeprocessor;

import java.util.Map;

/**
 * Gives a source block that names no language an empty one, on the HTML family, when the document's
 * highlighter is {@link IkeSourceHighlighter}.
 *
 * <p>AsciidoctorJ 3.0.1 hands a Java highlighter the block's language as a Java string, and a source block with
 * no language, {@code [source]} in a document with no {@code source-language}, has none: the conversion stops
 * with "wrong argument type NilClass (expected String)" before the highlighter is called. With an empty
 * language the highlighter is called as for any block: it escapes the source and leaves it plain, the
 * callouts are handled as they were around CodeRay, and the document's head gets the stylesheet that gives the block its background (IKE-Network/ike-issues#1442). The one trace is an empty
 * {@code data-lang} on the block's {@code code} element, which shows nothing.
 */
public class SourceWithoutLanguageTreeprocessor extends Treeprocessor {

    /** Creates the tree processor; Asciidoctor creates one per registration. */
    public SourceWithoutLanguageTreeprocessor() {
    }

    @Override
    public Document process(Document document) {
        if (!IkeSourceHighlighter.NAME.equals(document.getAttribute("source-highlighter"))
                || !"html".equals(document.getAttribute("basebackend"))) {
            return document;
        }
        for (StructuralNode node : document.findBy(Map.of("context", ":listing", "style", "source"))) {
            if (!node.hasAttribute("language")) {
                node.setAttribute("language", "", true);
            }
        }
        return document;
    }
}
