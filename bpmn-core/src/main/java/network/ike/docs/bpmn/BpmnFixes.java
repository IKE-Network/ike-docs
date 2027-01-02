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
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Changes of the text of a {@code [bpmn]} block that correct a mistake a person made in it.
 *
 * <p>Each change gives the whole text with only the lines of the mistake changed: every other line
 * stays as the person wrote it, a line with another mistake among them. A change that removes or
 * moves an arrow also removes what the layout still has of the step that is not there.
 */
public final class BpmnFixes {

    private final List<String> lines;
    private final BpmnText.Reader read;
    private final BpmnDiagram diagram;
    /** The lines to leave out, counted from 1. */
    private final TreeSet<Integer> gone = new TreeSet<>();
    /** The lines written in place of a line. */
    private final Map<Integer, String> instead = new TreeMap<>();
    /** The lines put in after a line; after line 0 is the beginning of the text. */
    private final Map<Integer, List<String>> after = new TreeMap<>();

    private BpmnFixes(String text) {
        this(text, ends -> false, Set.of());
    }

    /**
     * Reads a text as if something in it were not drawn. Its lines are still there to be changed.
     *
     * @param undrawn the flows that have no line
     * @param lifted  the steps that have no place
     */
    private BpmnFixes(String text, Predicate<BpmnFlowEnds> undrawn, Collection<String> lifted) {
        lines = text.lines().toList();
        read = new BpmnText.Reader();
        BpmnDiagram whole = read.read(lines).diagram();
        if (whole == null) {
            throw new IllegalArgumentException("The text has no process that can be read.");
        }
        Map<String, BpmnShape> shapes = new LinkedHashMap<>(whole.layout().shapes());
        shapes.keySet().removeAll(lifted);
        Map<BpmnFlowEnds, BpmnPath> paths = new LinkedHashMap<>(whole.layout().flows());
        paths.keySet().removeIf(ends -> undrawn.test(ends) || lifted.contains(ends.source()) || lifted.contains(ends.target()));
        diagram = new BpmnDiagram(whole.process(), new BpmnLayout(shapes, paths));
    }

    // ---------------------------------------------------------------- an arrow to a step that is not there

    /**
     * Puts a step back as an earlier process has it: its kind, its name, its concepts, its place, and
     * those of its own flows whose other end is still there.
     *
     * @param text    the block's text
     * @param missing the step that is not there
     * @param earlier a process that has the step
     * @return the text with the step; empty when the earlier process does not have it, or has it in a
     *         pool that the text does not have
     */
    public static Optional<String> putBack(String text, BpmnFault.MissingStep missing, BpmnDiagram earlier) {
        BpmnFixes fix = new BpmnFixes(text);
        BpmnStep step = earlier.step(missing.id());
        if (step == null) {
            return Optional.empty();
        }
        for (BpmnPool pool : earlier.process().pools()) {
            for (BpmnLane lane : pool.lanes()) {
                if (lane.steps().contains(step)) {
                    return fix.putBack(step, lane.steps(), fix.read.elementLine(lane.id()) != null ? lane.id() : pool.id(), missing, earlier);
                }
            }
            if (pool.steps().contains(step)) {
                return fix.putBack(step, pool.steps(), pool.id(), missing, earlier);
            }
        }
        return Optional.empty();
    }

