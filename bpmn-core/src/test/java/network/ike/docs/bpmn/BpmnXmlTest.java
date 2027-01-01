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

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** BPMN XML: what the writer gives from a text, what the reader takes from a file, and what it says it does not keep. */
class BpmnXmlTest {

    private static final UnaryOperator<String> KEY = BpmnXml.camelKey("");
    private static final String NAMESPACE = "https://example.org/bpmn/library";

    @Test
    void xmlWrittenFromTheTextSaysWhatTheHandMadeFileSays() {
        BpmnDiagram diagram = Fixtures.sound(Fixtures.text());

        assertEquals(XmlFacts.text(Fixtures.xml()), XmlFacts.text(BpmnXml.write(diagram, NAMESPACE)));
    }

    @Test
    void theHandMadeFileIsReadWithNothingLeftOut() {
        BpmnXml.Read read = BpmnXml.read(Fixtures.xml(), KEY);

        assertEquals(List.of(), read.problems());
        assertEquals(List.of(), read.diagram().problems());
        assertEquals(new Fixtures.Census(4, 2, 20, 19, 6), Fixtures.Census.of(read.diagram()));
        assertEquals(XmlFacts.text(Fixtures.xml()), XmlFacts.text(BpmnXml.write(read.diagram(), NAMESPACE)));
    }

    @Test
    void aFileGivesTheDiagramOfTheTextButForWhatXmlHasNoPlaceFor() {
        BpmnDiagram fromText = Fixtures.sound(Fixtures.text());
        BpmnDiagram fromXml = BpmnXml.read(Fixtures.xml(), KEY).diagram();

        // the layout is all there, and so is every step and flow; a file has no concept of a step, and no key or
        // label of a link, so those are made by the rule or absent
        assertEquals(fromText.layout(), fromXml.layout());
        assertEquals(fromText.process().concept(), fromXml.process().concept());
        assertNull(fromXml.step("fee").concept());
        assertEquals(new BpmnConcept("Shelving", "", "shelving"), fromXml.step("shelve").link());
        assertEquals(new BpmnConcept("Catalogue", "", "catalogue"), fromXml.process().pools().get(2).link());
        assertEquals(fromText.step("valid").then(), fromXml.step("valid").then());
        assertEquals(fromText.step("back").sends(), fromXml.step("back").sends());
        assertEquals(fromText.step("asked"), fromXml.step("asked"));
        assertEquals(BpmnText.write(fromText).replace("        concept = k:LateFee[Late fee]\n", "")
                .replace("k:Catalogue[Catalogue search]", "k:Catalogue[]"), BpmnText.write(fromXml));
    }

    @Test
    void aDiagramWrittenAndReadBackIsEqual() {
        BpmnDiagram fromXml = BpmnXml.read(Fixtures.xml(), KEY).diagram();
        BpmnXml.Read again = BpmnXml.read(BpmnXml.write(fromXml), KEY);

        assertEquals(List.of(), again.problems());
        assertEquals(fromXml, again.diagram());
    }

    @Test
    void namesAreWrittenSoThatXmlKeepsThem() {
        BpmnDiagram diagram = Fixtures.sound("""
                process: k:Odd[R&D <"quoted">] @id=odd
                  main pool a: A & B
                    task t: 1 +
                      <Ask> "why"  & wait
                      then u when "a < b & c"
                    task u:
                layout:
                  a at 0,0 size 400x120
                  t at 10,18
                  u at 200,18
                  t then u: 120,60 200,60
                """);
        String xml = BpmnXml.write(diagram);

        assertTrue(xml.contains("name=\"1&#10;&lt;Ask&gt; &quot;why&quot;  &amp; wait\""), xml);
        BpmnXml.Read read = BpmnXml.read(xml, KEY);
        assertEquals(List.of(), read.problems());
        assertEquals(diagram, read.diagram());
    }

    @Test
    void theConditionOfAFlowIsItsNameAndItsExpression() {
        String xml = BpmnXml.write(Fixtures.sound(Fixtures.text()));

        assertTrue(xml.contains("<sequenceFlow id=\"s-valid-fork\" name=\"valid\" sourceRef=\"valid\" targetRef=\"fork\">"
                + "<conditionExpression xsi:type=\"tFormalExpression\">valid</conditionExpression></sequenceFlow>"), xml);
        assertTrue(xml.contains("<exclusiveGateway id=\"valid\" name=\"Card valid?\" default=\"s-valid-refuse\"/>"), xml);
        assertTrue(xml.contains("<callActivity id=\"shelve\" name=\"Shelve the book\" calledElement=\"shelving\"/>"), xml);
        assertTrue(xml.contains("<messageFlow id=\"return-flow\" name=\"The book\" sourceRef=\"back\" targetRef=\"wait\"/>"),
                xml);
        assertTrue(xml.contains("<participant id=\"supplier\" name=\"Supplier\"/>"), xml);
    }

