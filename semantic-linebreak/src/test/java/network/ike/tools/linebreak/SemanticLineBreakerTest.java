package network.ike.tools.linebreak;

import network.ike.docs.linebreak.DocumentForm;
import network.ike.docs.linebreak.ProseAuthority;
import network.ike.docs.linebreak.asciidoctor.AsciidoctorProse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Maven tool on real documents, with Asciidoctor as the authority (AsciidoctorJ on JRuby). Each document must
 * render the same before and after, a second run must change nothing, and what is not prose must stay as it is.
 */
class SemanticLineBreakerTest {

    private static AsciidoctorProse asciidoctor;
    private static ProseAuthority authority;

    @BeforeAll
    static void start() {
        asciidoctor = new AsciidoctorProse();
        authority = asciidoctor.in(Path.of("src/test/resources/form").toAbsolutePath());
    }

    @AfterAll
    static void stop() {
        asciidoctor.close();
    }

    @Test
    void kecsParagraphIsOneChunkPerLine() {
        List<String> lines = List.of("= A note", "",
                "Patient is a 58-year old female with a history of hypertension",
                "and pre-diabetes.",
                "She is currently taking lisinopril, 20 mg oral tablet, once daily for blood pressure control,",
                "which she has been on for the past 2 years with good adherence and tolerability.");
        DocumentForm.Result result = DocumentForm.apply(lines, authority);
        assertThat(result.lines()).containsExactly("= A note", "",
                "Patient is a 58-year old female",
                "with a history of hypertension",
                "and pre-diabetes.",
                "She is currently taking lisinopril,",
                "20 mg oral tablet,",
                "once daily for blood pressure control,",
                "which she has been on for the past 2 years",
                "with good adherence",
                "and tolerability.");
    }

    @Test
    void whatIsNotProseStaysAsItIs() throws IOException {
        List<String> lines = resource("edges.adoc");
        DocumentForm.Result result = DocumentForm.apply(lines, authority);
        String after = String.join("\n", result.lines());
        // a paragraph with a comment line inside: Asciidoctor's lines are not the file's, so it is left alone
        assertThat(after).contains("A paragraph with a comment line inside, which Asciidoctor leaves out of its text,\n"
                + "// so the file's lines are not the paragraph's lines\n"
                + "must be left exactly as it is, however long its lines are.");
        // a paragraph that runs through conditionals
        assertThat(after).contains("The architecture lets systems at any level of maturity begin deriving value immediately\n"
                + "ifdef::missing-layer[]");
        // hard breaks, a listing, an ANF block, a table, a literal paragraph, a reference entry and an include
        assertThat(after).contains("[%hardbreaks]\n26,000 implants\n× 465 patients per 680 implants\n= 17,779 patients");
        assertThat(after).contains("A listing line, with a comma, and with a phrase, which is never touched.");
        assertThat(after).contains("topic:: candidate[clinical site inspection] disp=PENDING\n"
                + "result:: [1,1] k:InspectionResultScale[Inspection result scale] @id=inspection-result-scale");
        assertThat(after).contains("|A table cell, with a comma, and with a phrase |Another cell");
        assertThat(after).contains(" A literal paragraph, indented, with a comma, and with a phrase.");
        assertThat(after).contains("- [[[aho1977]]] Aho, A.V., & Ullman, J.D. (1977). _Principles of Compiler Design_. Addison-Wesley.");
        assertThat(after).contains("include::missing-file.adoc[]");
        assertThat(result.unconfirmed()).as("passages Komet's reader takes that Asciidoctor does not confirm").isPositive();
    }

    @Test
    void proseInListsAdmonitionsAndDescriptionsIsPutInTheForm() throws IOException {
        String after = String.join("\n", DocumentForm.apply(resource("edges.adoc"), authority).lines());
        // "U.S." ends no sentence, and a line ends before "and" and "or"
        assertThat(after).contains("The views expressed here are the author's own\n"
                + "and do not represent official positions\n"
                + "or guidance of the U.S. Department of Veterans Affairs\n"
                + "or the United States Government.");
        // a list item's text: every comma and listed word ends a line, the marker stays on the first line
        assertThat(after).contains("* A component,\nby its public id.");
        assertThat(after).contains("* A block,\n"
                + "by the public id of its element semantic.\n"
                + "Conversation journals\n"
                + "and documents materialized from git share one block model:\n"
                + "one element semantic per block,\n"
                + "which gets a new version only\n"
                + "when the block changes.");
        assertThat(after).contains("** A nested item,\nwith a comma,\nand with a phrase.");
        assertThat(after).contains("NOTE: An admonition paragraph,\nwith a comma,\nand with a phrase that runs on,\n"
                + "keeps its label on its first line.");
        assertThat(after).contains("Term:: A description on the term line,\nwith a comma,\nand with a phrase.");
    }