    private Optional<String> putBack(BpmnStep step, List<BpmnStep> beside, String container, BpmnFault.MissingStep missing, BpmnDiagram earlier) {
        BpmnText.Line holder = read.elementLine(container);
        if (holder == null) {
            return Optional.empty();
        }
        BpmnStep kept = step.withThen(step.then().stream().filter(flow -> reaches(flow.target(), step)).toList())
                .withSends(step.sends().stream().filter(flow -> reaches(flow.target(), step)).toList());
        // after the step it stood after, or before the one it stood before, or at the end
        int at = holder.end();
        int indent = inside(holder);
        int place = beside.indexOf(step);
        BpmnText.Line neighbour = null;
        for (int i = place - 1; i >= 0 && neighbour == null; i--) {
            neighbour = under(holder, beside.get(i).id());
            at = neighbour == null ? at : neighbour.end();
        }
        for (int i = place + 1; i < beside.size() && neighbour == null; i++) {
            neighbour = under(holder, beside.get(i).id());
            at = neighbour == null ? at : neighbour.number() - 1;
        }
        StringBuilder written = new StringBuilder();
        BpmnText.step(written, 0, kept);
        put(at, written, neighbour == null ? indent : neighbour.indent());

        StringBuilder places = new StringBuilder();
        if (!read.shapeLines().containsKey(step.id())) {
            BpmnText.shape(places, step.id(), step.kind().family(), earlier.layout());
        }
        put(lastShapeLine(), places, 0);
        StringBuilder paths = new StringBuilder();
        List<BpmnFlowEnds> flows = new ArrayList<>(missing.flows());
        kept.then().forEach(flow -> flows.add(BpmnFlowEnds.of(step.id(), flow)));
        kept.sends().forEach(flow -> flows.add(BpmnFlowEnds.of(step.id(), flow)));
        for (BpmnFlowEnds ends : flows) {
            BpmnPath path = earlier.layout().flows().get(ends);
            if (path != null && read.pathLines().keySet().stream().noneMatch(drawn -> drawn.equals(ends) || drawn.equals(ends.ends()))) {
                paths.append("  ").append(line(ends, path)).append('\n');
            }
        }
        put(lastLayoutLine(), paths, 0);
        return Optional.of(text());
    }

    private boolean reaches(String target, BpmnStep step) {
        return target.equals(step.id()) || read.elementLine(target) != null;
    }

    /**
     * Whether an end can be put where a missing step was: only arrows reach it, nothing is drawn as
     * leaving it, and the layout says where it was.
     *
     * @param text    the block's text
     * @param missing the step that is not there
     * @return whether {@link #addEnd} can put an end there
     */
    public static boolean canAddEnd(String text, BpmnFault.MissingStep missing) {
        BpmnFixes fix = new BpmnFixes(text);
        return missing.isStep() && fix.read.pathLines().keySet().stream().noneMatch(path -> path.source().equals(missing.id()))
                && fix.endBounds(missing).isPresent();
    }

    /**
     * Puts an end where a missing step was, so that the arrows to it reach it again.
     *
     * @param text    the block's text
     * @param missing the step that is not there
     * @param name    the end's name; empty for an end with none
     * @return the text with the end
     */
    public static String addEnd(String text, BpmnFault.MissingStep missing, String name) {
        BpmnFixes fix = new BpmnFixes(text);
        BpmnBounds bounds = fix.endBounds(missing).orElseThrow(() -> new IllegalArgumentException("The layout does not say where it was."));
        BpmnText.Line holder = fix.read.elementLine(fix.containerAt(bounds, missing.flows().getFirst().source()));
        StringBuilder step = new StringBuilder();
        BpmnText.step(step, 0, BpmnStep.of(BpmnStepKind.END, missing.id(), name));
        fix.put(holder.end(), step, fix.inside(holder));
        if (!fix.read.shapeLines().containsKey(missing.id())) {
            StringBuilder place = new StringBuilder();
            BpmnText.shape(place, missing.id(), BpmnStepFamily.EVENT, new BpmnLayout(Map.of(missing.id(), new BpmnShape(bounds, null)), null));
            fix.put(fix.lastShapeLine(), place, 0);
        }
        return fix.text();
    }

    /** Where an end is drawn: at the place the layout still has, when it is of that size, or else at the end of the arrow. */
    private Optional<BpmnBounds> endBounds(BpmnFault.MissingStep missing) {
        double width = BpmnStepFamily.EVENT.usualWidth();
        double height = BpmnStepFamily.EVENT.usualHeight();
        BpmnShape shape = diagram.layout().shapes().get(missing.id());
        if (shape != null) {
            BpmnBounds b = shape.bounds();
            // a place with no size is read as one of no width, since the reader does not know the kind of the step
            boolean fits = b.width() == 0 || b.width() == width && b.height() == height;
            return fits ? Optional.of(new BpmnBounds(b.x(), b.y(), width, height)) : Optional.empty();
        }
        for (BpmnFlowEnds ends : missing.flows()) {
            BpmnPath path = diagram.layout().flows().get(ends);
            if (path != null && path.points().size() > 1) {
                BpmnPoint last = path.points().getLast();
                BpmnPoint before = path.points().get(path.points().size() - 2);
                double length = Math.hypot(last.x() - before.x(), last.y() - before.y());
                if (length > 0) {
                    return Optional.of(new BpmnBounds(Math.rint(last.x() + (last.x() - before.x()) / length * width / 2 - width / 2),
                            Math.rint(last.y() + (last.y() - before.y()) / length * height / 2 - height / 2), width, height));
                }
            }
        }
        return Optional.empty();
    }

