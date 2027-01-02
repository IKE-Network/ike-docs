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
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A mistake in the text of a process is told once, in the words of the drawing, and each change that
 * corrects it leaves a sound text in which no other line is touched.
 */
class BpmnFixesTest {

    private static final String REVIEW = Fixtures.REVIEW;
    /** The trial process after a person deleted the line of its last step. */
    private static final String NO_STOP = REVIEW.replace("    end stopped: Stopped\n", "");
    private static final String PLACE = "  stopped at 560,42\n";
    private static final String ARROW = "      then stopped otherwise\n";
    private static final String PATH = "  again then stopped: 482,60 560,60\n";

    private static List<BpmnProblem> problems(String text) {
        return BpmnText.read(text).problems();
    }

    private static BpmnFault.MissingStep missing(String text) {
        List<BpmnProblem> problems = problems(text);
        assertEquals(1, problems.size(), problems.toString());
        return (BpmnFault.MissingStep) problems.getFirst().fault();
    }

    /** The lines of one text that the other does not have, each as often as it is missing there. */
    private static List<String> without(String text, String other) {
        List<String> left = new ArrayList<>(text.lines().toList());
        other.lines().forEach(left::remove);
        return left;
    }

    // ------------------------------------------------------------ one mistake, one message

    @Test
    void aDeletedStepIsOneMistakeInTheWordsOfTheDrawing() {
        assertEquals(List.of("line 15: The arrow from \u201cIs a round left?\u201d goes to a step that is not there: stopped."),
                problems(NO_STOP).stream().map(BpmnProblem::toString).toList());
        assertEquals(List.of(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "again", "stopped", null)), missing(NO_STOP).flows());
    }

    @Test
    void theWordsOfAnArrowSayWhichOneItIs() {
        String text = REVIEW.replace("    end accepted: Accepted\n", "");
        assertEquals("The arrow \u201cAccept\u201d from \u201cReviewer decides\u201d goes to a step that is not there: accepted.",
                problems(text).getFirst().message());
        assertEquals(1, problems(text).size());
    }

    @Test
    void severalArrowsToOneMissingStepAreOneMistake() {
        String text = REVIEW.replace("""
                    user task draft: Author writes the draft
                      request = k:DraftWriting[Draft writing]
                      then check when "Hand in"
                """, "");
        List<BpmnProblem> problems = problems(text);
        assertEquals("2 arrows go to a step that is not there: draft. They come from \u201cReview begins\u201d and "
                + "\u201cIs a round left?\u201d.", problems.getFirst().message());
        assertEquals(2, problems.size(), "the condition that counts the step is told as well: " + problems);
        assertTrue(problems.getLast().message().endsWith("counts how often a step was done that is not there: draft."));
    }

    @Test
    void twoThingsOfOneNameAreToldApart() {
        String text = NO_STOP.replace("Reviewer decides", "Is a round left?");
        assertEquals("The arrow from \u201cIs a round left?\u201d (again) goes to a step that is not there: stopped.",
                problems(text).getFirst().message());
    }

    // ------------------------------------------------------------ put back

    @Test
    void aStepIsPutBackAsItWas() {
        assertEquals(Optional.of(REVIEW), BpmnFixes.putBack(NO_STOP, missing(NO_STOP), Fixtures.sound(REVIEW)));
    }

    @Test
    void aStepIsPutBackWithItsConceptsItsArrowsAndItsPlaceWhereItStood() {
        String step = """
                    user task draft: Author writes the draft
                      request = k:DraftWriting[Draft writing]
                      then check when "Hand in"
                """;
        String text = REVIEW.replace(step, "").replace("  draft at 120,18\n", "").replace("  draft then check: 230,60 280,60\n", "");
        BpmnFault.MissingStep missing = (BpmnFault.MissingStep) problems(text).getFirst().fault();
        String back = BpmnFixes.putBack(text, missing, Fixtures.sound(REVIEW)).orElseThrow();
        assertEquals(Fixtures.sound(REVIEW), Fixtures.sound(back));
        assertTrue(back.startsWith(REVIEW.substring(0, REVIEW.indexOf("layout:"))), back);
    }

    @Test
    void anArrowOfTheStepWhoseEndIsGoneIsNotPutBack() {
        String text = NO_STOP.replace("    end accepted: Accepted\n", "")
                .replace("      then accepted when \"Accept\" if chosen\n", "").replace("  accepted at 300,180\n", "")
                .replace("  check then accepted: 335,102 335,180\n", "")
                .replace("    user task check: Reviewer decides\n      concept = k:Deciding[Deciding]\n"
                        + "      request = k:DraftReview[Draft review]\n      then again otherwise \"Send back\"\n", "")
                .replace("  check then again: 390,60 440,60\n", "");
        BpmnFault.MissingStep check = (BpmnFault.MissingStep) problems(text).stream().map(BpmnProblem::fault)
                .filter(fault -> fault instanceof BpmnFault.MissingStep gone && gone.id().equals("check")).findFirst().orElseThrow();
        String back = BpmnFixes.putBack(text, check, Fixtures.sound(REVIEW)).orElseThrow();
        assertEquals(List.of("again"), BpmnText.read(back).diagram().step("check").then().stream().map(BpmnSequenceFlow::target).toList());
        assertEquals(1, problems(back).size(), "only the step stopped is still missing: " + problems(back));
    }

    @Test
    void whatTheEarlierProcessDoesNotHaveCannotBePutBack() {
        String text = NO_STOP.replace("then stopped otherwise", "then elsewhere otherwise").replace(PLACE, "").replace(PATH, "");
        assertEquals(Optional.empty(), BpmnFixes.putBack(text, missing(text), Fixtures.sound(REVIEW)));
    }

    // ------------------------------------------------------------ an end there

    @Test
    void anEndStandsWhereTheStepWas() {
        assertTrue(BpmnFixes.canAddEnd(NO_STOP, missing(NO_STOP)));
        String text = BpmnFixes.addEnd(NO_STOP, missing(NO_STOP), "Given up");
        assertEquals(REVIEW.replace("Stopped\n", "Given up\n"), text);
        assertEquals("", Fixtures.sound(BpmnFixes.addEnd(NO_STOP, missing(NO_STOP), "")).step("stopped").name());
    }

    @Test
    void anEndStandsAtTheEndOfTheArrowWhenItsPlaceIsGoneToo() {
        String text = NO_STOP.replace(PLACE, "");
        BpmnDiagram diagram = Fixtures.sound(BpmnFixes.addEnd(text, missing(text), "Stopped"));
        assertEquals(new BpmnBounds(560, 42, 36, 36), diagram.layout().shapes().get("stopped").bounds());
        String lost = text.replace(PATH, "");
        assertFalse(BpmnFixes.canAddEnd(lost, missing(lost)), "nothing says where it was");
    }

    @Test
    void anEndIsNotOfferedForAStepThatSomethingLeft() {
        String text = NO_STOP + "  stopped then draft: 596,60 620,60\n";
        assertFalse(BpmnFixes.canAddEnd(text, missing(text)));
        String task = NO_STOP.replace(PLACE, "  stopped at 560,18 size 110x84\n");
        assertFalse(BpmnFixes.canAddEnd(task, missing(task)), "it was as large as a task");
    }

    @Test
    void anEndGoesIntoTheLaneItsPlaceIsIn() {
        String text = Fixtures.text();
        String cut = text.replaceFirst("(?m)^ *end refused:.*\\n", "");
        assertFalse(cut.equals(text));
        BpmnDiagram diagram = Fixtures.sound(BpmnFixes.addEnd(cut, missing(cut), "Refused"));
        assertTrue(diagram.process().pools().getFirst().lanes().getFirst().steps().stream().anyMatch(step -> step.id().equals("refused")));
    }

    // ------------------------------------------------------------ without the arrow

    @Test
    void theArrowGoesWithItsLineAndWhatTheLayoutHadOfTheStep() {
        String text = BpmnFixes.removeFlows(NO_STOP, missing(NO_STOP));
        Fixtures.sound(text);
        assertEquals(NO_STOP.replace(ARROW, "").replace(PATH, "").replace(PLACE, ""), text);
    }

    @Test
    void aMessageOfSeveralLinesGoesWhole() {
        String text = Fixtures.text().replace("  pool reader", "  pool other").replace("  reader at", "  other at");
        List<BpmnProblem> problems = problems(text);
        BpmnFault.MissingStep reader = (BpmnFault.MissingStep) problems.getFirst().fault();
        assertFalse(reader.isStep());
        assertFalse(BpmnFixes.canAddEnd(text, reader), "a message does not reach an end");
        Fixtures.sound(BpmnFixes.removeFlows(text, reader));
    }

    // ------------------------------------------------------------ to another step

    @Test
    void anArrowCanGoToAnyStepOfItsPoolThatItMakesSenseToReach() {
        assertEquals(List.of("check", "accepted"), BpmnFixes.targets(NO_STOP, missing(NO_STOP)),
                "not the start, not the step it leaves, not the one another arrow from there reaches");
    }

    @Test
    void anArrowSentElsewhereIsDrawnToTheNewStepAndAroundTheOthers() {
        String text = BpmnFixes.sendTo(NO_STOP, missing(NO_STOP), "accepted");
        BpmnDiagram diagram = Fixtures.sound(text);
        assertEquals(new BpmnSequenceFlow(null, "accepted", "", true), diagram.step("again").then().getLast());
        BpmnPath path = diagram.layout().flows().get(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, "again", "accepted", null));
        assertEquals(List.of(new BpmnPoint(490, 64), new BpmnPoint(510, 64), new BpmnPoint(510, 198), new BpmnPoint(336, 198)), path.points(),
                "out of the free side of the decision, past its name, then left to the end");
        assertEquals(List.of("      then stopped otherwise", "  stopped at 560,42", "  again then stopped: 482,60 560,60"), without(NO_STOP, text));
        assertEquals(List.of("      then accepted otherwise", "  again then accepted: 490,64 510,64 510,198 336,198"), without(text, NO_STOP));
    }

    @Test
    void theWordsTheConditionAndTheIdentifierOfAnArrowStay() {
        String text = REVIEW.replace("    end accepted: Accepted\n", "").replace("then accepted when", "then accepted @id=way when");
        BpmnDiagram diagram = Fixtures.sound(BpmnFixes.sendTo(text, missing(text), "stopped"));
        assertEquals(new BpmnSequenceFlow("way", "stopped", "Accept", false, new BpmnCondition.Chosen()), diagram.step("check").then().getFirst());
    }

    @Test
    void aMessageGoesToAnotherPoolOrAStepInOne() {
        String text = Fixtures.text().replace("  pool reader", "  pool other").replace("  reader at", "  other at");
        BpmnFault.MissingStep reader = (BpmnFault.MissingStep) problems(text).getFirst().fault();
        List<String> targets = BpmnFixes.targets(text, reader);
        assertTrue(targets.contains("other"), targets.toString());
        Fixtures.sound(BpmnFixes.sendTo(text, reader, "other"));
    }

    // ------------------------------------------------------------ an arrow with no line

    private static BpmnFault.NotDrawn notDrawn(String text) {
        List<BpmnProblem> problems = problems(text);
        assertEquals(1, problems.size(), problems.toString());
        return (BpmnFault.NotDrawn) problems.getFirst().fault();
    }

    /** No shape or name of a step stands on another one, no new arrow lies on another, and each new step is in its lane and its pool. */
    private static void assertClear(BpmnFixes.Placed placed) {
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        List<BpmnBounds> rooms = new ArrayList<>();
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                BpmnShape shape = diagram.layout().shapes().get(step.id());
                rooms.add(shape.bounds());
                BpmnFigures.nameBeside(step, shape).ifPresent(rooms::add);
                if (placed.steps().contains(step.id())) {
                    assertInside(shape.bounds(), diagram.layout().shapes().get(pool.id()).bounds(), step.id());
                }
            }
            for (BpmnLane lane : pool.lanes()) {
                lane.steps().stream().filter(step -> placed.steps().contains(step.id())).forEach(step -> assertInside(diagram.layout().shapes().get(step.id()).bounds(),
                        diagram.layout().shapes().get(lane.id()).bounds(), step.id()));
            }
        }
        for (BpmnFlowEnds drawn : placed.flows()) {
            List<BpmnPoint> points = diagram.layout().flows().get(drawn).points();
            diagram.layout().flows().forEach((other, path) -> {
                for (int i = 1; i < points.size() && !other.equals(drawn); i++) {
                    for (int k = 1; k < path.points().size(); k++) {
                        assertFalse(BpmnRoute.together(points.get(i - 1), points.get(i), path.points().get(k - 1), path.points().get(k)),
                                drawn.words() + " lies on " + other.words());
                    }
                }
            });
        }
        for (int i = 0; i < rooms.size(); i++) {
            for (int k = i + 1; k < rooms.size(); k++) {
                assertFalse(meet(rooms.get(i), rooms.get(k)), rooms.get(i) + " and " + rooms.get(k));
            }
        }
    }

    private static boolean meet(BpmnBounds a, BpmnBounds b) {
        return a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
    }

    private static void assertInside(BpmnBounds step, BpmnBounds holder, String id) {
        assertTrue(step.x() > holder.x() && step.y() > holder.y() && step.x() + step.width() < holder.x() + holder.width()
                && step.y() + step.height() < holder.y() + holder.height(), id + " is not inside: " + step + " in " + holder);
    }

    /** What had a place still has it, where nothing but the named pools and lanes got wider. */
    private static void assertNothingMoved(String before, BpmnDiagram after, List<String> wider) {
        BpmnText.read(before).diagram().layout().shapes().forEach((id, shape) -> {
            BpmnBounds now = after.layout().shapes().get(id).bounds();
            if (wider.contains(id)) {
                assertTrue(now.width() > shape.bounds().width(), id);
                assertEquals(new BpmnBounds(now.x(), now.y(), 0, now.height()), new BpmnBounds(shape.bounds().x(), shape.bounds().y(), 0, shape.bounds().height()));
            } else {
                assertEquals(shape.bounds(), now, id);
            }
        });
    }

    @Test
    void anArrowWithNoLineIsDrawn() {
        String text = REVIEW.replace(PATH, "");
        String drawn = BpmnFixes.draw(text, notDrawn(text)).orElseThrow();
        Fixtures.sound(drawn);
        assertEquals(text, drawn.replaceFirst("(?m)^  again then stopped: 490,64 .*560,60\n", ""), "one line is added, from side to side");
    }

    @Test
    void aNewArrowGoesAroundTheStepsBetween() {
        String text = REVIEW.replace("      then again otherwise \"Send back\"\n", "      then again otherwise \"Send back\"\n      then stopped @id=give-up when \"Give up\" if chosen\n");
        BpmnFault.NotDrawn missing = notDrawn(text);
        String drawn = BpmnFixes.draw(text, missing).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(drawn);
        assertEquals(List.of(), without(text, drawn), "every line stays");
        assertEquals(1, without(drawn, text).size());
        List<BpmnPoint> points = diagram.layout().flows().get(missing.flow()).points();
        BpmnBounds again = diagram.layout().shapes().get("again").bounds();
        for (int i = 1; i < points.size(); i++) {
            BpmnPoint a = points.get(i - 1);
            BpmnPoint b = points.get(i);
            assertFalse(meet(new BpmnBounds(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.abs(a.x() - b.x()) + 0.1,
                    Math.abs(a.y() - b.y()) + 0.1), again), "it goes through the decision: " + points);
        }
        assertEquals(Optional.empty(), BpmnFixes.draw(drawn, missing), "it is drawn already");
    }

    @Test
    void aSecondArrowBetweenTheSameStepsIsToldApartByItsIdentifier() {
        String text = REVIEW.replace("      then stopped otherwise\n", "      then stopped otherwise\n      then stopped @id=late when \"too late\"\n")
                .replace("  again then stopped:", "  again then stopped @id=late:").replace("  again then stopped @id=late: 482,60 560,60\n", "  again then stopped @id=late: 482,60 560,60\n");
        String drawn = BpmnFixes.draw(text, notDrawn(text)).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(drawn);
        assertEquals(2, diagram.layout().flows().keySet().stream().filter(ends -> ends.target().equals("stopped")).count());
    }

    @Test
    void aMessageWithNoLineIsDrawn() {
        String text = Fixtures.text().replaceFirst("(?m)^  hand sends to reader:.*\\n", "");
        BpmnDiagram diagram = Fixtures.sound(BpmnFixes.draw(text, notDrawn(text)).orElseThrow());
        assertEquals(Fixtures.sound(Fixtures.text()).process(), diagram.process());
    }

    @Test
    void anArrowToAStepWithNoPlaceCannotBeDrawn() {
        String text = REVIEW.replace(PLACE, "").replace(PATH, "");
        BpmnFault.NotDrawn missing = (BpmnFault.NotDrawn) problems(text).stream().map(BpmnProblem::fault)
                .filter(BpmnFault.NotDrawn.class::isInstance).findFirst().orElseThrow();
        assertEquals(Optional.empty(), BpmnFixes.draw(text, missing));
    }

    // ------------------------------------------------------------ a step with no place

    @Test
    void aNewStepBetweenTwoStandsNearThemWithItsArrowsAndTheOldArrowGoes() {
        String text = REVIEW.replace("      then check when \"Hand in\"\n", """
                      then spell
                    task spell: Check the spelling
                      then check when "Hand in"
                """);
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertEquals(List.of("spell"), placed.steps());
        assertEquals(List.of("draft then spell", "spell then check"), placed.flows().stream().map(BpmnFlowEnds::words).toList());
        assertEquals(List.of("draft then check"), placed.gone().stream().map(BpmnFlowEnds::words).toList());
        assertClear(placed);
        assertNothingMoved(text, diagram, List.of());
        assertEquals(List.of("  draft then check: 230,60 280,60"), without(text, placed.text()), "only the line of the old arrow goes");
        assertEquals(3, without(placed.text(), text).size());
    }

    /** The trial process with wider places, where a new step has less room under the row. */
    private static String wide(String process) {
        return process.replaceFirst("(?s)layout:.*", "") + """
                layout:
                  review at 0,0 size 780x280
                  begins at 60,92
                  draft at 140,68
                  check at 320,68
                  again at 510,85
                  accepted at 357,210
                  stopped at 660,92
                  begins then draft: 96,110 140,110
                  draft then check: 250,110 320,110
                  check then accepted: 375,152 375,210
                  check then again: 430,110 510,110
                  again then draft: 535,85 535,40 195,40 195,68
                  again then stopped: 560,110 660,110
                """;
    }

    @Test
    void theArrowThatARowOfNewStepsReplacesIsTakenOut() {
        BpmnFixes.Placed placed = BpmnFixes.place(wide(REVIEW.replace("      then check when \"Hand in\"\n", """
                      then spell
                    task spell: Check the spelling
                      then count
                    task count: Count the words
                      then check when "Hand in"
                """))).orElseThrow();
        assertEquals(List.of("spell", "count"), placed.steps());
        assertEquals(List.of("draft then check"), placed.gone().stream().map(BpmnFlowEnds::words).toList());
        assertClear(placed);
        Fixtures.sound(placed.text());
    }

    @Test
    void theTwoArrowsOfANewStepAreApart() {
        assertClear(BpmnFixes.place(wide(REVIEW.replace("      then check when \"Hand in\"\n", """
                      then spell
                    task spell: Check the spelling
                      then check when "Hand in"
                """))).orElseThrow());
    }

    @Test
    void aNewArrowDoesNotRunAlongTheStepItLeaves() {
        BpmnFixes.Placed placed = BpmnFixes.place(wide(REVIEW.replace("    end accepted: Accepted\n", "    end accepted: Accepted\n    end later: Put off\n")
                .replace("      then again otherwise", "      then later when \"Later\" if chosen\n      then again otherwise"))).orElseThrow();
        assertClear(placed);
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        BpmnBounds check = diagram.layout().shapes().get("check").bounds();
        List<BpmnPoint> points = diagram.layout().flows().get(placed.flows().getFirst()).points();
        for (int i = 2; i < points.size(); i++) {
            BpmnPoint a = points.get(i - 1);
            BpmnPoint b = points.get(i);
            assertFalse(meet(new BpmnBounds(Math.min(a.x(), b.x()) - 5, Math.min(a.y(), b.y()) - 5, Math.abs(a.x() - b.x()) + 10,
                    Math.abs(a.y() - b.y()) + 10), check), points.toString());
        }
    }

    @Test
    void aNewStepAtTheEndStandsToTheRightAndThePoolGetsWider() {
        String text = REVIEW.replace("    end stopped: Stopped\n", """
                    task tell: Tell the author
                      then stopped
                    end stopped: Stopped
                    send task file: File the draft
                """).replace("      then stopped otherwise\n", "      then tell otherwise\n")
                .replace(PLACE, "  stopped at 640,42\n").replace(PATH, "").replace("size 700x260", "size 700x120")
                .replace("    end accepted: Accepted\n", "").replace("      then accepted when \"Accept\" if chosen\n", "")
                .replace("  accepted at 300,180\n", "").replace("  check then accepted: 335,102 335,180\n", "");
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertEquals(List.of("tell", "file"), placed.steps());
        BpmnBounds stopped = diagram.layout().shapes().get("stopped").bounds();
        assertTrue(diagram.layout().shapes().get("file").bounds().x() > stopped.x() + stopped.width(), "nothing leads to it, so it is to the right of the last");
        assertClear(placed);
        assertNothingMoved(text, diagram, List.of("review"));
    }

    @Test
    void aRowOfNewStepsIsPlacedFromItsBeginning() {
        String text = REVIEW.replace("then accepted when \"Accept\" if chosen", "then sign when \"Accept\" if chosen")
                .replace("    end accepted: Accepted\n", """
                    user task sign: Sign the draft
                      then send
                    send task send: Send the draft out
                      then accepted
                    end accepted: Accepted
                """).replace("  accepted at 300,180\n", "").replace("  check then accepted: 335,102 335,180\n", "");
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertEquals(List.of("sign", "send", "accepted"), placed.steps());
        assertClear(placed);
        assertNothingMoved(text, diagram, diagram.layout().shapes().get("review").bounds().width() > 700 ? List.of("review") : List.of());
        double sign = diagram.layout().shapes().get("sign").bounds().x();
        double send = diagram.layout().shapes().get("send").bounds().x();
        assertTrue(sign < send && send < diagram.layout().shapes().get("accepted").bounds().x(), placed.text());
    }

    @Test
    void aNewStepStaysInItsLane() {
        String text = Fixtures.text().replaceFirst("(?m)^(\\s*)task fetch: 2 \\+\\n(.*)\\n\\s*then join\\n", "$1task fetch: 2 +\n$2\n$1  then wrap\n$1task wrap: Wrap it\n$1  then join\n");
        assertFalse(text.equals(Fixtures.text()));
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertEquals(List.of("fetch then join"), placed.gone().stream().map(BpmnFlowEnds::words).toList());
        assertClear(placed);
        assertNothingMoved(text, diagram, List.of());
    }

    @Test
    void aStepWhosePoolHasNoPlaceIsNotPlaced() {
        assertEquals(Optional.empty(), BpmnFixes.place(REVIEW.substring(0, REVIEW.indexOf("layout:"))));
        assertEquals(Optional.empty(), BpmnFixes.place(REVIEW), "nothing is without a place");
    }

    @Test
    void theFirstStepOfAnEmptyPoolStandsAtItsLeft() {
        String text = """
                process: k:Trial[Trial] @id=trial
                  main pool a: A
                    start go: Go
                layout:
                  a at 0,0 size 400x200
                """;
        BpmnDiagram diagram = Fixtures.sound(BpmnFixes.place(text).orElseThrow().text());
        assertEquals(new BpmnBounds(50, 82, 36, 36), diagram.layout().shapes().get("go").bounds());
    }

    // ------------------------------------------------------------ what is left in the layout

    @Test
    void whatTheLayoutHasForNothingIsToldAndRemoved() {
        String place = REVIEW + "  ghost at 1,1\n  ghost then draft: 1,1 2,2\n";
        List<BpmnProblem> problems = problems(place);
        assertEquals("The drawing has a place for a step that is not there: ghost.", problems.getFirst().message());
        assertEquals(REVIEW, BpmnFixes.remove(place, (BpmnFault.LeftoverPlace) problems.getFirst().fault()));

        String path = REVIEW + "  draft then stopped: 1,1 2,2\n";
        assertEquals(REVIEW, BpmnFixes.remove(path, (BpmnFault.LeftoverPath) problems(path).getFirst().fault()));
    }

    @Test
    void aLineWithAnotherMistakeStaysAsItIs() {
        String text = NO_STOP.replace("if chosen", "if the reviewer agrees").replace("  draft at 120,18\n", "  draft at 120,18\n\n");
        BpmnFault.MissingStep missing = (BpmnFault.MissingStep) problems(text).stream().filter(problem -> problem.fault() != null)
                .findFirst().orElseThrow().fault();
        String removed = BpmnFixes.removeFlows(text, missing);
        assertTrue(removed.contains("if the reviewer agrees") && removed.contains("  draft at 120,18\n\n"), removed);
    }

    // ------------------------------------------------------------ an end that new steps lead to

    private static final String LOAN = """
            process: k:Loan[Loan of a book] @id=loan
              main pool library: Library
                start asked: A reader asks
                  then stamp
                user task stamp: Librarian stamps the card
                  then lent
                end lent: Book lent
            layout:
              library at 0,0 size 580x220
              asked at 60,92
              stamp at 170,68
              lent at 420,92
              asked then stamp: 96,110 170,110
              stamp then lent: 280,110 420,110
            """;
    /** The loan with two new steps before its end. */
    private static final String LONGER_LOAN = LOAN.replace("      then lent\n", """
                  then remind
                user task remind: Librarian sends a reminder
                  then back
                user task back: Reader brings the book back
                  then lent
            """);

    private static BpmnBounds at(BpmnDiagram diagram, String id) {
        return diagram.layout().shapes().get(id).bounds();
    }

    private static BpmnPath path(BpmnDiagram diagram, String source, String target) {
        return diagram.layout().flows().get(new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, source, target, null));
    }

    @Test
    void anEndGoesToTheRightOfTheNewStepsThatLeadToIt() {
        BpmnFixes.Placed placed = BpmnFixes.place(LONGER_LOAN).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertClear(placed);
        assertEquals(List.of("lent"), placed.moved());
        assertEquals(List.of("remind", "back"), placed.steps());
        assertEquals(List.of("stamp then lent"), placed.gone().stream().map(BpmnFlowEnds::words).toList());
        for (String step : List.of("stamp", "remind", "back")) {
            assertEquals(68, at(diagram, step).y(), "one row: " + step);
        }
        assertTrue(at(diagram, "remind").x() < at(diagram, "back").x());
        assertEquals(new BpmnBounds(at(diagram, "back").x() + 110 + 50, 92, 36, 36), at(diagram, "lent"), "at the height it had");
        assertEquals(2, path(diagram, "back", "lent").points().size(), "one straight arrow");
        assertEquals(List.of(new BpmnBounds(60, 92, 36, 36), new BpmnBounds(170, 68, 110, 84)),
                List.of(at(diagram, "asked"), at(diagram, "stamp")), "nothing else moved");
        assertEquals(List.of("  library at 0,0 size 580x220", "  lent at 420,92", "  stamp then lent: 280,110 420,110"), without(LONGER_LOAN, placed.text()));
    }

    @Test
    void anEndStaysWhereTheNewStepStandsToTheLeftOfIt() {
        String text = LONGER_LOAN.replace("size 580x220", "size 980x220").replace("lent at 420,92", "lent at 820,92").replace("420,110", "820,110");
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        assertClear(placed);
        assertEquals(List.of(), placed.moved());
        assertNothingMoved(text, Fixtures.sound(placed.text()), List.of());
    }

    @Test
    void aStepThatIsNoEndStays() {
        String text = LONGER_LOAN.replace("    end lent: Book lent\n", "    event lent: Book lent\n      then over\n    end over: Over\n")
                .replace("  asked then stamp:", "  over at 520,92\n  lent then over: 456,110 520,110\n  asked then stamp:");
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        assertClear(placed);
        assertEquals(List.of(), placed.moved());
        assertNothingMoved(text, Fixtures.sound(placed.text()), List.of("library"));
    }

    @Test
    void anotherArrowToTheEndGetsLongerWhereNothingIsInItsWay() {
        String text = LONGER_LOAN.replace("      then remind\n", "      then remind otherwise\n      then lent when \"Lent already\" if chosen\n")
                .replace("stamp then lent: 280,110 420,110", "stamp then lent: 225,68 225,40 438,40 438,92");
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertClear(placed);
        assertEquals(List.of("lent"), placed.moved());
        assertEquals(List.of(), placed.gone(), "the process still has that arrow");
        double middle = at(diagram, "lent").x() + 18;
        assertEquals(List.of(new BpmnPoint(225, 68), new BpmnPoint(225, 40), new BpmnPoint(middle, 40), new BpmnPoint(middle, 92)),
                path(diagram, "stamp", "lent").points());
    }

    @Test
    void anotherArrowToTheEndIsDrawnAgainWhereSomethingIsInItsWay() {
        // the old arrow goes straight along the row, where the new steps stand now
        String text = LONGER_LOAN.replace("      then remind\n", "      then remind otherwise\n      then lent when \"Lent already\" if chosen\n");
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertClear(placed);
        assertEquals(List.of("lent"), placed.moved());
        List<BpmnPoint> points = path(diagram, "stamp", "lent").points();
        for (String step : placed.steps()) {
            for (int i = 1; i < points.size(); i++) {
                BpmnPoint a = points.get(i - 1);
                BpmnPoint b = points.get(i);
                assertFalse(meet(new BpmnBounds(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.abs(a.x() - b.x()) + 0.1,
                        Math.abs(a.y() - b.y()) + 0.1), at(diagram, step)), "it goes through " + step + ": " + points);
            }
        }
    }

    @Test
    void twoEndsOfOneNewStepBothGoToTheRight() {
        String text = LOAN.replace("      then lent\n", """
                      then ask
                    user task ask: Librarian asks for a card
                      then lent when "Has a card" if chosen
                      then refused otherwise
                """).replace("    end lent: Book lent\n", "    end lent: Book lent\n    end refused: No book\n")
                .replace("  asked then stamp:", "  refused at 300,165\n  asked then stamp:");
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        assertClear(placed);
        assertEquals(Set.of("lent", "refused"), Set.copyOf(placed.moved()));
        double right = at(diagram, "ask").x() + 110;
        assertTrue(at(diagram, "lent").x() > right && at(diagram, "refused").x() > right, placed.text());
        assertEquals(165, at(diagram, "refused").y());
    }

    @Test
    void theMessageOfAnEndThatMovesAndTheRoomOfItsNameGoWithIt() {
        String text = LONGER_LOAN.replace("    end lent: Book lent\n", "    message end lent: Book lent\n      sends to reader: \"Receipt\"\n  pool reader: Reader\n")
                .replace("size 580x220\n", "size 580x220\n  reader at 0,260 size 1000x60\n")
                .replace("  lent at 420,92\n", "  lent at 420,92 label 440,130 60x14\n") + "  lent sends to reader: 438,128 438,260\n";
        BpmnFixes.Placed placed = BpmnFixes.place(text).orElseThrow();
        BpmnDiagram diagram = Fixtures.sound(placed.text());
        double by = at(diagram, "lent").x() - 420;
        assertTrue(by > 0);
        assertEquals(new BpmnBounds(440 + by, 130, 60, 14), diagram.layout().shapes().get("lent").label());
        BpmnPoint first = diagram.layout().flows().get(new BpmnFlowEnds(BpmnFlowKind.MESSAGE, "lent", "reader", null)).points().getFirst();
        assertTrue(first.x() >= 420 + by && first.x() <= 456 + by, "the message leaves the end: " + first);
    }
}
