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
package network.ike.docs.koncept;

import org.asciidoctor.ast.Document;
import org.asciidoctor.extension.IncludeProcessor;
import org.asciidoctor.extension.PreprocessorReader;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An include that names a document by its identity rather than by its path:
 * {@code include::k:uuid=<id>[title="Case for the teaching conference"]}, the form Komet writes
 * with <em>Insert › Include Document…</em> (IKE-Network/ike-issues#1313, decision 9 of
 * {@code plan-2026-11-28-documents-kept-only-here}).
 *
 * <p>Komet resolves such an include against its knowledge base, where the document may be saved
 * only in the knowledge base, with no file anywhere. A render outside Komet has no knowledge base
 * to ask, so it looks for a file instead: under the document's source folder (its base directory,
 * the folder of the document, and the folder the {@code adoc} attribute names, when set) the
 * {@code .adoc} file whose header names that identity with {@code :document-id:}, as Komet reads
 * it ({@link #declared}). The include is then the built-in one of that file, with the directive's
 * other attributes ({@code leveloffset}, {@code tag}, {@code lines}) as written.
 *
 * <p>When no file there names the identity, the include shows one line in its place:
 * <em>Not shown here: &lt;title&gt; is kept in a knowledge base. Open this document in Komet to
 * read it.</em> The title is the directive's {@code title} attribute, since nothing outside Komet
 * can look it up. Two files that name one identity are not chosen between: the render logs both
 * and shows the line, as Komet refuses such a pair.
 */
public class DocumentIdIncludeProcessor extends IncludeProcessor {

    /** The target prefix that names a document by its identity, as a {@code k:uuid=} reference does. */
    static final String PREFIX = "k:uuid=";

    /** The header attribute that names a document's identity. */
    static final String ATTRIBUTE = "document-id";

    /** The role of the paragraph that stands for a document not shown. */
    static final String ROLE = "not-shown";

    private static final Pattern ID = Pattern.compile("^:" + ATTRIBUTE + ":(?:[ \\t]+(.*))?$");
    private static final Pattern ENTRY = Pattern.compile("^:!?\\w[\\w-]*!?:(?:[ \\t].*)?$");
    private static final Pattern TITLE = Pattern.compile("^=[ \\t]+\\S.*$");
    private static final Pattern COMMENT_BLOCK = Pattern.compile("^/{4,}$");

    /** What else may stand above the title: a comment, a line in brackets such as the title's anchor, an include or a condition. */
    private static final Pattern ABOVE_TITLE = Pattern.compile(
            "^(?://(?!/).*|\\[.*]|include::.*\\[.*]|(?:ifdef|ifndef)::.+\\[.*]|ifeval::\\[.*]|endif::.*\\[])$");

    /** The mark some programs put before the first letter of a file. */
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    /** The identity each file's header names, by real path, kept while the file is unchanged. */
    private static final Map<Path, Header> HEADERS = new ConcurrentHashMap<>();

    /** One file's header as last read: the identity it names, and when and how big the file was then. */
    private record Header(long modified, long size, Optional<UUID> identity) { }

    /** Creates the processor. */
    public DocumentIdIncludeProcessor() {
    }

    @Override
    public boolean handles(String target) {
        return target != null && target.strip().startsWith(PREFIX);
    }

    @Override
    public void process(Document document, PreprocessorReader reader, String target, Map<String, Object> attributes) {
        String value = target.strip().substring(PREFIX.length()).strip();
        String title = title(attributes);
        UUID identity;
        try {
            identity = UUID.fromString(value);
        } catch (IllegalArgumentException notAUuid) {
            log(new LogRecord(Severity.WARN, "include::" + target + "[]: " + value + " is not a document ID"));
            reader.pushInclude(placeholder(title), null, target, 1, Map.of());
            return;
        }
        List<Path> found = filesNaming(identity, roots(document));
        if (found.size() == 1) {
            // the built-in include of the file found, so its tags, lines and level offset are honored as for any include
            reader.pushInclude("include::" + found.getFirst() + "[" + attributeList(attributes) + "]", null, target, 1, Map.of());
            return;
        }
        if (found.size() > 1) {
            StringJoiner files = new StringJoiner(", ");
            found.forEach(file -> files.add(file.toString()));
            log(new LogRecord(Severity.ERROR, "include::" + target + "[]: more than one file names document ID " + identity
                    + " in its header (" + files + "); neither is included"));
        }
        reader.pushInclude(placeholder(title), null, target, 1, Map.of());
    }

    /**
     * The line that stands for a document a render outside Komet cannot show.
     *
     * @param title the document's title, as the include names it; blank when it names none
     * @return the paragraph, with its role
     */
    static String placeholder(String title) {
        String named = title == null || title.isBlank() ? "the included document" : title.strip();
        return "[." + ROLE + "]\nNot shown here: " + named + " is kept in a knowledge base. Open this document in Komet to read it.";
    }

    /**
     * The identity a file's header names, by the rule of Komet's own reader ({@code DocumentHeader} in
     * {@code komet-stamped-document-plugin}), since Komet writes the entry.
     *
     * <p>Comments, attribute entries, lines in brackets, includes, conditions and blank lines may stand above the
     * title, as in the topics of the lab, which have their title below a blank line. The first blank line under the
     * title ends the header. In a file without a title, the first line that is none of these ends it. An entry inside
     * a comment block, or in the value of the entry above it, is not one of the header's.
     *
     * @param lines the file's lines, read only as far as the header goes
     * @return the identity of the first {@code :document-id:} entry, or empty when the header has none or it is not a UUID
     */
    static Optional<UUID> declared(Iterable<String> lines) {
        boolean first = true;
        boolean titled = false;
        boolean continued = false;
        String commentEnd = null;
        for (String written : lines) {
            String line = (first && written.startsWith(BYTE_ORDER_MARK) ? written.substring(1) : written).stripTrailing();
            first = false;
            if (commentEnd != null) {
                commentEnd = line.equals(commentEnd) ? null : commentEnd;
                continue;
            }
            if (continued && !line.isEmpty()) {
                continued = line.endsWith(" \\");
                continue;
            }
            continued = false;
            Matcher id = ID.matcher(line);
            if (id.matches()) {
                return uuid(id.group(1));
            }
            if (line.isEmpty()) {
                if (titled) {
                    return Optional.empty();
                }
            } else if (COMMENT_BLOCK.matcher(line).matches()) {
                commentEnd = line;
            } else if (ENTRY.matcher(line).matches()) {
                continued = line.endsWith(" \\");
            } else if (!titled) {
                titled = TITLE.matcher(line).matches();
                if (!titled && !ABOVE_TITLE.matcher(line).matches()) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<UUID> uuid(String value) {
        try {
            return value == null ? Optional.empty() : Optional.of(UUID.fromString(value.strip()));
        } catch (IllegalArgumentException notAUuid) {
            return Optional.empty();
        }
    }

    /**
     * The {@code .adoc} files under the roots whose header names the identity, each once by its
     * real path, so a file reached through a link or under two roots is one file.
     *
     * @param identity the document's identity
     * @param roots    the folders to look in
     * @return the files, in the order found
     */
    static List<Path> filesNaming(UUID identity, List<Path> roots) {
        Set<Path> found = new LinkedHashSet<>();
        for (Path root : roots) {
            for (Path file : adocFiles(root)) {
                Path real;
                try {
                    real = file.toRealPath();
                } catch (IOException gone) {
                    continue;
                }
                if (header(real).filter(identity::equals).isPresent()) {
                    found.add(real);
                }
            }
        }
        return List.copyOf(found);
    }

    /** The folders a document's includes by identity are looked for in: its base directory, its own folder, and the {@code adoc} folder. */
    private static List<Path> roots(Document document) {
        Set<Path> candidates = new LinkedHashSet<>();
        Object baseDir = document.getOptions().get("base_dir");
        addRoot(candidates, baseDir);
        addRoot(candidates, document.getAttribute("docdir"));
        addRoot(candidates, document.getAttribute("adoc"));
        List<Path> roots = new ArrayList<>();
        for (Path candidate : candidates) {
            if (candidates.stream().noneMatch(other -> !other.equals(candidate) && candidate.startsWith(other))) {
                roots.add(candidate);                        // a folder under another root is walked with it
            }
        }
        return roots;
    }

    private static void addRoot(Set<Path> roots, Object value) {
        if (value == null || value.toString().isBlank()) {
            return;
        }
        try {
            Path path = Path.of(value.toString()).toAbsolutePath().normalize();
            if (Files.isDirectory(path)) {
                roots.add(path.toRealPath());
            }
        } catch (IOException | RuntimeException notAFolder) {
            // a value that names no folder is no root
        }
    }

    /** The {@code .adoc} files under a folder, links to files included, build output and hidden folders left out. */
    private static List<Path> adocFiles(Path root) {
        List<Path> files = new ArrayList<>();
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    String name = dir.getFileName() == null ? "" : dir.getFileName().toString();
                    if (!dir.equals(root) && (name.startsWith(".") || name.equals("target") || name.equals("node_modules"))) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (file.getFileName().toString().endsWith(".adoc") && Files.isRegularFile(file)) {
                        files.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException failure) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException unreadable) {
            // a folder that cannot be walked holds nothing to include
        }
        return files;
    }

    /** The identity a file's header names, read again only when the file has changed. */
    private static Optional<UUID> header(Path file) {
        try {
            BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            long modified = attrs.lastModifiedTime().toMillis();
            Header known = HEADERS.get(file);
            if (known != null && known.modified() == modified && known.size() == attrs.size()) {
                return known.identity();
            }
            Optional<UUID> identity;
            try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                identity = declared(in.lines()::iterator);
            }
            HEADERS.put(file, new Header(modified, attrs.size(), identity));
            return identity;
        } catch (IOException | RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    /** The directive's title attribute, which only the placeholder uses. */
    private static String title(Map<String, Object> attributes) {
        Object title = attributes == null ? null : attributes.get("title");
        return title == null ? "" : title.toString();
    }

    /** The directive's attributes other than its title, as an attribute list the built-in include reads. */
    static String attributeList(Map<String, Object> attributes) {
        if (attributes == null) {
            return "";
        }
        StringJoiner list = new StringJoiner(",");
        attributes.forEach((name, value) -> {
            if (name == null || name.equals("title") || name.chars().allMatch(Character::isDigit) || value == null) {
                return;                                      // a positional value means nothing to an include
            }
            String text = value.toString();
            boolean quote = text.isEmpty() || text.contains(",") || text.contains("\"") || text.contains(" ") || text.contains("]");
            list.add(name + "=" + (quote ? "\"" + text.replace("\"", "\\\"") + "\"" : text));
        });
        return list.toString();
    }
}
