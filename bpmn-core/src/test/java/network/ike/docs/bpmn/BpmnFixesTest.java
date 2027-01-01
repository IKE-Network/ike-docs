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
}
