package network.ike.tools.linebreak;

import network.ike.docs.linebreak.DocumentForm;
import network.ike.docs.linebreak.ProseAuthority;
import network.ike.docs.linebreak.asciidoctor.AsciidoctorProse;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Puts the prose of AsciiDoc files in the one form of semantic line breaks (design-2026-12-04-semantic-line-breaks,
 * ruled by KEC on 2026-12-04): each sentence starts a line, a line ends after every comma, semicolon, colon and dash
 * and before each listed word, and a piece still longer than 72 columns breaks at a word. The rules are those of
 * {@link network.ike.docs.linebreak.OneForm}, which Komet uses as well.
 *
 * <p>Asciidoctor decides what is prose, and judges what a reader sees: a file is changed only where Asciidoctor names
 * a passage of prose whose lines it can confirm, and a change after which Asciidoctor renders the file differently is
 * given back. A second run changes nothing.
 */
public class SemanticLineBreaker {

    /** What one run did, over all its files. */
    public record Totals(int files, int filesChanged, int passages, int passagesChanged, int unconfirmed, int refused,
                         int givenBack) {
    }

    private boolean dryRun = false;
    private boolean verbose = false;
    private Path output;
    private Consumer<String> out = System.err::println;

    /** Creates a semantic line breaker that writes the files it changes. */
    public SemanticLineBreaker() {
    }

    /**
     * Writes nothing: reports what would change.
     *
     * @param dryRun true to write nothing
     */
    void setDryRun(boolean dryRun) {
        this.dryRun = dryRun;
    }

    /**
     * Writes the result of a single file here, and leaves the file as it is.
     *
     * @param output the file to write, or null to write each file in place
     */
    void setOutput(Path output) {
        this.output = output;
    }

    /**
     * Reports each passage that changes.
     *
     * @param verbose true to report each passage
     */
    void setVerbose(boolean verbose) {
        this.verbose = verbose;
    }

    /**
     * Where the reports go.
     *
     * @param out the consumer of each line of report
     */
    void setOut(Consumer<String> out) {
        this.out = out;
    }

