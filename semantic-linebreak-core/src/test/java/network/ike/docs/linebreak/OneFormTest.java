/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.linebreak;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules of the one form, on real sentences of the IKE lab topics (design-2026-12-04-semantic-line-breaks, KEC's
 * rulings of 2026-12-04). The form is a pure function of a passage's words, so it is tested in isolation.
 */
class OneFormTest {

    /** The sentence KEC marked up: a line ends after every comma and before "with" and "and". */
    @Test
    void kecsSentenceIsOneChunkPerLine() {
        String text = """
                Patient is a 58-year old female with a history of hypertension
                and pre-diabetes.
                She is currently taking lisinopril,
                20 mg oral tablet,
                once daily for blood pressure control,
                which she has been on for the past 2 years with good adherence
                and tolerability.""";
        assertEquals(List.of(
                "Patient is a 58-year old female",
                "with a history of hypertension",
                "and pre-diabetes.",
                "She is currently taking lisinopril,",
                "20 mg oral tablet,",
                "once daily for blood pressure control,",
                "which she has been on for the past 2 years",
                "with good adherence",
                "and tolerability."), OneForm.lines(text));
    }

    /**
     * The good example of the written rule of 2026-10-21, and its wrapped bad example, come to the same lines. Under
     * KEC's ruling of 2026-12-04 a line also ends before "and", so the example gains a line.
     */
    @Test
    void theWrittenRulesExampleAndItsWrappedFormGiveTheSameLines() {
        List<String> form = List.of(
                "A working-set lease grants one machine at a time the right to write a working set.",
                "The lease record lives in the synced folder itself,",
                "so taking a lease",
                "and announcing it are the same act.");
        assertEquals(form, OneForm.lines("""
                A working-set lease grants one machine at a time the right to write a working set.
                The lease record lives in the synced folder itself,
                so taking a lease and announcing it are the same act."""));
        assertEquals(form, OneForm.lines("""
                A working-set lease grants one machine at a time the right to write a
                working set. The lease record lives in the synced folder itself, so taking
                a lease and announcing it are the same act."""));
    }

    @Test
    void everyMarkEndsALineWhateverTheSentencesLength() {
        assertEquals(List.of("In the UTI narrative,", "the patient was seen at the clinic."),
                OneForm.lines("In the UTI narrative, the patient was seen at the clinic."));
        assertEquals(List.of("The precedent is exact —", "closer than for any other design."),
                OneForm.lines("The precedent is exact — closer than for any other design."));
        assertEquals(List.of("A clause reuses that substrate unchanged:", "a second semantic on the same concept."),
                OneForm.lines("A clause reuses that substrate unchanged: a second semantic on the same concept."));
    }

    @Test
    void aLineEndsBeforeEachListedWord() {
        assertEquals(List.of("The patient was seen", "with her husband", "and her daughter."),
                OneForm.lines("The patient was seen with her husband and her daughter."));
        assertEquals(List.of("The kit is used", "when the site is inspected."),
                OneForm.lines("The kit is used when the site is inspected."));
    }

    @Test
    void aPieceOfOneWordJoinsItsNeighbour() {
        assertEquals(List.of("However, the letter was published."), OneForm.lines("However, the letter was published."));
    }

    @Test
    void theCommaOfADateEndsNoLine() {
        assertEquals(List.of("The dysuria began on July 7, 2023,", "and was still present on July 9, 2023."),
                OneForm.lines("The dysuria began on July 7, 2023, and was still present on July 9, 2023."));
    }

    @Test
    void anAbbreviationWithPeriodsInsideItEndsNoSentence() {
        assertEquals(List.of("The views do not represent the U.S. Department of Veterans Affairs",
                        "or the United States Government."),
                OneForm.lines("The views do not represent the U.S. Department of Veterans Affairs or the United States Government."));
    }

    @Test
    void aPieceStillPastTheMeasureBreaksAtAWord() {
        List<String> lines = OneForm.lines("OWL EL{plus}{plus} axiom sets are already stored as a semantic "
                + "in a single field that holds a tree of entity vertices of the concept model.");
        assertTrue(lines.size() > 1, lines.toString());
        for (String line : lines) {
            assertTrue(line.length() <= OneForm.MEASURE, line);
        }
        assertEquals("in a single field that holds a tree of entity vertices of the concept model.".split(" ").length
                + "OWL EL{plus}{plus} axiom sets are already stored as a semantic".split(" ").length,
                String.join(" ", lines).split(" ").length);
    }