    /** The lane or the pool that a place is in, among those of the pool of a step; else what contains that step. */
    private String containerAt(BpmnBounds bounds, String beside) {
        double cx = bounds.x() + bounds.width() / 2;
        double cy = bounds.y() + bounds.height() / 2;
        BpmnPool pool = poolOf(beside);
        String own = pool.id();
        for (BpmnLane lane : pool.lanes()) {
            BpmnShape shape = diagram.layout().shapes().get(lane.id());
            if (shape != null && cx >= shape.bounds().x() && cx <= shape.bounds().x() + shape.bounds().width()
                    && cy >= shape.bounds().y() && cy <= shape.bounds().y() + shape.bounds().height()) {
                return lane.id();
            }
            if (lane.steps().stream().anyMatch(step -> step.id().equals(beside))) {
                own = lane.id();
            }
        }
        return own;
    }

    /**
     * Removes the flows that reach a missing step, with their lines in the layout and what the
     * layout still has of the step.
     *
     * @param text    the block's text
     * @param missing the step that is not there
     * @return the text without them
     */
    public static String removeFlows(String text, BpmnFault.MissingStep missing) {
        BpmnFixes fix = new BpmnFixes(text);
        for (BpmnFlowEnds ends : missing.flows()) {
            fix.remove(fix.read.flowLine(ends));
        }
        fix.forget(missing.id(), true);
        return fix.text();
    }

    /**
     * The steps, or the pools, that the flows to a missing step can go to instead. An arrow goes to
     * another step of its own pool, and not to a start. A message goes to a step or to a pool that
     * is not its own. What a flow of the same kind from the same step already reaches is left out,
     * and so is what has no place in the drawing.
     *
     * @param text    the block's text
     * @param missing the step that is not there
     * @return their identifiers in the order of the text; empty when there is none
     */
    public static List<String> targets(String text, BpmnFault.MissingStep missing) {
        BpmnFixes fix = new BpmnFixes(text);
        List<String> targets = new ArrayList<>();
        for (BpmnPool pool : fix.diagram.process().pools()) {
            if (fix.takes(pool.id(), pool, null, missing)) {
                targets.add(pool.id());
            }
            for (BpmnStep step : pool.allSteps()) {
                if (fix.takes(step.id(), pool, step, missing)) {
                    targets.add(step.id());
                }
            }
        }
        return List.copyOf(targets);
    }

    private boolean takes(String id, BpmnPool pool, BpmnStep step, BpmnFault.MissingStep missing) {
        if (!diagram.layout().shapes().containsKey(id)) {
            return false;
        }
        for (BpmnFlowEnds ends : missing.flows()) {
            BpmnPool own = poolOf(ends.source());
            if (own == null || ends.source().equals(id)) {
                return false;
            }
            boolean arrow = ends.kind() == BpmnFlowKind.SEQUENCE;
            if (arrow != own.id().equals(pool.id()) || arrow && (step == null || step.kind() == BpmnStepKind.START
                    || step.kind() == BpmnStepKind.MESSAGE_START)) {
                return false;
            }
            BpmnStep from = diagram.step(ends.source());
            boolean there = arrow ? from.then().stream().anyMatch(flow -> flow.target().equals(id))
                    : (from != null ? from.sends() : own.sends()).stream().anyMatch(flow -> flow.target().equals(id));
            if (there) {
                return false;
            }
        }
        return true;
    }

