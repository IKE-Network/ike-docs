package network.ike.docs.plugin;

import org.asciidoctor.ast.Cursor;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * How {@code idoc:asciidoc} logs Asciidoctor's messages: its warnings and
 * errors as Maven warnings, never as errors, and with the document's name
 * where Asciidoctor gives no place (KEC, 2026-12-05,
 * IKE-Network/ike-issues#1440).
 */
class MavenLogHandlerTest {

    private final RecordingLog log = new RecordingLog();
    private final AsciidocMojo.MavenLogHandler handler = new AsciidocMojo.MavenLogHandler(log);

    /** A place in a source file, as Asciidoctor gives one. */
    private record Place(String file, int line) implements Cursor {
        @Override public int getLineNumber() { return line; }
        @Override public String getPath() { return file; }
        @Override public String getDir() { return ""; }
        @Override public String getFile() { return file; }
    }

    @Test
    void errors_fatal_errors_and_warnings_are_maven_warnings() {
        handler.log(new LogRecord(Severity.ERROR, new Place("/doc/a.adoc", 7), "include file not found: b.adoc"));
        handler.log(new LogRecord(Severity.FATAL, new Place("/doc/a.adoc", 9), "something fatal"));
        handler.log(new LogRecord(Severity.WARN, new Place("/doc/a.adoc", 3), "a warning"));

        assertThat(log.errors).isEmpty();
        assertThat(log.warnings).containsExactly(
                "/doc/a.adoc:7 — include file not found: b.adoc",
                "/doc/a.adoc:9 — something fatal",
                "/doc/a.adoc:3 — a warning");
    }

    @Test
    void a_message_without_a_place_names_the_document_being_converted() {
        handler.converting("cql/ike-guide.adoc");
        handler.log(new LogRecord(Severity.WARN, "could not retrieve image data from URI: data:x"));
        handler.converting(null);
        handler.log(new LogRecord(Severity.WARN, "between documents"));

        assertThat(log.warnings).containsExactly(
                "cql/ike-guide.adoc — could not retrieve image data from URI: data:x",
                "between documents");
    }

    @Test
    void the_same_message_is_logged_once() {
        handler.converting("a.adoc");
        handler.log(new LogRecord(Severity.WARN, "skipping reference to missing attribute: ge"));
        handler.log(new LogRecord(Severity.WARN, "skipping reference to missing attribute: ge"));

        assertThat(log.warnings).hasSize(1);
    }
}
