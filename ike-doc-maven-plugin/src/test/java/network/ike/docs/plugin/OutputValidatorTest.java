package network.ike.docs.plugin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The output checks of {@code idoc:asciidoc} (IKE-Network/ike-issues#1440).
 */
class OutputValidatorTest {

    @TempDir
    Path out;

    @Test
    void attribute_syntax_in_the_output_is_not_a_finding() throws IOException {
        Files.writeString(out.resolve("page.html"), """
                <p>A reference to a document attribute, such as {topics}, kept as written.</p>
                <pre>:topic-citation: version {ig-version} ({ig-publish-date})</pre>
                """);

        assertThat(new OutputValidator().validate(out, Backend.HTML)).isEmpty();
    }

    @Test
    void an_unresolved_include_is_a_finding_named_by_file_and_line() throws IOException {
        Files.writeString(out.resolve("page.html"), """
                <p>Before.</p>
                <p>Unresolved directive in page.adoc - include::absent.adoc[]</p>
                """);

        List<OutputValidator.Issue> issues = new OutputValidator().validate(out, Backend.HTML);

        assertThat(issues).singleElement().satisfies(issue -> {
            assertThat(issue.severity()).isEqualTo(OutputValidator.Severity.ERROR);
            assertThat(issue.toString())
                    .as("the log line gives the level; the finding does not repeat it")
                    .isEqualTo("page.html:2 — Unresolved include directive");
        });
    }
}