    /**
     * Sends the flows that reach a missing step to another step or pool, and draws each a new way
     * there. The words of a flow, its condition and its identifier stay.
     *
     * @param text    the block's text
     * @param missing the step that is not there
     * @param target  one of the {@link #targets}
     * @return the text with the flows going there
     */
    public static String sendTo(String text, BpmnFault.MissingStep missing, String target) {
        BpmnFixes fix = new BpmnFixes(text);
        StringBuilder added = new StringBuilder();
        for (BpmnFlowEnds ends : missing.flows()) {
            BpmnText.Line line = fix.read.flowLine(ends);
            fix.instead.put(line.number(), fix.lines.get(line.number() - 1).replaceFirst(
                    ends.kind() == BpmnFlowKind.SEQUENCE ? "^(\\s*then\\s+)\\S+" : "^(\\s*sends\\s+to\\s+)[^\\s:]+", "$1" + target));
            BpmnFlowEnds moved = new BpmnFlowEnds(ends.kind(), ends.source(), target, ends.id());
            // where two flows go the same way, a line of the layout says which it draws
            boolean alone = missing.flows().stream().filter(other -> other.ends().equals(ends.ends())).count() == 1;
            Optional<BpmnPath> way = fix.way(ends, target);
            if (way.isEmpty()) {
                continue;
            }
            String drawn = "  " + line(alone ? moved.ends() : moved, way.get());
            BpmnText.Line path = fix.read.pathLines().get(ends);
            if (path == null) {
                added.append(drawn).append('\n');
            } else {
                fix.instead.put(path.number(), drawn);
            }
        }
        fix.put(fix.lastLayoutLine(), added, 0);
        fix.forget(missing.id(), false);
        return fix.text();
    }

    private Optional<BpmnPath> way(BpmnFlowEnds ends, String target) {
        return way(ends, target, null);
    }

    private Optional<BpmnPath> way(BpmnFlowEnds ends, String target, BpmnPath liked) {
        BpmnShape from = diagram.layout().shapes().get(ends.source());
        BpmnShape to = diagram.layout().shapes().get(target);
        if (from == null || to == null) {
            return Optional.empty();
        }
        BpmnShape within = ends.kind() == BpmnFlowKind.SEQUENCE ? diagram.layout().shapes().get(poolOf(diagram, ends.source()).id()) : null;
        BpmnBounds inside = within == null ? null : within.bounds();
        BpmnRoute.Around around = around(diagram, ends, ends.source(), target, flows(diagram).get(ends));
        BpmnRoute.Way best = BpmnRoute.best(from.bounds(), to.bounds(), inside, around);
        boolean good = liked != null && BpmnRoute.cost(liked.points(), from.bounds(), to.bounds(), inside, around) < best.cost() + BpmnRoute.CROSSING;
        return Optional.of(good ? liked : new BpmnPath(best.points(), null));
    }

