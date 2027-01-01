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
import java.util.LinkedHashMap;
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
            public int request(String step) {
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

        /** The line of the topic of a step's request. */
        int request(String step);

        /** The line of a shape in the layout part. */
        int shape(String id);

        /** The line of a flow in the layout part. */
        int path(BpmnFlowEnds ends);
    }

    private enum What { POOL, LANE, STEP }

    static List<BpmnProblem> check(BpmnDiagram diagram, Lines lines) {
        return new Check(diagram, lines).run();
    }

    /** One check of one diagram. Its messages name a step as the drawing does. */
    private static final class Check {
        private final BpmnDiagram diagram;
        private final Lines lines;
        private final List<BpmnProblem> problems = new ArrayList<>();
        private final Map<String, What> elements = new HashMap<>();
        private final Map<String, String> poolOf = new HashMap<>();
        private final Set<String> identifiers = new HashSet<>();
        private final Set<BpmnFlowEnds> flows = new HashSet<>();
        /** The flows whose two ends are there, which are the ones the layout must draw. */
        private final Set<BpmnFlowEnds> drawn = new HashSet<>();
        /** The flows that reach what is not there, by the identifier they name. */
        private final Map<String, List<BpmnFlowEnds>> missing = new LinkedHashMap<>();
        /** The words of those flows, for the message. */
        private final Map<BpmnFlowEnds, String> words = new HashMap<>();
        private final Names names;

        Check(BpmnDiagram diagram, Lines lines) {
            this.diagram = diagram;
            this.lines = lines;
            this.names = new Names(diagram.process());
        }

        List<BpmnProblem> run() {
            BpmnProcess process = diagram.process();
            for (BpmnPool pool : process.pools()) {
                elements(pool);
            }
            for (BpmnPool pool : process.pools()) {
                for (BpmnMessageFlow flow : pool.sends()) {
                    message(pool.id(), flow);
                }
                for (BpmnStep step : pool.allSteps()) {
                    int defaults = 0;
                    for (BpmnSequenceFlow flow : step.then()) {
                        if (flow.otherwise()) {
                            defaults++;
                        }
                        sequence(pool, step, flow, defaults);
                    }
                    for (BpmnMessageFlow flow : step.sends()) {
                        message(step.id(), flow);
                    }
                }
            }
            missing.forEach(this::missingStep);
            layout(process, diagram.layout());
            problems.sort((a, b) -> Integer.compare(a.line(), b.line()));
            return List.copyOf(problems);
        }

        private void problem(int line, String message) {
            problems.add(new BpmnProblem(line, message));
        }

        private void problem(int line, String message, BpmnFault fault) {
            problems.add(new BpmnProblem(line, message, fault));
        }

        // -------------------------------------------------- pools, lanes and steps

        private void elements(BpmnPool pool) {
            boolean another = pool.main() && diagram.process().pools().stream().filter(BpmnPool::main).findFirst()
                    .filter(first -> first != pool).isPresent();
            claim(pool.id(), What.POOL);
            poolOf.put(pool.id(), pool.id());
            if (another) {
                problem(lines.element(pool.id()), "A process has one main pool, and " + names.of(pool.id()) + " is another.");
            }
            if (pool.link() != null) {
                link(pool.id(), pool.link());
                if (!pool.closed()) {
                    problem(lines.element(pool.id()), capital(names.of(pool.id()))
                            + " stands for another process, so nothing can be drawn inside it.");
                }
                if (pool.main()) {
                    problem(lines.element(pool.id()), capital(names.of(pool.id()))
                            + " is the main pool of this process, so it cannot stand for another process.");
                }
            }
            for (BpmnLane lane : pool.lanes()) {
                claim(lane.id(), What.LANE);
                poolOf.put(lane.id(), pool.id());
            }
            for (BpmnStep step : pool.allSteps()) {
                claim(step.id(), What.STEP);
                poolOf.put(step.id(), pool.id());
                if (step.request() != null && !step.kind().doneByPerson()) {
                    problem(lines.request(step.id()), "Only a user task can have a request, and " + names.of(step.id())
                            + " is " + a(step.kind()) + ".");
                }
                if (step.link() != null) {
                    link(step.id(), step.link());
                    if (step.kind() != BpmnStepKind.SUBPROCESS) {
                        problem(lines.element(step.id()), "Only a pool or a sub-process can stand for another process, and "
                                + names.of(step.id()) + " is " + a(step.kind()) + ".");
                    }
                }
            }
        }

        private void claim(String id, What what) {
            if (!identifiers.add(id)) {
                problem(lines.element(id), "The identifier " + id + " is used twice.");
            }
            elements.putIfAbsent(id, what);
        }

        private void link(String id, BpmnConcept link) {
            if (link.identifier() == null) {
                problem(lines.element(id), capital(names.of(id)) + " stands for another process. Name the block that shows "
                        + "that process with @id=.");
            }
        }

        // -------------------------------------------------- flows

        private void sequence(BpmnPool pool, BpmnStep step, BpmnSequenceFlow flow, int defaults) {
            BpmnFlowEnds ends = BpmnFlowEnds.of(step.id(), flow);
            int line = lines.flow(ends);
            What target = elements.get(flow.target());
            String arrow = "The arrow from " + names.of(step.id()) + " to " + names.of(flow.target());
            if (target == null) {
                missing(ends, flow.condition());
            } else if (target != What.STEP) {
                problem(line, arrow + " does not go to a step. What happens next is always a step.");
            } else if (!pool.id().equals(poolOf.get(flow.target()))) {
                problem(line, arrow + " goes into another pool. Between pools a message is sent, written sends to.");
            }
            if (flow.otherwise() && flow.test() != null) {
                problem(line, arrow + " is marked otherwise and also has a condition. It can have one of them.");
            }
            switch (flow.test()) {
                case null -> { }
                case BpmnCondition.Chosen chosen -> {
                    if (!step.kind().doneByPerson()) {
                        problem(line, arrow + " is taken when a person chooses it. A person chooses only at a user task, and "
                                + names.of(step.id()) + " is " + a(step.kind()) + ".");
                    }
                }
                case BpmnCondition.DoneFewerTimes counted -> {
                    if (elements.get(counted.step()) != What.STEP) {
                        problem(line, arrow + " counts how often a step was done that is not there: " + counted.step() + ".");
                    }
                }
            }
            if (flow.otherwise() && defaults > 1) {
                problem(line, capital(names.of(step.id())) + " has more than one arrow marked otherwise.");
            }
            if (target == What.STEP) {
                drawn.add(ends);
            }
            flow(ends, flow.idFrom(step.id()), line);
        }

        private void message(String source, BpmnMessageFlow flow) {
            BpmnFlowEnds ends = BpmnFlowEnds.of(source, flow);
            int line = lines.flow(ends);
            What target = elements.get(flow.target());
            String message = "The message from " + names.of(source) + " to " + names.of(flow.target());
            if (target == null) {
                missing(ends, flow.name());
            } else if (target == What.LANE) {
                problem(line, message + " goes to a lane. A message goes to a step or to a pool.");
            } else if (poolOf.get(source).equals(poolOf.get(flow.target()))) {
                problem(line, message + " stays in one pool. A message goes to another pool. What happens next in the same "
                        + "pool is written then.");
            }
            if (target == What.POOL || target == What.STEP) {
                drawn.add(ends);
            }
            flow(ends, flow.idFrom(source), line);
        }

        private void missing(BpmnFlowEnds ends, String said) {
            missing.computeIfAbsent(ends.target(), id -> new ArrayList<>()).add(ends);
            words.put(ends, said);
        }

        /** One message for a step that is not there, however many flows reach it. */
        private void missingStep(String id, List<BpmnFlowEnds> reach) {
            BpmnFault.MissingStep fault = new BpmnFault.MissingStep(id, reach);
            BpmnFlowEnds first = reach.getFirst();
            boolean arrows = fault.isStep();
            String what = arrows ? "a step" : "a step or a pool";
            String message;
            if (reach.size() == 1) {
                String said = Names.oneLine(words.get(first));
                message = (arrows ? "The arrow" : "The message") + (said.isEmpty() ? "" : " \u201c" + said + "\u201d")
                        + " from " + names.of(first.source()) + " goes to " + what + " that is not there: " + id + ".";
            } else {
                List<String> from = reach.stream().map(ends -> names.of(ends.source())).distinct().toList();
                message = reach.size() + (arrows ? " arrows go to " : " arrows or messages go to ") + what
                        + " that is not there: " + id + ". They come from " + and(from) + ".";
            }
            problem(lines.flow(first), message, fault);
        }

        private void flow(BpmnFlowEnds ends, String id, int line) {
            String said = (ends.kind() == BpmnFlowKind.SEQUENCE ? "The arrow from " : "The message from ")
                    + names.of(ends.source()) + " to " + names.of(ends.target());
            if (!flows.add(ends)) {
                problem(line, said + " is written twice. If there are to be two, give one of them an identifier with @id=.");
            } else if (!identifiers.add(id)) {
                problem(line, said + " has the identifier " + id + ", which is used twice. Give it another with @id=.");
            }
        }

        // -------------------------------------------------- the layout

        private void layout(BpmnProcess process, BpmnLayout layout) {
            for (BpmnPool pool : process.pools()) {
                placed(pool.id(), layout);
                pool.lanes().forEach(lane -> placed(lane.id(), layout));
                pool.allSteps().forEach(step -> placed(step.id(), layout));
            }
            for (BpmnFlowEnds ends : flows) {
                BpmnPath path = layout.flows().get(ends);
                if (path == null && !drawn.contains(ends)) {
                    continue;
                }
                String said = (ends.kind() == BpmnFlowKind.SEQUENCE ? "The arrow from " : "The message from ")
                        + names.of(ends.source()) + " to " + names.of(ends.target());
                if (path == null) {
                    problem(lines.flow(ends), said + " is not in the drawing. It needs a line under layout that begins with "
                            + ends.words() + ".", new BpmnFault.NotDrawn(ends));
                } else if (path.points().size() < 2) {
                    problem(lines.path(ends), said + " needs two points or more: where it begins and where it ends.");
                }
            }
            // what stands in the layout for a step that a flow names is part of that one mistake, and not another
            for (String id : layout.shapes().keySet()) {
                if (!elements.containsKey(id) && !missing.containsKey(id)) {
                    problem(lines.shape(id), "The drawing has a place for a step that is not there: " + id + ".",
                            new BpmnFault.LeftoverPlace(id));
                }
            }
            for (BpmnFlowEnds ends : layout.flows().keySet()) {
                if (!flows.contains(ends) && !missing.containsKey(ends.source()) && !missing.containsKey(ends.target())) {
                    problem(lines.path(ends), "The drawing has a line for "
                            + (ends.kind() == BpmnFlowKind.SEQUENCE ? "an arrow" : "a message") + " that is not there: from "
                            + names.of(ends.source()) + " to " + names.of(ends.target()) + ".", new BpmnFault.LeftoverPath(ends));
                }
            }
        }

        private void placed(String id, BpmnLayout layout) {
            if (!layout.shapes().containsKey(id)) {
                problem(lines.element(id), capital(names.of(id)) + " has no place in the drawing. It needs a line under layout "
                        + "that begins with " + id + " at.", new BpmnFault.NotPlaced(id));
            }
        }
    }

    /** What the things of a process are called in a message: by the words drawn on them, where they have any. */
    static final class Names {
        private final Map<String, String> called = new HashMap<>();

        Names(BpmnProcess process) {
            Map<String, Integer> uses = new HashMap<>();
            for (BpmnPool pool : process.pools()) {
                uses.merge(oneLine(pool.name()), 1, Integer::sum);
                pool.lanes().forEach(lane -> uses.merge(oneLine(lane.name()), 1, Integer::sum));
                pool.allSteps().forEach(step -> uses.merge(oneLine(step.name()), 1, Integer::sum));
            }
            for (BpmnPool pool : process.pools()) {
                put(pool.id(), pool.name(), "the pool ", "the pool ", uses);
                pool.lanes().forEach(lane -> put(lane.id(), lane.name(), "the lane ", "the lane ", uses));
                pool.allSteps().forEach(step -> put(step.id(), step.name(), "", "the " + words(step.kind()) + " ", uses));
            }
        }

        private void put(String id, String name, String before, String kind, Map<String, Integer> uses) {
            String said = oneLine(name);
            called.putIfAbsent(id, said.isEmpty() ? kind + id
                    : before + "\u201c" + said + "\u201d" + (uses.get(said) > 1 ? " (" + id + ")" : ""));
        }

        /** What a thing is called; its identifier when the process does not have it. */
        String of(String id) {
            return called.getOrDefault(id, id);
        }

        static String oneLine(String words) {
            return words == null ? "" : words.strip().replaceAll("\\s+", " ");
        }
    }

    private static String capital(String words) {
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private static String and(List<String> names) {
        return names.size() == 1 ? names.getFirst()
                : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.getLast();
    }

    private static String words(BpmnStepKind kind) {
        return kind.words() + (kind.family() == BpmnStepFamily.GATEWAY ? " gateway" : "");
    }

    /** A kind of step as a sentence names one: a user task, an exclusive gateway. */
    private static String a(BpmnStepKind kind) {
        String words = words(kind);
        return ("aeiou".indexOf(words.charAt(0)) >= 0 ? "an " : "a ") + words;
    }
}
