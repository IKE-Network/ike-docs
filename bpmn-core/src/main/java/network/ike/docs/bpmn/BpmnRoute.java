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

import java.util.ArrayList;
import java.util.List;

/**
 * A way for one arrow between two shapes, for an arrow that a person sends to another step. Of the
 * ways with level and upright parts between the middles of two sides, it takes the one that crosses
 * the fewest other shapes, names and arrows, and of those the shortest with the fewest turns.
 * Nothing else of the drawing is moved.
 */
final class BpmnRoute {

    /** How far an arrow goes straight out of a side before it turns. */
    private static final double STUB = 20;
    /** The length that the first and the last part have at least where there is room: an arrowhead is 10 long. */
    private static final double SHORT = 16;
    /** The least that speaks against a way which crosses or covers something. */
    static final double CROSSING = 200;

    private BpmnRoute() {
    }

    /**
     * What an arrow goes around where it can.
     *
     * @param shapes the other shapes
     * @param names  where the names beside shapes and arrows are, those of its own two ends among them
     * @param arrows the points of the other arrows: it may cross one, and does not lie on one
     * @param words  its own words, which are drawn at its middle and should cover nothing; null or empty for none
     */
    record Around(List<BpmnBounds> shapes, List<BpmnBounds> names, List<List<BpmnPoint>> arrows, String words) {
    }

    /** The middle of a side of a shape, and the direction out of the shape there. */
    private record Side(double x, double y, int dx, int dy) {

        BpmnPoint at() {
            return new BpmnPoint(x, y);
        }

        BpmnPoint out() {
            return new BpmnPoint(x + dx * STUB, y + dy * STUB);
        }
    }

    /**
     * The points of an arrow.
     *
     * @param from   the shape it leaves
     * @param to     the shape it reaches
     * @param within the shape it stays inside, its pool; null when it may go anywhere
     * @param around what it goes around where it can
     * @return the points, two or more
     */
    static List<BpmnPoint> between(BpmnBounds from, BpmnBounds to, BpmnBounds within, Around around) {
        return best(from, to, within, around).points();
    }

    /**
     * A way, with what speaks against it: its length, its turns, and much more for each thing it crosses.
     *
     * @param points the points, two or more
     * @param cost   the less, the better
     */
    record Way(List<BpmnPoint> points, double cost) {
    }

    /** The best way, as {@link #between} gives its points. */
    static Way best(BpmnBounds from, BpmnBounds to, BpmnBounds within, Around around) {
        List<BpmnPoint> best = null;
        double least = Double.POSITIVE_INFINITY;
        for (Side start : sides(from)) {
            for (Side end : sides(to)) {
                for (List<BpmnPoint> way : ways(start, end)) {
                    List<BpmnPoint> points = plain(way);
                    double cost = cost(points, from, to, within, around);
                    if (cost < least) {
                        least = cost;
                        best = points;
                    }
                }
            }
        }
        return new Way(best, least);
    }

    /** The sides in the order they are preferred when nothing else decides: right, below, above, left. */
    private static List<Side> sides(BpmnBounds b) {
        double cx = b.x() + b.width() / 2;
        double cy = b.y() + b.height() / 2;
        return List.of(new Side(b.x() + b.width(), cy, 1, 0), new Side(cx, b.y() + b.height(), 0, 1),
                new Side(cx, b.y(), 0, -1), new Side(b.x(), cy, -1, 0));
    }

    private static List<List<BpmnPoint>> ways(Side start, Side end) {
        List<List<BpmnPoint>> ways = new ArrayList<>();
        BpmnPoint a = start.at();
        BpmnPoint b = end.at();
        // straight across, or with one step in the middle, between two sides that face each other
        if (start.dx() != 0 && end.dx() == -start.dx() && (b.x() - a.x()) * start.dx() > 0) {
            double middle = (a.x() + b.x()) / 2;
            ways.add(List.of(a, new BpmnPoint(middle, a.y()), new BpmnPoint(middle, b.y()), b));
        }
        if (start.dy() != 0 && end.dy() == -start.dy() && (b.y() - a.y()) * start.dy() > 0) {
            double middle = (a.y() + b.y()) / 2;
            ways.add(List.of(a, new BpmnPoint(a.x(), middle), new BpmnPoint(b.x(), middle), b));
        }
        // one corner, between a level side and an upright one
        if (start.dx() != 0 && end.dy() != 0 && (b.x() - a.x()) * start.dx() > 0 && (a.y() - b.y()) * end.dy() > 0) {
            ways.add(List.of(a, new BpmnPoint(b.x(), a.y()), b));
        }
        if (start.dy() != 0 && end.dx() != 0 && (b.y() - a.y()) * start.dy() > 0 && (a.x() - b.x()) * end.dx() > 0) {
            ways.add(List.of(a, new BpmnPoint(a.x(), b.y()), b));
        }
        // around: straight out of both, joined by one corner either way
        BpmnPoint out = start.out();
        BpmnPoint in = end.out();
        ways.add(List.of(a, out, new BpmnPoint(in.x(), out.y()), in, b));
        ways.add(List.of(a, out, new BpmnPoint(out.x(), in.y()), in, b));
        // around, past the farther of the two stubs, for two sides that look the same way
        if (start.dy() != 0 && start.dy() == end.dy()) {
            double y = start.dy() > 0 ? Math.max(out.y(), in.y()) : Math.min(out.y(), in.y());
            ways.add(List.of(a, new BpmnPoint(a.x(), y), new BpmnPoint(b.x(), y), b));
        }
        if (start.dx() != 0 && start.dx() == end.dx()) {
            double x = start.dx() > 0 ? Math.max(out.x(), in.x()) : Math.min(out.x(), in.x());
            ways.add(List.of(a, new BpmnPoint(x, a.y()), new BpmnPoint(x, b.y()), b));
        }
        return ways;
    }

