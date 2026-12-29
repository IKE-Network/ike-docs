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
package network.ike.docs.figure;

import network.ike.docs.figure.Figure.Anchor;
import network.ike.docs.figure.Figure.Circle;
import network.ike.docs.figure.Figure.Polygon;
import network.ike.docs.figure.Figure.Polyline;
import network.ike.docs.figure.Figure.Rect;
import network.ike.docs.figure.Figure.Stroke;
import network.ike.docs.figure.Figure.Text;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** A figure written as Typst code (IKE-Network/ike-issues#1519). */
class FigureTypstTest {

    private static final Stroke INK = Stroke.solid("#222222", 2);

    /** A figure with every kind of mark, every anchor of text, a turned line, a dash and two links. */
    private static Figure everything() {
        return new Figure(200, 100, "test-figure", List.of(
                new Rect(10, 10, 60, 40, 8, "#ffffff", 1, INK, "box", "other-process"),
                new Text(40, 24, "A \"quoted\" \\ name", 12, false, false, "#0b5cad", Anchor.MIDDLE, false, "name",
                        "other-process"),
                new Rect(80, 10, 30, 20, "#eeeeee", 0.5, null, "square"),
                new Circle(130, 30, 12, null, INK, "ring", "third"),
                new Polygon(new double[] {150, 10, 170, 30, 150, 50}, "#222222", Stroke.solid("#222222", 1), "head"),
                new Polyline(new double[] {10, 70, 100, 70, 100, 90}, new Stroke("#222222", 1.5, 8), "dashes"),
                new Text(190, 60, "End", 10, true, true, "#222222", Anchor.END, false, "end", null),
                new Text(5, 60, "Begin", 10, false, false, "#222222", "begin"),
                new Text(180, 50, "Upward", 11, false, false, "#222222", Anchor.MIDDLE, true, "turned", null)));
    }

    @Test
    void theCodeIsOneBoxTheSizeOfTheFigure() {
        String written = FigureTypst.write(everything());

        assertTrue(written.startsWith("// test-figure\n#box(width: 200pt, height: 100pt, {\n"), written);
        assertTrue(written.endsWith("})\n"), written);
    }

    @Test
    void aMarkThatLeadsToAnAnchorIsInsideALinkToItsLabel() {
        String written = FigureTypst.write(everything());

        assertTrue(written.contains("place(dx: 10pt, dy: 10pt, link(label(\"other-process\"), rect(width: 60pt, "
                + "height: 40pt, radius: 8pt, "), written);
        assertTrue(written.contains("link(label(\"other-process\"), underline(text(size: 12pt, "), written);
        assertTrue(written.contains("link(label(\"third\"), circle(radius: 12pt, "), written);
        assertEquals(3, written.split("link\\(label\\(", -1).length - 1, written);
    }

    @Test
    void textIsSetByItsAnchorAndATurnedLineIsTurnedAboutItsPlace() {
        String written = FigureTypst.write(everything());

        assertTrue(written.contains("place(dx: 5pt, dy: 60pt, text(size: 10pt, top-edge: 0.8em, "
                + "fill: rgb(\"#222222\"), \"Begin\"))"), written);
        assertTrue(written.contains("place(dx: 190pt, dy: 60pt, move(dx: -2000pt, box(width: 2000pt, align(right, "
                + "text(size: 10pt, top-edge: 0.8em, weight: \"bold\", style: \"italic\", "), written);
        assertTrue(written.contains("place(dx: 180pt, dy: 50pt, rotate(-90deg, origin: top + left, move(dx: -1000pt, "
                + "box(width: 2000pt, align(center, text(size: 11pt, "), written);
        assertTrue(written.contains("\"A \\\"quoted\\\" \\\\ name\""), written);
    }

    @Test
    void aDashedLineHasDashesOfItsLengthAndASquareRectangleHasNoRadius() {
        String written = FigureTypst.write(everything());

        assertTrue(written.contains("dash: (array: (8pt, 8pt), phase: 0pt)"), written);
        assertTrue(written.contains("place(dx: 80pt, dy: 10pt, rect(width: 30pt, height: 20pt, "
                + "fill: rgb(\"#eeeeee\").transparentize(50%), stroke: none))"), written);
    }

    /**
     * Compiles the code with Typst, where the {@code typst} program is installed, and is passed
     * over elsewhere. A document that has the two anchors compiles, and one that lacks them is
     * refused.
     */
    @Test
    void theCodeCompilesWhereTypstIsInstalled(@TempDir Path folder) throws IOException, InterruptedException {
        assumeTrue(typst(folder, "#box[]") == 0, "the typst program is not installed");
        String figure = FigureTypst.write(everything());

        assertEquals(0, typst(folder, figure + "\n#[Other] <other-process>\n#[Third] <third>\n"), figure);
        assertTrue(typst(folder, figure) != 0, "a link to an anchor that the document does not have is refused");
    }

    /** Compiles a document, and gives the exit value of the program, or -1 where it cannot be run. */
    private static int typst(Path folder, String document) throws IOException, InterruptedException {
        Path source = folder.resolve("figure.typ");
        Files.writeString(source, "#set page(width: auto, height: auto)\n" + document, StandardCharsets.UTF_8);
        Process process;
        try {
            process = new ProcessBuilder("typst", "compile", source.toString(), folder.resolve("figure.pdf").toString())
                    .redirectErrorStream(true).redirectOutput(folder.resolve("typst.log").toFile()).start();
        } catch (IOException notInstalled) {
            return -1;
        }
        if (!process.waitFor(60, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            return -1;
        }
        return process.exitValue();
    }
}