    /**
     * Command-line entry point.
     *
     * @param args options and the files or folders to put in the form
     * @throws IOException if a file cannot be read or written
     */
    public static void main(String[] args) throws IOException {
        SemanticLineBreaker tool = new SemanticLineBreaker();
        List<Path> inputs = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--output", "-o" -> tool.output = Path.of(args[++i]);
                case "--dry-run", "-n" -> tool.dryRun = true;
                case "--verbose", "-v" -> tool.verbose = true;
                case "--help", "-h" -> {
                    printUsage();
                    return;
                }
                default -> {
                    if (arg.startsWith("-")) {
                        System.err.println("Unknown option: " + arg);
                        printUsage();
                        System.exit(1);
                    }
                    inputs.add(Path.of(arg));
                }
            }
        }
        if (inputs.isEmpty()) {
            printUsage();
            System.exit(1);
        }
        List<Path> files = new ArrayList<>();
        for (Path input : inputs) {
            if (!Files.exists(input)) {
                System.err.println("Not found: " + input);
                System.exit(1);
            }
            if (Files.isDirectory(input)) {
                collectAdocFiles(input, files);
            } else {
                files.add(input);
            }
        }
        tool.run(files);
    }

    /**
     * Puts the prose of each file in the form.
     *
     * @param files the AsciiDoc files
     * @return what the run did
     * @throws IOException if a file cannot be read or written
     */
    public Totals run(List<Path> files) throws IOException {
        if (output != null && files.size() != 1) {
            throw new IllegalArgumentException("an output file is for one input file, not " + files.size());
        }
        int filesChanged = 0;
        int passages = 0;
        int passagesChanged = 0;
        int unconfirmed = 0;
        int refused = 0;
        int givenBack = 0;
        try (AsciidoctorProse asciidoctor = new AsciidoctorProse()) {
            for (Path file : files) {
                DocumentForm.Result result = processFile(asciidoctor, file);
                filesChanged += result.changed() ? 1 : 0;
                passages += result.passages();
                passagesChanged += result.changes().size();
                unconfirmed += result.unconfirmed();
                refused += result.refused();
                givenBack += result.givenBack();
            }
        }
        Totals totals = new Totals(files.size(), filesChanged, passages, passagesChanged, unconfirmed, refused, givenBack);
        out.accept(String.format("%d of %d file(s) %s; %d of %d passage(s) of prose %s.%s", filesChanged, files.size(),
                dryRun ? "are not in the form" : "put in the form", passagesChanged, passages,
                dryRun ? "would change" : "changed",
                unconfirmed + refused + givenBack == 0 ? ""
                        : String.format(" Left as they are: %d Asciidoctor does not confirm, %d whose new lines would "
                                + "change the blocks, %d whose change would change what a reader sees.",
                        unconfirmed, refused, givenBack)));
        return totals;
    }

    /**
     * Puts the prose of one file in the form, and writes it unless this is a dry run.
     *
     * @param asciidoctor the authority, started once for the run
     * @param file        the file
     * @return what was done to it
     * @throws IOException if the file cannot be read or written
     */
    DocumentForm.Result processFile(AsciidoctorProse asciidoctor, Path file) throws IOException {
        // The file's own trailing-newline state survives (IKE-Network/ike-issues#503).
        String raw = Files.readString(file);
        boolean trailingNewline = raw.endsWith("\n");
        List<String> lines = raw.lines().toList();
        Path folder = file.toAbsolutePath().getParent();
        ProseAuthority authority = asciidoctor.in(folder);
        DocumentForm.Result result = DocumentForm.apply(lines, authority);
        if (verbose) {
            for (DocumentForm.Change change : result.changes()) {
                out.accept(String.format("%s:%d-%d: %d line(s) to %d", file, change.first(), change.last(),
                        change.before().size(), change.after().size()));
            }
        }
        if (result.changed()) {
            out.accept(String.format("%s: %d of %d passage(s) %s", file, result.changes().size(), result.passages(),
                    dryRun ? "not in the form" : "put in the form"));
        }
        if (!dryRun && (result.changed() || output != null)) {
            String text = String.join("\n", result.lines());
            Path target = output != null ? output : file;
            Files.writeString(target, trailingNewline ? text + "\n" : text);
            if (output != null) {
                out.accept("Wrote " + target);
            }
        }
        return result;
    }

    /**
     * Collects every {@code *.adoc} file under a folder, skipping {@code target} folders.
     *
     * @param dir    the folder
     * @param result where the files go
     * @throws IOException if the folder cannot be walked
     */
    static void collectAdocFiles(Path dir, List<Path> result) throws IOException {
        PathMatcher matcher = dir.getFileSystem().getPathMatcher("glob:*.adoc");
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                if (d.getFileName() != null && d.getFileName().toString().equals("target")) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (matcher.matches(file.getFileName())) {
                    result.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        result.sort(null);
    }

    private static void printUsage() {
        System.err.println("""
                Usage: semantic-linebreak [options] <file.adoc or folder> ...

                Puts the prose of AsciiDoc files in the one form of semantic line breaks: each sentence
                starts a line; a line ends after every comma, semicolon, colon and dash, and before and,
                or, nor, with, without, but, because, although, though, unless, until, whereas, while,
                if, when, where, whether, rather, which, who and whose; a piece still longer than 72
                columns breaks at a word. Asciidoctor decides what is prose, and a change that would
                change what a reader sees is not made. A second run changes nothing.

                A folder is walked for *.adoc files, skipping target folders.

                Options:
                  -o, --output    Write the result of the one input file here, and leave the file as it is
                  -n, --dry-run   Write nothing; report what would change
                  -v, --verbose   Report each passage that changes
                  -h, --help      Show this message
                """);
    }
}
