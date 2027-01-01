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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The text of a {@code [bpmn]} block: its reader and its writer.
 *
 * <p>The text has two parts. The first is the process, where indentation is containment: a pool
 * is in the process, a lane in a pool, a step in a pool or a lane, and a flow under the step or
 * the pool it leaves. The second begins with the line {@code layout:} and has one line for every
 * shape and every flow, in points.
 *
 * <pre>
 * process: k:Key[Label] @id=anchor
 *   main pool care: Patient care
 *     message start arrives: Patient arrives
 *       then assess
 *     user task assess: 1 +
 *       Assess
 *       then more
 *       sends to lab: Specimen
 *     exclusive more: More to assess?
 *       then assess when "more findings"
 *       then done otherwise
 *     end done:
 *   pool lab: Laboratory
 *     process = k:LabWork[] @id=lab-work
 * layout:
 *   care at 0,0 size 600x200
 *   arrives at 40,80 label 20,120 80x28
 *   assess at 120,58
 *   arrives then assess: 76,98 120,98
 *   assess sends to lab: 175,142 175,260
 * </pre>
 *
 * <p>A line break inside a name is written as AsciiDoc writes one: the line ends with a space and
 * a plus sign, and the name goes on in the next line. Nothing else in a name is a mark, a backslash
 * and a quotation mark included, with one exception: a name that itself ends with a space and a
 * plus sign is written with a backslash before the plus sign, so that it is not read as a break.
 * The words of a flow run from the first quotation mark after {@code when} or {@code otherwise} to
 * the last one of its line.
 *
 * <p>What a kernel reads is written apart from what a person reads. After {@code if} stands one of
 * the forms of {@link BpmnCondition}, and a line {@code request =} under a user task names the
 * topic of the request that the step asks:
 *
 * <pre>
 *     user task check: Reviewer decides
 *       request = k:DraftReview[Draft review]
 *       then accepted when "Accept" if chosen
 *       then again otherwise "Send back"
 *     exclusive again: Is a round left?
 *       then draft when "fewer than three drafts" if draft done fewer than 3 times
 *       then stopped otherwise
 * </pre>
 *
 * <p>A flow has no identifier in the text unless a line gives one with {@code @id=}; otherwise it
 * is the one {@link BpmnIds#ofFlow} makes from its two ends. Two flows of one kind between the same
 * two ends are told apart by their identifiers, in the process and in the layout:
 * {@code a then b @id=second: 10,20 30,40}. A shape's size is written only when it is not the usual
 * size of its kind; a pool and a lane always have theirs.
 *
 * <p>The writer writes one form: the same diagram gives the same text, and that text read back
 * gives an equal diagram.
 */
public final class BpmnText {

    /** The line that begins the layout part. */
    public static final String LAYOUT = "layout:";

    private static final String NUMBER = "(-?\\d+(?:\\.\\d+)?)";
    private static final String SIZE = "(\\d+(?:\\.\\d+)?)x(\\d+(?:\\.\\d+)?)";
    private static final Pattern HEADER = Pattern.compile("^\\[[A-Za-z].*]$");
    private static final Pattern DELIMITER = Pattern.compile("^-{2,}$");
    private static final Pattern PROCESS = Pattern.compile("^process\\s*:\\s*(.*)$");
    private static final Pattern CONCEPT = Pattern.compile("^k:([^\\[\\]\\s]*)\\[(.*?)](?:\\s+@id=(\\S+))?\\s*$");
    private static final Pattern PROPERTY = Pattern.compile("^(process|concept|request)\\s*=\\s*(.*)$");
    private static final Pattern THEN = Pattern.compile(
            "^then\\s+(\\S+)(?:\\s+@id=(\\S+))?(?:\\s+when\\s+\"(.*)\")?"
                    + "(?:(\\s+otherwise)(?:\\s+\"(.*)\")?)?(?:\\s+if\\s+(\\S.*?))?\\s*$", Pattern.DOTALL);
    private static final Pattern SENDS = Pattern.compile(
            "^sends\\s+to\\s+([^\\s:]+)(?:\\s+@id=([^\\s:]+))?\\s*(?::\\s?(.*))?$", Pattern.DOTALL);
    private static final Pattern ELEMENT = Pattern.compile("^([^:\\n]*?)\\s*:\\s?(.*)$", Pattern.DOTALL);
    /** A plus sign at the end of a line that is no line break: a backslash, or more, stands before it. */
    private static final Pattern PLUS_KEPT = Pattern.compile("(?:^|(?<=\\s))\\\\+\\+$");
    /** The end of a name that would be read as a line break, or as a plus sign kept from being one. */
    private static final Pattern PLUS_AT_END = Pattern.compile("(?:^|(?<=\\s))\\\\*\\+$");
    private static final Pattern SHAPE = Pattern.compile("^(\\S+)\\s+at\\s+" + NUMBER + "," + NUMBER
            + "(?:\\s+size\\s+" + SIZE + ")?"
            + "(?:\\s+label\\s+" + NUMBER + "," + NUMBER + "\\s+" + SIZE + ")?\\s*$");
    private static final Pattern PATH = Pattern.compile(
            "^(\\S+)\\s+(then|sends\\s+to)\\s+([^\\s:]+)(?:\\s+@id=([^\\s:]+))?\\s*:(.*)$");
    private static final Pattern POINT = Pattern.compile("^" + NUMBER + "," + NUMBER + "$");
    private static final Pattern LABEL = Pattern.compile("^(.*?)\\s*\\blabel\\s+" + NUMBER + "," + NUMBER + "\\s+"
            + SIZE + "\\s*$");

    private BpmnText() {
    }

    /**
     * What reading a text gives.
     *
     * @param diagram  the diagram, as far as the text could be read; null when the text has no
     *                 process line that can be read
     * @param problems what is wrong with the text, in the order of its lines; empty when the
     *                 text is sound
     */
    public record Parsed(BpmnDiagram diagram, List<BpmnProblem> problems) {

        /** Keeps the list so that it cannot change. */
        public Parsed {
            problems = List.copyOf(problems);
        }

        /**
         * Whether the text was read with nothing wrong.
         *
         * @return whether there is a diagram and no problem
         */
        public boolean sound() {
            return diagram != null && problems.isEmpty();
        }
    }

    // ---------------------------------------------------------------- reading

    /**
     * Reads the text of a block.
     *
     * @param text the content of the block; a first line such as {@code [bpmn, id=…]} and the
     *             lines of hyphens that fence the block are passed over
     * @return the diagram and what is wrong with the text
     */
    public static Parsed read(String text) {
        return read(text.lines().toList());
    }

    /**
     * Reads the lines of a block.
     *
     * @param raw the lines of the block's content
     * @return the diagram and what is wrong with the text
     */
    public static Parsed read(List<String> raw) {
        Reader reader = new Reader();
        return reader.read(raw);
    }

    /** One line of the process part, with the last line its words go on to, and the lines indented under it. */
    record Line(int number, int last, int indent, String text, List<Line> children) {

        /** The last line of all that is indented under this one, or of this one. */
        int end() {
            return children.isEmpty() ? last : children.getLast().end();
        }
    }

    /** One reading of one text: the lines seen, where each thing was written, and what is wrong. */
    static final class Reader implements BpmnChecks.Lines {
        private final List<BpmnProblem> problems = new ArrayList<>();
        private final Map<String, Line> elementLines = new HashMap<>();
        private final Map<BpmnFlowEnds, Line> flowLines = new HashMap<>();
        private final Map<String, Integer> requestLines = new HashMap<>();
        private final Map<String, Line> shapeLines = new LinkedHashMap<>();
        private final Map<BpmnFlowEnds, Line> pathLines = new LinkedHashMap<>();
        /** The line that begins the layout part; 0 when there is none. */
        private int layoutLine;
        /** The family of each step, for the usual size of a shape; null for a pool or a lane. */
        private final Map<String, BpmnStepFamily> families = new HashMap<>();
        /** The identifiers given to the flows of each kind between each two ends; null for a flow given none. */
        private final Map<BpmnFlowEnds, List<String>> flowIds = new HashMap<>();

        Parsed read(List<String> raw) {
            List<Line> roots = new ArrayList<>();
            List<Line> layoutLines = new ArrayList<>();
            Deque<Line> open = new ArrayDeque<>();
            boolean inLayout = false;
            for (int index = 0; index < raw.size(); index++) {
                String text = raw.get(index);
                int number = index + 1;
                String stripped = text.strip();
                if (stripped.isEmpty() || HEADER.matcher(stripped).matches() || DELIMITER.matcher(stripped).matches()) {
                    continue;
                }
                if (text.indexOf('\t') >= 0 && text.indexOf('\t') < text.length() - text.stripLeading().length()) {
                    problem(number, "This line is indented with a tab. Use spaces.");
                }
                int indent = text.length() - text.stripLeading().length();
                if (stripped.equals(LAYOUT)) {
                    if (inLayout) {
                        problem(number, "The text already has a layout part, and this line begins another.");
                    }
                    inLayout = true;
                    layoutLine = number;
                    continue;
                }
                // a line that ends with a space and a plus sign goes on in the next line, as in AsciiDoc
                StringBuilder whole = new StringBuilder();
                String part = stripped;
                while (true) {
                    Matcher kept = PLUS_KEPT.matcher(part);
                    if (kept.find()) {
                        whole.append(part, 0, kept.start()).append(part, kept.start() + 1, part.length());
                        break;
                    }
                    if (!part.equals("+") && !part.endsWith(" +") && !part.endsWith("\t+")) {
                        whole.append(part);
                        break;
                    }
                    whole.append(part, 0, part.length() - 1).append('\n');
                    if (index + 1 >= raw.size() || raw.get(index + 1).isBlank()) {
                        problem(number, "This line ends with a plus sign, which means that the name goes on in the next "
                                + "line, and nothing follows. For a plus sign that belongs to the name, write \\+.");
                        break;
                    }
                    index++;
                    part = raw.get(index).strip();
                }
                Line line = new Line(number, index + 1, indent, whole.toString(), new ArrayList<>());
                if (inLayout) {
                    layoutLines.add(line);
                    continue;
                }
                while (!open.isEmpty() && open.peek().indent() >= indent) {
                    open.pop();
                }
                if (open.isEmpty()) {
                    roots.add(line);
                } else {
                    open.peek().children().add(line);
                }
                open.push(line);
            }

            BpmnProcess process = null;
            for (Line root : roots) {
                Matcher matcher = PROCESS.matcher(root.text());
                if (!matcher.matches()) {
                    problem(root.number(), "The text begins with the line process: k:Key[Label] @id=anchor, and every "
                            + "other line of the process is indented under it. This line is not: " + root.text());
                } else if (process != null) {
                    problem(root.number(), "A block has one process, and this line begins another.");
                } else {
                    process = process(root, matcher.group(1));
                }
            }
            if (process == null) {
                if (roots.isEmpty()) {
                    problems.add(new BpmnProblem(0, "The text has no line that begins with process:."));
                }
                return new Parsed(null, problems);
            }
            if (!inLayout) {
                problems.add(new BpmnProblem(0, "The text does not say where anything is drawn. That part begins with the line " + LAYOUT));
            }
            BpmnLayout layout = layout(layoutLines);
            BpmnDiagram diagram = new BpmnDiagram(process, layout);
            for (BpmnProblem problem : BpmnChecks.check(diagram, this)) {
                // with no layout part at all, one problem says so; it is not said again for every element
                if (inLayout || !(problem.fault() instanceof BpmnFault.NotPlaced || problem.fault() instanceof BpmnFault.NotDrawn)) {
                    problems.add(problem);
                }
            }
            problems.sort((a, b) -> Integer.compare(a.line(), b.line()));
            return new Parsed(diagram, problems);
        }

        private void problem(int line, String message) {
            problems.add(new BpmnProblem(line, message));
        }

        // -------------------------------------------------- the process part

        private BpmnProcess process(Line root, String rest) {
            BpmnConcept concept = concept(root.number(), rest, "process:");
            if (concept == null) {
                return null;
            }
            if (concept.identifier() == null) {
                problem(root.number(), "The process needs an identifier, by which other documents link to it. "
                        + "Write process: " + concept.token() + " @id=anchor");
                return null;
            }
            List<BpmnPool> pools = new ArrayList<>();
            for (Line child : root.children()) {
                Matcher element = ELEMENT.matcher(child.text());
                String[] head = element.matches() && !isFlowOrProperty(child.text())
                        ? element.group(1).strip().split("\\s+") : new String[0];
                boolean main = head.length == 3 && head[0].equals("main") && head[1].equals("pool");
                if (!main && !(head.length == 2 && head[0].equals("pool"))) {
                    problem(child.number(), "Directly under the process stand its pools, written pool id: name or main "
                            + "pool id: name. This line is not a pool: " + child.text());
                    continue;
                }
                String id = head[head.length - 1];
                if (!identifier(child.number(), id)) {
                    continue;
                }
                pools.add(pool(child, id, element.group(2), main));
            }
            return new BpmnProcess(concept, pools);
        }

        private static boolean isFlowOrProperty(String text) {
            return text.equals("then") || text.startsWith("then ") || text.startsWith("sends ")
                    || PROPERTY.matcher(text).matches();
        }

        private BpmnPool pool(Line line, String id, String name, boolean main) {
            elementLines.put(id, line);
            BpmnConcept[] properties = new BpmnConcept[2];
            List<BpmnLane> lanes = new ArrayList<>();
            List<BpmnStep> steps = new ArrayList<>();
            List<BpmnMessageFlow> sends = new ArrayList<>();
            for (Line child : line.children()) {
                String text = child.text();
                if (property(child, properties, "pool " + id)) {
                    continue;
                }
                if (text.equals("then") || text.startsWith("then ")) {
                    problem(child.number(), "A line that begins with then stands under a step, and this one stands under a pool: " + text);
                    continue;
                }
                if (text.startsWith("sends ")) {
                    BpmnMessageFlow flow = sends(child, id);
                    if (flow != null) {
                        sends.add(flow);
                    }
                    continue;
                }
                Matcher element = ELEMENT.matcher(text);
                if (!element.matches()) {
                    problem(child.number(), "This line under a pool is not a lane, a step or a message: " + text);
                    continue;
                }
                String[] head = element.group(1).strip().split("\\s+");
                if (head.length == 2 && head[0].equals("lane")) {
                    if (identifier(child.number(), head[1])) {
                        lanes.add(lane(child, head[1], element.group(2)));
                    }
                    continue;
                }
                BpmnStep step = step(child, head, element.group(2));
                if (step != null) {
                    steps.add(step);
                }
            }
            return new BpmnPool(id, name, main, properties[0], properties[1], lanes, steps, sends);
        }

        private BpmnLane lane(Line line, String id, String name) {
            elementLines.put(id, line);
            List<BpmnStep> steps = new ArrayList<>();
            for (Line child : line.children()) {
                Matcher element = ELEMENT.matcher(child.text());
                if (isFlowOrProperty(child.text()) || !element.matches()) {
                    problem(child.number(), "Under a lane stand only steps, and this line is not a step: " + child.text());
                    continue;
                }
                BpmnStep step = step(child, element.group(1).strip().split("\\s+"), element.group(2));
                if (step != null) {
                    steps.add(step);
                }
            }
            return new BpmnLane(id, name, steps);
        }

        private BpmnStep step(Line line, String[] head, String rest) {
            if (head.length < 2) {
                problem(line.number(), "A step is written kind id: name, such as task inputs: Receive results. "
                        + "This line is not: " + line.text());
                return null;
            }
            String id = head[head.length - 1];
            String words = String.join(" ", List.of(head).subList(0, head.length - 1));
            BpmnStepKind kind = BpmnStepKind.ofWords(words).orElse(null);
            if (kind == null) {
                problem(line.number(), "\"" + words + "\" is not a kind of step. The kinds are " + kinds() + ".");
                return null;
            }
            if (!identifier(line.number(), id)) {
                return null;
            }
            elementLines.put(id, line);
            families.put(id, kind.family());
            BpmnConcept[] properties = new BpmnConcept[3];
            List<BpmnSequenceFlow> then = new ArrayList<>();
            List<BpmnMessageFlow> sends = new ArrayList<>();
            for (Line child : line.children()) {
                String text = child.text();
                if (property(child, properties, "step " + id)) {
                    if (PROPERTY.matcher(text).replaceFirst("$1").equals("request")) {
                        requestLines.putIfAbsent(id, child.number());
                    }
                    continue;
                }
                if (text.equals("then") || text.startsWith("then ")) {
                    Matcher matcher = THEN.matcher(text);
                    if (!matcher.matches() || !BpmnIds.isIdentifier(matcher.group(1))
                            || matcher.group(2) != null && !BpmnIds.isIdentifier(matcher.group(2))) {
                        problem(child.number(), "An arrow is written then target, then target when "
                                + "\"words\" or then target otherwise \"words\", with if and a condition at the end. "
                                + "This line is not: " + text);
                        continue;
                    }
                    boolean otherwise = matcher.group(4) != null;
                    if (otherwise && matcher.group(3) != null) {
                        problem(child.number(), "The arrow to " + matcher.group(1) + " has both when and otherwise. "
                                + "It can have one of them. The words of an arrow marked otherwise follow otherwise.");
                    }
                    BpmnSequenceFlow flow = new BpmnSequenceFlow(matcher.group(2), matcher.group(1),
                            matcher.group(3) != null ? matcher.group(3) : matcher.group(5), otherwise,
                            condition(child.number(), matcher.group(6)));
                    seen(BpmnFlowEnds.of(id, flow), child);
                    then.add(flow);
                } else if (text.startsWith("sends ")) {
                    BpmnMessageFlow flow = sends(child, id);
                    if (flow != null) {
                        sends.add(flow);
                    }
                } else {
                    problem(child.number(), "Under a step stand its arrows, its messages and its properties, and this line is none of them: " + text);
                }
            }
            return new BpmnStep(id, kind, rest, properties[0], properties[1], properties[2], then, sends);
        }

        /** Reads what stands after {@code if}; null when nothing does, or when it is no condition. */
        private BpmnCondition condition(int line, String text) {
            if (text == null) {
                return null;
            }
            try {
                return BpmnCondition.of(text);
            } catch (IllegalArgumentException e) {
                problem(line, e.getMessage());
                return null;
            }
        }

        private static String kinds() {
            List<String> words = new ArrayList<>();
            for (BpmnStepKind kind : BpmnStepKind.values()) {
                words.add(kind.words());
            }
            return String.join(", ", words);
        }

        /**
         * Reads a {@code process =}, {@code concept =} or {@code request =} line into its place; false when the
         * line is no property. A pool has no place for a request.
         */
        private boolean property(Line line, BpmnConcept[] properties, String owner) {
            Matcher matcher = PROPERTY.matcher(line.text());
            if (!matcher.matches()) {
                return false;
            }
            int place = switch (matcher.group(1)) {
                case "process" -> 0;
                case "concept" -> 1;
                default -> 2;
            };
            if (place >= properties.length) {
                problem(line.number(), "Only a user task has a line request =, and " + owner + " is not one.");
                return true;
            }
            BpmnConcept concept = concept(line.number(), matcher.group(2).strip(), matcher.group(1) + " =");
            if (properties[place] != null) {
                problem(line.number(), "There is already a line " + matcher.group(1) + " = for " + owner + ", and this is another.");
            } else {
                properties[place] = concept;
            }
            for (Line child : line.children()) {
                problem(child.number(), "Nothing stands under a property, and this line is indented under one: " + child.text());
            }
            return true;
        }

        private BpmnMessageFlow sends(Line line, String source) {
            Matcher matcher = SENDS.matcher(line.text());
            if (!matcher.matches() || !BpmnIds.isIdentifier(matcher.group(1))
                    || matcher.group(2) != null && !BpmnIds.isIdentifier(matcher.group(2))) {
                problem(line.number(), "A message is written sends to target or sends to target: name. "
                        + "This line is not: " + line.text());
                return null;
            }
            BpmnMessageFlow flow = new BpmnMessageFlow(matcher.group(2), matcher.group(1),
                    matcher.group(3));
            seen(BpmnFlowEnds.of(source, flow), line);
            for (Line child : line.children()) {
                problem(child.number(), "Nothing stands under a message, and this line is indented under one: " + child.text());
            }
            return flow;
        }

        private BpmnConcept concept(int line, String text, String what) {
            Matcher matcher = CONCEPT.matcher(text);
            if (!matcher.matches() || matcher.group(3) != null && !BpmnIds.isIdentifier(matcher.group(3))) {
                problem(line, "After " + what + " stands a concept, written k:Key[Label] or k:Key[Label] @id=identifier. This is not: " + text);
                return null;
            }
            return new BpmnConcept(matcher.group(1), matcher.group(2), matcher.group(3));
        }

        private boolean identifier(int line, String word) {
            if (BpmnIds.isIdentifier(word)) {
                return true;
            }
            problem(line, "\"" + word + "\" is not an identifier. An identifier begins with a letter, and goes on with "
                    + "letters, digits, hyphens, underscores and full stops.");
            return false;
        }

        /** Keeps the line a flow was written on, and its identifier among those of the flows between its two ends. */
        private void seen(BpmnFlowEnds flow, Line line) {
            flowLines.put(flow, line);
            flowIds.computeIfAbsent(flow.ends(), ends -> new ArrayList<>()).add(flow.id());
        }

        // -------------------------------------------------- the layout part

        private BpmnLayout layout(List<Line> lines) {
            Map<String, BpmnShape> shapes = new LinkedHashMap<>();
            Map<BpmnFlowEnds, BpmnPath> flows = new LinkedHashMap<>();
            for (Line line : lines) {
                Matcher path = PATH.matcher(line.text());
                if (path.matches()) {
                    path(line, path, flows);
                    continue;
                }
                Matcher shape = SHAPE.matcher(line.text());
                if (!shape.matches()) {
                    problem(line.number(), "A line under layout is written id at x,y, with size WxH and label x,y WxH "
                            + "when needed, or source then target: x,y x,y. This line is not: " + line.text());
                    continue;
                }
                String id = shape.group(1);
                if (shapes.containsKey(id)) {
                    problem(line.number(), "There are two places for " + id + " under layout.");
                    continue;
                }
                shapeLines.put(id, line);
                double width;
                double height;
                if (shape.group(4) != null) {
                    width = Double.parseDouble(shape.group(4));
                    height = Double.parseDouble(shape.group(5));
                } else {
                    BpmnStepFamily family = families.get(id);
                    if (family == null) {
                        if (elementLines.containsKey(id)) {
                            problem(line.number(), "A pool and a lane need a size. Write " + id
                                    + " at x,y size WxH");
                        }
                        // an element the process does not have is reported by the checks
                        width = 0;
                        height = 0;
                    } else {
                        width = family.usualWidth();
                        height = family.usualHeight();
                    }
                }
                BpmnBounds bounds = new BpmnBounds(Double.parseDouble(shape.group(2)),
                        Double.parseDouble(shape.group(3)), width, height);
                BpmnBounds label = shape.group(6) == null ? null : new BpmnBounds(Double.parseDouble(shape.group(6)),
                        Double.parseDouble(shape.group(7)), Double.parseDouble(shape.group(8)),
                        Double.parseDouble(shape.group(9)));
                shapes.put(id, new BpmnShape(bounds, label));
            }
            return new BpmnLayout(shapes, flows);
        }

        private void path(Line line, Matcher matcher, Map<BpmnFlowEnds, BpmnPath> flows) {
            BpmnFlowKind kind = matcher.group(2).equals("then") ? BpmnFlowKind.SEQUENCE : BpmnFlowKind.MESSAGE;
            BpmnFlowEnds ends = new BpmnFlowEnds(kind, matcher.group(1), matcher.group(3), matcher.group(4));
            if (ends.id() == null) {
                // a line with no identifier is the line of the one flow between these ends, whatever its identifier,
                // or else of the one that was given none
                List<String> given = flowIds.getOrDefault(ends, List.of());
                if (given.size() == 1) {
                    ends = new BpmnFlowEnds(kind, ends.source(), ends.target(), given.get(0));
                } else if (given.size() > 1 && !given.contains(null)) {
                    problem(line.number(), "The process has more than one line " + ends.words()
                            + ". Say which one this is with @id=.");
                    return;
                }
            }
            String rest = matcher.group(5).strip();
            BpmnBounds label = null;
            Matcher labelled = LABEL.matcher(rest);
            if (labelled.matches()) {
                rest = labelled.group(1).strip();
                label = new BpmnBounds(Double.parseDouble(labelled.group(2)), Double.parseDouble(labelled.group(3)),
                        Double.parseDouble(labelled.group(4)), Double.parseDouble(labelled.group(5)));
            }
            List<BpmnPoint> points = new ArrayList<>();
            for (String word : rest.isEmpty() ? new String[0] : rest.split("\\s+")) {
                Matcher point = POINT.matcher(word);
                if (!point.matches()) {
                    problem(line.number(), "The points of an arrow are written x,y x,y, and \"" + word
                            + "\" is not a point.");
                    return;
                }
                points.add(new BpmnPoint(Double.parseDouble(point.group(1)), Double.parseDouble(point.group(2))));
            }
            if (flows.containsKey(ends)) {
                problem(line.number(), "There are two lines for " + ends.words() + " under layout.");
                return;
            }
            pathLines.put(ends, line);
            flows.put(ends, new BpmnPath(points, label));
        }

        // -------------------------------------------------- where each thing was written

        @Override
        public int element(String id) {
            return number(elementLines.get(id));
        }

        @Override
        public int flow(BpmnFlowEnds ends) {
            return number(flowLines.get(ends));
        }

        @Override
        public int request(String step) {
            return requestLines.getOrDefault(step, 0);
        }

        @Override
        public int shape(String id) {
            return number(shapeLines.get(id));
        }

        @Override
        public int path(BpmnFlowEnds ends) {
            return number(pathLines.get(ends));
        }

        private static int number(Line line) {
            return line == null ? 0 : line.number();
        }

        // -------------------------------------------------- what a change of the text needs of a reading

        /** The line of a pool, a lane or a step, with the lines under it; null when the text has none. */
        Line elementLine(String id) {
            return elementLines.get(id);
        }

        /** The line of a flow in the process part; null when the text has none. */
        Line flowLine(BpmnFlowEnds ends) {
            return flowLines.get(ends);
        }

        /** The lines of the layout that place something, by its identifier, in the order of the text. */
        Map<String, Line> shapeLines() {
            return shapeLines;
        }

        /** The lines of the layout that draw a flow, in the order of the text. */
        Map<BpmnFlowEnds, Line> pathLines() {
            return pathLines;
        }

        /** The line that begins the layout part; 0 when there is none. */
        int layoutLine() {
            return layoutLine;
        }
    }

    // ---------------------------------------------------------------- writing

    /**
     * Writes a diagram as the text of a block: the process, the line {@code layout:}, and the
     * layout in the order of the process, which is pools, lanes, steps, sequence flows and
     * message flows. A thing the layout does not place has no line.
     *
     * @param diagram the diagram
     * @return the text, each line ended by a line feed
     */
    public static String write(BpmnDiagram diagram) {
        StringBuilder text = new StringBuilder();
        BpmnProcess process = diagram.process();
        text.append("process: ").append(process.concept().token()).append('\n');
        for (BpmnPool pool : process.pools()) {
            element(text, 1, pool.main() ? "main pool" : "pool", pool.id(), pool.name());
            properties(text, 2, pool.link(), pool.concept());
            for (BpmnMessageFlow flow : pool.sends()) {
                sends(text, 2, flow);
            }
            for (BpmnLane lane : pool.lanes()) {
                element(text, 2, "lane", lane.id(), lane.name());
                for (BpmnStep step : lane.steps()) {
                    step(text, 3, step);
                }
            }
            for (BpmnStep step : pool.steps()) {
                step(text, 2, step);
            }
        }
        text.append(LAYOUT).append('\n');
        BpmnLayout layout = diagram.layout();
        // how many flows of each kind there are between each two ends: where there are two, a line says which
        Map<BpmnFlowEnds, Integer> between = new HashMap<>();
        for (BpmnPool pool : process.pools()) {
            for (BpmnMessageFlow flow : pool.sends()) {
                between.merge(BpmnFlowEnds.of(pool.id(), flow).ends(), 1, Integer::sum);
            }
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnSequenceFlow flow : step.then()) {
                    between.merge(BpmnFlowEnds.of(step.id(), flow).ends(), 1, Integer::sum);
                }
                for (BpmnMessageFlow flow : step.sends()) {
                    between.merge(BpmnFlowEnds.of(step.id(), flow).ends(), 1, Integer::sum);
                }
            }
        }
        for (BpmnPool pool : process.pools()) {
            shape(text, pool.id(), null, layout);
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnLane lane : pool.lanes()) {
                shape(text, lane.id(), null, layout);
            }
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnStep step : pool.allSteps()) {
                shape(text, step.id(), step.kind().family(), layout);
            }
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnSequenceFlow flow : step.then()) {
                    path(text, BpmnFlowEnds.of(step.id(), flow), between, layout);
                }
            }
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnMessageFlow flow : pool.sends()) {
                path(text, BpmnFlowEnds.of(pool.id(), flow), between, layout);
            }
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnMessageFlow flow : step.sends()) {
                    path(text, BpmnFlowEnds.of(step.id(), flow), between, layout);
                }
            }
        }
        return text.toString();
    }

    private static void indent(StringBuilder text, int level) {
        text.append("  ".repeat(level));
    }

    private static void element(StringBuilder text, int level, String words, String id, String name) {
        indent(text, level);
        text.append(words).append(' ').append(id).append(':');
        if (!name.isEmpty()) {
            text.append(' ');
            words(text, level, name, true);
        }
        text.append('\n');
    }

    private static void properties(StringBuilder text, int level, BpmnConcept link, BpmnConcept concept) {
        if (link != null) {
            indent(text, level);
            text.append("process = ").append(link.token()).append('\n');
        }
        if (concept != null) {
            indent(text, level);
            text.append("concept = ").append(concept.token()).append('\n');
        }
    }

    /** Writes the words of a flow in quotation marks. */
    private static void quoted(StringBuilder text, int level, String words) {
        text.append(" \"");
        words(text, level, words, false);
        text.append('"');
    }

    static void step(StringBuilder text, int level, BpmnStep step) {
        element(text, level, step.kind().words(), step.id(), step.name());
        properties(text, level + 1, step.link(), step.concept());
        if (step.request() != null) {
            indent(text, level + 1);
            text.append("request = ").append(step.request().token()).append('\n');
        }
        for (BpmnSequenceFlow flow : step.then()) {
            indent(text, level + 1);
            text.append("then ").append(flow.target());
            if (flow.id() != null) {
                text.append(" @id=").append(flow.id());
            }
            if (flow.otherwise()) {
                text.append(" otherwise");
            } else if (!flow.condition().isEmpty()) {
                text.append(" when");
            }
            if (!flow.condition().isEmpty()) {
                quoted(text, level + 1, flow.condition());
            }
            if (flow.test() != null) {
                text.append(" if ").append(flow.test().text());
            }
            text.append('\n');
        }
        for (BpmnMessageFlow flow : step.sends()) {
            sends(text, level + 1, flow);
        }
    }

    private static void sends(StringBuilder text, int level, BpmnMessageFlow flow) {
        indent(text, level);
        text.append("sends to ").append(flow.target());
        if (flow.id() != null) {
            text.append(" @id=").append(flow.id());
        }
        if (!flow.name().isEmpty()) {
            text.append(": ");
            words(text, level, flow.name(), true);
        }
        text.append('\n');
    }

    static void shape(StringBuilder text, String id, BpmnStepFamily family, BpmnLayout layout) {
        BpmnShape shape = layout.shapes().get(id);
        if (shape == null) {
            return;
        }
        BpmnBounds bounds = shape.bounds();
        indent(text, 1);
        text.append(id).append(" at ").append(BpmnNumbers.text(bounds.x())).append(',')
                .append(BpmnNumbers.text(bounds.y()));
        if (family == null || bounds.width() != family.usualWidth() || bounds.height() != family.usualHeight()) {
            text.append(" size ").append(BpmnNumbers.text(bounds.width())).append('x')
                    .append(BpmnNumbers.text(bounds.height()));
        }
        label(text, shape.label());
        text.append('\n');
    }

    private static void path(StringBuilder text, BpmnFlowEnds ends, Map<BpmnFlowEnds, Integer> between,
                             BpmnLayout layout) {
        BpmnPath path = layout.flows().get(ends);
        if (path == null) {
            return;
        }
        indent(text, 1);
        text.append(between.get(ends.ends()) > 1 ? ends.words() : ends.ends().words()).append(':');
        for (BpmnPoint point : path.points()) {
            text.append(' ').append(BpmnNumbers.text(point.x())).append(',').append(BpmnNumbers.text(point.y()));
        }
        label(text, path.label());
        text.append('\n');
    }

    static void label(StringBuilder text, BpmnBounds label) {
        if (label != null) {
            text.append(" label ").append(BpmnNumbers.text(label.x())).append(',').append(BpmnNumbers.text(label.y()))
                    .append(' ').append(BpmnNumbers.text(label.width())).append('x')
                    .append(BpmnNumbers.text(label.height()));
        }
    }

    /**
     * Writes a name or a condition. Each line of it but the last ends with a space and a plus sign, and
     * the next goes one level deeper than the line it began on.
     *
     * @param level   the level of the line the words begin on
     * @param atEnd   whether the words are the last thing on their line, as a name is and a condition, which a
     *                quotation mark follows, is not
     */
    private static void words(StringBuilder text, int level, String words, boolean atEnd) {
        String[] lines = words.split("\n", -1);
        for (int i = 0; i < lines.length - 1; i++) {
            text.append(lines[i]).append(lines[i].isEmpty() ? "+" : " +").append('\n');
            indent(text, level + 1);
        }
        String last = lines[lines.length - 1];
        Matcher plus = atEnd ? PLUS_AT_END.matcher(last) : null;
        if (plus != null && plus.find()) {
            // a name that ends with a plus sign of its own: one more backslash keeps it from being a line break
            text.append(last, 0, plus.start()).append('\\').append(last, plus.start(), last.length());
        } else {
            text.append(last);
        }
    }
}
