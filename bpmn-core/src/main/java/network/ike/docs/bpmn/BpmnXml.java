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

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * BPMN 2.0 XML with its diagram interchange: the reader, which brings a file from another tool
 * into the model, and the writer, which gives the model to another tool.
 *
 * <p>The text of a block is the form a document keeps, and XML is an export. The text does not
 * write what XML needs and a person does not: the identifier of a flow, of a pool's process, of
 * the collaboration and of each shape. The writer makes them by rule, as the first five diagrams
 * have them: {@code s-source-target} and {@code m-source-target} for a flow, the diagram's
 * identifier for the process of the main pool, {@code diagram-pool} for the process of another
 * pool, and {@code -definitions}, {@code -collaboration}, {@code -diagram}, {@code -plane},
 * {@code -lanes} and {@code -di} after the identifier each belongs to.
 *
 * <p>The reader keeps an identifier that the rule would not make only where the text has a place
 * for it, which is a flow's {@code @id=}. It says in {@link Read#problems()} each element and each
 * flow of a file that the model does not keep. It does not yet say when the identifier of a part
 * of the file, such as the definitions, the collaboration or a shape, differs from the one the
 * rule makes, nor when an element has an attribute it does not know; those are written by rule or
 * left out (IKE-Network/ike-issues#1518).
 *
 * <p>Two things of the model have no place in BPMN XML and are not written: the concept a step
 * or a pool is bound to, and the key and label of a link's concept.
 */
public final class BpmnXml {

    /** The namespace of BPMN's model. */
    public static final String MODEL = "http://www.omg.org/spec/BPMN/20100524/MODEL";
    /** The namespace of BPMN's diagram interchange. */
    public static final String BPMNDI = "http://www.omg.org/spec/BPMN/20100524/DI";
    /** The namespace of the bounds of a shape. */
    public static final String DC = "http://www.omg.org/spec/DD/20100524/DC";
    /** The namespace of the points of an edge. */
    public static final String DI = "http://www.omg.org/spec/DD/20100524/DI";
    /** The target namespace the writer gives a file when the caller gives none. */
    public static final String DEFAULT_TARGET_NAMESPACE = "https://ike.network/bpmn";

    /**
     * The language of a condition expression that has the text of a {@link BpmnCondition}. Another
     * tool shows such an expression and does not run it.
     */
    public static final String CONDITION_LANGUAGE = "https://ike.network/bpmn/condition";

    private static final Set<String> PASSED_OVER = Set.of("incoming", "outgoing");

    private BpmnXml() {
    }

    /**
     * What reading a file gives.
     *
     * @param diagram  the diagram; null when the file could not be read as one
     * @param problems what the file has that the diagram does not keep, and what is wrong with
     *                 the file; empty when the diagram holds all of it. None has a line
     */
    public record Read(BpmnDiagram diagram, List<BpmnProblem> problems) {

        /** Keeps the list so that it cannot change. */
        public Read {
            problems = List.copyOf(problems);
        }
    }

    /**
     * A rule that names a process's concept from the identifier of the process, which is all a
     * file has: the words of the identifier, each with a capital, after a prefix is taken away.
     * {@code camelKey("ikm-bpmn-")} names {@code ikm-bpmn-symptom-surveillance} as
     * {@code SymptomSurveillance}.
     *
     * @param prefix the beginning to take away from an identifier that has it; may be empty
     * @return the rule
     */
    public static UnaryOperator<String> camelKey(String prefix) {
        return id -> {
            String rest = !prefix.isEmpty() && id.startsWith(prefix) ? id.substring(prefix.length()) : id;
            StringBuilder key = new StringBuilder();
            for (String word : rest.split("[^A-Za-z0-9]+")) {
                if (!word.isEmpty()) {
                    key.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
                }
            }
            return key.toString();
        };
    }

    // ---------------------------------------------------------------- reading

    /**
     * Reads a BPMN 2.0 file.
     *
     * @param xml        the file's content
     * @param conceptKey the rule that names the concept of a process from the identifier of the
     *                   process, for the diagram's own process and for each link; see
     *                   {@link #camelKey(String)}
     * @return the diagram, and what the file has that the diagram does not keep
     */
    public static Read read(String xml, UnaryOperator<String> conceptKey) {
        Document document;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            document = builder.parse(new InputSource(new StringReader(xml)));
        } catch (SAXException | IOException | ParserConfigurationException e) {
            return new Read(null, List.of(new BpmnProblem(0, "the file is not XML that can be read: " + e.getMessage())));
        }
        return new XmlReader(conceptKey).read(document.getDocumentElement());
    }

    /** A step while its flows are still being found. */
    private static final class Draft {
        final String id;
        final BpmnStepKind kind;
        final String name;
        final BpmnConcept link;
        final String defaultFlow;
        final List<BpmnSequenceFlow> then = new ArrayList<>();
        final List<BpmnMessageFlow> sends = new ArrayList<>();

        Draft(String id, BpmnStepKind kind, String name, BpmnConcept link, String defaultFlow) {
            this.id = id;
            this.kind = kind;
            this.name = name;
            this.link = link;
            this.defaultFlow = defaultFlow;
        }

        BpmnStep step() {
            return new BpmnStep(id, kind, name, link, null, then, sends);
        }
    }

    /** One reading of one file. */
    private static final class XmlReader {
        private final UnaryOperator<String> conceptKey;
        private final List<BpmnProblem> problems = new ArrayList<>();
        /** Every step read, by identifier, in whatever process it is. */
        private final Map<String, Draft> nodes = new LinkedHashMap<>();
        /** The process each step is in. */
        private final Map<String, String> processOfStep = new HashMap<>();
        /** The steps of each lane of each pool, in the order of the file. */
        private final Map<String, Map<String, List<String>>> lanesByPool = new HashMap<>();
        /** The steps of each pool that are in no lane, in the order of the file. */
        private final Map<String, List<String>> direct = new HashMap<>();
        /** The name of each lane. */
        private final Map<String, String> laneNames = new HashMap<>();
        /** The flow each identifier of the file names, for the edges of the drawing. */
        private final Map<String, BpmnFlowEnds> flowsById = new HashMap<>();

        XmlReader(UnaryOperator<String> conceptKey) {
            this.conceptKey = conceptKey;
        }

        private void note(String message) {
            problems.add(new BpmnProblem(0, message));
        }

        Read read(Element definitions) {
            if (!MODEL.equals(definitions.getNamespaceURI()) || !"definitions".equals(definitions.getLocalName())) {
                note("the file does not begin with the definitions element of BPMN 2.0");
                return new Read(null, problems);
            }
            Map<String, Element> processes = new LinkedHashMap<>();
            Element collaboration = null;
            Element drawing = null;
            for (Element child : children(definitions)) {
                String local = child.getLocalName();
                if (MODEL.equals(child.getNamespaceURI()) && "process".equals(local)) {
                    processes.put(attribute(child, "id"), child);
                } else if (MODEL.equals(child.getNamespaceURI()) && "collaboration".equals(local)) {
                    if (collaboration != null) {
                        note("the file has more than one collaboration; the first is read");
                    } else {
                        collaboration = child;
                    }
                } else if (BPMNDI.equals(child.getNamespaceURI()) && "BPMNDiagram".equals(local)) {
                    if (drawing != null) {
                        note("the file has more than one drawing; the first is read");
                    } else {
                        drawing = child;
                    }
                } else {
                    note("the " + local + " of the file is not kept");
                }
            }
            if (collaboration == null) {
                note("the file has no collaboration; a process drawn with no pool is not read");
                return new Read(null, problems);
            }
            List<Element> participants = new ArrayList<>();
            List<Element> messageFlows = new ArrayList<>();
            for (Element child : children(collaboration)) {
                if ("participant".equals(child.getLocalName())) {
                    participants.add(child);
                } else if ("messageFlow".equals(child.getLocalName())) {
                    messageFlows.add(child);
                } else {
                    note("the " + child.getLocalName() + " of the collaboration is not kept");
                }
            }

            // which process is the diagram's own
            String definitionsId = attribute(definitions, "id");
            String stem = stem(definitionsId, "-definitions");
            String main = stem != null && processes.containsKey(stem) ? stem : null;
            if (main == null) {
                for (Element participant : participants) {
                    String ref = attribute(participant, "processRef");
                    if (ref != null && processes.containsKey(ref)) {
                        main = ref;
                        break;
                    }
                }
            }
            String diagramId = main != null ? main : stem != null ? stem
                    : stem(attribute(collaboration, "id"), "-collaboration") != null
                    ? stem(attribute(collaboration, "id"), "-collaboration") : definitionsId;
            if (!BpmnIds.isIdentifier(diagramId)) {
                note("the file gives the diagram no identifier that can be used: " + diagramId);
                return new Read(null, problems);
            }
            String definitionsName = oneLine(attribute(definitions, "name"));
            String label = main != null ? oneLine(attribute(processes.get(main), "name")) : "";
            if (label.isEmpty()) {
                label = definitionsName;
            } else if (!definitionsName.isEmpty() && !definitionsName.equals(label)) {
                note("the name of the definitions, \"" + definitionsName + "\", is not kept; the diagram has the "
                        + "name of its process, \"" + label + "\"");
            }
            BpmnConcept concept = new BpmnConcept(conceptKey.apply(diagramId), label, diagramId);

            // the pools, each with the steps of its process
            Map<String, String> poolOfProcess = new HashMap<>();
            Map<String, Element> pools = new LinkedHashMap<>();
            Map<String, List<BpmnMessageFlow>> poolSends = new HashMap<>();
            for (Element participant : participants) {
                String id = attribute(participant, "id");
                if (!BpmnIds.isIdentifier(id)) {
                    note("a participant has no identifier that can be used, and is not read: " + id);
                    continue;
                }
                pools.put(id, participant);
                poolSends.put(id, new ArrayList<>());
                String ref = attribute(participant, "processRef");
                if (ref != null && processes.containsKey(ref)) {
                    if (poolOfProcess.putIfAbsent(ref, id) != null) {
                        note("the process " + ref + " belongs to two participants; " + id + " is read as a pool "
                                + "with no steps");
                        continue;
                    }
                    process(id, processes.get(ref), ref.equals(main), diagramId, attribute(participant, "name"));
                }
            }
            for (Map.Entry<String, Element> process : processes.entrySet()) {
                if (!poolOfProcess.containsKey(process.getKey())) {
                    note("the process " + process.getKey() + " belongs to no participant and is not read");
                }
            }

            // message flows, held by what sends
            for (Element flow : messageFlows) {
                String id = attribute(flow, "id");
                String source = attribute(flow, "sourceRef");
                String target = attribute(flow, "targetRef");
                boolean sourceKnown = nodes.containsKey(source) || pools.containsKey(source);
                boolean targetKnown = nodes.containsKey(target) || pools.containsKey(target);
                if (!sourceKnown || !targetKnown) {
                    note("the message flow " + id + " from " + source + " to " + target
                            + " has an end that was not read, and is not kept");
                    continue;
                }
                String made = BpmnIds.ofFlow(BpmnFlowKind.MESSAGE, source, target);
                String given = given(id, made, "message flow");
                BpmnMessageFlow message = new BpmnMessageFlow(given, target, attribute(flow, "name"));
                if (nodes.containsKey(source)) {
                    nodes.get(source).sends.add(message);
                } else {
                    poolSends.get(source).add(message);
                }
                if (id != null) {
                    flowsById.put(id, new BpmnFlowEnds(BpmnFlowKind.MESSAGE, source, target, given));
                }
            }

            List<BpmnPool> read = new ArrayList<>();
            for (Map.Entry<String, Element> pool : pools.entrySet()) {
                String id = pool.getKey();
                String ref = attribute(pool.getValue(), "processRef");
                boolean own = ref != null && id.equals(poolOfProcess.get(ref));
                BpmnConcept link = null;
                if (ref != null && !processes.containsKey(ref)) {
                    if (BpmnIds.isIdentifier(ref)) {
                        link = new BpmnConcept(conceptKey.apply(ref), "", ref);
                    } else {
                        note("pool " + id + " refers to a process whose identifier cannot be used: " + ref);
                    }
                }
                List<BpmnLane> lanes = new ArrayList<>();
                List<BpmnStep> steps = new ArrayList<>();
                if (own) {
                    for (Map.Entry<String, List<String>> lane : lanesByPool.getOrDefault(id, Map.of()).entrySet()) {
                        List<BpmnStep> inLane = new ArrayList<>();
                        for (String step : lane.getValue()) {
                            inLane.add(nodes.get(step).step());
                        }
                        lanes.add(new BpmnLane(lane.getKey(), laneNames.get(lane.getKey()), inLane));
                    }
                    for (String step : direct.getOrDefault(id, List.of())) {
                        steps.add(nodes.get(step).step());
                    }
                }
                read.add(new BpmnPool(id, attribute(pool.getValue(), "name"), own && ref.equals(main), link, null,
                        lanes, steps, poolSends.get(id)));
            }

            BpmnProcess process = new BpmnProcess(concept, read);
            BpmnLayout layout = drawing == null ? BpmnLayout.empty() : layout(drawing, pools.keySet());
            if (drawing == null) {
                note("the file has no drawing, so nothing has a place");
            }
            return new Read(new BpmnDiagram(process, layout), problems);
        }

        private void process(String pool, Element process, boolean main, String diagramId, String poolName) {
            String id = attribute(process, "id");
            if (!main) {
                String made = BpmnIds.ofPoolProcess(diagramId, pool);
                if (!made.equals(id)) {
                    note("the identifier " + id + " of the process of pool " + pool + " is not kept; it is written "
                            + made);
                }
                String name = BpmnNames.name(attribute(process, "name"));
                if (!name.isEmpty() && !name.equals(BpmnNames.name(poolName))) {
                    note("the name \"" + oneLine(name) + "\" of the process of pool " + pool
                            + " is not kept; it is written with the pool's name");
                }
            }
            Map<String, List<String>> lanes = new LinkedHashMap<>();
            Map<String, String> laneOf = new HashMap<>();
            List<Element> flows = new ArrayList<>();
            List<String> order = new ArrayList<>();
            for (Element child : children(process)) {
                String local = child.getLocalName();
                if ("laneSet".equals(local)) {
                    for (Element lane : children(child)) {
                        if (!"lane".equals(lane.getLocalName())) {
                            continue;
                        }
                        String laneId = attribute(lane, "id");
                        if (!BpmnIds.isIdentifier(laneId)) {
                            note("a lane of pool " + pool + " has no identifier that can be used, and is not read");
                            continue;
                        }
                        lanes.put(laneId, new ArrayList<>());
                        laneNames.put(laneId, attribute(lane, "name"));
                        for (Element ref : children(lane)) {
                            if ("flowNodeRef".equals(ref.getLocalName())) {
                                laneOf.putIfAbsent(ref.getTextContent().strip(), laneId);
                            } else {
                                note("the " + ref.getLocalName() + " of lane " + laneId + " is not kept");
                            }
                        }
                    }
                } else if ("sequenceFlow".equals(local)) {
                    flows.add(child);
                } else {
                    Draft node = node(child);
                    if (node != null) {
                        nodes.put(node.id, node);
                        processOfStep.put(node.id, id);
                        order.add(node.id);
                    }
                }
            }
            List<String> inNoLane = new ArrayList<>();
            for (String step : order) {
                String lane = laneOf.get(step);
                if (lane == null) {
                    inNoLane.add(step);
                } else {
                    lanes.get(lane).add(step);
                }
            }
            lanesByPool.put(pool, lanes);
            direct.put(pool, inNoLane);

            for (Element flow : flows) {
                String flowId = attribute(flow, "id");
                String source = attribute(flow, "sourceRef");
                String target = attribute(flow, "targetRef");
                if (!id.equals(processOfStep.get(source)) || !id.equals(processOfStep.get(target))) {
                    note("the sequence flow " + flowId + " from " + source + " to " + target
                            + " has an end that was not read, and is not kept");
                    continue;
                }
                String name = BpmnNames.name(attribute(flow, "name"));
                String condition = "";
                BpmnCondition test = null;
                for (Element part : children(flow)) {
                    if ("conditionExpression".equals(part.getLocalName())
                            && CONDITION_LANGUAGE.equals(attribute(part, "language"))) {
                        try {
                            test = BpmnCondition.of(part.getTextContent());
                        } catch (IllegalArgumentException e) {
                            note("the condition of the sequence flow " + flowId + " is not kept: " + e.getMessage());
                        }
                    } else if ("conditionExpression".equals(part.getLocalName())) {
                        condition = part.getTextContent().strip();
                    } else {
                        note("the " + part.getLocalName() + " of the sequence flow " + flowId + " is not kept");
                    }
                }
                Draft from = nodes.get(source);
                boolean otherwise = flowId != null && flowId.equals(from.defaultFlow);
                if (otherwise && (test != null || !condition.isEmpty() && !condition.equals(name))) {
                    note("the condition \"" + (test != null ? test.text() : condition) + "\" of the default flow "
                            + flowId + " is not kept");
                    test = null;
                    condition = "";
                }
                if (condition.isEmpty()) {
                    condition = name;
                } else if (!name.isEmpty() && !name.equals(condition)) {
                    note("the name \"" + name + "\" of the sequence flow " + flowId
                            + " is not kept; the flow has its condition, \"" + condition + "\"");
                }
                String made = BpmnIds.ofFlow(BpmnFlowKind.SEQUENCE, source, target);
                String given = given(flowId, made, "sequence flow");
                from.then.add(new BpmnSequenceFlow(given, target, condition, otherwise, test));
                if (flowId != null) {
                    flowsById.put(flowId, new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, source, target, given));
                }
            }
        }

        /** The identifier a flow keeps in the text: none when it is the one made from the ends. */
        private String given(String id, String made, String what) {
            if (id == null || id.equals(made)) {
                return null;
            }
            if (!BpmnIds.isIdentifier(id)) {
                note("the identifier " + id + " of a " + what + " cannot be used; it is written " + made);
                return null;
            }
            return id;
        }

        private Draft node(Element element) {
            String local = element.getLocalName();
            String id = attribute(element, "id");
            if (Set.of("documentation", "extensionElements").contains(local)) {
                note("the " + local + " of a process is not kept");
                return null;
            }
            boolean message = false;
            boolean inside = false;
            for (Element part : children(element)) {
                String partName = part.getLocalName();
                if ("messageEventDefinition".equals(partName)) {
                    message = true;
                } else if (PASSED_OVER.contains(partName)) {
                    continue;
                } else if ("subProcess".equals(local) && !Set.of("documentation", "extensionElements",
                        "multiInstanceLoopCharacteristics", "standardLoopCharacteristics").contains(partName)) {
                    inside = true;
                } else {
                    note("the " + partName + " of " + id + " is not kept");
                }
            }
            BpmnStepKind kind;
            BpmnConcept link = null;
            if ("callActivity".equals(local)) {
                kind = BpmnStepKind.SUBPROCESS;
                String called = attribute(element, "calledElement");
                if (called != null && BpmnIds.isIdentifier(called)) {
                    link = new BpmnConcept(conceptKey.apply(called), "", called);
                } else {
                    note("the call activity " + id + " names no process that can be used; it is read as a "
                            + "sub-process with no link");
                }
            } else {
                kind = BpmnStepKind.ofElement(local, message).orElse(null);
            }
            if (kind == null) {
                note("the " + local + " " + id + (message ? " with a message" : "")
                        + " is not in the first set of elements, and is not read");
                return null;
            }
            if (!BpmnIds.isIdentifier(id)) {
                note("a " + local + " has no identifier that can be used, and is not read: " + id);
                return null;
            }
            if (inside) {
                note("the sub-process " + id + " is drawn open in the file; it is read closed, and what is inside "
                        + "it is not read");
            }
            return new Draft(id, kind, attribute(element, "name"), link, attribute(element, "default"));
        }

        private BpmnLayout layout(Element drawing, Set<String> pools) {
            Map<String, BpmnShape> shapes = new LinkedHashMap<>();
            Map<BpmnFlowEnds, BpmnPath> flows = new LinkedHashMap<>();
            Element plane = null;
            for (Element child : children(drawing)) {
                if ("BPMNPlane".equals(child.getLocalName()) && plane == null) {
                    plane = child;
                }
            }
            if (plane == null) {
                note("the drawing of the file has no plane, so nothing has a place");
                return BpmnLayout.empty();
            }
            for (Element child : children(plane)) {
                String element = attribute(child, "bpmnElement");
                if ("BPMNShape".equals(child.getLocalName())) {
                    if (!nodes.containsKey(element) && !pools.contains(element) && !laneNames.containsKey(element)) {
                        note("the shape of " + element + ", which was not read, is not kept");
                        continue;
                    }
                    if ("false".equals(attribute(child, "isHorizontal"))) {
                        note(element + " is drawn upright in the file; the model keeps its rectangle only");
                    }
                    BpmnBounds bounds = null;
                    BpmnBounds label = null;
                    for (Element part : children(child)) {
                        if ("Bounds".equals(part.getLocalName())) {
                            bounds = bounds(part);
                        } else if ("BPMNLabel".equals(part.getLocalName())) {
                            label = labelBounds(part);
                        }
                    }
                    if (bounds == null) {
                        note("the shape of " + element + " has no bounds that can be used, and is not kept");
                        continue;
                    }
                    shapes.put(element, new BpmnShape(bounds, label));
                } else if ("BPMNEdge".equals(child.getLocalName())) {
                    BpmnFlowEnds ends = flowsById.get(element);
                    if (ends == null) {
                        note("the edge of " + element + ", which was not read, is not kept");
                        continue;
                    }
                    List<BpmnPoint> points = new ArrayList<>();
                    BpmnBounds label = null;
                    boolean whole = true;
                    for (Element part : children(child)) {
                        if ("waypoint".equals(part.getLocalName())) {
                            try {
                                points.add(new BpmnPoint(number(part, "x"), number(part, "y")));
                            } catch (IllegalArgumentException e) {
                                whole = false;
                            }
                        } else if ("BPMNLabel".equals(part.getLocalName())) {
                            label = labelBounds(part);
                        }
                    }
                    if (!whole) {
                        note("the edge of " + element + " has a point that cannot be used, and is not kept");
                        continue;
                    }
                    flows.put(ends, new BpmnPath(points, label));
                }
            }
            return new BpmnLayout(shapes, flows);
        }

        private static BpmnBounds labelBounds(Element label) {
            for (Element part : children(label)) {
                if ("Bounds".equals(part.getLocalName())) {
                    return bounds(part);
                }
            }
            return null;
        }

        /** The rectangle an element gives; null when a number of it is missing or is none, or a size is below zero. */
        private static BpmnBounds bounds(Element bounds) {
            try {
                return new BpmnBounds(number(bounds, "x"), number(bounds, "y"), number(bounds, "width"),
                        number(bounds, "height"));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        private static double number(Element element, String name) {
            String value = attribute(element, name);
            if (value == null) {
                throw new IllegalArgumentException("no " + name);
            }
            return Double.parseDouble(value.strip());
        }

        private static String stem(String id, String ending) {
            return id != null && id.endsWith(ending) && id.length() > ending.length()
                    ? id.substring(0, id.length() - ending.length()) : null;
        }

        private static String oneLine(String words) {
            return words == null ? "" : words.replaceAll("\\s+", " ").strip();
        }

    }

    private static List<Element> children(Element parent) {
        List<Element> children = new ArrayList<>();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                children.add(element);
            }
        }
        return children;
    }

    private static String attribute(Element element, String name) {
        return element.hasAttribute(name) ? element.getAttribute(name) : null;
    }

    /** The condition expression of a flow; empty when it has none, as a default flow never has. */
    private static String expression(BpmnSequenceFlow flow) {
        if (flow.otherwise() || flow.test() == null && flow.condition().isEmpty()) {
            return "";
        }
        return "<conditionExpression xsi:type=\"tFormalExpression\""
                + (flow.test() == null ? ">" + escape(flow.condition())
                        : " language=\"" + CONDITION_LANGUAGE + "\">" + escape(flow.test().text()))
                + "</conditionExpression>";
    }

    // ---------------------------------------------------------------- writing

    /**
     * Writes a diagram as a BPMN 2.0 file, with {@link #DEFAULT_TARGET_NAMESPACE}.
     *
     * @param diagram the diagram
     * @return the file's content
     */
    public static String write(BpmnDiagram diagram) {
        return write(diagram, DEFAULT_TARGET_NAMESPACE);
    }

    /**
     * Writes a diagram as a BPMN 2.0 file. The words of a flow are its name, which other tools draw
     * beside the arrow. Its condition expression is the condition that a kernel reads, in
     * {@link #CONDITION_LANGUAGE}, or else the words again; a default flow has none. A thing the
     * layout does not place is written with no shape. The concept of a step and the topic of its
     * request are not written, since BPMN has no place for them.
     *
     * @param diagram         the diagram
     * @param targetNamespace the target namespace of the file, which the text of a block has no
     *                        place for
     * @return the file's content
     */
    public static String write(BpmnDiagram diagram, String targetNamespace) {
        BpmnProcess process = diagram.process();
        BpmnLayout layout = diagram.layout();
        String id = process.id();
        boolean conditions = false;
        for (BpmnPool pool : process.pools()) {
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnSequenceFlow flow : step.then()) {
                    conditions |= !expression(flow).isEmpty();
                }
            }
        }
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<definitions xmlns=\"").append(MODEL).append("\"\n");
        xml.append("             xmlns:bpmndi=\"").append(BPMNDI).append("\"\n");
        xml.append("             xmlns:dc=\"").append(DC).append("\"\n");
        xml.append("             xmlns:di=\"").append(DI).append("\"\n");
        if (conditions) {
            xml.append("             xmlns:xsi=\"").append(XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI).append("\"\n");
        }
        xml.append("             id=\"").append(id).append("-definitions\"");
        named(xml, process.concept().label());
        xml.append("\n             targetNamespace=\"").append(escape(targetNamespace)).append("\">\n");

        xml.append("  <collaboration id=\"").append(id).append("-collaboration\">\n");
        for (BpmnPool pool : process.pools()) {
            xml.append("    <participant id=\"").append(pool.id()).append('"');
            named(xml, pool.name());
            String ref = processOf(pool, id);
            if (ref != null) {
                xml.append(" processRef=\"").append(ref).append('"');
            }
            xml.append("/>\n");
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnMessageFlow flow : pool.sends()) {
                messageFlow(xml, pool.id(), flow);
            }
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnMessageFlow flow : step.sends()) {
                    messageFlow(xml, step.id(), flow);
                }
            }
        }
        xml.append("  </collaboration>\n");

        for (BpmnPool pool : process.pools()) {
            if (pool.link() != null || !pool.main() && pool.closed()) {
                continue;
            }
            xml.append("  <process id=\"").append(processOf(pool, id)).append('"');
            named(xml, pool.main() ? process.concept().label() : pool.name());
            xml.append(" isExecutable=\"false\">\n");
            if (!pool.lanes().isEmpty()) {
                xml.append("    <laneSet id=\"").append(pool.id()).append("-lanes\">\n");
                for (BpmnLane lane : pool.lanes()) {
                    xml.append("      <lane id=\"").append(lane.id()).append('"');
                    named(xml, lane.name());
                    xml.append('>');
                    for (BpmnStep step : lane.steps()) {
                        xml.append("<flowNodeRef>").append(step.id()).append("</flowNodeRef>");
                    }
                    xml.append("</lane>\n");
                }
                xml.append("    </laneSet>\n");
            }
            for (BpmnStep step : pool.allSteps()) {
                step(xml, step);
            }
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnSequenceFlow flow : step.then()) {
                    xml.append("    <sequenceFlow id=\"").append(flow.idFrom(step.id())).append('"');
                    named(xml, flow.condition());
                    xml.append(" sourceRef=\"").append(step.id()).append("\" targetRef=\"").append(flow.target())
                            .append('"');
                    xml.append(expression(flow).isEmpty() ? "/>\n" : ">" + expression(flow) + "</sequenceFlow>\n");
                }
            }
            xml.append("  </process>\n");
        }

        xml.append("  <bpmndi:BPMNDiagram id=\"").append(id).append("-diagram\">\n");
        xml.append("    <bpmndi:BPMNPlane id=\"").append(id).append("-plane\" bpmnElement=\"").append(id)
                .append("-collaboration\">\n");
        for (BpmnPool pool : process.pools()) {
            shape(xml, pool.id(), " isHorizontal=\"true\"" + (pool.closed() ? " isExpanded=\"false\"" : ""), layout);
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnLane lane : pool.lanes()) {
                shape(xml, lane.id(), " isHorizontal=\"true\"", layout);
            }
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnStep step : pool.allSteps()) {
                boolean closedSubProcess = step.kind() == BpmnStepKind.SUBPROCESS && step.link() == null;
                shape(xml, step.id(), closedSubProcess ? " isExpanded=\"false\"" : "", layout);
            }
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnSequenceFlow flow : step.then()) {
                    edge(xml, flow.idFrom(step.id()), BpmnFlowEnds.of(step.id(), flow), layout);
                }
            }
        }
        for (BpmnPool pool : process.pools()) {
            for (BpmnMessageFlow flow : pool.sends()) {
                edge(xml, flow.idFrom(pool.id()), BpmnFlowEnds.of(pool.id(), flow), layout);
            }
            for (BpmnStep step : pool.allSteps()) {
                for (BpmnMessageFlow flow : step.sends()) {
                    edge(xml, flow.idFrom(step.id()), BpmnFlowEnds.of(step.id(), flow), layout);
                }
            }
        }
        xml.append("    </bpmndi:BPMNPlane>\n");
        xml.append("  </bpmndi:BPMNDiagram>\n");
        xml.append("</definitions>\n");
        return xml.toString();
    }

    /** The identifier of the process a participant refers to; null when it refers to none. */
    private static String processOf(BpmnPool pool, String diagram) {
        if (pool.link() != null) {
            return pool.link().identifier();
        }
        if (pool.main()) {
            return diagram;
        }
        return pool.closed() ? null : BpmnIds.ofPoolProcess(diagram, pool.id());
    }

    private static void named(StringBuilder xml, String name) {
        if (!name.isEmpty()) {
            xml.append(" name=\"").append(escape(name)).append('"');
        }
    }

    private static void messageFlow(StringBuilder xml, String source, BpmnMessageFlow flow) {
        xml.append("    <messageFlow id=\"").append(flow.idFrom(source)).append('"');
        named(xml, flow.name());
        xml.append(" sourceRef=\"").append(source).append("\" targetRef=\"").append(flow.target()).append("\"/>\n");
    }

    private static void step(StringBuilder xml, BpmnStep step) {
        boolean call = step.kind() == BpmnStepKind.SUBPROCESS && step.link() != null;
        String element = call ? "callActivity" : step.kind().element();
        xml.append("    <").append(element).append(" id=\"").append(step.id()).append('"');
        named(xml, step.name());
        if (call && step.link().identifier() != null) {
            xml.append(" calledElement=\"").append(step.link().identifier()).append('"');
        }
        for (BpmnSequenceFlow flow : step.then()) {
            if (flow.otherwise()) {
                xml.append(" default=\"").append(flow.idFrom(step.id())).append('"');
                break;
            }
        }
        if (step.kind().message()) {
            xml.append("><messageEventDefinition/></").append(element).append(">\n");
        } else {
            xml.append("/>\n");
        }
    }

    private static void shape(StringBuilder xml, String id, String attributes, BpmnLayout layout) {
        BpmnShape shape = layout.shapes().get(id);
        if (shape == null) {
            return;
        }
        xml.append("      <bpmndi:BPMNShape id=\"").append(id).append("-di\" bpmnElement=\"").append(id).append('"')
                .append(attributes).append('>');
        bounds(xml, shape.bounds());
        label(xml, shape.label());
        xml.append("</bpmndi:BPMNShape>\n");
    }

    private static void edge(StringBuilder xml, String id, BpmnFlowEnds ends, BpmnLayout layout) {
        BpmnPath path = layout.flows().get(ends);
        if (path == null) {
            return;
        }
        xml.append("      <bpmndi:BPMNEdge id=\"").append(id).append("-di\" bpmnElement=\"").append(id).append("\">");
        for (BpmnPoint point : path.points()) {
            xml.append("<di:waypoint x=\"").append(BpmnNumbers.text(point.x())).append("\" y=\"")
                    .append(BpmnNumbers.text(point.y())).append("\"/>");
        }
        label(xml, path.label());
        xml.append("</bpmndi:BPMNEdge>\n");
    }

    private static void label(StringBuilder xml, BpmnBounds label) {
        if (label != null) {
            xml.append("<bpmndi:BPMNLabel>");
            bounds(xml, label);
            xml.append("</bpmndi:BPMNLabel>");
        }
    }

    private static void bounds(StringBuilder xml, BpmnBounds bounds) {
        xml.append("<dc:Bounds x=\"").append(BpmnNumbers.text(bounds.x())).append("\" y=\"")
                .append(BpmnNumbers.text(bounds.y())).append("\" width=\"").append(BpmnNumbers.text(bounds.width()))
                .append("\" height=\"").append(BpmnNumbers.text(bounds.height())).append("\"/>");
    }

    private static String escape(String words) {
        StringBuilder text = new StringBuilder(words.length() + 16);
        for (int i = 0; i < words.length(); i++) {
            char c = words.charAt(i);
            switch (c) {
                case '&' -> text.append("&amp;");
                case '<' -> text.append("&lt;");
                case '>' -> text.append("&gt;");
                case '"' -> text.append("&quot;");
                case '\n' -> text.append("&#10;");
                case '\r' -> text.append("&#13;");
                case '\t' -> text.append("&#9;");
                default -> text.append(c);
            }
        }
        return text.toString();
    }
}
