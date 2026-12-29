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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The checks of a diagram, the same for one read from text and for one made in code. */
final class BpmnChecks {

    private BpmnChecks() {
    }

    /** Where in the text a thing was written, so that a problem can name its line. */
    interface Lines {
        /** A lookup for a diagram that was not read from text: every line is 0. */
        Lines NONE = new Lines() {
            @Override
            public int element(String id) {
                return 0;
            }

            @Override
            public int flow(BpmnFlowEnds ends) {
                return 0;
            }

            @Override
            public int shape(String id) {
                return 0;
            }

            @Override
            public int path(BpmnFlowEnds ends) {
                return 0;
            }
        };

        /** The line of a pool, a lane or a step. */
        int element(String id);

        /** The line of a flow in the process part. */
        int flow(BpmnFlowEnds ends);

        /** The line of a shape in the layout part. */
        int shape(String id);

        /** The line of a flow in the layout part. */
        int path(BpmnFlowEnds ends);
    }

    private enum What { POOL, LANE, STEP }

    static List<BpmnProblem> check(BpmnDiagram diagram, Lines lines) {
        List<BpmnProblem> problems = new ArrayList<>();
        BpmnProcess process = diagram.process();
        Map<String, What> elements = new HashMap<>();
        Map<String, String> poolOf = new HashMap<>();
        Set<String> identifiers = new HashSet<>();
        int mainPools = 0;

        for (BpmnPool pool : process.pools()) {
            claim(pool.id(), What.POOL, lines, elements, identifiers, problems);
            poolOf.put(pool.id(), pool.id());
            if (pool.main() && ++mainPools > 1) {
                problems.add(new BpmnProblem(lines.element(pool.id()), "a diagram has one main pool; "
                        + pool.id() + " is another"));
            }
            if (pool.link() != null) {
                link(pool.id(), pool.link(), lines, problems);
                if (!pool.closed()) {
                    problems.add(new BpmnProblem(lines.element(pool.id()), "pool " + pool.id()
                            + " is a link to another process, so it holds no lanes and no steps"));
                }
                if (pool.main()) {
                    problems.add(new BpmnProblem(lines.element(pool.id()), "the main pool " + pool.id()
                            + " is this diagram's own process, so it is not a link"));
                }
            }
            for (BpmnLane lane : pool.lanes()) {
                claim(lane.id(), What.LANE, lines, elements, identifiers, problems);
                poolOf.put(lane.id(), pool.id());
            }
            for (BpmnStep step : pool.allSteps()) {
                claim(step.id(), What.STEP, lines, elements, identifiers, problems);
                poolOf.put(step.id(), pool.id());
                if (step.link() != null) {
                    link(step.id(), step.link(), lines, problems);
                    if (step.kind() != BpmnStepKind.SUBPROCESS) {
                        problems.add(new BpmnProblem(lines.element(step.id()), "only a pool or a sub-process is a "
                                + "link to another process; " + step.id() + " is a " + step.kind().words()));
                    }
                }
            }
        }

        Set<BpmnFlowEnds> flows = new HashSet<>();
        // the flows whose two ends are there, which are the ones the layout must draw
        Set<BpmnFlowEnds> drawn = new HashSet<>();
        for (BpmnPool pool : process.pools()) {
            for (BpmnMessageFlow flow : pool.sends()) {
                message(pool.id(), flow, lines, elements, poolOf, identifiers, flows, drawn, problems);
            }
            for (BpmnStep step : pool.allSteps()) {
                int defaults = 0;
                for (BpmnSequenceFlow flow : step.then()) {
                    BpmnFlowEnds ends = BpmnFlowEnds.of(step.id(), flow);
                    int line = lines.flow(ends);
                    What target = elements.get(flow.target());
                    if (target == null) {
                        problems.add(new BpmnProblem(line, "then " + flow.target() + ": the process has no step "
                                + flow.target()));
                    } else if (target != What.STEP) {
                        problems.add(new BpmnProblem(line, "then " + flow.target() + ": a sequence flow reaches a "
                                + "step, and " + flow.target() + " is a " + target.name().toLowerCase()));
                    } else if (!pool.id().equals(poolOf.get(flow.target()))) {
                        problems.add(new BpmnProblem(line, "then " + flow.target() + ": a sequence flow stays in "
                                + "its pool, and " + flow.target() + " is in pool " + poolOf.get(flow.target())
                                + "; a message between pools is written sends to"));
                    }
                    if (flow.otherwise() && !flow.condition().isEmpty()) {
                        problems.add(new BpmnProblem(line, "then " + flow.target()
                                + ": a flow has a condition or is the default flow, not both"));
                    }
                    if (flow.otherwise() && ++defaults > 1) {
                        problems.add(new BpmnProblem(line, "step " + step.id() + " has one default flow; then "
                                + flow.target() + " otherwise is another"));
                    }
                    if (target == What.STEP) {
                        drawn.add(ends);
                    }
                    flow(ends, flow.idFrom(step.id()), line, identifiers, flows, problems);
                }
                for (BpmnMessageFlow flow : step.sends()) {
                    message(step.id(), flow, lines, elements, poolOf, identifiers, flows, drawn, problems);
                }
            }
        }

        BpmnLayout layout = diagram.layout();
        for (BpmnPool pool : process.pools()) {
            placed(pool.id(), "pool", lines, layout, problems);
            for (BpmnLane lane : pool.lanes()) {
                placed(lane.id(), "lane", lines, layout, problems);
            }
            for (BpmnStep step : pool.allSteps()) {
                placed(step.id(), "step", lines, layout, problems);
            }
        }
        for (BpmnFlowEnds ends : flows) {
            BpmnPath path = layout.flows().get(ends);
            if (path == null && !drawn.contains(ends)) {
                continue;
            }
            if (path == null) {
                problems.add(new BpmnProblem(lines.flow(ends), "the layout has no line for the flow " + ends.words()));
            } else if (path.points().size() < 2) {
                problems.add(new BpmnProblem(lines.path(ends), "the flow " + ends.words()
                        + " has two points or more, its start and its end"));
            }
        }
        for (String id : layout.shapes().keySet()) {
            if (!elements.containsKey(id)) {
                problems.add(new BpmnProblem(lines.shape(id), "the layout places " + id
                        + ", and the process has no pool, lane or step " + id));
            }
        }
        for (BpmnFlowEnds ends : layout.flows().keySet()) {
            if (!flows.contains(ends)) {
                problems.add(new BpmnProblem(lines.path(ends), "the layout draws the flow " + ends.words()
                        + ", and the process has no such flow"));
            }
        }
        problems.sort((a, b) -> Integer.compare(a.line(), b.line()));
        return List.copyOf(problems);
    }

