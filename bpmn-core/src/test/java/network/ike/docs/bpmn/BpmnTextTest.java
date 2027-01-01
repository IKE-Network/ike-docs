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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The text of a block: what the reader takes, what the writer gives, and what the reader says is wrong. */
class BpmnTextTest {

    // ------------------------------------------------------------ the whole first set

    @Test
    void readsEveryElementOfTheFirstSet() {
        BpmnDiagram diagram = Fixtures.sound(Fixtures.text());

        assertEquals(new BpmnConcept("BookLoan", "Book loan", "book-loan"), diagram.process().concept());
        assertEquals(new Fixtures.Census(4, 2, 20, 19, 6), Fixtures.Census.of(diagram));
        List<BpmnStepKind> kinds = new ArrayList<>();
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                kinds.add(step.kind());
            }
        }
        for (BpmnStepKind kind : BpmnStepKind.values()) {
            assertTrue(kinds.contains(kind), "the diagram of the tests has no " + kind.words());
        }
    }

    @Test
    void readsNamesFlowsAndProperties() {
        BpmnDiagram diagram = Fixtures.sound(Fixtures.text());

        assertEquals("Request\narrives", diagram.step("asked").name());
        assertEquals("4  Work out the fee", diagram.step("fee").name());
        assertEquals("", diagram.step("fork").name());
        assertEquals(new BpmnConcept("LateFee", "Late fee", null), diagram.step("fee").concept());
        assertEquals(new BpmnConcept("Shelving", "", "shelving"), diagram.step("shelve").link());
        assertEquals(List.of(new BpmnSequenceFlow(null, "fork", "valid", false),
                new BpmnSequenceFlow(null, "refuse", "", true)), diagram.step("valid").then());
        assertEquals(List.of(new BpmnMessageFlow("return-flow", "wait", "The book")), diagram.step("back").sends());
        assertEquals(List.of(BpmnMessageFlow.to("reader")), diagram.step("done").sends());

        BpmnPool library = diagram.process().pools().get(0);
        BpmnPool catalogue = diagram.process().pools().get(2);
        BpmnPool supplier = diagram.process().pools().get(3);
        assertTrue(library.main());
        assertEquals(List.of("desk", "stacks"), library.lanes().stream().map(BpmnLane::id).toList());
        assertEquals(new BpmnConcept("Catalogue", "Catalogue search", "catalogue"), catalogue.link());
        assertEquals(List.of(new BpmnMessageFlow(null, "check", "Reader record")), catalogue.sends());
        assertTrue(supplier.closed());
        assertNull(supplier.link());
    }

    @Test
    void readsEveryPosition() {
        BpmnLayout layout = Fixtures.sound(Fixtures.text()).layout();

        assertEquals(26, layout.shapes().size());
        assertEquals(25, layout.flows().size());
        assertEquals(new BpmnShape(new BpmnBounds(0, -100, 400, 60), null), layout.shapes().get("catalogue"));
        assertEquals(new BpmnShape(new BpmnBounds(160, 38, 110, 84), null), layout.shapes().get("check"),
                "a task with no size has the usual one");
        assertEquals(new BpmnShape(new BpmnBounds(760, 30, 130, 100), null), layout.shapes().get("fee"));
        assertEquals(new BpmnShape(new BpmnBounds(80, 62, 36, 36), new BpmnBounds(58, 102, 80, 28)),
                layout.shapes().get("asked"));
        assertEquals(new BpmnShape(new BpmnBounds(640, 330.5, 110, 84), null), layout.shapes().get("log"));
        assertEquals(new BpmnPath(List.of(new BpmnPoint(335, 105), new BpmnPoint(335, 305), new BpmnPoint(400, 305)),
                        new BpmnBounds(340, 190, 30, 14)),
                layout.flows().get(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "valid", "fork", null)));
        assertEquals(4, layout.flows().get(new BpmnFlowEnds(BpmnFlowKind.MESSAGE, "back", "wait", "return-flow"))
                .points().size());
    }

    // ------------------------------------------------------------ round trips

    @Test
    void theTextOfTheTestsIsWrittenBackByteForByte() {
        String text = Fixtures.text();
        assertEquals(text, BpmnText.write(Fixtures.sound(text)));
    }

    @Test
    void textWrittenFromAModelReadsBackEqualAndWritesTheSameBytes() {
        BpmnDiagram model = awkward();
        assertEquals(List.of(), model.problems());

        String text = BpmnText.write(model);
        BpmnText.Parsed parsed = BpmnText.read(text);

        assertEquals(List.of(), parsed.problems(), text);
        assertEquals(model, parsed.diagram(), text);
        assertEquals(text, BpmnText.write(parsed.diagram()));
    }

    @Test
    void theOrderOfTheLayoutLinesDoesNotChangeTheDiagram() {
        String text = Fixtures.text();
        int start = text.indexOf(BpmnText.LAYOUT + "\n") + BpmnText.LAYOUT.length() + 1;
        List<String> lines = new ArrayList<>(text.substring(start).lines().toList());
        Collections.shuffle(lines, new Random(1518));
        String shuffled = text.substring(0, start) + String.join("\n", lines) + "\n";

        assertFalse(shuffled.equals(text));
        BpmnDiagram diagram = Fixtures.sound(shuffled);
        assertEquals(Fixtures.sound(text), diagram);
        assertEquals(text, BpmnText.write(diagram));
    }

    @Test
    void theBlockLineAndItsFenceArePassedOverAndIndentationNeedOnlyNest() {
        String text = """
                [bpmn, id=small]
                ----
                process:   k:Small[Small] @id=small

                    main pool a:   Only pool
                            start go: Go
                                    then stop
                            end stop:
                layout:
                a at 0,0 size 300x120
                go at 40,42
                stop at 200,42
                go then stop: 76,60 200,60
                ----
                """;
        BpmnDiagram diagram = Fixtures.sound(text);

        assertEquals("Only pool", diagram.process().pools().get(0).name());
        assertEquals("""
                process: k:Small[Small] @id=small
                  main pool a: Only pool
                    start go: Go
                      then stop
                    end stop:
                layout:
                  a at 0,0 size 300x120
                  go at 40,42
                  stop at 200,42
                  go then stop: 76,60 200,60
                """, BpmnText.write(diagram));
    }

    @Test
    void aSizeIsWrittenOnlyWhenItIsNotTheUsualOne() {
        String text = BpmnText.write(awkward());
        assertTrue(text.contains("\n  a at 10,20\n"), text);
        assertTrue(text.contains("\n  b at 200.25,-20.5 size 36x40 label 190,30 60.5x14\n"), text);
        assertTrue(text.contains("\n  p at -5,-50 size 600x300\n"), text);
    }

    /**
     * A sound diagram with what is hard to write: line breaks, an empty line in a name, backslashes, quotation
     * marks, colons, plus signs at the end of a line and of a name, two flows between the same two ends, given
     * identifiers, and positions that are not whole numbers.
     */
    private static BpmnDiagram awkward() {
        BpmnStep a = new BpmnStep("a", BpmnStepKind.TASK, "1 +\nA: with \\n and \"quotes\"  twice\n\nVitamin C +", null,
                new BpmnConcept("Some.Key-1", "A label: with a colon", "an_id.1"),
                List.of(new BpmnSequenceFlow("first", "b", "said \"yes\" \\ or +\nmore \"", false),
                        new BpmnSequenceFlow("second", "b", "another way +", false),
                        new BpmnSequenceFlow(null, "b", "", false),
                        new BpmnSequenceFlow(null, "c", "", true)),
                List.of(new BpmnMessageFlow("to-other", "other", "a name: with a colon\nand a second line \\+"),
                        new BpmnMessageFlow(null, "x", "+")));
        BpmnStep b = BpmnStep.of(BpmnStepKind.EVENT, "b", "then what");
        BpmnStep c = new BpmnStep("c", BpmnStepKind.SUBPROCESS, "", new BpmnConcept("Other", "", "other-diagram"), null,
                List.of(), List.of());
        BpmnStep x = BpmnStep.of(BpmnStepKind.RECEIVE_TASK, "x", "sends to nobody\nlayout:\n----\n  then b");
        BpmnPool p = new BpmnPool("p", "process = not a property", true, null, new BpmnConcept("Party", "", null),
                List.of(new BpmnLane("l", "", List.of(a, b))), List.of(c), List.of());
        BpmnPool other = new BpmnPool("other", "", false, new BpmnConcept("Else", "Else where", "else"), null,
                List.of(), List.of(), List.of(new BpmnMessageFlow(null, "p", "")));
        BpmnPool q = new BpmnPool("q", "Q", false, null, null, List.of(), List.of(x), List.of());

        Map<String, BpmnShape> shapes = new LinkedHashMap<>();
        shapes.put("x", new BpmnShape(new BpmnBounds(0, 500, 110, 84), null));
        shapes.put("p", new BpmnShape(new BpmnBounds(-5, -50, 600, 300), null));
        shapes.put("l", new BpmnShape(new BpmnBounds(25, -50, 570, 300), null));
        shapes.put("other", new BpmnShape(new BpmnBounds(0, 300, 600, 60), null));
        shapes.put("q", new BpmnShape(new BpmnBounds(0, 400, 600, 200), null));
        shapes.put("a", new BpmnShape(new BpmnBounds(10, 20, 110, 84), null));
        shapes.put("b", new BpmnShape(new BpmnBounds(200.25, -20.5, 36, 40), new BpmnBounds(190, 30, 60.5, 14)));
        shapes.put("c", new BpmnShape(new BpmnBounds(300, 20, 110, 84), null));
        Map<BpmnFlowEnds, BpmnPath> flows = new LinkedHashMap<>();
        flows.put(new BpmnFlowEnds(BpmnFlowKind.MESSAGE, "other", "p", null),
                new BpmnPath(List.of(new BpmnPoint(300, 300), new BpmnPoint(300, 250)), null));
        flows.put(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "a", "b", "first"),
                new BpmnPath(List.of(new BpmnPoint(120, 62), new BpmnPoint(200.25, -0.125)),
                        new BpmnBounds(130, 10, 40, 14)));
        flows.put(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "a", "b", "second"),
                new BpmnPath(List.of(new BpmnPoint(120, 70), new BpmnPoint(200.25, 8)), null));
        flows.put(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "a", "b", null),
                new BpmnPath(List.of(new BpmnPoint(120, 80), new BpmnPoint(200.25, 16)), null));
        flows.put(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "a", "c", null),
                new BpmnPath(List.of(new BpmnPoint(65, 104), new BpmnPoint(65, 130), new BpmnPoint(355, 130),
                        new BpmnPoint(355, 104)), null));
        flows.put(new BpmnFlowEnds(BpmnFlowKind.MESSAGE, "a", "other", "to-other"),
                new BpmnPath(List.of(new BpmnPoint(30, 104), new BpmnPoint(30, 300)), null));
        flows.put(new BpmnFlowEnds(BpmnFlowKind.MESSAGE, "a", "x", null),
                new BpmnPath(List.of(new BpmnPoint(50, 104), new BpmnPoint(50, 500)), null));
        return new BpmnDiagram(new BpmnProcess(new BpmnConcept("Awkward", "An [awkward] one", "awkward"),
                List.of(p, other, q)), new BpmnLayout(shapes, flows));
    }

    // ------------------------------------------------------------ what is wrong

    private static final String SMALL = """
            process: k:Small[Small] @id=small
              main pool a: A
                start go: Go
                  then work
                task work: Work
                  then stop
                  sends to b
                end stop:
              pool b: B
            layout:
              a at 0,0 size 400x120
              b at 0,160 size 400x60
              go at 40,42
              work at 120,18
              stop at 300,42
              go then work: 76,60 120,60
              work then stop: 230,60 300,60
              work sends to b: 175,102 175,160
            """;

    private static List<String> problems(String text) {
        return BpmnText.read(text).problems().stream().map(BpmnProblem::toString).toList();
    }

    private static void assertProblem(String text, String expected) {
        List<String> problems = problems(text);
        assertTrue(problems.stream().anyMatch(problem -> problem.contains(expected)),
                "expected a problem with \"" + expected + "\" and got " + problems);
    }

    @Test
    void theSmallDiagramIsSound() {
        assertEquals(List.of(), problems(SMALL));
    }

    @Test
    void aProblemNamesItsLine() {
        assertEquals(List.of("line 4: The arrow from \u201cGo\u201d goes to a step that is not there: nowhere."),
                problems(SMALL.replace("      then work\n", "      then nowhere\n")
                        .replace("  go then work: 76,60 120,60\n", "")));
    }

    @Test
    void saysWhatIsWrongWithTheProcess() {
        assertProblem(SMALL.replace("task work:", "chore work:"), "line 5: \"chore\" is not a kind of step");
        assertProblem(SMALL.replace("end stop:", "end go:"), "The identifier go is used twice.");
        assertProblem(SMALL.replace("task work:", "task 9work:"), "line 5: \"9work\" is not an identifier");
        assertProblem(SMALL.replace("then stop", "then b"),
                "line 6: The arrow from \u201cWork\u201d to the pool \u201cB\u201d does not go to a step.");
        assertProblem(SMALL.replace("sends to b", "sends to stop"),
                "line 7: The message from \u201cWork\u201d to the end stop stays in one pool.");
        assertProblem(SMALL.replace("  pool b: B", "  main pool b: B"), "line 9: A process has one main pool, and the pool \u201cB\u201d is another.");
        assertProblem(SMALL.replace("      then stop\n", "      then stop\n      then stop\n"),
                "line 7: The arrow from \u201cWork\u201d to the end stop is written twice.");
        assertProblem(SMALL.replace("      then stop\n", "      then stop when \"x\" otherwise\n"),
                "The arrow to stop has both when and otherwise.");
        assertProblem(SMALL.replace("    end stop:", "\t    end stop:"), "line 8: This line is indented with a tab.");
        assertProblem(SMALL.replace("  pool b: B", "  pool b: B\n    process = k:Other[]"),
                "line 9: The pool \u201cB\u201d stands for another process. Name the block that shows that process with @id=");
        assertProblem(SMALL.replace("task work: Work", "task work: Work\n      process = k:Other[] @id=other"),
                "Only a pool or a sub-process can stand for another process, and \u201cWork\u201d is a task.");
        assertProblem(SMALL.replace("  pool b: B", "  pool b: B\n    then stop"),
                "line 10: A line that begins with then stands under a step");
        assertProblem(SMALL.replace("  pool b: B", "  swimming pool b: B"), "line 9: Directly under the process stand its pools");
    }

    @Test
    void aLineBreakInANameIsASpaceAndAPlusSignAtTheEndOfTheLine() {
        String text = SMALL.replace("    task work: Work\n", "    task work: 2 +\n      Do the +\n      + \n      work\n")
                .replace("      sends to b\n", "      sends to b: A parcel +\n        of two lines\n");
        BpmnDiagram diagram = Fixtures.sound(text);

        assertEquals("2\nDo the\n\nwork", diagram.step("work").name());
        assertEquals("A parcel\nof two lines", diagram.step("work").sends().get(0).name());
        assertEquals(List.of(BpmnSequenceFlow.to("stop")), diagram.step("work").then());
        String written = BpmnText.write(diagram);
        assertTrue(written.contains("""
                    task work: 2 +
                      Do the +
                      +
                      work
                      then stop
                      sends to b: A parcel +
                        of two lines
                """), written);
        assertEquals(diagram, Fixtures.sound(written));
    }

    @Test
    void aBackslashAndAQuotationMarkAreOrdinaryAndAPlusSignCanBeKept() {
        String text = SMALL.replace("task work: Work", "task work: C:\\notes \"new\" \\+")
                .replace("      then stop\n", "      then stop when \"the reader said \"yes\" \\n\"\n");
        BpmnDiagram diagram = Fixtures.sound(text);

        assertEquals("C:\\notes \"new\" +", diagram.step("work").name());
        assertEquals("the reader said \"yes\" \\n", diagram.step("work").then().get(0).condition());
        assertEquals(text, BpmnText.write(diagram));
    }

    @Test
    void aLineBreakWithNothingAfterItIsSaid() {
        assertProblem(SMALL.replace("  pool b: B\n", "  pool b: B +\n\n"), "line 9: This line ends with a plus sign");
        assertProblem(SMALL + "  b at 0,160 size 400x60 +", "line 19: This line ends with a plus sign");
    }

    @Test
    void twoFlowsBetweenTheSameEndsAreToldApartByTheirIdentifiers() {
        String text = SMALL.replace("      then stop\n", "      then stop when \"done\"\n      then stop @id=late when \"late\"\n")
                .replace("  work then stop: 230,60 300,60\n",
                        "  work then stop: 230,60 300,60\n  work then stop @id=late: 230,70 300,70\n");
        BpmnDiagram diagram = Fixtures.sound(text);

        assertEquals(List.of(new BpmnSequenceFlow(null, "stop", "done", false),
                new BpmnSequenceFlow("late", "stop", "late", false)), diagram.step("work").then());
        assertEquals(List.of(new BpmnPoint(230, 70), new BpmnPoint(300, 70)),
                diagram.layout().flows().get(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "work", "stop", "late")).points());
        assertEquals(text, BpmnText.write(diagram));

        // a flow that is alone between its ends needs no identifier on its line of the layout, even when it has one
        String alone = SMALL.replace("      then stop\n", "      then stop @id=only\n");
        assertEquals(alone, BpmnText.write(Fixtures.sound(alone)));
        assertEquals(Fixtures.sound(alone), Fixtures.sound(alone.replace("  work then stop:", "  work then stop @id=only:")));

        assertProblem(text.replace("then stop @id=late when", "then stop when"), "The arrow from \u201cWork\u201d to the end stop is written twice.");
        assertProblem(text.replace("  work then stop @id=late: 230,70 300,70\n", ""),
                "It needs a line under layout that begins with work then stop @id=late.");
        assertProblem(text.replace("then stop when \"done\"", "then stop @id=early when \"done\"")
                .replace("  work then stop: 230,60", "  work then stop: 230,60"),
                "line 18: The process has more than one line work then stop. Say which one this is with @id=");
    }

    @Test
    void aSequenceFlowDoesNotLeaveItsPool() {
        String text = SMALL.replace("  pool b: B\n", "  pool b: B\n    task far: Far\n")
                .replace("      then stop\n", "      then far\n");
        assertProblem(text, "line 6: The arrow from \u201cWork\u201d to \u201cFar\u201d goes into another pool.");
    }

    @Test
    void saysWhatIsWrongWithTheLayout() {
        assertProblem(SMALL.replace("  work at 120,18\n", ""), "line 5: \u201cWork\u201d has no place in the drawing.");
        assertProblem(SMALL.replace("  work then stop: 230,60 300,60\n", ""),
                "line 6: The arrow from \u201cWork\u201d to the end stop is not in the drawing.");
        assertProblem(SMALL.replace("  b at 0,160 size 400x60\n", "  b at 0,160\n"),
                "line 12: A pool and a lane need a size.");
        assertProblem(SMALL + "  ghost at 1,1\n", "line 19: The drawing has a place for a step that is not there: ghost.");
        assertProblem(SMALL + "  go then stop: 1,1 2,2\n", "line 19: The drawing has a line for an arrow that is not there: from \u201cGo\u201d to the end stop.");
        assertProblem(SMALL + "  go at 1,1\n", "line 19: There are two places for go under layout.");
        assertProblem(SMALL.replace("76,60 120,60", "76,60 120;60"), "line 16: The points of an arrow");
        assertProblem(SMALL.replace("76,60 120,60", "76,60"), "line 16: The arrow from \u201cGo\u201d to \u201cWork\u201d needs two points or more");
        assertProblem(SMALL.replace("  go at 40,42\n", "  go is at 40,42\n"), "line 13: A line under layout is written");
        assertProblem(SMALL + "layout:\n", "line 19: The text already has a layout part");
        assertProblem(SMALL.replace("size 400x60", "size -400x60"), "line 12: A line under layout is written");
    }

    @Test
    void aTextWithNoLayoutPartSaysSoOnce() {
        String text = SMALL.substring(0, SMALL.indexOf("layout:"));
        assertEquals(List.of("The text does not say where anything is drawn. That part begins with the line layout:"), problems(text));
        assertNotNull(BpmnText.read(text).diagram());
    }

    @Test
    void aTextWithNoProcessHasNoDiagram() {
        assertNull(BpmnText.read("").diagram());
        assertEquals(List.of("The text has no line that begins with process:."), problems(""));
        assertNull(BpmnText.read("pool a: A\n").diagram());
        assertProblem("pool a: A\n", "line 1: The text begins with the line process:");
        assertProblem("process: k:Small[Small]\n", "line 1: The process needs an identifier");
        assertProblem("process: Small\n", "line 1: After process: stands a concept");
        assertProblem("process: k:Sm]all[Small] @id=small\n", "line 1: After process: stands a concept");
    }

    @Test
    void aModelMadeInCodeIsCheckedTheSameWay() {
        BpmnPool pool = new BpmnPool("a", "A", true, null, null, List.of(),
                List.of(BpmnStep.of(BpmnStepKind.START, "go", "").withThen(List.of(BpmnSequenceFlow.to("gone")))),
                List.of());
        BpmnDiagram diagram = new BpmnDiagram(new BpmnProcess(new BpmnConcept("K", "", "k"), List.of(pool)), null);

        List<String> problems = diagram.problems().stream().map(BpmnProblem::toString).toList();
        assertTrue(problems.contains("The arrow from the start go goes to a step that is not there: gone."), problems.toString());
        assertTrue(problems.contains("The pool \u201cA\u201d has no place in the drawing. It needs a line under layout that begins with a at."), problems.toString());
    }

    // ------------------------------------------------------------ what a kernel reads

    @Test
    void readsWhatAKernelReadsApartFromTheWords() {
        BpmnDiagram diagram = Fixtures.sound(Fixtures.REVIEW);

        BpmnStep check = diagram.step("check");
        assertEquals(new BpmnConcept("DraftReview", "Draft review", null), check.request());
        assertEquals(new BpmnConcept("Deciding", "Deciding", null), check.concept());
        assertEquals(List.of(new BpmnSequenceFlow(null, "accepted", "Accept", false, new BpmnCondition.Chosen()),
                new BpmnSequenceFlow(null, "again", "Send back", true)), check.then());
        assertEquals(List.of(new BpmnSequenceFlow(null, "draft", "fewer than three drafts", false,
                        new BpmnCondition.DoneFewerTimes("draft", 3)),
                new BpmnSequenceFlow(null, "stopped", "", true)), diagram.step("again").then());
        assertEquals(Fixtures.REVIEW, BpmnText.write(diagram));
    }

    @Test
    void aConditionNeedsNoWordsAndWordsMayLookLikeOne() {
        BpmnStep work = Fixtures.sound(Fixtures.REVIEW
                .replace("when \"Accept\" if chosen", "if   chosen")
                .replace("otherwise \"Send back\"", "otherwise \"send \"it\" back if chosen\"")
                .replace("when \"fewer than three drafts\" if", "when \"a\" if chosen\" if")).step("check");
        assertEquals(new BpmnSequenceFlow(null, "accepted", "", false, new BpmnCondition.Chosen()), work.then().get(0));
        assertEquals("chosen", work.then().get(0).label());
        assertEquals(new BpmnSequenceFlow(null, "again", "send \"it\" back if chosen", true), work.then().get(1));
    }

    @Test
    void wordsThatLookLikeWhatAKernelReadsComeBackAsWords() {
        for (String words : List.of("a\" if chosen", "\" otherwise \"b", "if chosen", "one +\ntwo\" if chosen", "\"")) {
            for (boolean otherwise : List.of(false, true)) {
                for (BpmnCondition test : java.util.Arrays.asList(null, new BpmnCondition.DoneFewerTimes("work", 2))) {
                    if (otherwise && test != null) {
                        continue;
                    }
                    BpmnDiagram small = Fixtures.sound(SMALL);
                    BpmnSequenceFlow flow = new BpmnSequenceFlow(null, "stop", words, otherwise, test);
                    BpmnPool pool = small.process().pools().get(0);
                    List<BpmnStep> steps = pool.steps().stream()
                            .map(step -> step.id().equals("work") ? step.withThen(List.of(flow)) : step).toList();
                    BpmnDiagram diagram = new BpmnDiagram(new BpmnProcess(small.process().concept(), List.of(
                            new BpmnPool("a", "A", true, null, null, List.of(), steps, List.of()),
                            small.process().pools().get(1))), small.layout());
                    assertEquals(diagram, Fixtures.sound(BpmnText.write(diagram)), words);
                }
            }
        }
    }

    @Test
    void saysWhyAKernelCouldNotReadALine() {
        String text = Fixtures.REVIEW;
        assertProblem(text.replace("if chosen", "if the reviewer agrees"),
                "\"the reviewer agrees\" is not a condition that a program can check");
        assertProblem(text.replace("if chosen", "if chosen otherwise"), "\"chosen otherwise\" is not a condition");
        assertProblem(text.replace("if draft done", "if gone done"),
                "counts how often a step was done that is not there: gone.");
        assertProblem(text.replace("if draft done", "if review done"), "counts how often a step was done that is not there: review.");
        assertProblem(text.replace("than 3 times", "than 0 times"), "The number of times is one or more, and not 0.");
        assertProblem(text.replace("otherwise \"Send back\"", "otherwise \"Send back\" if chosen"),
                "is marked otherwise and also has a condition.");
        assertProblem(text.replace("if draft done fewer than 3 times", "if chosen"),
                "is an exclusive gateway.");
        assertProblem(text.replace("user task draft", "send task draft"),
                "Only a user task can have a request, and ");
        assertProblem(text.replace("Review\n    start", "Review\n    request = k:Topic[Topic]\n    start"),
                "Only a user task has a line request =, and pool review is not one.");
        assertProblem(text.replace("      request = k:DraftWriting[Draft writing]\n",
                "      request = k:DraftWriting[Draft writing]\n      request = k:Other[Other]\n"),
                "There is already a line request = for step draft, and this is another.");
    }

    @Test
    void theLineOfARequestIsTheLineThatIsWrong() {
        List<BpmnProblem> problems = BpmnText.read(Fixtures.REVIEW.replace("user task draft", "send task draft")).problems();
        assertEquals(6, problems.get(0).line());
    }
}
