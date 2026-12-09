package network.ike.docs.linebreak.asciidoctor;

import network.ike.docs.linebreak.ProseAuthority;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.DescriptionList;
import org.asciidoctor.ast.DescriptionListEntry;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.ListItem;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.log.LogRecord;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.logging.Filter;
import java.util.logging.Logger;

/**
 * Asciidoctor as the authority on what a document's prose is and on what a reader sees
 * (design-2026-12-04-semantic-line-breaks, decision 7). It runs on the Java implementation of AsciidoctorJ 4
 * (KEC, 2026-12-04; IKE-Network/ike-issues#1421). The Maven tool and Komet both use it, so a document breaks the same
 * way in the documentation build and in Komet.
 *
 * <p>Asciidoctor gives the first line of a block and its lines of text, and nothing about where the block ends. A
 * passage is confirmed only when the file's lines from that first line on are exactly its lines of text, so a
 * paragraph with a comment line or a conditional inside it is never confirmed, and is left alone.
 *
 * <p>Asciidoctor's own messages about a document, such as an include it cannot find, are collected and not printed:
 * the documentation build reports them. AsciidoctorJ also writes every message to the Java logger
 * {@code asciidoctor}; a filter on that logger drops the messages of this tool's own calls, on the thread that makes
 * them, and lets every other caller's through.
 */
public final class AsciidoctorProse implements AutoCloseable {

    /** Whether the current thread is inside a call of this tool, whose messages are not printed. */
    private static final ThreadLocal<Boolean> QUIET = ThreadLocal.withInitial(() -> false);
    /** Held here, since Java logging keeps a logger only weakly, and a new one would come without the filter. */
    private static Logger asciidoctorLogger;

    private final Asciidoctor asciidoctor;
    private final List<LogRecord> messages = new ArrayList<>();

    /** Starts Asciidoctor, once for every document this authority reads. */
    public AsciidoctorProse() {
        installFilter();
        asciidoctor = quietly(Asciidoctor.Factory::create);
        asciidoctor.registerLogHandler(messages::add);
    }

    /** Adds, once, a filter to the logger AsciidoctorJ writes to, which drops what this tool's own calls write. */
    private static synchronized void installFilter() {
        if (asciidoctorLogger != null) {
            return;
        }
        Logger logger = Logger.getLogger("asciidoctor");
        Filter previous = logger.getFilter();
        logger.setFilter(record -> !QUIET.get() && (previous == null || previous.isLoggable(record)));
        asciidoctorLogger = logger;
    }

    private static <T> T quietly(Supplier<T> call) {
        boolean was = QUIET.get();
        QUIET.set(true);
        try {
            return call.get();
        } finally {
            QUIET.set(was);
        }
    }

    /**
     * The authority for documents in one folder, which resolves their includes from that folder.
     *
     * @param baseDir the folder the documents are in
     * @return the authority
     */
    public ProseAuthority in(Path baseDir) {
        Options load = Options.builder().sourcemap(true).safe(SafeMode.SAFE).baseDir(baseDir.toFile()).build();
        Options render = Options.builder().safe(SafeMode.SAFE).standalone(false).toFile(false)
                .baseDir(baseDir.toFile()).build();
        return new ProseAuthority() {
            @Override
            public Map<Integer, Integer> prose(List<String> lines) {
                return confirmed(quietly(() -> asciidoctor.load(String.join("\n", lines), load)), lines);
            }

            @Override
            public boolean rendersSame(List<String> before, List<String> after) {
                return rendered(before, render).equals(rendered(after, render));
            }
        };
    }

    /** @return the messages Asciidoctor gave about the documents read so far */
    public List<LogRecord> messages() {
        return List.copyOf(messages);
    }

    @Override
    public void close() {
        asciidoctor.close();
    }

    private String rendered(List<String> lines, Options render) {
        return quietly(() -> asciidoctor.convert(String.join("\n", lines), render)).replaceAll("\\s+", " ");
    }

    /** A passage of prose as Asciidoctor has it: its first line in the file and its lines of text. */
    private record Prose(int line, List<String> text) { }

    /** The passages whose lines of text are the file's lines from their first line on: first line to number of lines. */
    static Map<Integer, Integer> confirmed(Document document, List<String> lines) {
        List<Prose> found = new ArrayList<>();
        walk(document, found);
        Map<Integer, Integer> confirmed = new TreeMap<>();
        for (Prose prose : found) {
            boolean same = prose.line() >= 1 && prose.line() - 1 + prose.text().size() <= lines.size();
            for (int i = 0; same && i < prose.text().size(); i++) {
                String source = lines.get(prose.line() - 1 + i).strip();
                String text = prose.text().get(i).strip();
                same = i == 0 ? source.endsWith(text) : source.equals(text);
            }
            if (same) {
                confirmed.put(prose.line(), prose.text().size());
            }
        }
        return confirmed;
    }

    /** Every paragraph, admonition paragraph, list item's text and description in the document's own file. */
    private static void walk(StructuralNode node, List<Prose> found) {
        String context = node.getContext();
        if (node instanceof org.asciidoctor.ast.Block block && ("paragraph".equals(context) || "admonition".equals(context))
                && block.getLines() != null && !block.getLines().isEmpty()) {
            add(node.getSourceLocation(), block.getLines(), found);
        }
        if (node instanceof DescriptionList list) {
            for (DescriptionListEntry entry : list.getItems()) {
                if (entry.getDescription() != null) {
                    item(entry.getDescription(), found);
                }
            }
            return;
        }
        if (node instanceof org.asciidoctor.ast.List list) {
            for (StructuralNode child : list.getItems()) {
                if (child instanceof ListItem item) {
                    item(item, found);
                }
            }
            return;
        }
        if (node.getBlocks() != null) {
            for (StructuralNode child : node.getBlocks()) {
                walk(child, found);
            }
        }
    }

    private static void item(ListItem item, List<Prose> found) {
        if (item.hasText() && item.getSource() != null) {
            add(item.getSourceLocation(), List.of(item.getSource().split("\n")), found);
        }
        if (item.getBlocks() != null) {
            for (StructuralNode child : item.getBlocks()) {
                walk(child, found);
            }
        }
    }

    /** Adds a passage that starts in the document's own file; text from an included file is not this file's. */
    private static void add(Cursor at, List<String> text, List<Prose> found) {
        if (at != null && (at.getFile() == null || at.getFile().isEmpty())) {
            found.add(new Prose(at.getLineNumber(), text));
        }
    }
}
