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

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A drawing as marks on a page: rectangles, circles, polygons, polylines and text, each at a place
 * in the figure's own units, each with its paint and a role that names what it stands for.
 *
 * <p>A figure is the whole of what a writer needs. {@link FigureSvg} and {@link FigureTypst}
 * translate the marks and decide nothing, so the two media draw the same picture, and a test reads
 * the roles back from the SVG.
 *
 * <p>The origin is the top left corner, and a unit is a point in print and a pixel on a page.
 *
 * @param width  the figure's width, in its units
 * @param height the figure's height
 * @param role   what the figure is, such as {@code bpmn-diagram}; the class of the SVG document
 * @param marks  the marks, in drawing order: what comes later is drawn over what comes before
 */
public record Figure(double width, double height, String role, List<Mark> marks) {

    /** Keeps the marks so that no later change to the list given reaches the figure. */
    public Figure {
        Objects.requireNonNull(role, "role");
        marks = Collections.unmodifiableList(List.copyOf(marks));
    }

    /**
     * How a mark's outline is drawn. A mark with no outline has a null stroke.
     *
     * @param colour the colour, as a CSS hex string such as {@code #22242a}
     * @param width  the width of the line
     * @param dash   the length of a dash and of the gap after it; zero for an unbroken line
     */
    public record Stroke(String colour, double width, double dash) {

        /**
         * An unbroken line.
         *
         * @param colour the colour, as a CSS hex string
         * @param width  the width of the line
         * @return the stroke
         */
        public static Stroke solid(String colour, double width) {
            return new Stroke(colour, width, 0);
        }

        /**
         * A line of short dashes, three units long.
         *
         * @param colour the colour, as a CSS hex string
         * @param width  the width of the line
         * @return the stroke
         */
        public static Stroke dashed(String colour, double width) {
            return new Stroke(colour, width, 3);
        }

        /**
         * Whether the line is broken into dashes.
         *
         * @return true when the stroke has a dash length above zero
         */
        public boolean dashed() {
            return dash > 0;
        }
    }

    /** Where a run of text lies about the place it is given. */
    public enum Anchor {
        /** The run begins at its place. */
        START,
        /** The run is centred on its place. */
        MIDDLE,
        /** The run ends at its place. */
        END
    }

    /** One mark of the figure. Every colour is a CSS hex string, and a null fill is no fill. */
    public sealed interface Mark permits Rect, Circle, Polygon, Polyline, Text {

        /**
         * What the mark stands for.
         *
         * @return the role, which is the class of the mark's SVG element
         */
        String role();

        /**
         * Where the mark leads.
         *
         * @return the name of an anchor in the document that holds the figure, without a number
         *         sign; null when the mark leads nowhere
         */
        String link();
    }

    /**
     * A rectangle with its sides along the axes.
     *
     * @param x       the left side
     * @param y       the top side
     * @param w       the width
     * @param h       the height
     * @param radius  the radius of the four corners; zero for square corners
     * @param fill    the fill colour, or null for none
     * @param opacity how much of the fill covers what is under it, from 0 to 1
     * @param stroke  the outline, or null for none
     * @param role    what the mark stands for
     * @param link    the anchor the mark leads to, or null
     */
    public record Rect(double x, double y, double w, double h, double radius, String fill, double opacity,
                       Stroke stroke, String role, String link) implements Mark {

        /**
         * A rectangle with square corners that leads nowhere.
         *
         * @param x       the left side
         * @param y       the top side
         * @param w       the width
         * @param h       the height
         * @param fill    the fill colour, or null for none
         * @param opacity how much of the fill covers what is under it, from 0 to 1
         * @param stroke  the outline, or null for none
         * @param role    what the mark stands for
         */
        public Rect(double x, double y, double w, double h, String fill, double opacity, Stroke stroke, String role) {
            this(x, y, w, h, 0, fill, opacity, stroke, role, null);
        }
    }