    @Test
    void aFlowNamedOnlyByItsNameIsReadAsItsCondition() {
        String xml = wrap("""
                <startEvent id="a"/><exclusiveGateway id="g" default="other"/><task id="b"/><task id="c"/>
                <sequenceFlow id="s-a-g" sourceRef="a" targetRef="g"/>
                <sequenceFlow id="s-g-b" name="yes" sourceRef="g" targetRef="b"/>
                <sequenceFlow id="other" sourceRef="g" targetRef="c"/>
                """, "");
        BpmnXml.Read read = BpmnXml.read(xml, KEY);

        assertEquals(List.of("the file has no drawing, so nothing has a place"), messages(read));
        assertEquals(List.of(new BpmnSequenceFlow(null, "b", "yes", false), new BpmnSequenceFlow("other", "c", "", true)),
                read.diagram().step("g").then());
    }

    @Test
    void saysWhatAFileHasThatIsNotKept() {
        String xml = wrap("""
                <startEvent id="a"><outgoing>s-a-b</outgoing></startEvent>
                <serviceTask id="b" name="Call a service"/>
                <task id="c"><documentation>why</documentation></task>
                <boundaryEvent id="late" attachedToRef="c"><timerEventDefinition/></boundaryEvent>
                <subProcess id="open"><task id="inside"/></subProcess>
                <sequenceFlow id="s-a-b" sourceRef="a" targetRef="b"/>
                <sequenceFlow id="s-a-c" sourceRef="a" targetRef="c"/>
                """, """
                <bpmndi:BPMNShape id="b-di" bpmnElement="b"><dc:Bounds x="1" y="2" width="3" height="4"/></bpmndi:BPMNShape>
                <bpmndi:BPMNEdge id="s-a-b-di" bpmnElement="s-a-b"><di:waypoint x="1" y="2"/></bpmndi:BPMNEdge>
                """);
        BpmnXml.Read read = BpmnXml.read(xml, KEY);

        assertNotNull(read.diagram());
        assertEquals(List.of(
                "the serviceTask b is not in the first set of elements, and is not read",
                "the documentation of c is not kept",
                "the timerEventDefinition of late is not kept",
                "the boundaryEvent late is not in the first set of elements, and is not read",
                "the sub-process open is drawn open in the file; it is read closed, and what is inside it is not read",
                "the sequence flow s-a-b from a to b has an end that was not read, and is not kept",
                "the shape of b, which was not read, is not kept",
                "the edge of s-a-b, which was not read, is not kept"), messages(read));
        assertEquals(new Fixtures.Census(1, 0, 3, 1, 0), Fixtures.Census.of(read.diagram()));
    }

    @Test
    void anIdentifierTheRuleWouldNotMakeIsKeptOnlyOnAFlow() {
        String xml = """
                <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" id="Definitions_1" name="Some file">
                  <collaboration id="Collaboration_1">
                    <participant id="Participant_1" name="One" processRef="Process_1"/>
                    <participant id="Participant_2" name="Two" processRef="Process_2"/>
                    <messageFlow id="Flow_9" sourceRef="Activity_1" targetRef="Participant_2"/>
                  </collaboration>
                  <process id="Process_1" name="Main work"><task id="Activity_1"/></process>
                  <process id="Process_2" name="Second"><task id="Activity_2"/></process>
                </definitions>
                """;
        BpmnXml.Read read = BpmnXml.read(xml, KEY);

        assertEquals(List.of(
                "the name of the definitions, \"Some file\", is not kept; the diagram has the name of its process, "
                        + "\"Main work\"",
                "the identifier Process_2 of the process of pool Participant_2 is not kept; it is written "
                        + "Process_1-Participant_2",
                "the name \"Second\" of the process of pool Participant_2 is not kept; it is written with the pool's "
                        + "name",
                "the file has no drawing, so nothing has a place"), messages(read));
        assertEquals(new BpmnConcept("Process1", "Main work", "Process_1"), read.diagram().process().concept());
        assertEquals(List.of(new BpmnMessageFlow("Flow_9", "Participant_2", "")),
                read.diagram().step("Activity_1").sends());
    }

