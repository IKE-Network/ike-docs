package network.ike.docs.plugin;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scans generated AsciiDoc output for common conversion problems.
 *
 * <p>Detects missing includes, broken cross-references and missing images.
 * Results are returned as a list of {@link Issue} records for the caller to
 * log or fail the build.
 *
 * <p>It does not look for unresolved attribute references. Read from the
 * finished output, {@code {name}} cannot be told from an example of the
 * syntax in a listing or in prose, and on five IKE documents 38 of 56 such
 * findings were examples (IKE-Network/ike-issues#1440). Asciidoctor reports
 * a reference to an attribute that has no value itself, under
 * {@code attribute-missing=warn}, which {@link AsciidocAttributeSet} sets.
 */
public class OutputValidator {

    /** Creates a new output validator. */
    public OutputValidator() {}

    /** AsciidoctorJ's marker for a missing include directive. */
    private static final String UNRESOLVED_INCLUDE = "Unresolved directive in";

    /** Broken cross-reference marker. */
    private static final String BROKEN_XREF = "[broken]";

    /** HTML image tag — group 1 captures the src path. */
    private static final Pattern IMG_SRC =
            Pattern.compile("<img[^>]+src=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);

    /** Severity levels for validation issues. */
    public enum Severity {
        /** Non-fatal issue (e.g., missing image). */
        WARNING,
        /** Fails the build in strict mode (e.g., an unresolved include). */
        ERROR
    }

    /**
     * A single validation issue found in a generated file.
     *
     * @param file     the file containing the issue
     * @param line     the 1-based line number
     * @param severity WARNING or ERROR
     * @param message  human-readable description
     */
    public record Issue(Path file, int line, Severity severity, String message) {

        @Override
        public String toString() {
            return "%s:%d — %s".formatted(file.getFileName(), line, message);
        }
    }

    /**
     * Validate all files in the given output directory.
     *
     * @param outputDir the directory to scan
     * @param backend   the backend that produced the output
     * @return list of issues found (empty if clean)
     * @throws IOException if directory traversal fails
     */
    public List<Issue> validate(Path outputDir, Backend backend) throws IOException {
        if (!Files.isDirectory(outputDir)) {
            return List.of();
        }

        List<Issue> issues = new ArrayList<>();
        String extension = switch (backend) {
            case HTML -> "*.html";
            case DOCBOOK -> "*.xml";
            case PDF -> null; // binary — skip
            case TYPST -> "*.typ";
        };

        if (extension == null) {
            return issues;
        }

        PathMatcher matcher = outputDir.getFileSystem().getPathMatcher("glob:" + extension);

        Files.walkFileTree(outputDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (matcher.matches(file.getFileName())) {
                    validateFile(file, backend, issues);
                }
                return FileVisitResult.CONTINUE;
            }
        });

        return issues;
    }

    private void validateFile(Path file, Backend backend, List<Issue> issues) throws IOException {
        List<String> lines = Files.readAllLines(file);

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int lineNum = i + 1;

            // Unresolved include directives
            if (line.contains(UNRESOLVED_INCLUDE)) {
                issues.add(new Issue(file, lineNum, Severity.ERROR,
                        "Unresolved include directive"));
            }

            // Broken cross-references
            if (line.contains(BROKEN_XREF)) {
                issues.add(new Issue(file, lineNum, Severity.ERROR,
                        "Broken cross-reference"));
            }

            // Missing images (HTML only)
            if (backend == Backend.HTML) {
                Matcher imgMatcher = IMG_SRC.matcher(line);
                while (imgMatcher.find()) {
                    String src = imgMatcher.group(1);
                    if (!src.startsWith("data:") && !src.startsWith("http")) {
                        Path imgPath = file.getParent().resolve(src);
                        if (!Files.exists(imgPath)) {
                            issues.add(new Issue(file, lineNum, Severity.WARNING,
                                    "Missing image: " + src));
                        }
                    }
                }
            }
        }
    }
}
