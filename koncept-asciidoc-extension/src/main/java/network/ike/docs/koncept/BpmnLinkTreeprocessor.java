/*
 * Copyright © 2026 IKE Network (support@ike.network)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.koncept;

import network.ike.docs.bpmn.BpmnProblem;
import network.ike.docs.koncept.DocumentBpmn.Drawn;
import network.ike.docs.koncept.DocumentBpmn.Place;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.extension.Treeprocessor;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reports what is wrong with the {@code [bpmn]} blocks of a document and checks their links,
 * once the whole document is read (IKE-Network/ike-issues#1520).
 *
 * <p>What is wrong with the text of a block is a warning, and a block with no process line that
 * can be read is an error. Each names the file and the line where Asciidoctor keeps the place of
 * a block, which {@link SourcemapPreprocessor} asks for. The line is that of the block's text
 * where the file can be read, and else the message gives the line inside the block.
 *
 * <p>A pool or a sub-process of a diagram may name another process by the anchor of the block
 * that shows it, and the drawing then leads there. Two things can be wrong with such a link, and
 * each is logged as a fatal finding, which fails a strict documentation build and is a warning
 * in any other:
 *
 * <ul>
 *   <li>nothing has the anchor: not the document, and not an AsciiDoc file of the library the
 *       block was read from;
 *   <li>the file that holds the anchor has no cross reference back to the diagram, so a reader
 *       who follows the link has no way back.
 * </ul>
 *
 * <p>The library is looked in because a topic is also converted alone, and an assembly may take
 * one topic and leave another out. The anchor is then in a file and not in the document. That is
 * not an error. It is logged for information, as Asciidoctor logs a cross reference to an anchor
 * the document does not have, and the diagram is drawn again without that link, so that no link
 * leads nowhere. The Typst backend needs this: it refuses a document with a link to a label that
 * does not exist.
 *
 * <p>The library is the folder the attribute {@code adoc} names, which the documentation build
 * sets to the folder of every topic, and the folder of the block's own file. A folder that is a
 * link is followed, because the build's folder of every topic holds each package as a link to
 * its source. A document that was not read from a file has no library, and the cross reference
 * back is looked for in the document's own text.
 */
public final class BpmnLinkTreeprocessor extends Treeprocessor {

    /** The four ways a file gives an anchor a name, the name written {@code %s}. */
    private static final String DEFINES = "\\[\\[%1$s\\s*(?:,[^\\]]*)?\\]\\]"   // [[name]] and [[name,text]]
            + "|\\[#%1$s[\\].,%%]"                                             // [#name] and [#name.role]
            + "|(?<![\\w-])id\\s*=\\s*\"?%1$s\"?\\s*[,\\]]"                    // [bpmn, id=name]
            + "|(?m:^process:.*@id=%1$s\\s*$)";                                // a [bpmn] block with no id

    /** The line that opens or closes a listing block. */
    private static final Pattern FENCE = Pattern.compile("-{4,}\\s*");

    /** Creates the treeprocessor. */
    public BpmnLinkTreeprocessor() {
    }

    @Override
    public Document process(Document document) {
        Map<String, Object> refs = document.getCatalog().getRefs();
        Map<String, String> texts = new HashMap<>();
        Map<Path, List<Path>> libraries = new HashMap<>();
        for (Drawn drawn : DocumentBpmn.of(document).drawn()) {
            Place block = place(drawn.block());
            report(drawn, block, texts);
            if (drawn.diagram() == null) {
                continue;
            }
            Set<String> targets = new LinkedHashSet<>(drawn.diagram().links().values());
            Set<String> missing = new LinkedHashSet<>();
            for (String target : targets) {
                Object node = refs.get(target);
                if (node == null) {
                    missing.add(target);
                    String holder = holder(document, block, target, libraries, texts);
                    if (holder == null) {
                        log(record(Severity.FATAL, block, "bpmn: the diagram " + drawn.id() + " links to the process "
                                + target + ", and nothing has the anchor " + target));
                    } else {
                        log(record(Severity.INFO, block, "bpmn: the diagram " + drawn.id() + " links to the process "
                                + target + ", which " + Path.of(holder).getFileName() + " shows and this document"
                                + " leaves out; the name is drawn without a link"));
                        if (!refers(texts.get(holder), drawn.id())) {
                            log(record(Severity.FATAL, new Place(holder, Path.of(holder).getParent().toString(), 0),
                                    backMessage(drawn.id(), target)));
                        }
                    }
                } else if (!refersBack(document, node, drawn.id(), texts)) {
                    Place place = place(node);
                    log(record(Severity.FATAL, place != null ? place : block, backMessage(drawn.id(), target)));
                }
            }
            if (!missing.isEmpty()) {
                BpmnBlockProcessor.redraw(document, drawn, anchor -> !missing.contains(anchor));
            }
        }
        return document;
    }

    private static String backMessage(String diagram, String target) {
        return "bpmn: the diagram " + diagram + " links to " + target + ", and the text with that anchor has no cross"
                + " reference back: xref:" + diagram + "[…]";
    }