    /** The points without one that repeats the one before it or stands on the straight line between its neighbours. */
    private static List<BpmnPoint> plain(List<BpmnPoint> way) {
        List<BpmnPoint> points = new ArrayList<>();
        for (BpmnPoint point : way) {
            if (!points.isEmpty() && points.getLast().equals(point)) {
                continue;
            }
            if (points.size() > 1) {
                BpmnPoint before = points.get(points.size() - 2);
                BpmnPoint last = points.getLast();
                boolean level = before.y() == last.y() && last.y() == point.y() && (last.x() - before.x()) * (point.x() - last.x()) > 0;
                boolean upright = before.x() == last.x() && last.x() == point.x() && (last.y() - before.y()) * (point.y() - last.y()) > 0;
                if (level || upright) {
                    points.removeLast();
                }
            }
            points.add(point);
        }
        return List.copyOf(points);
    }

    /** What speaks against a way, as {@link Way} says. */
    static double cost(List<BpmnPoint> points, BpmnBounds from, BpmnBounds to, BpmnBounds within,
                               Around around) {
        double cost = 0;
        for (int i = 1; i < points.size(); i++) {
            BpmnPoint a = points.get(i - 1);
            BpmnPoint b = points.get(i);
            double length = Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
            cost += length;
            cost += length < SHORT && (i == 1 || i == points.size() - 1) ? 250 : 0;
            if (i > 1) {
                BpmnPoint before = points.get(i - 2);
                boolean back = (a.x() - before.x()) * (b.x() - a.x()) < 0 || (a.y() - before.y()) * (b.y() - a.y()) < 0;
                cost += back ? 20_000 : 30;
            }
            for (BpmnBounds shape : around.shapes()) {
                cost += crosses(a, b, shape, 6) ? 1_000 : 0;
            }
            for (BpmnBounds name : around.names()) {
                cost += crosses(a, b, name, 2) ? 600 : 0;
            }
            for (List<BpmnPoint> arrow : around.arrows()) {
                for (int k = 1; k < arrow.size(); k++) {
                    cost += together(a, b, arrow.get(k - 1), arrow.get(k)) ? 800 : 0;
                }
            }
            // only the part at a shape touches it: another part does not run along its side either
            cost += crosses(a, b, from, i == 1 ? -1 : 8) ? 5_000 : 0;
            cost += crosses(a, b, to, i == points.size() - 1 ? -1 : 8) ? 5_000 : 0;
            if (within != null && (b.x() < within.x() || b.x() > within.x() + within.width()
                    || b.y() < within.y() || b.y() > within.y() + within.height())) {
                cost += 3_000;
            }
        }
        BpmnBounds words = BpmnFigures.wordsBeside(around.words(), new BpmnPath(points, null)).orElse(null);
        if (words != null) {
            for (BpmnBounds shape : around.shapes()) {
                cost += covers(words, shape) ? 600 : 0;
            }
            for (BpmnBounds name : around.names()) {
                cost += covers(words, name) ? 600 : 0;
            }
            for (List<BpmnPoint> arrow : around.arrows()) {
                for (int k = 1; k < arrow.size(); k++) {
                    cost += crosses(arrow.get(k - 1), arrow.get(k), words, 1) ? CROSSING : 0;
                }
            }
            cost += covers(words, from) || covers(words, to) ? CROSSING : 0;
        }
        return cost;
    }

    /** Whether two rectangles have a part in common. */
    private static boolean covers(BpmnBounds a, BpmnBounds b) {
        return a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
    }

    /** Whether two parts, each level or upright, run along one another. */
    static boolean together(BpmnPoint a, BpmnPoint b, BpmnPoint c, BpmnPoint d) {
        boolean level = Math.abs(a.y() - b.y()) < 0.5 && Math.abs(c.y() - d.y()) < 0.5 && Math.abs(a.y() - c.y()) < 6;
        boolean upright = Math.abs(a.x() - b.x()) < 0.5 && Math.abs(c.x() - d.x()) < 0.5 && Math.abs(a.x() - c.x()) < 6;
        return level && Math.min(Math.max(a.x(), b.x()), Math.max(c.x(), d.x())) - Math.max(Math.min(a.x(), b.x()), Math.min(c.x(), d.x())) > 1
                || upright && Math.min(Math.max(a.y(), b.y()), Math.max(c.y(), d.y())) - Math.max(Math.min(a.y(), b.y()), Math.min(c.y(), d.y())) > 1;
    }

    /** Whether a level or upright part passes through a shape made larger by some room, or smaller by a negative one. */
    private static boolean crosses(BpmnPoint a, BpmnPoint b, BpmnBounds shape, double room) {
        return Math.max(a.x(), b.x()) > shape.x() - room && Math.min(a.x(), b.x()) < shape.x() + shape.width() + room
                && Math.max(a.y(), b.y()) > shape.y() - room && Math.min(a.y(), b.y()) < shape.y() + shape.height() + room;
    }
}
