/*
 * Copyright © 2026 IKE Network (support@ike.network)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.koncept;

import network.ike.docs.bpmn.BpmnDiagram;
import network.ike.docs.bpmn.BpmnFigures;
import network.ike.docs.bpmn.BpmnProblem;
import network.ike.docs.bpmn.BpmnText;
import network.ike.docs.figure.Figure;
import network.ike.docs.figure.FigureSvg;
import network.ike.docs.figure.FigureTypst;
import network.ike.docs.koncept.DocumentBpmn.Drawn;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.extension.BlockProcessor;
import org.asciidoctor.extension.ContentModel;
import org.asciidoctor.extension.Contexts;
import org.asciidoctor.extension.Name;
import org.asciidoctor.extension.Reader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The {@code [bpmn]} block in the documentation build (IKE-Network/ike-issues#1520): a BPMN
 * diagram written as text, drawn by the code that draws it in Komet. The block's text has a
 * process part and a layout part ({@link BpmnText}), and the drawing puts every pool, lane, step
 * and flow where the layout says ({@link BpmnFigures}). No diagram server is asked.
 *
 * <pre>
 * [bpmn, id=book-loan, alt="A reader asks for a book, and the library lends it."]
 * .How a book is lent
 * ----
 * process: k:BookLoan[Book loan] @id=book-loan
 *   main pool library: Library
 *     message start asked: Request arrives
 *       then check
 *     …
 * layout:
 *   library at 0,0 size 1400x400
 *   …
 * ----
 * </pre>
 *
 * <p>The block's id is its anchor. A block that gives none takes the name after {@code @id=} on
 * its process line, which is the name another diagram links to. The title is the figure's
 * caption, numbered as a picture's is. The attribute {@code alt} says what the diagram shows, for
 * a reader who does not see it.
 *
 * <p>The drawing is SVG in the page on the html5 family, so its links are links of the page;
 * Typst drawing code on the Typst backend, in a passthrough block with the roles {@code typst}
 * and {@code drawing}; and an SVG file in an image block where the converter places files
 * (DocBook), where the links inside the picture lead nowhere.
 *
 * <p>The block draws what it could read. A block with no process line that can be read is
 * written as a listing, so the text is seen and not dropped. What is wrong with the text is
 * reported after the whole document is read, by {@link BpmnLinkTreeprocessor}, which then knows
 * the file and the line of the block, and which checks the links to other processes.
 */
@Name("bpmn")
@Contexts(Contexts.LISTING)
@ContentModel(ContentModel.RAW)
public class BpmnBlockProcessor extends BlockProcessor {

    /** The role the figure's block carries, which is also the class of its SVG document. */
    static final String ROLE = BpmnFigures.ROLE;

    /** Creates a new block processor instance. */
    public BpmnBlockProcessor() {
    }

    @Override
    public Object process(StructuralNode parent, Reader reader, Map<String, Object> attributes) {
        List<String> lines = reader.readLines();
        Document doc = parent.getDocument();
        BpmnText.Parsed parsed = BpmnText.read(lines);
        List<BpmnProblem> problems = new ArrayList<>(parsed.problems());
        BpmnDiagram diagram = parsed.diagram();
        if (diagram == null) {
            Block listing = createBlock(parent, "listing", lines);
            DocumentBpmn.of(doc).add(new Drawn(null, null, null, "", null, problems, listing));
            return listing;
        }
        String anchor = diagram.process().id();
        String id = text(attributes.get("id"));
        if (id == null) {
            id = anchor;
        } else if (!id.equals(anchor)) {
            problems.add(new BpmnProblem(0, "the block's id is " + id + " and its process line says @id=" + anchor
                    + "; a link from another diagram leads to " + anchor));
        }
        String title = text(attributes.get("title"));
        Drawn drawn = place(this, parent, doc, id, diagram, title, title == null ? "" : caption(doc),
                text(attributes.get("alt")), problems);
        DocumentBpmn.of(doc).add(drawn);
        return drawn.block();
    }

