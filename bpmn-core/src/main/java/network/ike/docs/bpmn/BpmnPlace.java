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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * A place for one new step in a drawing that a person made. The step stands in its own lane, or in
 * its pool where that has none, to the right of the steps that lead to it and at their height where
 * there is room, and else as near to there as it covers nothing. Of two places as near, it takes the
 * one whose arrows cross less.
 *
 * <p>Nothing that is drawn is moved. Where there is no good room, the pool and its lanes get wider
 * on the right, unless another pool is there.
 */
final class BpmnPlace {

    /** The usual room between two steps, in which an arrow with no words is drawn. */
    private static final double GAP = 50;
    /** The room that stays free at the sides of a pool or a lane. */
    private static final double EDGE = 20;
    /** The room that stays free above and below. */
    private static final double BRIM = 10;
    /** The distance between two places that are looked at. */
    private static final double GRID = 10;
    /** How much nearer a place must be for the pool to be made wider for it. */
    private static final double WIDER = 150;
    /** How many of the nearest places are compared by their arrows. */
    private static final int COMPARED = 150;

    /**
     * Where a step goes.
     *
     * @param bounds its place
     * @param wider  the pool and the lanes that get wider for it, by identifier; empty when none does
     */
    record Found(BpmnBounds bounds, Map<String, BpmnBounds> wider) {
    }

    /** A flow between the new step and a step or a pool that has a place. */
    private record Near(BpmnFlowKind kind, boolean leadsHere, BpmnBounds other, String id, String words, double gap) {
    }

    /** A place that is looked at, and how far it is from where the step should be. */
    private record Spot(BpmnBounds bounds, double away) {
    }

    /** What is drawn, and how far the shape of a new step and its name beside it stay from it. */
    private record Taken(BpmnBounds room, double fromShape, double fromName) {
    }

    private final BpmnDiagram diagram;
    private final BpmnPool pool;
    private final BpmnLane lane;
    private final BpmnStep step;
    private final double width;
    private final double height;
    /** The name beside the shape when the shape stands at 0,0; null when the name is inside it. */
    private final BpmnBounds name;
    private final List<Near> near = new ArrayList<>();
    private final List<Taken> taken = new ArrayList<>();

    private BpmnPlace(BpmnDiagram diagram, BpmnPool pool, BpmnLane lane, BpmnStep step) {
        this.diagram = diagram;
        this.pool = pool;
        this.lane = lane;
        this.step = step;
        this.width = step.kind().family().usualWidth();
        this.height = step.kind().family().usualHeight();
        this.name = BpmnFigures.nameBeside(step, new BpmnShape(new BpmnBounds(0, 0, width, height), null)).orElse(null);
        gather();
    }

