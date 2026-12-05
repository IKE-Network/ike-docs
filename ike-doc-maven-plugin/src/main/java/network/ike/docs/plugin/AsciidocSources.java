package network.ike.docs.plugin;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Which files of an AsciiDoc source directory are documents and which are
 * resources, by the rules {@code asciidoctor-maven-plugin} 3.2.0 applied for
 * ike-platform's {@code doc-pipeline} profile (IKE-Network/ike-issues#1440).
 *
 * <ul>
 *   <li>A document has the extension {@code .adoc}, {@code .ad}, {@code .asc}
 *       or {@code .asciidoc}.</li>
 *   <li>A file or folder whose name begins with an underscore is internal:
 *       neither converted nor copied, nor is anything below it.</li>
 *   <li>A file or folder whose name begins with a dot is hidden, and is
 *       skipped the same way.</li>
 *   <li>Every other file is a resource, copied into each output folder at
 *       its relative path, except the docinfo files, which Asciidoctor reads
 *       in place.</li>
 * </ul>
 */
final class AsciidocSources {

    private static final List<String> DOCUMENT_EXTENSIONS =
            List.of(".adoc", ".ad", ".asc", ".asciidoc");

    private AsciidocSources() {
    }

    /**
     * The documents of a source directory, in path order.
     *
     * @param root the source directory
     * @return the documents to convert
     */
    static List<Path> documents(Path root) {
        return walk(root).filter(AsciidocSources::isDocument).toList();
    }

    /**
     * The resources of a source directory, in path order.
     *
     * @param root the source directory
     * @return the files to copy into each output folder
     */
    static List<Path> resources(Path root) {
        return walk(root)
                .filter(p -> !isDocument(p))
                .filter(p -> !isDocinfo(p.getFileName().toString()))
                .toList();
    }

    /**
     * Copy the resources of a source directory into an output folder,
     * keeping their relative paths and replacing what is there.
     *
     * @param root   the source directory
     * @param target the output folder
     * @return the number of files copied
     */
    static int copyResources(Path root, Path target) {
        List<Path> resources = resources(root);
        try {
            for (Path source : resources) {
                Path to = target.resolve(root.relativize(source).toString());
                Files.createDirectories(to.getParent());
                Files.copy(source, to, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not copy resources from " + root, e);
        }
        return resources.size();
    }

    /**
     * A document written over an earlier one of the same name.
     *
     * @param earlier the document whose output is replaced
     * @param later   the document whose output replaces it
     */
    record Overwrite(Path earlier, Path later) {
    }

    /**
     * The documents of one output that are written over an earlier one. An
     * output folder is flat: each document is written under its own name,
     * without its folders, so of two documents with the same name the one
     * converted later replaces the other. {@code asciidoctor-maven-plugin}
     * warned of each, and the goal warns of them too.
     *
     * @param documents the documents of one output, in conversion order
     * @return each document written over an earlier one, in conversion order
     */
    static List<Overwrite> overwrites(List<Path> documents) {
        Map<String, Path> written = new HashMap<>();
        List<Overwrite> overwrites = new ArrayList<>();
        for (Path document : documents) {
            Path earlier = written.put(outputName(document), document);
            if (earlier != null) {
                overwrites.add(new Overwrite(earlier, document));
            }
        }
        return overwrites;
    }

    /** A document's name without its AsciiDoc extension: the name of its output. */
    private static String outputName(Path document) {
        String name = document.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /**
     * Whether a path names an AsciiDoc document.
     *
     * @param path the path
     * @return true for the four AsciiDoc extensions
     */
    static boolean isDocument(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return DOCUMENT_EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    /**
     * Whether a file name is a docinfo file, which stays in the source
     * directory: {@code docinfo.html}, {@code docinfo-header.html},
     * {@code docinfo-footer.html}, their {@code <name>-} forms, and the same
     * with {@code .xml}.
     *
     * @param name the file name
     * @return true for a docinfo file
     */
    static boolean isDocinfo(String name) {
        for (String extension : List.of(".html", ".xml")) {
            for (String kind : List.of("docinfo", "docinfo-header", "docinfo-footer")) {
                String file = kind + extension;
                if (name.equals(file) || name.endsWith("-" + file)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Every regular file below the root that is neither internal nor hidden. */
    private static Stream<Path> walk(Path root) {
        if (!Files.isDirectory(root)) {
            return Stream.empty();
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(p -> isVisible(root.relativize(p)))
                    .sorted()
                    .toList()
                    .stream();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + root, e);
        }
    }

    /** No part of the relative path begins with an underscore or a dot. */
    private static boolean isVisible(Path relative) {
        for (Path part : relative) {
            String name = part.toString();
            if (name.startsWith("_") || name.startsWith(".")) {
                return false;
            }
        }
        return true;
    }
}
