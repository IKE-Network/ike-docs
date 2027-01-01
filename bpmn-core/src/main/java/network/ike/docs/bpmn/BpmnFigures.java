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
package network.ike.docs.bpmn;

import network.ike.docs.figure.Figure;
import network.ike.docs.figure.Figure.Anchor;
import network.ike.docs.figure.Figure.Circle;
import network.ike.docs.figure.Figure.Mark;
import network.ike.docs.figure.Figure.Polygon;
import network.ike.docs.figure.Figure.Polyline;
import network.ike.docs.figure.Figure.Rect;
import network.ike.docs.figure.Figure.Stroke;
import network.ike.docs.figure.Figure.Text;
import network.ike.docs.figure.FigureText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Draws a diagram as a {@link Figure}, from the positions in its layout
 * (IKE-Network/ike-issues#1519).
 *
 * <p>Nothing is arranged here. A pool, a lane or a step is drawn where its line of the layout
 * puts it, and a flow is drawn through the points of its line. What has no line of the layout is
 * not drawn, and {@link BpmnDiagram#problems()} names it.
 *
 * <p>The shapes are those of BPMN:
 *
 * <ul>
 *   <li>A pool is a rectangle. A pool with steps has its name turned upward in a band on its
 *       left side, and a pool with none has its name in its middle.</li>
 *   <li>A lane is a rectangle inside its pool, with its name turned upward on its left side.</li>
 *   <li>A task is a rectangle with round corners and its name inside. A user task, a send task,
 *       a receive task and a rule task have a small sign in the top left corner. A sub-process
 *       has a plus sign in a small square at the bottom.</li>
 *   <li>An event is a circle: thin for a start, double for an event between, thick for an end.
 *       An event with a message has an envelope inside, black when the event sends.</li>
 *   <li>A gateway is a diamond, with a cross for an exclusive one and a plus sign for a parallel
 *       one.</li>
 *   <li>A sequence flow is a line with a black arrowhead. A message flow is a dashed line that
 *       begins with a small circle and ends with a white arrowhead.</li>
 * </ul>
 *
 * <p>The name of an event, a gateway or a flow is drawn outside the shape: in the rectangle that
 * the layout gives for it, or else under the shape, or beside the middle of the flow.
 *
 * <p>A flow that reaches a step that the process does not have is drawn in red. At its end stands
 * a dashed circle with a question mark, and the word <em>missing</em> under it.
 *
 * <p>A pool or a sub-process that names another process is drawn as a link. Its marks lead to the
 * anchor of that process, and its name has the colour of a link. A sub-process that names another
 * process has a thick outline, as BPMN draws a call to a process.
 *
 * <p>The sizes of the lines and of the type follow the drawings that the first five diagrams had
 * before this class, which a common BPMN program made.
 */
public final class BpmnFigures {

    /** The role of the figure of a diagram, which is the class of its SVG document. */
    public static final String ROLE = "bpmn-diagram";
    /** The colour of lines and of names. */
    public static final String INK = "#22242a";
    /** The colour inside a shape. */
    public static final String PAPER = "#ffffff";
    /** The colour of a flow that reaches what is not there. */
    public static final String WRONG = "#b3261e";
    /** The colour of the name of a pool or a sub-process that leads to another process. */
    public static final String LINK = "#0b5cad";

    /** The room around the drawing, on each of the four sides. */
    private static final double MARGIN = 5;
    /** The width of the band that holds the turned name of a pool or a lane. */
    static final double BAND = 30;
    /** The size of the type of a name inside a shape. */
    private static final double NAME_SIZE = 12;
    /** The size of the type of a name outside a shape. */
    private static final double LABEL_SIZE = 11;
    /** The height of a line of a name, as a multiple of the size of its type. */
    private static final double LEADING = 1.2;
    /** The room between a name and the sides of the shape that holds it. */
    private static final double PADDING = 7;
    /** The room between a turned name and the two ends of its band. */
    private static final double BAND_PADDING = 3;
    /** The room between a shape and its name, where the layout gives the name no place. */
    private static final double GAP = 5;
    /** The width in which a name outside a shape is broken into lines, where the layout gives none. */
    private static final double LABEL_WIDTH = 90;

    private BpmnFigures() {
    }

    /**
     * Draws a diagram.
     *
     * @param diagram the diagram
     * @return the figure, as large as what is drawn and a margin of five units; its top left
     *         corner is the top left corner of the drawing, wherever the layout begins
     */
    public static Figure figure(BpmnDiagram diagram) {
        return figure(diagram, anchor -> true);
    }

    /**
     * Draws a diagram, with a link only where the document has the anchor that the link leads to.
     * A pool or a sub-process that names a process whose anchor is not known is drawn as one that
     * names none, so the drawing has no link that leads nowhere.
     *
     * @param diagram the diagram
     * @param known   whether an anchor is one a link may lead to
     * @return the figure, as {@link #figure(BpmnDiagram)} gives it
     */
    public static Figure figure(BpmnDiagram diagram, Predicate<String> known) {
        Objects.requireNonNull(known, "known");
        Draft draft = new Draft(diagram, known);
        for (BpmnPool pool : diagram.process().pools()) {
            draft.pool(pool);
        }
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                draft.step(step);
            }
        }
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnSequenceFlow flow : step.then()) {
                    draft.sequenceFlow(step.id(), flow);
                }
            }
        }
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnMessageFlow flow : pool.sends()) {
                draft.messageFlow(pool.id(), flow);
            }
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnMessageFlow flow : step.sends()) {
                    draft.messageFlow(step.id(), flow);
                }
            }
        }
        return draft.figure();
    }

    /**
     * Where the name of a step is drawn beside its shape: the name of an event and of a gateway is,
     * and the name of an activity is inside it.
     *
     * @param step  the step
     * @param shape its place
     * @return the room its words take; empty when nothing is drawn beside the shape
     */
    static Optional<BpmnBounds> nameBeside(BpmnStep step, BpmnShape shape) {
        if ((step.kind().family() != BpmnStepFamily.EVENT && step.kind().family() != BpmnStepFamily.GATEWAY) || step.name() == null || step.name().isBlank()) {
            return Optional.empty();
        }
        BpmnBounds room = nameRoom(shape);
        List<String> lines = Draft.lines(step.name(), LABEL_SIZE, room.width() > 0 ? room.width() + 2 : LABEL_WIDTH);
        double wide = lines.stream().mapToDouble(line -> FigureText.width(line, LABEL_SIZE, false)).max().orElse(0);
        return Optional.of(new BpmnBounds(room.x() + room.width() / 2 - wide / 2, room.y(), wide, lines.size() * LABEL_SIZE * LEADING));
    }

    /**
     * Where the words of a flow are drawn.
     *
     * @param words the words; null or empty for none
     * @param path  the line of the flow
     * @return the room they take; empty when there are none
     */
    static Optional<BpmnBounds> wordsBeside(String words, BpmnPath path) {
        double[] points = Draft.points(path);
        if (words == null || words.isBlank() || points.length < 4) {
            return Optional.empty();
        }
        double lead = LABEL_SIZE * LEADING;
        if (path.label() != null) {
            BpmnBounds label = path.label();
            List<String> lines = Draft.lines(words, LABEL_SIZE, label.width() > 0 ? label.width() + 2 : LABEL_WIDTH);
            double wide = wide(lines);
            return Optional.of(new BpmnBounds(label.x() + label.width() / 2 - wide / 2, label.y(), wide, lines.size() * lead));
        }
        Beside beside = Beside.of(words, points);
        double wide = wide(beside.lines());
        return Optional.of(new BpmnBounds(beside.level() ? beside.x() - wide / 2 : beside.x(), beside.top(), wide, beside.lines().size() * lead));
    }

    /** The width that the words of a flow take beside it, where the layout gives them no place; 0 for none. */
    static double wordsWidth(String words) {
        return wide(Draft.lines(words, LABEL_SIZE, LABEL_WIDTH));
    }

    private static double wide(List<String> lines) {
        return lines.stream().mapToDouble(line -> FigureText.width(line, LABEL_SIZE, false)).max().orElse(0);
    }

    /**
     * Words beside the middle of a flow: above a level part, centred on it, and to the right of an
     * upright one.
     *
     * @param lines the words in lines
     * @param level whether the part is level
     * @param x     the middle of the lines on a level part, their left side on an upright one
     * @param top   the top of the first line
     */
    private record Beside(List<String> lines, boolean level, double x, double top) {

        static Beside of(String words, double[] points) {
            double whole = 0;
            for (int i = 2; i < points.length; i += 2) {
                whole += Math.hypot(points[i] - points[i - 2], points[i + 1] - points[i - 1]);
            }
            double left = whole / 2;
            int i = 2;
            double part = Math.hypot(points[2] - points[0], points[3] - points[1]);
            while (left > part && i < points.length - 2) {
                left -= part;
                i += 2;
                part = Math.hypot(points[i] - points[i - 2], points[i + 1] - points[i - 1]);
            }
            double dx = points[i] - points[i - 2];
            double dy = points[i + 1] - points[i - 1];
            double share = part == 0 ? 0 : Math.min(1, left / part);
            double mx = points[i - 2] + dx * share;
            double my = points[i - 1] + dy * share;
            List<String> lines = Draft.lines(words, LABEL_SIZE, LABEL_WIDTH);
            double high = lines.size() * LABEL_SIZE * LEADING;
            boolean level = Math.abs(dx) >= Math.abs(dy);
            return new Beside(lines, level, level ? mx : mx + 6, level ? my - 4 - high : my - high / 2);
        }
    }

    /** The rectangle a name beside a shape is centred in: the one the layout gives, or else one under the shape. */
    private static BpmnBounds nameRoom(BpmnShape shape) {
        BpmnBounds b = shape.bounds();
        return shape.label() != null ? shape.label()
                : new BpmnBounds(b.x() + b.width() / 2 - LABEL_WIDTH / 2, b.y() + b.height() + GAP, LABEL_WIDTH, 0);
    }

    /** The marks of one figure while they are gathered, in the coordinates of the layout. */
    private static final class Draft {

        private final BpmnLayout layout;
        /** Whether an anchor is one a link may lead to. */
        private final Predicate<String> known;
        /** The shapes and the flows, with the names that are inside a shape. */
        private final List<Mark> marks = new ArrayList<>();
        /** The names outside a shape, which are drawn last, over everything else. */
        private final List<Mark> names = new ArrayList<>();
        private double left = Double.POSITIVE_INFINITY;
        private double top = Double.POSITIVE_INFINITY;
        private double right = Double.NEGATIVE_INFINITY;
        private double bottom = Double.NEGATIVE_INFINITY;

        /** The identifiers of the pools and the steps, which are what a flow can reach. */
        private final Set<String> present = new HashSet<>();

        Draft(BpmnDiagram diagram, Predicate<String> known) {
            this.layout = diagram.layout();
            for (BpmnPool pool : diagram.process().pools()) {
                present.add(pool.id());
                pool.lanes().forEach(lane -> present.add(lane.id()));
                pool.allSteps().forEach(step -> present.add(step.id()));
            }
            this.known = known;
        }

        /**
         * The figure: every mark moved so that the drawing begins at the margin. The move is a
         * whole number of units, so that a line on a whole number in the layout is on one in the
         * figure.
         */
        Figure figure() {
            if (marks.isEmpty() && names.isEmpty()) {
                return new Figure(2 * MARGIN, 2 * MARGIN, ROLE, List.of());
            }
            left = Math.floor(left);
            top = Math.floor(top);
            right = Math.ceil(right);
            bottom = Math.ceil(bottom);
            double dx = MARGIN - left;
            double dy = MARGIN - top;
            List<Mark> moved = new ArrayList<>();
            for (Mark mark : marks) {
                moved.add(moved(mark, dx, dy));
            }
            for (Mark mark : names) {
                moved.add(moved(mark, dx, dy));
            }
            return new Figure(right - left + 2 * MARGIN, bottom - top + 2 * MARGIN, ROLE, moved);
        }

        // ---- pools and lanes

        void pool(BpmnPool pool) {
            BpmnShape shape = layout.shapes().get(pool.id());
            String link = anchor(pool.link());
            if (shape != null) {
                BpmnBounds b = shape.bounds();
                rect(b.x(), b.y(), b.width(), b.height(), 0, PAPER, 1.5, "bpmn-pool", link);
                if (pool.closed()) {
                    inside(pool.name(), b, link, "bpmn-pool-name");
                } else {
                    line(new double[] {b.x() + BAND, b.y(), b.x() + BAND, b.y() + b.height()}, 1.5, 0, "bpmn-pool-band",
                            link);
                    turned(pool.name(), b, link, "bpmn-pool-name");
                }
            }
            for (BpmnLane lane : pool.lanes()) {
                BpmnShape laneShape = layout.shapes().get(lane.id());
                if (laneShape != null) {
                    BpmnBounds b = laneShape.bounds();
                    rect(b.x(), b.y(), b.width(), b.height(), 0, null, 1.5, "bpmn-lane", null);
                    turned(lane.name(), b, null, "bpmn-lane-name");
                }
            }
        }

        // ---- steps

        void step(BpmnStep step) {
            BpmnShape shape = layout.shapes().get(step.id());
            if (shape == null) {
                return;
            }
            switch (step.kind().family()) {
                case ACTIVITY -> activity(step, shape.bounds());
                case EVENT -> event(step, shape);
                case GATEWAY -> gateway(step, shape);
            }
        }

        private void activity(BpmnStep step, BpmnBounds b) {
            String link = anchor(step.link());
            boolean call = step.kind() == BpmnStepKind.SUBPROCESS && link != null;
            rect(b.x(), b.y(), b.width(), b.height(), 10, PAPER, call ? 4 : 2, "bpmn-activity", link);
            double x = b.x();
            double y = b.y();
            switch (step.kind()) {
                case USER_TASK -> {
                    polygon(new double[] {x + 8.5, y + 22, x + 8.5, y + 19.5, x + 10, y + 17, x + 12.5, y + 15.8, x + 15,
                            y + 15.5, x + 17.5, y + 15.8, x + 20, y + 17, x + 21.5, y + 19.5, x + 21.5, y + 22}, PAPER, 1,
                            "bpmn-marker", link);
                    circle(x + 15, y + 11.5, 3.6, PAPER, 1, "bpmn-marker", link);
                }
                case SEND_TASK -> envelope(x + 7, y + 8, 17, 11, true, link);
                case RECEIVE_TASK -> envelope(x + 7, y + 8, 17, 11, false, link);
                case RULE_TASK -> {
                    rect(x + 7, y + 8, 17, 12, 0, PAPER, 1, "bpmn-marker", link);
                    marks.add(new Rect(x + 7, y + 8, 17, 4, 0, INK, 0.3, null, "bpmn-marker", link));
                    line(new double[] {x + 7, y + 12, x + 24, y + 12}, 1, 0, "bpmn-marker", link);
                    line(new double[] {x + 7, y + 16, x + 24, y + 16}, 1, 0, "bpmn-marker", link);
                    line(new double[] {x + 12, y + 12, x + 12, y + 20}, 1, 0, "bpmn-marker", link);
                }
                case SUBPROCESS -> {
                    double cx = x + b.width() / 2;
                    double boxTop = y + b.height() - 20;
                    rect(cx - 7, boxTop, 14, 14, 0, PAPER, 1, "bpmn-marker", link);
                    line(new double[] {cx, boxTop + 3, cx, boxTop + 11}, 1.5, 0, "bpmn-marker", link);
                    line(new double[] {cx - 4, boxTop + 7, cx + 4, boxTop + 7}, 1.5, 0, "bpmn-marker", link);
                }
                default -> {
                }
            }
            inside(step.name(), b, link, "bpmn-activity-name");
        }

        private void event(BpmnStep step, BpmnShape shape) {
            BpmnBounds b = shape.bounds();
            double r = Math.min(b.width(), b.height()) / 2;
            double cx = b.x() + b.width() / 2;
            double cy = b.y() + b.height() / 2;
            BpmnStepKind kind = step.kind();
            switch (kind) {
                case START, MESSAGE_START -> circle(cx, cy, r, PAPER, 2, "bpmn-event", null);
                case END, MESSAGE_END -> circle(cx, cy, r - 1, PAPER, 4, "bpmn-event", null);
                default -> {
                    circle(cx, cy, r, PAPER, 1.5, "bpmn-event", null);
                    circle(cx, cy, r - 3, null, 1.5, "bpmn-event", null);
                }
            }
            if (kind.message()) {
                boolean sends = kind == BpmnStepKind.SEND_EVENT || kind == BpmnStepKind.MESSAGE_END;
                double d = 2 * r;
                envelope(cx - 0.2625 * d, cy - 0.175 * d, 0.525 * d, 0.35 * d, sends, null);
            }
            outside(step.name(), shape, "bpmn-event-name");
        }

        private void gateway(BpmnStep step, BpmnShape shape) {
            BpmnBounds b = shape.bounds();
            double cx = b.x() + b.width() / 2;
            double cy = b.y() + b.height() / 2;
            polygon(new double[] {cx, b.y(), b.x() + b.width(), cy, cx, b.y() + b.height(), b.x(), cy}, PAPER, 2,
                    "bpmn-gateway", null);
            double w = b.width() / 50;
            double h = b.height() / 50;
            if (step.kind() == BpmnStepKind.EXCLUSIVE) {
                line(new double[] {cx - 7 * w, cy - 9 * h, cx + 7 * w, cy + 9 * h}, 3 * w, 0, "bpmn-gateway-marker", null);
                line(new double[] {cx + 7 * w, cy - 9 * h, cx - 7 * w, cy + 9 * h}, 3 * w, 0, "bpmn-gateway-marker", null);
            } else if (step.kind() == BpmnStepKind.PARALLEL) {
                line(new double[] {cx, cy - 13 * h, cx, cy + 13 * h}, 4 * w, 0, "bpmn-gateway-marker", null);
                line(new double[] {cx - 13 * w, cy, cx + 13 * w, cy}, 4 * w, 0, "bpmn-gateway-marker", null);
            }
            outside(step.name(), shape, "bpmn-gateway-name");
        }

        /** An envelope, the sign of a message: black with white lines when the message is sent. */
        private void envelope(double x, double y, double w, double h, boolean sends, String link) {
            String paper = sends ? INK : PAPER;
            String ink = sends ? PAPER : INK;
            marks.add(new Rect(x, y, w, h, 0, paper, 1, Stroke.solid(INK, 1), "bpmn-marker", link));
            marks.add(new Polyline(new double[] {x, y, x + w / 2, y + h * 0.45, x + w, y}, Stroke.solid(ink, 1),
                    "bpmn-marker", link));
            grow(x, y, x + w, y + h);
        }

        // ---- flows

        void sequenceFlow(String source, BpmnSequenceFlow flow) {
            BpmnPath path = layout.flows().get(BpmnFlowEnds.of(source, flow));
            double[] points = points(path);
            if (points.length < 4) {
                return;
            }
            double[] end = end(points);
            double[] shaft = points.clone();
            if (end != null) {
                double back = Math.min(8, end[4] / 2);
                shaft[shaft.length - 2] -= end[2] * back;
                shaft[shaft.length - 1] -= end[3] * back;
            }
            boolean missing = !present.contains(flow.target());
            line(shaft, 2, 0, missing ? "bpmn-sequence-flow bpmn-missing" : "bpmn-sequence-flow", missing ? WRONG : INK, null);
            if (flow.otherwise()) {
                double[] start = start(points);
                if (start != null) {
                    double cx = points[0] + start[0] * 10;
                    double cy = points[1] + start[1] * 10;
                    line(new double[] {cx - start[1] * 5 - start[0] * 2.5, cy + start[0] * 5 - start[1] * 2.5,
                            cx + start[1] * 5 + start[0] * 2.5, cy - start[0] * 5 + start[1] * 2.5}, 1.5, 0,
                            "bpmn-default-marker", null);
                }
            }
            if (end != null) {
                String ink = missing ? WRONG : INK;
                polygon(head(end, 10, 4.5), ink, 1, "bpmn-sequence-flow-end", ink, null);
                if (missing) {
                    missing(end);
                }
            }
            beside(flow.label(), path, points);
        }

        void messageFlow(String source, BpmnMessageFlow flow) {
            BpmnPath path = layout.flows().get(BpmnFlowEnds.of(source, flow));
            double[] points = points(path);
            if (points.length < 4) {
                return;
            }
            double[] start = start(points);
            double[] end = end(points);
            double[] shaft = points.clone();
            double ring = 4;
            if (start != null) {
                shaft[0] += start[0] * Math.min(2 * ring, start[2] / 2);
                shaft[1] += start[1] * Math.min(2 * ring, start[2] / 2);
            }
            if (end != null) {
                double back = Math.min(10, end[4] / 2);
                shaft[shaft.length - 2] -= end[2] * back;
                shaft[shaft.length - 1] -= end[3] * back;
            }
            boolean missing = !present.contains(flow.target());
            line(shaft, 1.5, 8, missing ? "bpmn-message-flow bpmn-missing" : "bpmn-message-flow", missing ? WRONG : INK, null);
            if (start != null) {
                circle(points[0] + start[0] * ring, points[1] + start[1] * ring, ring, PAPER, 1.5,
                        "bpmn-message-flow-start", null);
            }
            if (end != null) {
                polygon(head(end, 10, 4.5), PAPER, 1.5, "bpmn-message-flow-end", missing ? WRONG : INK, null);
                if (missing) {
                    missing(end);
                }
            }
            beside(flow.name(), path, points);
        }

        /**
         * The mark of a step that is not there, where the flow would reach it: a dashed circle with a
         * question mark, and the word under it, so that the mark does not depend on its colour.
         */
        private void missing(double[] end) {
            double r = 14;
            double cx = end[0] + end[2] * r;
            double cy = end[1] + end[3] * r;
            marks.add(new Circle(cx, cy, r, PAPER, new Stroke(WRONG, 1.5, 4), "bpmn-missing", null));
            grow(cx - r - 1, cy - r - 1, cx + r + 1, cy + r + 1);
            double size = 16;
            names.add(new Text(cx, cy - size * LEADING / 2, "?", size, true, false, WRONG, Anchor.MIDDLE, false,
                    "bpmn-missing", null));
            double top = cy + r + GAP;
            names.add(new Text(cx, top, "missing", LABEL_SIZE, true, false, WRONG, Anchor.MIDDLE, false, "bpmn-missing",
                    null));
            grow(cx - 24, top, cx + 24, top + LABEL_SIZE * LEADING);
        }

        /** The points of a path as one array, without a point that repeats the one before it. */
        private static double[] points(BpmnPath path) {
            if (path == null) {
                return new double[0];
            }
            List<BpmnPoint> kept = new ArrayList<>();
            for (BpmnPoint point : path.points()) {
                if (kept.isEmpty() || !kept.getLast().equals(point)) {
                    kept.add(point);
                }
            }
            double[] points = new double[kept.size() * 2];
            for (int i = 0; i < kept.size(); i++) {
                points[2 * i] = kept.get(i).x();
                points[2 * i + 1] = kept.get(i).y();
            }
            return points;
        }

        /** The direction in which a path leaves its first point, and the length of its first part. */
        private static double[] start(double[] points) {
            double dx = points[2] - points[0];
            double dy = points[3] - points[1];
            double length = Math.hypot(dx, dy);
            return length == 0 ? null : new double[] {dx / length, dy / length, length};
        }

        /** The last point of a path, the direction in which the path reaches it, and the length of its last part. */
        private static double[] end(double[] points) {
            int n = points.length;
            double dx = points[n - 2] - points[n - 4];
            double dy = points[n - 1] - points[n - 3];
            double length = Math.hypot(dx, dy);
            return length == 0 ? null : new double[] {points[n - 2], points[n - 1], dx / length, dy / length, length};
        }

        /** An arrowhead whose tip is the end of a path. */
        private static double[] head(double[] end, double length, double half) {
            double bx = end[0] - end[2] * length;
            double by = end[1] - end[3] * length;
            return new double[] {end[0], end[1], bx - end[3] * half, by + end[2] * half, bx + end[3] * half,
                    by - end[2] * half};
        }

        // ---- names

        /** A name inside a shape, in its middle. */
        private void inside(String name, BpmnBounds b, String link, String role) {
            List<String> lines = lines(name, NAME_SIZE, b.width() - 2 * PADDING);
            double lead = NAME_SIZE * LEADING;
            double first = b.y() + (b.height() - lines.size() * lead) / 2;
            for (int i = 0; i < lines.size(); i++) {
                text(marks, b.x() + b.width() / 2, first + i * lead, lines.get(i), NAME_SIZE, link, Anchor.MIDDLE, false,
                        role);
            }
        }

        /** A name turned upward in the band on the left side of a pool or a lane. */
        private void turned(String name, BpmnBounds b, String link, String role) {
            List<String> lines = lines(name, NAME_SIZE, b.height() - 2 * BAND_PADDING);
            double lead = NAME_SIZE * LEADING;
            double first = b.x() + (BAND - lines.size() * lead) / 2;
            for (int i = 0; i < lines.size(); i++) {
                text(marks, first + i * lead, b.y() + b.height() / 2, lines.get(i), NAME_SIZE, link, Anchor.MIDDLE, true,
                        role);
            }
        }

        /** A name outside its shape: in the rectangle the layout gives, or else under the shape. */
        private void outside(String name, BpmnShape shape, String role) {
            label(name, nameRoom(shape), role);
        }

        /** The name of a flow: in the rectangle the layout gives, or else beside the middle of the flow. */
        private void beside(String name, BpmnPath path, double[] points) {
            if (name == null || name.isBlank()) {
                return;
            }
            if (path.label() != null) {
                label(name, path.label(), "bpmn-flow-name");
                return;
            }
            Beside beside = Beside.of(name, points);
            for (int k = 0; k < beside.lines().size(); k++) {
                text(names, beside.x(), beside.top() + k * LABEL_SIZE * LEADING, beside.lines().get(k), LABEL_SIZE, null,
                        beside.level() ? Anchor.MIDDLE : Anchor.START, false, "bpmn-flow-name");
            }
        }

        /**
         * A name in a rectangle of the layout: centred across it, from its top down, and broken
         * into lines no wider than the rectangle.
         */
        private void label(String name, BpmnBounds label, String role) {
            List<String> lines = lines(name, LABEL_SIZE, label.width() > 0 ? label.width() + 2 : LABEL_WIDTH);
            double lead = LABEL_SIZE * LEADING;
            for (int i = 0; i < lines.size(); i++) {
                text(names, label.x() + label.width() / 2, label.y() + i * lead, lines.get(i), LABEL_SIZE, null,
                        Anchor.MIDDLE, false, role);
            }
        }

        /** The lines of a name: its own lines, each broken again where it is wider than the room. */
        private static List<String> lines(String name, double size, double room) {
            List<String> lines = new ArrayList<>();
            if (name == null || name.isBlank()) {
                return lines;
            }
            for (String own : name.split("\n", -1)) {
                List<String> broken = FigureText.wrap(own, size, Math.max(room, size));
                if (broken.isEmpty()) {
                    lines.add("");
                } else {
                    lines.addAll(broken);
                }
            }
            return lines;
        }

        /**
         * One line of a name. The line is given by the top of its room, and the baseline is nine
         * tenths of the size beneath it, so that the capitals are in the middle of the room.
         */
        private void text(List<Mark> to, double x, double lineTop, String words, double size, String link, Anchor anchor,
                          boolean turned, String role) {
            if (words.isEmpty()) {
                return;
            }
            double drop = size * 0.9 - FigureText.ascent(size);
            double width = FigureText.width(words, size, false);
            double before = anchor == Anchor.START ? 0 : anchor == Anchor.MIDDLE ? width / 2 : width;
            String colour = link == null ? INK : LINK;
            if (turned) {
                to.add(new Text(x + drop, lineTop, words, size, false, false, colour, anchor, true, role, link));
                grow(x, lineTop - (width - before), x + size * LEADING, lineTop + before);
            } else {
                to.add(new Text(x, lineTop + drop, words, size, false, false, colour, anchor, false, role, link));
                grow(x - before, lineTop, x - before + width, lineTop + size * LEADING);
            }
        }

        // ---- marks

        private void rect(double x, double y, double w, double h, double radius, String fill, double stroke, String role,
                          String link) {
            marks.add(new Rect(x, y, w, h, radius, fill, 1, Stroke.solid(INK, stroke), role, link));
            grow(x - stroke / 2, y - stroke / 2, x + w + stroke / 2, y + h + stroke / 2);
        }

        private void circle(double cx, double cy, double r, String fill, double stroke, String role, String link) {
            marks.add(new Circle(cx, cy, r, fill, Stroke.solid(INK, stroke), role, link));
            grow(cx - r - stroke / 2, cy - r - stroke / 2, cx + r + stroke / 2, cy + r + stroke / 2);
        }

        private void polygon(double[] points, String fill, double stroke, String role, String link) {
            polygon(points, fill, stroke, role, INK, link);
        }

        private void polygon(double[] points, String fill, double stroke, String role, String colour, String link) {
            marks.add(new Polygon(points, fill, Stroke.solid(colour, stroke), role, link));
            grow(points, stroke);
        }

        private void line(double[] points, double stroke, double dash, String role, String link) {
            line(points, stroke, dash, role, INK, link);
        }

        private void line(double[] points, double stroke, double dash, String role, String colour, String link) {
            marks.add(new Polyline(points, new Stroke(colour, stroke, dash), role, link));
            grow(points, stroke);
        }

        private void grow(double[] points, double stroke) {
            for (int i = 0; i + 1 < points.length; i += 2) {
                grow(points[i] - stroke / 2, points[i + 1] - stroke / 2, points[i] + stroke / 2, points[i + 1] + stroke / 2);
            }
        }

        private void grow(double x0, double y0, double x1, double y1) {
            left = Math.min(left, x0);
            top = Math.min(top, y0);
            right = Math.max(right, x1);
            bottom = Math.max(bottom, y1);
        }

        private String anchor(BpmnConcept link) {
            String anchor = link == null ? null : link.identifier();
            return anchor != null && known.test(anchor) ? anchor : null;
        }

        private static Mark moved(Mark mark, double dx, double dy) {
            return switch (mark) {
                case Rect r -> new Rect(r.x() + dx, r.y() + dy, r.w(), r.h(), r.radius(), r.fill(), r.opacity(), r.stroke(),
                        r.role(), r.link());
                case Circle c -> new Circle(c.cx() + dx, c.cy() + dy, c.r(), c.fill(), c.stroke(), c.role(), c.link());
                case Polygon p -> new Polygon(moved(p.points(), dx, dy), p.fill(), p.stroke(), p.role(), p.link());
                case Polyline p -> new Polyline(moved(p.points(), dx, dy), p.stroke(), p.role(), p.link());
                case Text t -> new Text(t.x() + dx, t.top() + dy, t.text(), t.size(), t.bold(), t.italic(), t.colour(),
                        t.anchor(), t.turned(), t.role(), t.link());
            };
        }

        private static double[] moved(double[] points, double dx, double dy) {
            double[] moved = new double[points.length];
            for (int i = 0; i < points.length; i++) {
                moved[i] = points[i] + (i % 2 == 0 ? dx : dy);
            }
            return moved;
        }
    }
}