    /**
     * Finds a place for a step.
     *
     * @param diagram the diagram
     * @param id      the step
     * @return its place; empty when it is no step, when its pool or its lane has no place itself, or
     *         when there is no room
     */
    static Optional<Found> of(BpmnDiagram diagram, String id) {
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.steps()) {
                // a step beside the lanes of its pool has no room of its own
                if (step.id().equals(id)) {
                    return pool.lanes().isEmpty() && shape(diagram, pool.id()) != null
                            ? new BpmnPlace(diagram, pool, null, step).find() : Optional.empty();
                }
            }
            for (BpmnLane lane : pool.lanes()) {
                for (BpmnStep step : lane.steps()) {
                    if (step.id().equals(id)) {
                        return shape(diagram, pool.id()) != null && shape(diagram, lane.id()) != null
                                ? new BpmnPlace(diagram, pool, lane, step).find() : Optional.empty();
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static BpmnBounds shape(BpmnDiagram diagram, String id) {
        BpmnShape shape = diagram.layout().shapes().get(id);
        return shape == null ? null : shape.bounds();
    }

    // ---------------------------------------------------------------- what is there

    private void gather() {
        for (BpmnPool each : diagram.process().pools()) {
            for (BpmnMessageFlow flow : each.sends()) {
                flow(BpmnFlowKind.MESSAGE, each.id(), flow.target(), flow.id(), flow.name());
            }
            for (BpmnStep other : each.allSteps()) {
                BpmnShape shape = diagram.layout().shapes().get(other.id());
                if (shape != null) {
                    taken.add(new Taken(shape.bounds(), 20, 6));
                    BpmnFigures.nameBeside(other, shape).ifPresent(words -> taken.add(new Taken(words, 6, 4)));
                }
                for (BpmnSequenceFlow flow : other.then()) {
                    flow(BpmnFlowKind.SEQUENCE, other.id(), flow.target(), flow.id(), flow.label());
                }
                for (BpmnMessageFlow flow : other.sends()) {
                    flow(BpmnFlowKind.MESSAGE, other.id(), flow.target(), flow.id(), flow.name());
                }
            }
        }
    }

    private void flow(BpmnFlowKind kind, String source, String target, String id, String words) {
        BpmnPath path = diagram.layout().flows().get(new BpmnFlowEnds(kind, source, target, id));
        if (path != null) {
            for (int i = 1; i < path.points().size(); i++) {
                BpmnPoint a = path.points().get(i - 1);
                BpmnPoint b = path.points().get(i);
                taken.add(new Taken(new BpmnBounds(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.abs(a.x() - b.x()), Math.abs(a.y() - b.y())), 10, 4));
            }
            BpmnFigures.wordsBeside(words, path).ifPresent(room -> taken.add(new Taken(room, 6, 4)));
        }
        boolean leadsHere = target.equals(step.id());
        if (leadsHere == source.equals(step.id())) {
            return;
        }
        BpmnBounds other = shape(diagram, leadsHere ? source : target);
        if (other != null) {
            near.add(new Near(kind, leadsHere, other, leadsHere ? source : target, words, Math.max(GAP, BpmnFigures.wordsWidth(words) + 20)));
        }
    }

    // ---------------------------------------------------------------- the search

    private Optional<Found> find() {
        BpmnBounds own = shape(diagram, lane == null ? pool.id() : lane.id());
        List<Near> reference = near.stream().anyMatch(one -> one.kind() == BpmnFlowKind.SEQUENCE) ? near : beside();
        double left = own.x() + BpmnFigures.BAND + EDGE;
        double right = own.x() + own.width() - EDGE;
        // as far to the right as the pool can get for this step
        double farthest = Math.max(right, rightmost() + reference.stream().mapToDouble(Near::gap).max().orElse(GAP) + width + 2 * EDGE);
        boolean canGrow = grown(own, farthest + EDGE).isPresent();
        List<Spot> spots = new ArrayList<>();
        for (double x : across(left, canGrow ? farthest : right, reference)) {
            for (double y : down(own, reference)) {
                BpmnBounds at = new BpmnBounds(x, y, width, height);
                if (inside(at, own, left, canGrow ? farthest : right) && free(at)) {
                    spots.add(new Spot(at, away(at, own, reference) + (reaches(at) > right ? WIDER : 0)));
                }
            }
        }
        spots.sort(Comparator.comparingDouble(Spot::away));
        List<BpmnRoute.Around> around = near.stream().map(one -> BpmnFixes.around(diagram, null, step.id(), one.id(), one.words())).toList();
        BpmnBounds best = null;
        double least = Double.POSITIVE_INFINITY;
        for (Spot spot : spots.subList(0, Math.min(COMPARED, spots.size()))) {
            double cost = spot.away();
            // the arrows of one place are looked at together, so that none of them lies on another
            List<List<BpmnPoint>> drawn = new ArrayList<>();
            for (int i = 0; i < near.size() && cost < least; i++) {
                BpmnRoute.Way way = way(spot.bounds(), near.get(i), around.get(i), drawn);
                drawn.add(way.points());
                // a place can be chosen so that an arrow has no turn, so a turn counts for more here
                cost += way.cost() + 40 * (way.points().size() - 2);
            }
            if (cost < least) {
                least = cost;
                best = spot.bounds();
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        return Optional.of(new Found(best, reaches(best) > right ? grown(own, reaches(best) + EDGE).orElseThrow() : Map.of()));
    }

    /** The arrow or the message between the step at a place and another step or pool, beside those it has already. */
    private BpmnRoute.Way way(BpmnBounds at, Near one, BpmnRoute.Around around, List<List<BpmnPoint>> drawn) {
        List<List<BpmnPoint>> arrows = new ArrayList<>(around.arrows());
        arrows.addAll(drawn);
        List<BpmnBounds> names = new ArrayList<>(around.names());
        BpmnBounds words = nameAt(at);
        if (words != null) {
            names.add(words);
        }
        return BpmnRoute.best(one.leadsHere() ? one.other() : at, one.leadsHere() ? at : one.other(),
                one.kind() == BpmnFlowKind.SEQUENCE ? shape(diagram, pool.id()) : null,
                new BpmnRoute.Around(around.shapes(), names, arrows, around.words()));
    }

    /** What a step that no arrow joins to the others stands beside: the last one that is written before it, or the one farthest right. */
    private List<Near> beside() {
        List<Near> beside = new ArrayList<>(near);
        BpmnBounds last = null;
        for (BpmnStep other : lane == null ? pool.steps() : lane.steps()) {
            if (other.id().equals(step.id()) && last != null) {
                break;
            }
            BpmnBounds shape = shape(diagram, other.id());
            last = shape == null ? last : shape;
        }
        if (last != null) {
            beside.add(new Near(BpmnFlowKind.SEQUENCE, true, last, null, null, GAP));
        }
        return beside;
    }

    private double rightmost() {
        return pool.allSteps().stream().map(other -> shape(diagram, other.id())).filter(shape -> shape != null)
                .mapToDouble(shape -> shape.x() + shape.width()).max().orElse(0);
    }

    private TreeSet<Double> across(double left, double right, List<Near> reference) {
        TreeSet<Double> xs = new TreeSet<>();
        for (double x = Math.ceil(left / GRID) * GRID; x + width <= right; x += GRID) {
            xs.add(x);
        }
        for (Near one : reference) {
            xs.add(Math.rint(one.leadsHere() ? one.other().x() + one.other().width() + one.gap() : one.other().x() - one.gap() - width));
            xs.add(one.other().x() + one.other().width() / 2 - width / 2);
        }
        return xs;
    }

    private TreeSet<Double> down(BpmnBounds own, List<Near> reference) {
        TreeSet<Double> ys = new TreeSet<>();
        for (double y = Math.ceil((own.y() + BRIM) / GRID) * GRID; y + height <= own.y() + own.height() - BRIM; y += GRID) {
            ys.add(y);
        }
        ys.add(Math.rint(own.y() + own.height() / 2 - height / 2));
        reference.forEach(one -> ys.add(one.other().y() + one.other().height() / 2 - height / 2));
        return ys;
    }

    /** The name beside a shape that stands there; null when the name is inside it. */
    private BpmnBounds nameAt(BpmnBounds at) {
        return name == null ? null : new BpmnBounds(at.x() + name.x(), at.y() + name.y(), name.width(), name.height());
    }

    /** How far to the right the shape or its name reaches. */
    private double reaches(BpmnBounds at) {
        BpmnBounds words = nameAt(at);
        return Math.max(at.x() + at.width(), words == null ? 0 : words.x() + words.width());
    }

    private boolean inside(BpmnBounds at, BpmnBounds own, double left, double right) {
        BpmnBounds words = nameAt(at);
        double low = Math.max(at.y() + at.height(), words == null ? Double.NEGATIVE_INFINITY : words.y() + words.height());
        double first = Math.min(at.x(), words == null ? Double.POSITIVE_INFINITY : words.x());
        return at.x() >= left && first >= left - EDGE && reaches(at) <= right && at.y() >= own.y() + BRIM && low <= own.y() + own.height() - BRIM;
    }

    private boolean free(BpmnBounds at) {
        BpmnBounds words = nameAt(at);
        for (Taken one : taken) {
            if (meet(at, one.room(), one.fromShape()) || words != null && meet(words, one.room(), one.fromName())) {
                return false;
            }
        }
        return true;
    }

    private static boolean meet(BpmnBounds a, BpmnBounds b, double room) {
        return a.x() < b.x() + b.width() + room && b.x() < a.x() + a.width() + room
                && a.y() < b.y() + b.height() + room && b.y() < a.y() + a.height() + room;
    }

    /**
     * How far a place is from where the step should be: to the right of what leads to it, at the same
     * height, and to the left of what it leads to. What leads to it counts more, since an arrow that
     * leaves a step often goes back.
     */
    private double away(BpmnBounds at, BpmnBounds own, List<Near> reference) {
        double cx = at.x() + at.width() / 2;
        double cy = at.y() + at.height() / 2;
        if (reference.isEmpty()) {
            return at.x() - own.x() + Math.abs(cy - own.y() - own.height() / 2);
        }
        double away = 0;
        for (Near one : reference) {
            BpmnBounds other = one.other();
            if (one.kind() == BpmnFlowKind.MESSAGE) {
                away += 0.3 * Math.abs(cx - other.x() - other.width() / 2);
                continue;
            }
            double past = one.leadsHere() ? at.x() - (other.x() + other.width() + one.gap()) : other.x() - one.gap() - (at.x() + at.width());
            double beside = Math.abs(cy - other.y() - other.height() / 2);
            away += (one.leadsHere() ? 1 : 0.5) * ((past < 0 ? -3 * past : past) + beside + (beside > 0.5 ? 30 : 0));
        }
        return away;
    }

    /** The pool and the lanes with a new right side; empty when another pool is there. */
    private Optional<Map<String, BpmnBounds>> grown(BpmnBounds own, double right) {
        BpmnBounds whole = shape(diagram, pool.id());
        double end = whole.x() + whole.width();
        Map<String, BpmnBounds> wider = new LinkedHashMap<>();
        if (right > end) {
            BpmnBounds grown = wider(whole, right);
            for (BpmnPool other : diagram.process().pools()) {
                BpmnBounds shape = shape(diagram, other.id());
                if (other != pool && shape != null && !meet(whole, shape, 0) && meet(grown, shape, EDGE)
                        && !meet(whole, shape, EDGE)) {
                    return Optional.empty();
                }
            }
            wider.put(pool.id(), grown);
        }
        for (BpmnLane each : pool.lanes()) {
            BpmnBounds shape = shape(diagram, each.id());
            if (shape != null && shape.x() + shape.width() < right && (each == lane || right > end && Math.abs(shape.x() + shape.width() - end) < 0.5)) {
                wider.put(each.id(), wider(shape, right));
            }
        }
        return Optional.of(wider);
    }

    private static BpmnBounds wider(BpmnBounds b, double right) {
        return new BpmnBounds(b.x(), b.y(), Math.ceil(right - b.x()), b.height());
    }
}