    /**
     * The file of the block's library that gives an anchor its name; null when none does, or when
     * the block was not read from a file. The files are listed once for a library, and each is
     * read once.
     */
    private static String holder(Document document, Place block, String anchor, Map<Path, List<Path>> libraries,
                                 Map<String, String> texts) {
        if (block == null || block.file() == null) {
            return null;
        }
        Pattern defines = Pattern.compile(DEFINES.formatted(Pattern.quote(anchor)));
        for (Path root : library(document, block)) {
            for (Path file : libraries.computeIfAbsent(root, BpmnLinkTreeprocessor::adocFiles)) {
                String text = texts.computeIfAbsent(file.toString(), BpmnLinkTreeprocessor::read);
                if (text != null && defines.matcher(text).find()) {
                    return file.toString();
                }
            }
        }
        return null;
    }

    /** The folders of the block's library: the folder of the block's file, then the one {@code adoc} names. */
    private static List<Path> library(Document document, Place block) {
        List<Path> roots = new ArrayList<>();
        try {
            Path folder = Path.of(block.file()).toAbsolutePath().normalize().getParent();
            if (folder != null && Files.isDirectory(folder)) {
                roots.add(folder);
            }
            Object adoc = document.getAttribute("adoc");
            if (adoc != null && !adoc.toString().isBlank()) {
                Path named = Path.of(adoc.toString()).toAbsolutePath().normalize();
                if (Files.isDirectory(named) && !roots.contains(named)) {
                    roots.add(named);
                }
            }
        } catch (RuntimeException notAFolder) {
            // a value that names no folder is no part of the library
        }
        return roots;
    }

    /**
     * The {@code .adoc} files under a folder, in the order of their paths. A folder that is a link
     * is followed. Hidden folders and build output are left out, and so is what cannot be read.
     */
    private static List<Path> adocFiles(Path root) {
        List<Path> files = new ArrayList<>();
        try {
            Files.walkFileTree(root, EnumSet.of(FileVisitOption.FOLLOW_LINKS), 32, new SimpleFileVisitor<>() {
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
                    if (attrs.isRegularFile() && file.getFileName().toString().endsWith(".adoc")) {
                        files.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException failure) {
                    return FileVisitResult.CONTINUE;         // a link that leads in a circle, or a file that is gone
                }
            });
        } catch (IOException unreadable) {
            // a folder that cannot be walked holds no anchor
        }
        files.sort(null);
        return files;
    }

    /** Logs what is wrong with a block's text, each finding on its line of the file where that can be told. */
    private void report(Drawn drawn, Place block, Map<String, String> texts) {
        Place content = content(block, texts);
        for (BpmnProblem problem : drawn.problems()) {
            if (problem.line() > 0 && content != null) {
                log(record(Severity.WARN, content.atLine(problem.line()), "bpmn: " + problem.message()));
            } else {
                log(record(Severity.WARN, block, "bpmn: " + (problem.line() > 0 ? "line " + problem.line()
                        + " of the block: " : "") + problem.message()));
            }
        }
        if (drawn.diagram() == null) {
            log(record(Severity.ERROR, block, "bpmn: the block has no process line that can be read,"
                    + " so it is written as text"));
        }
    }

    /**
     * Where a block's text begins: the line after its fence, the first line of four or more
     * hyphens at or after the block's own place. Null when the file cannot be read.
     */
    private static Place content(Place block, Map<String, String> texts) {
        if (block == null || block.file() == null || block.line() <= 0) {
            return null;
        }
        String text = texts.computeIfAbsent(block.file(), BpmnLinkTreeprocessor::read);
        if (text == null) {
            return null;
        }
        List<String> lines = text.lines().toList();
        for (int i = block.line() - 1; i < lines.size(); i++) {
            if (FENCE.matcher(lines.get(i)).matches()) {
                return new Place(block.file(), block.dir(), i + 2);
            }
        }
        return null;
    }

    private static LogRecord record(Severity severity, Place place, String message) {
        return place == null ? new LogRecord(severity, message) : new LogRecord(severity, place, message);
    }

    /** Whether the text that holds a node refers to an anchor: its file, or else the document's text. */
    private static boolean refersBack(Document document, Object node, String anchor, Map<String, String> texts) {
        Place place = place(node);
        String file = place == null ? null : place.file();
        String text;
        if (file == null) {
            text = document.getSource();
        } else {
            text = texts.computeIfAbsent(file, BpmnLinkTreeprocessor::read);
        }
        return refers(text, anchor);
    }

    /** Whether a text has a cross reference to an anchor; a text that could not be read is not judged. */
    private static boolean refers(String text, String anchor) {
        if (text == null) {
            return true;
        }
        String name = Pattern.quote(anchor);
        return Pattern.compile("xref:" + name + "(?:\\.adoc)?\\[|<<" + name + "\\s*[,>]").matcher(text).find();
    }

    /** A file's text; null when it cannot be read, and then nothing is said about it. */
    private static String read(String file) {
        try {
            return Files.readString(Path.of(file), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Where a node of the document was read from: its own place, or that of the block it is in. */
    private static Place place(Object node) {
        Object current = node;
        while (current instanceof ContentNode content) {
            if (content instanceof StructuralNode structural && structural.getSourceLocation() != null) {
                Cursor at = structural.getSourceLocation();
                return new Place(at.getFile(), at.getDir(), at.getLineNumber());
            }
            current = content.getParent();
        }
        return null;
    }
}