    @Test
    void noLineEndsInsideInlineCodeALinkOrAMacrosBrackets() {
        for (String line : OneForm.lines("Run `mvn ws:sibling-list, then ws:feature-finish` and read "
                + "https://example.org/page[the guide, which says so] before anything else.")) {
            assertEquals(count(line, '`') % 2, 0, line);
            assertEquals(count(line, '['), count(line, ']'), line);
        }
    }

    @Test
    void aFootnoteStaysAttachedToItsWord() {
        List<String> lines = OneForm.lines("A line of prose reads best at about 45 to 75 characters, 66 the usual "
                + "ideal,footnote:[Bringhurst, The Elements of Typographic Style, section 2.1.2.] which is about 33 ems.");
        assertTrue(lines.stream().anyMatch(line -> line.contains("ideal,footnote:[")), lines.toString());
        assertFalse(lines.stream().anyMatch(line -> line.startsWith("footnote:")), lines.toString());
    }

    @Test
    void aHiddenIndexTermBetweenSpacesHasALineOfItsOwn() {
        assertEquals(List.of("Haendel and colleagues propose governing health data",
                        "(((public utility)))",
                        "as a public utility."),
                OneForm.lines("Haendel and colleagues propose governing health data (((public utility))) as a public utility."));
    }

    @Test
    void aHardLineBreakStays() {
        assertEquals(List.of("*Medication History* +", "Patient Name:", "Jane Doe +", "Clinician: Dr. Jim Wilson"),
                OneForm.lines("*Medication History* +\nPatient Name:\nJane Doe +\nClinician: Dr. Jim Wilson"));
    }

    @Test
    void noLineBeginsWithAMarkAsciiDocReadsAsStructure() {
        for (String line : OneForm.lines("LOINC-originated concepts with Component = sodium and Property, "
                + "= mass concentration, follow.")) {
            assertFalse(line.startsWith("= "), line);
        }
        for (String line : OneForm.lines("We cite Chawathe, S. Rajaraman, A. Garcia-Molina and H. Widom.")) {
            assertFalse(line.matches("^[A-Za-z]\\. .*"), line);
        }
    }

    @Test
    void noLineEndsInALonePlus() {
        for (String line : OneForm.lines("Yet each must be encoded as Component + Property + Time + System + Scale "
                + "+ Method + Kind + Class in every single one of the many codes.")) {
            assertFalse(line.endsWith(" +"), line);
            assertFalse(line.startsWith("+ "), line);
        }
    }

    /** The lines depend on the words alone: laying out lines in the form again gives the same lines. */
    @Test
    void layingOutTheFormAgainChangesNothing() {
        for (String text : List.of(
                "Patient is a 58-year old female with a history of hypertension and pre-diabetes. She is currently "
                        + "taking lisinopril, 20 mg oral tablet, once daily for blood pressure control, which she has "
                        + "been on for the past 2 years with good adherence and tolerability.",
                "For example, as a general matter, high-risk and innovative moderate-risk devices will typically "
                        + "need clinical evidence to show reasonable assurance of safety and effectiveness, including "
                        + "that the benefits of the device outweigh its risks.footnote:[Most low-risk devices are "
                        + "exempt from FDA review before marketing, although manufacturers are still subject to "
                        + "certain requirements.] However, non-clinical performance data can also help.",
                "The precedent is exact — closer than for any other graph-valued design. One concept, two patterns "
                        + "— the EL{plus}{plus} stated and inferred axioms for what the concept _is_, the clause for "
                        + "the criterion that must _hold_ — one STAMP-versioned source of truth.")) {
            List<String> once = OneForm.lines(text);
            assertEquals(once, OneForm.lines(String.join("\n", once)), text);
        }
    }

    /** A writer's own line ends inside a passage do not survive: the lines come from the words alone. */
    @Test
    void aWritersOwnLineEndsAreReplacedByTheForms() {
        assertEquals(OneForm.lines("The patient was seen with her husband and her daughter."),
                OneForm.lines("The patient\nwas seen with\nher husband and her\ndaughter."));
    }

    private static int count(String s, char c) {
        return (int) s.chars().filter(ch -> ch == c).count();
    }
}
