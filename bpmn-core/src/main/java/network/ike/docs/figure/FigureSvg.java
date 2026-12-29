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

import java.util.List;
import java.util.Objects;

/**
 * A {@link Figure} as one SVG document that needs nothing outside itself: a {@code viewBox} the
 * size of the figure, every mark an element whose {@code class} is the mark's role, and text in
 * the sans face that {@link FigureText} measures. The document is at home in a page, an image
 * tag, a data URI or a file.
 *
 * <p>Marks that follow one another and lead to the same anchor are written inside one {@code a}
 * element, whose address is a number sign and the anchor's name. The address is written twice,
 * as {@code href} and as {@code xlink:href}, for the programs that know only the older of the two.
 *
 * <p>A figure can be written with a name and a description for a reader who does not see it. The
 * name is the document's {@code aria-label}, and the description its {@code desc} element. A
 * named figure with no link has the role {@code img}. One with links has the role {@code group},
 * because a program that reads a page aloud does not go inside an image, and so would not reach
 * the links.
 */
public final class FigureSvg {

    private FigureSvg() {
    }

    /**
     * Writes a figure as SVG.
     *
     * @param figure the figure
     * @return the SVG document, without an XML declaration
     */
    public static String write(Figure figure) {
        return write(figure, null, null);
    }

    /**
     * Writes a figure as SVG, with what a reader who does not see it is told.
     *
     * @param figure      the figure
     * @param name        what the figure is called, in a few words; null or blank for none
     * @param description what the figure shows, in a sentence or more; null or blank for none
     * @return the SVG document, without an XML declaration
     */
    public static String write(Figure figure, String name, String description) {
        List<Mark> marks = figure.marks();
        boolean links = marks.stream().anyMatch(mark -> mark.link() != null);
        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\"");
        if (links) {
            sb.append(" xmlns:xlink=\"http://www.w3.org/1999/xlink\"");
        }
        if (name != null && !name.isBlank()) {
            sb.append(" role=\"").append(links ? "group" : "img").append("\" aria-label=\"")
                    .append(escape(name.strip())).append('"');
        }
        sb.append(" class=\"").append(escape(figure.role()))
                .append("\" width=\"").append(n(figure.width())).append("\" height=\"").append(n(figure.height()))
                .append("\" viewBox=\"0 0 ").append(n(figure.width())).append(' ').append(n(figure.height()))
                .append("\" font-family=\"").append(FigureText.FAMILY).append("\">\n");
        if (description != null && !description.isBlank()) {
            sb.append("  <desc>").append(escape(description.strip())).append("</desc>\n");
        }
        String open = null;
        for (Mark mark : marks) {
            if (!Objects.equals(open, mark.link())) {
                if (open != null) {
                    sb.append("  </a>\n");
                }
                open = mark.link();
                if (open != null) {
                    String address = escape("#" + open);
                    sb.append("  <a href=\"").append(address).append("\" xlink:href=\"").append(address).append("\">\n");
                }
            }
            sb.append(open == null ? "  " : "    ");
            mark(sb, mark);
            sb.append('\n');
        }
        if (open != null) {
            sb.append("  </a>\n");
        }
        return sb.append("</svg>\n").toString();
    }

    private static void mark(StringBuilder sb, Mark mark) {
        switch (mark) {
            case Rect r -> {
                sb.append("<rect class=\"").append(escape(r.role())).append("\" x=\"").append(n(r.x()))
                        .append("\" y=\"").append(n(r.y())).append("\" width=\"").append(n(r.w()))
                        .append("\" height=\"").append(n(r.h())).append('"');
                if (r.radius() > 0) {
                    sb.append(" rx=\"").append(n(r.radius())).append("\" ry=\"").append(n(r.radius())).append('"');
                }
                fill(sb, r.fill());
                if (r.opacity() < 1) {
                    sb.append(" fill-opacity=\"").append(n(r.opacity())).append('"');
                }
                stroke(sb, r.stroke());
                sb.append("/>");
            }
            case Circle c -> {
                sb.append("<circle class=\"").append(escape(c.role())).append("\" cx=\"").append(n(c.cx()))
                        .append("\" cy=\"").append(n(c.cy())).append("\" r=\"").append(n(c.r())).append('"');
                fill(sb, c.fill());
                stroke(sb, c.stroke());
                sb.append("/>");
            }
            case Polygon p -> {
                sb.append("<polygon class=\"").append(escape(p.role())).append("\" points=\"")
                        .append(points(p.points())).append('"');
                fill(sb, p.fill());
                if (p.stroke() != null) {
                    sb.append(" stroke-linejoin=\"round\"");
                }
                stroke(sb, p.stroke());
                sb.append("/>");
            }
            case Polyline p -> {
                sb.append("<polyline class=\"").append(escape(p.role())).append("\" points=\"")
                        .append(points(p.points()))
                        .append("\" fill=\"none\" stroke-linecap=\"round\" stroke-linejoin=\"round\"");
                stroke(sb, p.stroke());
                sb.append("/>");
            }
            case Text t -> {
                sb.append("<text class=\"").append(escape(t.role())).append("\" x=\"").append(n(t.x()))
                        .append("\" y=\"").append(n(t.top() + FigureText.ascent(t.size())))
                        .append("\" font-size=\"").append(n(t.size())).append('"');
                if (t.anchor() != Anchor.START) {
                    sb.append(" text-anchor=\"").append(t.anchor() == Anchor.MIDDLE ? "middle" : "end").append('"');
                }
                if (t.turned()) {
                    sb.append(" transform=\"rotate(-90 ").append(n(t.x())).append(' ').append(n(t.top())).append(")\"");
                }
                if (t.bold()) {
                    sb.append(" font-weight=\"bold\"");
                }
                if (t.italic()) {
                    sb.append(" font-style=\"italic\"");
                }
                if (t.link() != null) {
                    sb.append(" text-decoration=\"underline\"");
                }
                sb.append(" fill=\"").append(t.colour()).append("\">").append(escape(t.text())).append("</text>");
            }
        }
    }

    private static void fill(StringBuilder sb, String fill) {
        sb.append(" fill=\"").append(fill == null ? "none" : fill).append('"');
    }

    private static void stroke(StringBuilder sb, Stroke stroke) {
        if (stroke == null) {
            return;
        }
        sb.append(" stroke=\"").append(stroke.colour()).append("\" stroke-width=\"").append(n(stroke.width())).append('"');
        if (stroke.dashed()) {
            sb.append(" stroke-dasharray=\"").append(n(stroke.dash())).append(' ').append(n(stroke.dash())).append('"');
        }
    }

    private static String points(double[] points) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + 1 < points.length; i += 2) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(n(points[i])).append(',').append(n(points[i + 1]));
        }
        return sb.toString();
    }

    private static String n(double value) {
        return FigureText.length(value);
    }

    /**
     * Makes text safe in an attribute or between two tags.
     *
     * @param text the text; null counts as empty
     * @return the text with the four marks of XML written as entities
     */
    static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
