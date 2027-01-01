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
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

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
        lines = text.lines().toList();
        read = new BpmnText.Reader();
        diagram = read.read(lines).diagram();
        if (diagram == null) {
            throw new IllegalArgumentException("The text has no process that can be read.");
        }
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
        BpmnShape from = diagram.layout().shapes().get(ends.source());
        BpmnShape to = diagram.layout().shapes().get(target);
        if (from == null || to == null) {
            return Optional.empty();
        }
        List<BpmnBounds> others = new ArrayList<>();
        List<BpmnBounds> names = new ArrayList<>();
        List<List<BpmnPoint>> arrows = new ArrayList<>();
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                BpmnShape shape = diagram.layout().shapes().get(step.id());
                if (shape != null && !step.id().equals(ends.source()) && !step.id().equals(target)) {
                    others.add(shape.bounds());
                }
                if (shape != null) {
                    BpmnFigures.nameBeside(step, shape).ifPresent(names::add);
                }
            }
        }
        diagram.layout().flows().forEach((flow, path) -> {
            if (!flow.equals(ends)) {
                arrows.add(path.points());
                if (path.label() != null) {
                    names.add(path.label());
                }
            }
        });
        BpmnShape within = ends.kind() == BpmnFlowKind.SEQUENCE ? diagram.layout().shapes().get(poolOf(ends.source()).id()) : null;
        return Optional.of(new BpmnPath(BpmnRoute.between(from.bounds(), to.bounds(), within == null ? null : within.bounds(),
                new BpmnRoute.Around(others, names, arrows)), null));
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
