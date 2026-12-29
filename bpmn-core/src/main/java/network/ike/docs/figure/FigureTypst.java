/*
 * Copyright © 2026 Knowledge Graphlet / IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.figure;

import network.ike.docs.figure.Figure.Anchor;
import network.ike.docs.figure.Figure.Circle;
import network.ike.docs.figure.Figure.Mark;
import network.ike.docs.figure.Figure.Polygon;
import network.ike.docs.figure.Figure.Polyline;
import network.ike.docs.figure.Figure.Rect;
import network.ike.docs.figure.Figure.Stroke;
import network.ike.docs.figure.Figure.Text;

/**
 * A {@link Figure} as Typst code: one {@code box} the size of the figure, in points, and inside
 * it every mark {@code place}d at its coordinates. Print then draws the figure itself, with the
 * document's own type, and not as an embedded image.
 *
 * <p>The code is a fragment in Typst's markup mode, which begins with {@code #box}. A converter
 * from AsciiDoc to Typst can paste it where the block stood, and it compiles on its own in a page.
 *
 * <p>A mark that leads to an anchor is written inside {@code link}, with the anchor as a label.
 * Typst refuses a document in which that label does not exist.
 */
public final class FigureTypst {

    /** Wider than any line of a figure: the box in which a centred or right-set line is laid. */
    private static final double ROOM = 2000;

    private FigureTypst() {
    }

    /**
     * Writes a figure as Typst code. One unit of the figure is one point.
     *
     * @param figure the figure
     * @return the fragment, in markup mode
     */
    public static String write(Figure figure) {
        StringBuilder sb = new StringBuilder();
        sb.append("// ").append(figure.role()).append('\n');
        sb.append("#box(width: ").append(pt(figure.width())).append(", height: ").append(pt(figure.height()))
                .append(", {\n");
        for (Mark mark : figure.marks()) {
            sb.append("  ");
            switch (mark) {
                case Rect r -> {
                    StringBuilder rect = new StringBuilder("rect(width: ").append(pt(r.w()))
                            .append(", height: ").append(pt(r.h()));
                    if (r.radius() > 0) {
                        rect.append(", radius: ").append(pt(r.radius()));
                    }
                    rect.append(", fill: ").append(fill(r.fill(), r.opacity()))
                            .append(", stroke: ").append(stroke(r.stroke(), false)).append(')');
                    sb.append("place(dx: ").append(pt(r.x())).append(", dy: ").append(pt(r.y())).append(", ")
                            .append(linked(r.link(), rect.toString())).append(')');
                }
                case Circle c -> sb.append("place(dx: ").append(pt(c.cx() - c.r())).append(", dy: ").append(pt(c.cy() - c.r()))
                        .append(", ").append(linked(c.link(), "circle(radius: " + pt(c.r())
                                + ", fill: " + fill(c.fill(), 1) + ", stroke: " + stroke(c.stroke(), false) + ")"))
                        .append(')');
                case Polygon p -> {
                    StringBuilder polygon = new StringBuilder("polygon(fill: ").append(fill(p.fill(), 1))
                            .append(", stroke: ").append(stroke(p.stroke(), true));
                    for (int i = 0; i + 1 < p.points().length; i += 2) {
                        polygon.append(", (").append(pt(p.points()[i])).append(", ").append(pt(p.points()[i + 1])).append(')');
                    }
                    sb.append("place(").append(linked(p.link(), polygon.append(')').toString())).append(')');
                }
                case Polyline p -> {
                    StringBuilder curve = new StringBuilder("curve(stroke: ").append(stroke(p.stroke(), true));
                    for (int i = 0; i + 1 < p.points().length; i += 2) {
                        curve.append(", curve.").append(i == 0 ? "move" : "line").append("((")
                                .append(pt(p.points()[i])).append(", ").append(pt(p.points()[i + 1])).append("))");
                    }
                    sb.append("place(").append(linked(p.link(), curve.append(')').toString())).append(')');
                }
                case Text t -> sb.append("place(dx: ").append(pt(t.x())).append(", dy: ").append(pt(t.top()))
                        .append(", ").append(line(t)).append(')');
            }
            sb.append('\n');
        }
        return sb.append("})\n").toString();
    }

    /** One line of text, laid about the place that {@code place} gives it. */
    private static String line(Text t) {
        StringBuilder text = new StringBuilder("text(size: ").append(pt(t.size())).append(", top-edge: 0.8em");
        if (t.bold()) {
            text.append(", weight: \"bold\"");
        }
        if (t.italic()) {
            text.append(", style: \"italic\"");
        }
        text.append(", fill: ").append(rgb(t.colour())).append(", \"").append(escape(t.text())).append("\")");
        String run = text.toString();
        if (t.link() != null) {
            run = linked(t.link(), "underline(" + run + ")");
        }
        String laid = run;
        if (t.anchor() != Anchor.START) {
            boolean middle = t.anchor() == Anchor.MIDDLE;
            laid = "move(dx: -" + pt(middle ? ROOM / 2 : ROOM) + ", box(width: " + pt(ROOM) + ", align("
                    + (middle ? "center" : "right") + ", " + run + ")))";
        }
        return t.turned() ? "rotate(-90deg, origin: top + left, " + laid + ")" : laid;
    }

    private static String linked(String link, String content) {
        return link == null ? content : "link(label(\"" + escape(link) + "\"), " + content + ")";
    }

    private static String fill(String fill, double opacity) {
        if (fill == null) {
            return "none";
        }
        if (opacity < 1) {
            return rgb(fill) + ".transparentize(" + FigureText.length((1 - opacity) * 100) + "%)";
        }
        return rgb(fill);
    }

    private static String stroke(Stroke stroke, boolean round) {
        if (stroke == null) {
            return "none";
        }
        StringBuilder sb = new StringBuilder("(paint: ").append(rgb(stroke.colour()))
                .append(", thickness: ").append(pt(stroke.width()));
        if (stroke.dashed()) {
            sb.append(", dash: (array: (").append(pt(stroke.dash())).append(", ").append(pt(stroke.dash()))
                    .append("), phase: 0pt)");
        }
        if (round) {
            sb.append(", cap: \"round\", join: \"round\"");
        }
        return sb.append(')').toString();
    }

    private static String rgb(String colour) {
        return "rgb(\"" + colour + "\")";
    }

    private static String pt(double value) {
        return FigureText.length(value) + "pt";
    }

    /**
     * Makes text safe inside a string of Typst code.
     *
     * @param text the text; null counts as empty
     * @return the text with a backslash before each backslash and each quotation mark
     */
    static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