    private static void claim(String id, What what, Lines lines, Map<String, What> elements,
                              Set<String> identifiers, List<BpmnProblem> problems) {
        if (!identifiers.add(id)) {
            problems.add(new BpmnProblem(lines.element(id), "the identifier " + id + " is used twice"));
        }
        elements.putIfAbsent(id, what);
    }

    private static void link(String id, BpmnConcept link, Lines lines, List<BpmnProblem> problems) {
        if (link.identifier() == null) {
            problems.add(new BpmnProblem(lines.element(id), "the link of " + id
                    + " names the block that shows the other process, with @id="));
        }
    }

    private static void message(String source, BpmnMessageFlow flow, Lines lines, Map<String, What> elements,
                                Map<String, String> poolOf, Set<String> identifiers, Set<BpmnFlowEnds> flows,
                                Set<BpmnFlowEnds> drawn, List<BpmnProblem> problems) {
        BpmnFlowEnds ends = BpmnFlowEnds.of(source, flow);
        int line = lines.flow(ends);
        What target = elements.get(flow.target());
        if (target == null) {
            problems.add(new BpmnProblem(line, "sends to " + flow.target() + ": the process has no step and no pool "
                    + flow.target()));
        } else if (target == What.LANE) {
            problems.add(new BpmnProblem(line, "sends to " + flow.target()
                    + ": a message reaches a step or a pool, and " + flow.target() + " is a lane"));
        } else if (poolOf.get(source).equals(poolOf.get(flow.target()))) {
            problems.add(new BpmnProblem(line, "sends to " + flow.target() + ": a message goes from one pool to "
                    + "another, and both ends are in pool " + poolOf.get(source)
                    + "; what happens next in a pool is written then"));
        }
        if (target == What.POOL || target == What.STEP) {
            drawn.add(ends);
        }
        flow(ends, flow.idFrom(source), line, identifiers, flows, problems);
    }

    private static void flow(BpmnFlowEnds ends, String id, int line, Set<String> identifiers,
                             Set<BpmnFlowEnds> flows, List<BpmnProblem> problems) {
        if (!flows.add(ends)) {
            problems.add(new BpmnProblem(line, "the flow " + ends.words() + " is written twice; a second flow "
                    + "between the same two ends has an identifier of its own, given with @id="));
        } else if (!identifiers.add(id)) {
            problems.add(new BpmnProblem(line, "the identifier " + id + " of the flow " + ends.words()
                    + " is used twice; give the flow another with @id="));
        }
    }

    private static void placed(String id, String what, Lines lines, BpmnLayout layout, List<BpmnProblem> problems) {
        if (!layout.shapes().containsKey(id)) {
            problems.add(new BpmnProblem(lines.element(id), "the layout has no line for the " + what + " " + id));
        }
    }
}
