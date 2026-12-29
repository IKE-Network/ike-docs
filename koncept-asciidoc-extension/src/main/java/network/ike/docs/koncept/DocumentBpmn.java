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

import network.ike.docs.bpmn.BpmnDiagram;
import network.ike.docs.bpmn.BpmnProblem;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.Document;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The {@code [bpmn]} blocks one document has read so far, kept until the whole document is
 * read. A link in a diagram may lead to an anchor further down, and a block learns the file and
 * the line it was read from only after it is made. So {@link BpmnLinkTreeprocessor} checks the
 * links and reports what is wrong after the last block, and the block that draws does neither.
 */
final class DocumentBpmn {

    private static final Map<Document, DocumentBpmn> BY_DOCUMENT = new WeakHashMap<>();

    private final List<Drawn> drawn = new ArrayList<>();

    private DocumentBpmn() {
    }

    static synchronized DocumentBpmn of(Document document) {
        return BY_DOCUMENT.computeIfAbsent(document, d -> new DocumentBpmn());
    }

    synchronized void add(Drawn diagram) {
        drawn.add(diagram);
    }

    /** The diagrams drawn, in the order of the document. */
    synchronized List<Drawn> drawn() {
        return List.copyOf(drawn);
    }

    /**
     * One block as it was read and drawn.
     *
     * @param id       the block's id, which is the anchor a link to the diagram leads to; null
     *                 when the text gave no diagram
     * @param diagram  the diagram; null when the text has no process line that can be read
     * @param title    the block's title; null when it has none
     * @param caption  what stands before the title, such as {@code Figure 3. }; empty for nothing
     * @param alt      what the diagram shows, for a reader who does not see it; null for nothing
     * @param problems what is wrong with the block, each on a line of the block's text or on none
     * @param block    the block the drawing is in, or the listing that shows a text with no diagram
     */
    record Drawn(String id, BpmnDiagram diagram, String title, String caption, String alt, List<BpmnProblem> problems,
                 Block block) {

        /** Keeps the list so that it cannot change. */
        Drawn {
            problems = List.copyOf(problems);
        }
    }

    /**
     * A line of a source file, for a message.
     *
     * @param file the file; null when the text was not read from a file
     * @param dir  the file's folder; null when it is not known
     * @param line the line, counted from 1; 0 when it is not known
     */
    record Place(String file, String dir, int line) implements Cursor {

        /** The place a number of lines further down, where line 1 is this place. */
        Place atLine(int number) {
            return number <= 1 || line <= 0 ? this : new Place(file, dir, line + number - 1);
        }

        @Override
        public int getLineNumber() {
            return line;
        }

        @Override
        public String getPath() {
            return file == null ? null : Path.of(file).getFileName().toString();
        }

        @Override
        public String getDir() {
            return dir;
        }

        @Override
        public String getFile() {
            return file;
        }

        /** The place as a log line names it, as Asciidoctor names its own. */
        @Override
        public String toString() {
            String path = getPath();
            return (path == null ? "<stdin>" : path) + ": line " + line;
        }
    }
}