    @Test
    void aFileThatIsNoDiagramHasNone() {
        assertNull(BpmnXml.read("not xml", KEY).diagram());
        assertNull(BpmnXml.read("<other/>", KEY).diagram());
        assertEquals(List.of("the file has no collaboration; a process drawn with no pool is not read"),
                messages(BpmnXml.read("<definitions xmlns=\"" + BpmnXml.MODEL + "\" id=\"x-definitions\">"
                        + "<process id=\"x\"><task id=\"t\"/></process></definitions>", KEY)).subList(0, 1));
        BpmnXml.Read withDoctype = BpmnXml.read("<!DOCTYPE definitions [<!ENTITY e SYSTEM \"file:///etc/hosts\">]>"
                + "<definitions xmlns=\"" + BpmnXml.MODEL + "\" id=\"x\">&e;</definitions>", KEY);
        assertNull(withDoctype.diagram(), "a file with a document type is refused");
    }

    @Test
    void twoFlowsBetweenTheSameEndsGoToXmlAndBack() {
        BpmnDiagram diagram = Fixtures.sound("""
                process: k:Twins[Twins] @id=twins
                  main pool a: A
                    exclusive g:
                      then t when "one way"
                      then t @id=other-way when "another way"
                    task t:
                layout:
                  a at 0,0 size 400x120
                  g at 10,35
                  t at 200,18
                  g then t: 60,60 200,60
                  g then t @id=other-way: 35,85 35,100 200,100
                """);
        String xml = BpmnXml.write(diagram);

        assertTrue(xml.contains("<sequenceFlow id=\"s-g-t\" name=\"one way\""), xml);
        assertTrue(xml.contains("<sequenceFlow id=\"other-way\" name=\"another way\""), xml);
        assertTrue(xml.contains("<bpmndi:BPMNEdge id=\"other-way-di\" bpmnElement=\"other-way\"><di:waypoint x=\"35\" y=\"85\"/>"),
                xml);
        BpmnXml.Read read = BpmnXml.read(xml, KEY);
        assertEquals(List.of(), read.problems());
        assertEquals(diagram, read.diagram());
    }