    @Test
    void everyDocumentRendersTheSameAndASecondRunChangesNothing() throws IOException {
        for (String name : List.of("edges.adoc", "probe.adoc", "../sample.adoc")) {
            List<String> lines = resource(name);
            DocumentForm.Result once = DocumentForm.apply(lines, authority);
            assertThat(authority.rendersSame(lines, once.lines())).as(name + " renders the same").isTrue();
            assertThat(once.givenBack()).as(name + " needed no change given back").isZero();
            DocumentForm.Result twice = DocumentForm.apply(once.lines(), authority);
            assertThat(twice.changes()).as(name + " changes nothing a second time").isEmpty();
        }
    }

    @Test
    void aFileIsWrittenWithItsOwnTrailingNewlineAndADryRunWritesNothing(@TempDir Path folder) throws IOException {
        Path with = folder.resolve("with.adoc");
        Path without = folder.resolve("without.adoc");
        String text = "= T\n\nThe patient was seen with her husband and her daughter.";
        Files.writeString(with, text + "\n");
        Files.writeString(without, text);
        Path untouched = folder.resolve("untouched.adoc");
        Files.writeString(untouched, text + "\n");

        SemanticLineBreaker dry = new SemanticLineBreaker();
        dry.setDryRun(true);
        dry.setOut(line -> { });
        SemanticLineBreaker.Totals report = dry.run(List.of(untouched));
        assertThat(report.filesChanged()).isEqualTo(1);
        assertThat(Files.readString(untouched)).isEqualTo(text + "\n");

        SemanticLineBreaker breaker = new SemanticLineBreaker();
        breaker.setOut(line -> { });
        breaker.run(List.of(with, without));
        String form = "= T\n\nThe patient was seen\nwith her husband\nand her daughter.";
        assertThat(Files.readString(with)).isEqualTo(form + "\n");
        assertThat(Files.readString(without)).isEqualTo(form);
        assertThat(breaker.run(List.of(with, without)).filesChanged()).isZero();
    }

    @Test
    void anOutputFileTakesTheResultAndTheInputStaysAsItIs(@TempDir Path folder) throws IOException {
        Path input = folder.resolve("in.adoc");
        Path output = folder.resolve("out.adoc");
        String text = "= T\n\nThe patient was seen with her husband and her daughter.\n";
        Files.writeString(input, text);
        SemanticLineBreaker breaker = new SemanticLineBreaker();
        breaker.setOut(line -> { });
        breaker.setOutput(output);
        breaker.run(List.of(input));
        assertThat(Files.readString(input)).isEqualTo(text);
        assertThat(Files.readString(output)).isEqualTo("= T\n\nThe patient was seen\nwith her husband\nand her daughter.\n");
    }

    /** Asciidoctor's messages about a document are the documentation build's to report, not this tool's. */
    @Test
    void asciidoctorsMessagesAreCollectedNotPrinted() {
        java.util.List<java.util.logging.LogRecord> printed = new java.util.ArrayList<>();
        java.util.logging.Handler handler = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                printed.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        java.util.logging.Logger logger = java.util.logging.Logger.getLogger("asciidoctor");
        logger.addHandler(handler);
        try {
            int before = asciidoctor.messages().size();
            authority.prose(List.of("= T", "", "include::no-such-file.adoc[]", "", "A paragraph."));
            assertThat(asciidoctor.messages().size()).as("the message is collected").isGreaterThan(before);
            System.gc();
            authority.prose(List.of("= T", "", "include::no-such-file.adoc[]"));
            assertThat(printed).as("nothing is printed").isEmpty();
        } finally {
            logger.removeHandler(handler);
        }
    }

    @Test
    void aFolderIsWalkedForAsciiDocFilesButNotItsTargetFolder(@TempDir Path folder) throws IOException {
        Files.createDirectories(folder.resolve("topics"));
        Files.createDirectories(folder.resolve("target"));
        Files.writeString(folder.resolve("topics/a.adoc"), "= A\n");
        Files.writeString(folder.resolve("target/b.adoc"), "= B\n");
        Files.writeString(folder.resolve("topics/c.txt"), "c\n");
        List<Path> found = new java.util.ArrayList<>();
        SemanticLineBreaker.collectAdocFiles(folder, found);
        assertThat(found).containsExactly(folder.resolve("topics/a.adoc"));
    }

    private static List<String> resource(String name) throws IOException {
        try (InputStream in = SemanticLineBreakerTest.class.getResourceAsStream("/form/" + name)) {
            if (in == null) {
                throw new IOException("no test document " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }
}
