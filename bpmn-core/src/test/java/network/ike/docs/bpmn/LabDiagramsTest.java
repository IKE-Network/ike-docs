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
import network.ike.docs.figure.FigureSvg;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The first five diagrams, which were drawn as BPMN files before there was a text form
 * (IKE-Network/ike-issues#1518), and their drawing as figures (IKE-Network/ike-issues#1519). They are in another repository, {@code ike-lab-documents}, and are
 * not copied here. The tests run where that repository is checked out beside this one, or where
 * the system property {@code bpmn.lab.diagrams} names the folder of the files, and are passed over
 * elsewhere.
 */
class LabDiagramsTest {

    private static final String FOLDER = "ike-lab-documents/topics/src/docs/asciidoc/network.ike.lab/ikm/images";
    private static final List<String> FILES = List.of("ikm-bpmn-symptom-surveillance.bpmn",
            "ikm-bpmn-patient-journey.bpmn", "ikm-bpmn-scenario-1-terminology.bpmn",
            "ikm-bpmn-scenario-1-diagnosis.bpmn", "ikm-bpmn-scenario-1-history.bpmn");
    private static final Pattern NAMESPACE = Pattern.compile("targetNamespace=\"([^\"]*)\"");
    private static final Pattern LINK = Pattern.compile("<a href=\"([^\"]*)\"");

    /** The five files by name, or an empty map where they are not to be had. */
    private static Map<String, String> files() throws IOException {
        Path folder = null;
        String named = System.getProperty("bpmn.lab.diagrams");
        if (named != null && !named.isBlank()) {
            folder = Path.of(named);
        } else {
            for (Path above = Path.of("").toAbsolutePath(); above != null && folder == null; above = above.getParent()) {
                if (Files.isDirectory(above.resolve(FOLDER))) {
                    folder = above.resolve(FOLDER);
                }
            }
        }
        Map<String, String> files = new LinkedHashMap<>();
        if (folder == null) {
            return files;
        }
        for (String name : FILES) {
            Path file = folder.resolve(name);
            if (!Files.isRegularFile(file)) {
                return Map.of();
            }
            files.put(name, Files.readString(file, StandardCharsets.UTF_8));
        }
        return files;
    }

    private static BpmnDiagram read(String name, String xml) {
        BpmnXml.Read read = BpmnXml.read(xml, BpmnXml.camelKey("ikm-bpmn-"));
        assertEquals(List.of(), read.problems(), name + ": the file has something the diagram does not keep");
        assertEquals(List.of(), read.diagram().problems(), name);
        return read.diagram();
    }

    @Test
    void theFiveFilesAreReadWithAllTheirPoolsAndFlows() throws IOException {
        Map<String, String> files = files();
        assumeTrue(!files.isEmpty(), "the five diagrams of ike-lab-documents are not here");

        int pools = 0;
        int messageFlows = 0;
        int sequenceFlows = 0;
        int steps = 0;
        int lanes = 0;
        for (Map.Entry<String, String> file : files.entrySet()) {
            Fixtures.Census census = Fixtures.Census.of(read(file.getKey(), file.getValue()));
            pools += census.pools();
            messageFlows += census.messageFlows();
            sequenceFlows += census.sequenceFlows();
            steps += census.steps();
            lanes += census.lanes();
        }
        assertEquals(22, pools, "participants");
        assertEquals(27, messageFlows, "message flows");
        assertEquals(43, sequenceFlows, "sequence flows");
        assertEquals(2, lanes, "lanes");
        assertEquals(17 + 6 + 5 + 2 + 1 + 6 + 7 + 7 + 5 + 2, steps, "steps: tasks of five kinds, sub-processes, "
                + "start, end and intermediate events, gateways");
    }

    @Test
    void textWrittenFromEachIsReadBackEqualAndWrittenAgainTheSame() throws IOException {
        Map<String, String> files = files();
        assumeTrue(!files.isEmpty(), "the five diagrams of ike-lab-documents are not here");

        for (Map.Entry<String, String> file : files.entrySet()) {
            BpmnDiagram diagram = read(file.getKey(), file.getValue());
            String text = BpmnText.write(diagram);
            BpmnText.Parsed parsed = BpmnText.read(text);

            assertEquals(List.of(), parsed.problems(), file.getKey());
            assertEquals(diagram, parsed.diagram(), file.getKey());
            assertEquals(text, BpmnText.write(parsed.diagram()), file.getKey());
        }
    }

    @Test
    void xmlWrittenFromTheTextSaysWhatTheFileSays() throws IOException {
        Map<String, String> files = files();
        assumeTrue(!files.isEmpty(), "the five diagrams of ike-lab-documents are not here");

        for (Map.Entry<String, String> file : files.entrySet()) {
            String source = file.getValue();
            String text = BpmnText.write(read(file.getKey(), source));
            // the text has no place for the file's target namespace, so the writer is given it
            Matcher namespace = NAMESPACE.matcher(source);
            String written = BpmnXml.write(Fixtures.sound(text),
                    namespace.find() ? namespace.group(1) : BpmnXml.DEFAULT_TARGET_NAMESPACE);

            assertEquals(XmlFacts.text(source), XmlFacts.text(written), file.getKey());
        }
    }

    /** Each of the five is drawn with all its parts, and with a link for each pool that names a process. */
    @Test
    void eachIsDrawnWithAllItsPartsAndItsLinks() throws IOException {
        Map<String, String> files = files();
        assumeTrue(!files.isEmpty(), "the five diagrams of ike-lab-documents are not here");

        int links = 0;
        for (Map.Entry<String, String> file : files.entrySet()) {
            BpmnDiagram diagram = Fixtures.sound(BpmnText.write(read(file.getKey(), file.getValue())));
            Fixtures.Census census = Fixtures.Census.of(diagram);
            Figure figure = BpmnFigures.figure(diagram);
            String svg = FigureSvg.write(figure);

            assertEquals(census.pools(), count(figure, "bpmn-pool"), file.getKey());
            assertEquals(census.lanes(), count(figure, "bpmn-lane"), file.getKey());
            assertEquals(census.sequenceFlows(), count(figure, "bpmn-sequence-flow"), file.getKey());
            assertEquals(census.sequenceFlows(), count(figure, "bpmn-sequence-flow-end"), file.getKey());
            assertEquals(census.messageFlows(), count(figure, "bpmn-message-flow"), file.getKey());
            assertEquals(census.messageFlows(), count(figure, "bpmn-message-flow-end"), file.getKey());
            int shapes = count(figure, "bpmn-activity") + count(figure, "bpmn-gateway")
                    + (int) figure.marks().stream().filter(mark -> mark.role().equals("bpmn-event")
                    && mark instanceof Figure.Circle circle && circle.fill() != null).count();
            assertEquals(census.steps(), shapes, file.getKey() + ": tasks, gateways and events");

            Set<String> named = new TreeSet<>();
            for (BpmnPool pool : diagram.process().pools()) {
                if (pool.link() != null) {
                    named.add("#" + pool.link().identifier());
                }
            }
            Set<String> drawn = new TreeSet<>();
            Matcher link = LINK.matcher(svg);
            while (link.find()) {
                drawn.add(link.group(1));
            }
            assertEquals(named, drawn, file.getKey() + ": the links of the drawing");
            links += drawn.size();
        }
        assertEquals(8, links, "the links of the five drawings that the files had before");
    }

    private static int count(Figure figure, String role) {
        return (int) figure.marks().stream().filter(mark -> mark.role().equals(role)).count();
    }
}