    /**
     * A circle about its centre.
     *
     * @param cx     the centre's distance from the left
     * @param cy     the centre's distance from the top
     * @param r      the radius
     * @param fill   the fill colour, or null for none
     * @param stroke the outline, or null for none
     * @param role   what the mark stands for
     * @param link   the anchor the mark leads to, or null
     */
    public record Circle(double cx, double cy, double r, String fill, Stroke stroke, String role, String link)
            implements Mark {

        /**
         * A circle that leads nowhere.
         *
         * @param cx     the centre's distance from the left
         * @param cy     the centre's distance from the top
         * @param r      the radius
         * @param fill   the fill colour, or null for none
         * @param stroke the outline, or null for none
         * @param role   what the mark stands for
         */
        public Circle(double cx, double cy, double r, String fill, Stroke stroke, String role) {
            this(cx, cy, r, fill, stroke, role, null);
        }
    }

    /**
     * A closed polygon through its points.
     *
     * @param points the points, as {@code x0, y0, x1, y1, …}
     * @param fill   the fill colour, or null for none
     * @param stroke the outline, or null for none
     * @param role   what the mark stands for
     * @param link   the anchor the mark leads to, or null
     */
    public record Polygon(double[] points, String fill, Stroke stroke, String role, String link) implements Mark {

        /**
         * A polygon that leads nowhere.
         *
         * @param points the points, as {@code x0, y0, x1, y1, …}
         * @param fill   the fill colour, or null for none
         * @param stroke the outline, or null for none
         * @param role   what the mark stands for
         */
        public Polygon(double[] points, String fill, Stroke stroke, String role) {
            this(points, fill, stroke, role, null);
        }
    }

    /**
     * An open line through its points, with round ends and round corners.
     *
     * @param points the points, as {@code x0, y0, x1, y1, …}
     * @param stroke how the line is drawn
     * @param role   what the mark stands for
     * @param link   the anchor the mark leads to, or null
     */
    public record Polyline(double[] points, Stroke stroke, String role, String link) implements Mark {

        /**
         * A line that leads nowhere.
         *
         * @param points the points, as {@code x0, y0, x1, y1, …}
         * @param stroke how the line is drawn
         * @param role   what the mark stands for
         */
        public Polyline(double[] points, Stroke stroke, String role) {
            this(points, stroke, role, null);
        }
    }

    /**
     * One line of text. The place {@code (x, top)} is on the top of the line: its left end, its
     * middle or its right end, as the anchor says. A writer sets the baseline from the size, so a
     * name sits where the builder put its box.
     *
     * <p>A turned line is the same line, turned a quarter of a circle about its place so that it
     * reads from the bottom of the figure to the top. Its top then faces left.
     *
     * <p>A line that leads to an anchor is underlined by the writers.
     *
     * @param x      the place's distance from the left
     * @param top    the place's distance from the top
     * @param text   the words
     * @param size   the size of the type
     * @param bold   whether the type is bold
     * @param italic whether the type is italic
     * @param colour the colour of the type
     * @param anchor where the line lies about its place
     * @param turned whether the line reads upward
     * @param role   what the mark stands for
     * @param link   the anchor the mark leads to, or null
     */
    public record Text(double x, double top, String text, double size, boolean bold, boolean italic, String colour,
                       Anchor anchor, boolean turned, String role, String link) implements Mark {

        /** A line with no anchor given begins at its place. */
        public Text {
            anchor = anchor == null ? Anchor.START : anchor;
        }

        /**
         * A level line that begins at its place and leads nowhere.
         *
         * @param x      the left end's distance from the left
         * @param top    the top's distance from the top
         * @param text   the words
         * @param size   the size of the type
         * @param bold   whether the type is bold
         * @param italic whether the type is italic
         * @param colour the colour of the type
         * @param role   what the mark stands for
         */
        public Text(double x, double top, String text, double size, boolean bold, boolean italic, String colour,
                    String role) {
            this(x, top, text, size, bold, italic, colour, Anchor.START, false, role, null);
        }
    }
}