    /** What a flow between two things goes around: all else that is drawn for something the process has. */
    static BpmnRoute.Around around(BpmnDiagram diagram, BpmnFlowEnds own, String one, String other, String words) {
        List<BpmnBounds> others = new ArrayList<>();
        List<BpmnBounds> names = new ArrayList<>();
        List<List<BpmnPoint>> arrows = new ArrayList<>();
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                BpmnShape shape = diagram.layout().shapes().get(step.id());
                if (shape != null && !step.id().equals(one) && !step.id().equals(other)) {
                    others.add(shape.bounds());
                }
                if (shape != null) {
                    BpmnFigures.nameBeside(step, shape).ifPresent(names::add);
                }
            }
        }
        flows(diagram).forEach((flow, said) -> {
            BpmnPath path = flow.equals(own) ? null : diagram.layout().flows().get(flow);
            if (path != null) {
                arrows.add(path.points());
                BpmnFigures.wordsBeside(said, path).ifPresent(names::add);
            }
        });
        return new BpmnRoute.Around(others, names, arrows, words);
    }

    // ---------------------------------------------------------------- what the layout lacks

    /**
     * The text with places for steps that had none.
     *
     * @param text  the changed text
     * @param steps the steps that have a place now, in the order of the text
     * @param flows the flows from or to them that have a line now
     * @param gone  the lines that are taken out: an arrow that went from the step before a new one,
     *              or before a row of them, straight to the step after it, which the process does not have any more
     * @param moved the ends that went to the right, since new steps lead straight to them
     */
    public record Placed(String text, List<String> steps, List<BpmnFlowEnds> flows, List<BpmnFlowEnds> gone, List<String> moved) {
        /** Keeps the lists so that they cannot change. */
        public Placed {
            steps = List.copyOf(steps);
            flows = List.copyOf(flows);
            gone = List.copyOf(gone);
            moved = List.copyOf(moved);
        }
    }

    /**
     * Gives every step that has no place in the drawing one, and draws its arrows and its messages.
     * A step goes to the right of the steps that lead to it, in its own lane, where it covers
     * nothing. Where there is no room the pool gets wider on the right.
     *
     * <p>Nothing that is drawn is moved, but for one thing: an end goes to the right when a new step
     * leads straight to it and would not stand to the left of it. The new steps then take the room
     * it had. It keeps its height. An arrow or a message that it has gets longer where nothing is in
     * the way, and is drawn again where something is.
     *
     * @param text the block's text
     * @return the changed text with what has changed; empty when no step can be given a place, as
     *         when its pool has none itself
     */
    public static Optional<Placed> place(String text) {
        Optional<Placed> unmoved = place(text, List.of());
        List<String> ends = List.of();
        for (Optional<Placed> placed = unmoved; placed.isPresent(); placed = place(text, ends)) {
            List<String> passed = passed(text, placed.get(), ends);
            if (passed.isEmpty()) {
                return ends.isEmpty() ? placed : moved(text, placed.get(), ends).or(() -> unmoved);
            }
            ends = Stream.concat(ends.stream(), passed.stream()).toList();
        }
        return unmoved;
    }

    /** The ends that a new step leads straight to and is not to the left of, among those that still stand where they were. */
    private static List<String> passed(String before, Placed placed, List<String> lifted) {
        Map<String, BpmnShape> old = new BpmnFixes(before).diagram.layout().shapes();
        BpmnDiagram now = new BpmnFixes(placed.text()).diagram;
        List<String> passed = new ArrayList<>();
        for (BpmnFlowEnds ends : flows(now).keySet()) {
            String end = ends.target();
            if (ends.kind() == BpmnFlowKind.SEQUENCE && placed.steps().contains(ends.source()) && old.containsKey(end) && !lifted.contains(end)
                    && !passed.contains(end) && isEnd(now.step(end))
                    && right(now.layout().shapes().get(ends.source()).bounds()) > old.get(end).bounds().x()) {
                passed.add(end);
            }
        }
        return passed;
    }

    private static boolean isEnd(BpmnStep step) {
        return step.kind() == BpmnStepKind.END || step.kind() == BpmnStepKind.MESSAGE_END;
    }

    private static double right(BpmnBounds bounds) {
        return bounds.x() + bounds.width();
    }

    /** The text with the ends to the right of the new steps that lead to them; empty when one of them has no room there. */
    private static Optional<Placed> moved(String before, Placed placed, List<String> ends) {
        Map<String, BpmnShape> old = new BpmnFixes(before).diagram.layout().shapes();
        String now = placed.text();
        List<String> moved = new ArrayList<>();
        for (int i = 0; i < ends.size(); i++) {
            String end = ends.get(i);
            List<String> waiting = ends.subList(i, ends.size());
            // the arrows of an end that has its new place are not drawn again yet
            BpmnFixes fix = new BpmnFixes(now, flow -> ends.contains(flow.source()) || ends.contains(flow.target()), waiting);
            double least = old.get(end).bounds().x();
            for (Map.Entry<BpmnFlowEnds, String> flow : flows(fix.diagram).entrySet()) {
                BpmnFlowEnds way = flow.getKey();
                if (way.kind() == BpmnFlowKind.SEQUENCE && way.target().equals(end) && placed.steps().contains(way.source())) {
                    BpmnBounds from = fix.diagram.layout().shapes().get(way.source()).bounds();
                    least = Math.max(least, right(from) + BpmnPlace.gap(flow.getValue()));
                }
            }
            Optional<BpmnPlace.Found> found = BpmnPlace.right(fix.diagram, end, old.get(end), least);
            if (found.isEmpty()) {
                return Optional.empty();
            }
            fix.widen(found.get());
            double by = found.get().bounds().x() - old.get(end).bounds().x();
            if (by > 0) {
                moved.add(end);
            }
            fix.shape(end, fix.diagram.step(end).kind().family(), BpmnPlace.shifted(old.get(end), by, 0));
            now = fix.text();
        }
        List<BpmnFlowEnds> flows = new ArrayList<>(placed.flows());
        List<BpmnFlowEnds> again = new ArrayList<>();
        BpmnFixes drawn = new BpmnFixes(now);
        for (BpmnFlowEnds flow : flows(drawn.diagram).keySet()) {
            boolean here = ends.contains(flow.source()) || ends.contains(flow.target());
            boolean isNew = placed.steps().contains(flow.source()) || placed.steps().contains(flow.target());
            if (here && (isNew || drawn.diagram.layout().flows().containsKey(flow))) {
                again.add(flow);
                if (isNew) {
                    flows.add(flow);
                }
            }
        }
        while (!again.isEmpty()) {
            BpmnFixes fix = new BpmnFixes(now, again::contains, List.of());
            BpmnFlowEnds flow = again.removeFirst();
            BpmnPath path = drawn.diagram.layout().flows().get(flow);
            fix.drawn(flow, path == null ? null : longer(path, by(flow.source(), old, drawn), by(flow.target(), old, drawn)));
            now = fix.text();
        }
        return Optional.of(new Placed(now, placed.steps(), flows, placed.gone(), moved));
    }

    /** How far something went to the right. */
    private static double by(String id, Map<String, BpmnShape> old, BpmnFixes now) {
        BpmnShape shape = old.get(id);
        return shape == null ? 0 : now.diagram.layout().shapes().get(id).bounds().x() - shape.bounds().x();
    }

    /** A line whose ends went to the right, with only its parts at those ends changed; null when that cannot be. */
    private static BpmnPath longer(BpmnPath path, double atFirst, double atLast) {
        List<BpmnPoint> points = new ArrayList<>(path.points());
        boolean keepsLabel = true;
        for (double by : new double[]{atFirst, atLast}) {
            // the part at the end that is looked at comes first
            if (by != 0) {
                boolean upright = points.get(0).x() == points.get(1).x();
                if (upright && points.size() < 3) {
                    return null;
                }
                for (int i = 0; i < (upright ? 2 : 1); i++) {
                    points.set(i, new BpmnPoint(points.get(i).x() + by, points.get(i).y()));
                }
                keepsLabel &= !upright;
            }
            Collections.reverse(points);
        }
        return new BpmnPath(points, keepsLabel ? path.label() : null);
    }

    /**
     * Places the new steps as if some ends were not drawn.
     *
     * @param lifted the ends, which still have their lines in the text that comes back
     */
    private static Optional<Placed> place(String text, List<String> lifted) {
        List<String> steps = new ArrayList<>();
        List<BpmnFlowEnds> flows = new ArrayList<>();
        List<BpmnFlowEnds> gone = new ArrayList<>();
        String now = text;
        for (Optional<BpmnFixes> next = placeNext(now, lifted, steps, gone); next.isPresent(); next = placeNext(now, lifted, steps, gone)) {
            now = next.get().text();
            String placed = steps.getLast();
            for (BpmnFlowEnds ends : flows(next.get().diagram).keySet()) {
                if (ends.source().equals(placed) || ends.target().equals(placed)) {
                    Optional<String> drawn = new BpmnFixes(now, flow -> false, lifted).draw(ends);
                    if (drawn.isPresent()) {
                        now = drawn.get();
                        flows.add(ends);
                    }
                }
            }
        }
        return steps.isEmpty() ? Optional.empty() : Optional.of(new Placed(now,
                new BpmnFixes(now).diagram.process().pools().stream().flatMap(pool -> pool.allSteps().stream()).map(BpmnStep::id).filter(steps::contains).toList(),
                flows, gone, List.of()));
    }

    /** Places one step: one that a placed step leads to, when there is one, so that a row of new steps is placed from its beginning. */
    private static Optional<BpmnFixes> placeNext(String text, List<String> lifted, List<String> placed, List<BpmnFlowEnds> gone) {
        BpmnFixes fix = new BpmnFixes(text, flow -> false, lifted);
        Map<String, BpmnShape> shapes = fix.diagram.layout().shapes();
        List<BpmnFlowEnds> flows = flows(fix.diagram).keySet().stream().filter(ends -> ends.kind() == BpmnFlowKind.SEQUENCE).toList();
        List<String> ready = new ArrayList<>();
        List<String> leads = new ArrayList<>();
        List<String> alone = new ArrayList<>();
        for (BpmnPool pool : fix.diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                String id = step.id();
                if (!shapes.containsKey(id) && !placed.contains(id) && !lifted.contains(id)) {
                    boolean after = flows.stream().anyMatch(ends -> ends.target().equals(id) && shapes.containsKey(ends.source()));
                    boolean before = flows.stream().anyMatch(ends -> ends.source().equals(id) && shapes.containsKey(ends.target()));
                    (after ? ready : before ? leads : alone).add(id);
                }
            }
        }
        ready.addAll(leads);
        ready.addAll(alone);
        for (String id : ready) {
            Optional<BpmnPlace.Found> found = BpmnPlace.of(fix.diagram, id);
            if (found.isPresent()) {
                fix.place(id, found.get(), flows, gone);
                placed.add(id);
                return Optional.of(fix);
            }
        }
        return Optional.empty();
    }

    private void place(String id, BpmnPlace.Found found, List<BpmnFlowEnds> flows, List<BpmnFlowEnds> gone) {
        widen(found);
        StringBuilder place = new StringBuilder();
        BpmnText.shape(place, id, diagram.step(id).kind().family(), new BpmnLayout(Map.of(id, new BpmnShape(found.bounds(), null)), null));
        put(lastShapeLine(), place, 0);
        read.pathLines().forEach((drawn, line) -> {
            boolean there = flows(diagram).containsKey(drawn);
            if (!there && drawn.kind() == BpmnFlowKind.SEQUENCE && flows.stream().anyMatch(ends -> ends.source().equals(drawn.source()) && ends.target().equals(id))
                    && leads(id, drawn.target(), flows, new HashSet<>())) {
                remove(line);
                gone.add(drawn);
            }
        });
    }

    private void widen(BpmnPlace.Found found) {
        found.wider().forEach((holder, bounds) -> shape(holder, null, new BpmnShape(bounds, diagram.layout().shapes().get(holder).label())));
    }

    /** Writes the place of something that has a line for it. */
    private void shape(String id, BpmnStepFamily family, BpmnShape shape) {
        StringBuilder line = new StringBuilder();
        BpmnText.shape(line, id, family, new BpmnLayout(Map.of(id, shape), null));
        instead.put(read.shapeLines().get(id).number(), line.toString().stripTrailing());
    }

    /** Whether a new step leads to a step, itself or through a row of other steps that have no place yet. */
    private boolean leads(String id, String to, List<BpmnFlowEnds> flows, Set<String> seen) {
        return seen.add(id) && flows.stream().filter(ends -> ends.source().equals(id)).map(BpmnFlowEnds::target)
                .anyMatch(next -> next.equals(to) || !diagram.layout().shapes().containsKey(next) && leads(next, to, flows, seen));
    }

    /**
     * Draws an arrow or a message that has no line in the drawing, around the steps between.
     *
     * @param text    the block's text
     * @param missing the flow that the layout does not draw
     * @return the text with a line for it; empty when one of its two ends has no place in the
     *         drawing, or when it has a line already
     */
    public static Optional<String> draw(String text, BpmnFault.NotDrawn missing) {
        return new BpmnFixes(text).draw(missing.flow());
    }

    private Optional<String> draw(BpmnFlowEnds ends) {
        return flows(diagram).containsKey(ends) && !diagram.layout().flows().containsKey(ends) && drawn(ends, null) ? Optional.of(text()) : Optional.empty();
    }

    /**
     * Draws a flow, in place of the line it has.
     *
     * @param liked the line that is taken when it crosses no more than the best one; null for none
     * @return false when one of its ends has no place
     */
    private boolean drawn(BpmnFlowEnds ends, BpmnPath liked) {
        Optional<BpmnPath> way = way(ends, ends.target(), liked);
        if (way.isEmpty()) {
            return false;
        }
        // where two flows go the same way, a line of the layout says which it draws
        boolean alone = flows(diagram).keySet().stream().filter(other -> other.ends().equals(ends.ends())).count() == 1;
        String drawn = "  " + line(alone ? ends.ends() : ends, way.get());
        BpmnText.Line there = read.pathLines().get(ends);
        if (there == null) {
            put(lastLayoutLine(), new StringBuilder(drawn), 0);
        } else {
            instead.put(there.number(), drawn);
        }
        return true;
    }

    /** Every flow of the process with its words, in the order of the text. */
    private static Map<BpmnFlowEnds, String> flows(BpmnDiagram diagram) {
        Map<BpmnFlowEnds, String> flows = new LinkedHashMap<>();
        for (BpmnPool pool : diagram.process().pools()) {
            pool.sends().forEach(flow -> flows.put(BpmnFlowEnds.of(pool.id(), flow), flow.name()));
            for (BpmnStep step : pool.allSteps()) {
                step.then().forEach(flow -> flows.put(BpmnFlowEnds.of(step.id(), flow), flow.label()));
                step.sends().forEach(flow -> flows.put(BpmnFlowEnds.of(step.id(), flow), flow.name()));
            }
        }
        return flows;
    }

    // ---------------------------------------------------------------- what the layout has too much

    /**
     * Removes from the layout a place, with every line drawn to it or from it.
     *
     * @param text  the block's text
     * @param place the place that is there for nothing
     * @return the text without it
     */
    public static String remove(String text, BpmnFault.LeftoverPlace place) {
        BpmnFixes fix = new BpmnFixes(text);
        fix.forget(place.id(), true);
        return fix.text();
    }

    /**
     * Removes from the layout a line for a flow the process does not have.
     *
     * @param text the block's text
     * @param path the line that is there for nothing
     * @return the text without it
     */
    public static String remove(String text, BpmnFault.LeftoverPath path) {
        BpmnFixes fix = new BpmnFixes(text);
        fix.remove(fix.read.pathLines().get(path.flow()));
        return fix.text();
    }

    // ---------------------------------------------------------------- the lines

    /** Removes what the layout has of a step: its place, the lines that leave it, and those that reach it when asked. */
    private void forget(String id, boolean reaching) {
        remove(read.shapeLines().get(id));
        read.pathLines().forEach((ends, line) -> {
            if (ends.source().equals(id) || reaching && ends.target().equals(id)) {
                remove(line);
            }
        });
    }

    private void remove(BpmnText.Line line) {
        if (line != null) {
            for (int number = line.number(); number <= line.end(); number++) {
                gone.add(number);
            }
        }
    }

    private void put(int at, StringBuilder written, int indent) {
        written.toString().lines().forEach(line -> after.computeIfAbsent(at, number -> new ArrayList<>()).add(" ".repeat(indent) + line));
    }

    private static String line(BpmnFlowEnds ends, BpmnPath path) {
        StringBuilder text = new StringBuilder(ends.words()).append(':');
        for (BpmnPoint point : path.points()) {
            text.append(' ').append(BpmnNumbers.text(point.x())).append(',').append(BpmnNumbers.text(point.y()));
        }
        BpmnText.label(text, path.label());
        return text.toString();
    }

    private BpmnPool poolOf(String id) {
        return poolOf(diagram, id);
    }

    private static BpmnPool poolOf(BpmnDiagram diagram, String id) {
        for (BpmnPool pool : diagram.process().pools()) {
            if (pool.id().equals(id) || pool.allSteps().stream().anyMatch(step -> step.id().equals(id))) {
                return pool;
            }
        }
        return null;
    }

    /** The indentation of what stands in a pool or a lane. */
    private static int inside(BpmnText.Line holder) {
        return holder.children().isEmpty() ? holder.indent() + 2 : holder.children().getFirst().indent();
    }

    private BpmnText.Line under(BpmnText.Line holder, String id) {
        BpmnText.Line line = read.elementLine(id);
        return line != null && holder.children().contains(line) ? line : null;
    }

    private int lastShapeLine() {
        return read.shapeLines().values().stream().mapToInt(BpmnText.Line::end).max().orElseGet(this::layoutLine);
    }

    private int lastLayoutLine() {
        return Math.max(lastShapeLine(), read.pathLines().values().stream().mapToInt(BpmnText.Line::end).max().orElse(0));
    }

    /** The line that begins the layout, put at the end of the text when there is none. */
    private int layoutLine() {
        if (read.layoutLine() > 0) {
            return read.layoutLine();
        }
        after.computeIfAbsent(lines.size(), number -> new ArrayList<>());
        if (!after.get(lines.size()).contains(BpmnText.LAYOUT)) {
            after.get(lines.size()).add(BpmnText.LAYOUT);
        }
        return lines.size();
    }

    private String text() {
        StringBuilder text = new StringBuilder();
        for (int number = 0; number <= lines.size(); number++) {
            if (number > 0 && !gone.contains(number)) {
                text.append(instead.getOrDefault(number, lines.get(number - 1))).append('\n');
            }
            after.getOrDefault(number, List.of()).forEach(line -> text.append(line).append('\n'));
        }
        return text.toString();
    }
}