    @Test
    void aPlaceThatIsNoneIsSaidAndNotKept() {
        String xml = wrap("<task id=\"a\"/><task id=\"b\"/><sequenceFlow id=\"s-a-b\" sourceRef=\"a\" targetRef=\"b\"/>",
                """
                <bpmndi:BPMNShape id="p-di" bpmnElement="p"><dc:Bounds x="0" y="0" width="300" height="100"/></bpmndi:BPMNShape>
                <bpmndi:BPMNShape id="a-di" bpmnElement="a"><dc:Bounds x="1" y="2" width="-3" height="4"/></bpmndi:BPMNShape>
                <bpmndi:BPMNShape id="b-di" bpmnElement="b"><dc:Bounds x="1" y="wide" width="3" height="4"/></bpmndi:BPMNShape>
                <bpmndi:BPMNEdge id="s-a-b-di" bpmnElement="s-a-b"><di:waypoint x="1"/><di:waypoint x="1" y="2"/></bpmndi:BPMNEdge>
                """);
        BpmnXml.Read read = BpmnXml.read(xml, KEY);

        assertEquals(List.of("the shape of a has no bounds that can be used, and is not kept",
                "the shape of b has no bounds that can be used, and is not kept",
                "the edge of s-a-b has a point that cannot be used, and is not kept"), messages(read));
        assertEquals(1, read.diagram().layout().shapes().size());
        assertEquals(List.of(new BpmnFault.NotPlaced("a"), new BpmnFault.NotPlaced("b"),
                        new BpmnFault.NotDrawn(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "a", "b", null))),
                read.diagram().problems().stream().map(BpmnProblem::fault).toList());
    }

    @Test
    void theComparisonOfTwoFilesSeesAChangedPlaceReferenceOrElement() {
        String xml = Fixtures.xml();
        String facts = XmlFacts.text(xml);

        assertEquals(229, XmlFacts.of(xml).size(), "one fact for each element of the file");
        assertEquals(facts, XmlFacts.text(xml.replace("bpmn:", "x:").replace(":bpmn=", ":x=").replace("\n", " ")),
                "another prefix and other white space say the same");
        assertTrue(!facts.equals(XmlFacts.text(xml.replace("y=\"372.5\"/><di:waypoint x=\"795\"", "y=\"372\"/><di:waypoint x=\"795\""))),
                "a moved point");
        assertTrue(!facts.equals(XmlFacts.text(xml.replace("targetRef=\"wait\"/>", "targetRef=\"reader\"/>"))), "another end");
        assertTrue(!facts.equals(XmlFacts.text(xml.replace("<bpmn:messageEventDefinition/>", ""))), "a lost message");
        assertTrue(!facts.equals(XmlFacts.text(xml.replace(
                "<di:waypoint x=\"335\" y=\"105\"/><di:waypoint x=\"335\" y=\"305\"/>",
                "<di:waypoint x=\"335\" y=\"305\"/><di:waypoint x=\"335\" y=\"105\"/>"))), "points in another order");
        assertTrue(!facts.equals(XmlFacts.text(xml.replace(" isExpanded=\"false\"", ""))), "a lost attribute");
    }

    @Test
    void theRuleNamesAConceptFromAnIdentifier() {
        assertEquals("SymptomSurveillance", BpmnXml.camelKey("ikm-bpmn-").apply("ikm-bpmn-symptom-surveillance"));
        assertEquals("BookLoan", KEY.apply("book-loan"));
        assertEquals("Process1", KEY.apply("Process_1"));
        assertEquals("OtherThing", BpmnXml.camelKey("ikm-bpmn-").apply("other.thing"));
    }

    private static List<String> messages(BpmnXml.Read read) {
        return read.problems().stream().map(BpmnProblem::toString).toList();
    }

    /** A file with one pool, whose process holds the given elements, and the given shapes and edges if any. */
    private static String wrap(String process, String drawing) {
        return "<definitions xmlns=\"" + BpmnXml.MODEL + "\" xmlns:bpmndi=\"" + BpmnXml.BPMNDI + "\" xmlns:dc=\""
                + BpmnXml.DC + "\" xmlns:di=\"" + BpmnXml.DI + "\" id=\"w-definitions\">"
                + "<collaboration id=\"w-collaboration\"><participant id=\"p\" processRef=\"w\"/></collaboration>"
                + "<process id=\"w\">" + process + "</process>"
                + (drawing.isEmpty() ? "" : "<bpmndi:BPMNDiagram id=\"w-diagram\"><bpmndi:BPMNPlane id=\"w-plane\" "
                + "bpmnElement=\"w-collaboration\">" + drawing + "</bpmndi:BPMNPlane></bpmndi:BPMNDiagram>")
                + "</definitions>";
    }

    @Test
    void whatAKernelReadsIsAnExpressionInALanguageOfItsOwn() {
        BpmnDiagram diagram = Fixtures.sound(Fixtures.REVIEW);
        String xml = BpmnXml.write(diagram);

        assertTrue(xml.contains("<sequenceFlow id=\"s-check-accepted\" name=\"Accept\" sourceRef=\"check\" "
                + "targetRef=\"accepted\"><conditionExpression xsi:type=\"tFormalExpression\" "
                + "language=\"https://ike.network/bpmn/condition\">chosen</conditionExpression></sequenceFlow>"), xml);
        assertTrue(xml.contains("<sequenceFlow id=\"s-check-again\" name=\"Send back\" sourceRef=\"check\" "
                + "targetRef=\"again\"/>"), xml);

        BpmnXml.Read read = BpmnXml.read(xml, KEY);
        assertEquals(List.of(), read.problems());
        for (String step : List.of("draft", "check", "again")) {
            assertEquals(diagram.step(step).then(), read.diagram().step(step).then());
        }
    }

    @Test
    void aConditionThatIsNoneOfOursAndOneOfADefaultFlowAreSaid() {
        String xml = BpmnXml.write(Fixtures.sound(Fixtures.REVIEW));
        BpmnXml.Read read = BpmnXml.read(xml.replace(">chosen<", ">maybe<")
                .replace("default=\"s-again-stopped\"", "default=\"s-again-draft\""), KEY);

        assertEquals(List.of("the condition of the sequence flow s-check-accepted is not kept: \"maybe\" is not a "
                        + "condition that a program can check. After if stands chosen, or step done fewer than number times.",
                "the condition \"draft done fewer than 3 times\" of the default flow s-again-draft is not kept"),
                messages(read));
        assertEquals(new BpmnSequenceFlow(null, "accepted", "Accept", false), read.diagram().step("check").then().get(0));
        assertEquals(new BpmnSequenceFlow(null, "draft", "fewer than three drafts", true),
                read.diagram().step("again").then().get(0));
    }
}