    /**
     * What stands before a figure's title, and counts the figure: {@code Figure 3. } unless the
     * document has unset {@code figure-caption}, as Asciidoctor captions a titled picture.
     */
    static String caption(Document doc) {
        Object word = doc.getAttribute("figure-caption");
        if (word == null) {
            return "";
        }
        return word + " " + doc.getAndIncrementCounter("figure-number") + ". ";
    }

    /** Draws a diagram into a new block, with every link it names. */
    private static Drawn place(BlockProcessor processor, StructuralNode parent, Document doc, String id,
                               BpmnDiagram diagram, String title, String caption, String alt,
                               List<BpmnProblem> problems) {
        Figure figure = BpmnFigures.figure(diagram);
        Block block;
        if (DecisionTreeBlockProcessor.isTypst(doc)) {
            block = processor.createBlock(parent, "pass", FigureTypst.write(figure), new HashMap<>());
            block.addRole(DecisionTreeBlockProcessor.ROLE_TYPST);
            block.addRole(DecisionTreeBlockProcessor.ROLE_DRAWING);
        } else if (isDocbook(doc)) {
            Map<String, Object> image = new HashMap<>();
            image.put("target", DecisionTreeBlockProcessor.svgFile(ROLE, svg(figure, diagram, title, alt)));
            image.put("alt", alt != null ? alt : name(diagram, title));
            block = processor.createBlock(parent, "image", "", image);
        } else {
            block = processor.createBlock(parent, "pass", html(id, figure, diagram, title, caption, alt), new HashMap<>());
        }
        block.addRole(ROLE);
        block.setId(id);
        if (title != null) {
            block.setTitle(title);
            block.setCaption(caption);
        }
        return new Drawn(id, diagram, title, caption, alt, problems, block);
    }

    /**
     * Draws a diagram again into the block it has, with a link only where the document has the
     * anchor. The block keeps its place, its id and its caption.
     *
     * @param doc   the document
     * @param drawn the diagram and its block
     * @param known whether an anchor is one the document has
     */
    static void redraw(Document doc, Drawn drawn, Predicate<String> known) {
        Figure figure = BpmnFigures.figure(drawn.diagram(), known);
        if (DecisionTreeBlockProcessor.isTypst(doc)) {
            drawn.block().setSource(FigureTypst.write(figure));
        } else if (isDocbook(doc)) {
            drawn.block().setAttribute("target",
                    DecisionTreeBlockProcessor.svgFile(ROLE, svg(figure, drawn.diagram(), drawn.title(), drawn.alt())), true);
        } else {
            drawn.block().setSource(html(drawn.id(), figure, drawn.diagram(), drawn.title(), drawn.caption(), drawn.alt()));
        }
    }

    /** The figure as a picture's block of a page: the SVG, and the caption under it. */
    static String html(String id, Figure figure, BpmnDiagram diagram, String title, String caption, String alt) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div id=\"").append(DecisionTreeFormat.html(id)).append("\" class=\"imageblock ").append(ROLE)
                .append("\">\n<div class=\"content\">\n").append(svg(figure, diagram, title, alt)).append("</div>\n");
        if (title != null) {
            sb.append("<div class=\"title\">").append(DecisionTreeFormat.html(caption + title)).append("</div>\n");
        }
        return sb.append("</div>").toString();
    }

    private static String svg(Figure figure, BpmnDiagram diagram, String title, String alt) {
        return FigureSvg.write(figure, name(diagram, title), alt);
    }

    /** What the drawing is called: the block's title, or else the label or the key of its process. */
    private static String name(BpmnDiagram diagram, String title) {
        if (title != null) {
            return title;
        }
        String label = diagram.process().concept().label();
        return label.isEmpty() ? diagram.process().concept().key() : label;
    }

    private static boolean isDocbook(Document doc) {
        String backend = doc.getAttribute("backend", "html5").toString();
        return "docbook5".equals(backend) || "docbook".equals(backend);
    }

    /** An attribute's value, or null when it is absent or blank. */
    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).strip();
        return text.isEmpty() ? null : text;
    }
}
