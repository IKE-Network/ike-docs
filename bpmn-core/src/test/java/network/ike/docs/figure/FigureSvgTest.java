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
import network.ike.docs.figure.Figure.Mark;
import network.ike.docs.figure.Figure.Polygon;
import network.ike.docs.figure.Figure.Polyline;
import network.ike.docs.figure.Figure.Rect;
import network.ike.docs.figure.Figure.Stroke;
import network.ike.docs.figure.Figure.Text;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A figure written as SVG (IKE-Network/ike-issues#1519): the document is read back as XML. */
class FigureSvgTest {

    private static final Stroke INK = Stroke.solid("#222222", 2);

    private static Element svg(Mark... marks) throws Exception {
        return parse(FigureSvg.write(new Figure(200, 100, "test-figure", List.of(marks))));
    }

    private static Element parse(String written) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(written)));
        return document.getDocumentElement();
    }

    private static List<Element> children(Element parent) {
        List<Element> children = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            if (nodes.item(i).getNodeType() == Node.ELEMENT_NODE) {
                children.add((Element) nodes.item(i));
            }
        }
        return children;
    }

    @Test
    void theDocumentIsTheSizeOfTheFigureAndHasItsRole() throws Exception {
        Element svg = svg(new Rect(1, 2, 30, 40, "#ffffff", 1, INK, "box"));

        assertEquals("svg", svg.getLocalName());
        assertEquals("http://www.w3.org/2000/svg", svg.getNamespaceURI());
        assertEquals("test-figure", svg.getAttribute("class"));
        assertEquals("200", svg.getAttribute("width"));
        assertEquals("100", svg.getAttribute("height"));
        assertEquals("0 0 200 100", svg.getAttribute("viewBox"));
    }

    @Test
    void aRectangleHasRoundCornersOnlyWhenItHasARadius() throws Exception {
        Element svg = svg(new Rect(1, 2, 30, 40, "#ffffff", 1, INK, "square"),
                new Rect(1, 2, 30, 40, 10, "#ffffff", 1, INK, "round", null));

        Element square = children(svg).get(0);
        Element round = children(svg).get(1);
        assertFalse(square.hasAttribute("rx"));
        assertEquals("10", round.getAttribute("rx"));
        assertEquals("10", round.getAttribute("ry"));
        assertEquals("round", round.getAttribute("class"));
    }

    @Test
    void marksThatFollowOneAnotherAndLeadToOneAnchorAreInOneLink() throws Exception {
        Element svg = svg(new Rect(0, 0, 10, 10, null, 1, INK, "before"),
                new Rect(0, 0, 50, 20, 0, null, 1, INK, "box", "other-process"),
                new Text(25, 4, "Other", 12, false, false, "#0000ff", Anchor.MIDDLE, false, "name", "other-process"),
                new Circle(5, 5, 3, null, INK, "ring", "third"),
                new Polyline(new double[] {0, 0, 5, 5}, INK, "after"));

        List<Element> top = children(svg);
        assertEquals(List.of("rect", "a", "a", "polyline"), top.stream().map(Element::getLocalName).toList());
        Element first = top.get(1);
        assertEquals("#other-process", first.getAttribute("href"));
        assertEquals("#other-process", first.getAttributeNS("http://www.w3.org/1999/xlink", "href"));
        assertEquals(List.of("rect", "text"), children(first).stream().map(Element::getLocalName).toList());
        assertEquals("underline", children(first).get(1).getAttribute("text-decoration"));
        assertEquals("#third", top.get(2).getAttribute("href"));
        assertEquals(List.of("circle"), children(top.get(2)).stream().map(Element::getLocalName).toList());
    }

    @Test
    void aNamedFigureTellsAReaderWhoDoesNotSeeItWhatItIsAndWhatItShows() throws Exception {
        Figure plain = new Figure(10, 10, "plain", List.of(new Rect(1, 2, 3, 4, "#ffffff", 1, INK, "box")));
        Figure linked = new Figure(10, 10, "linked",
                List.of(new Rect(1, 2, 3, 4, 0, "#ffffff", 1, INK, "box", "elsewhere")));

        Element image = parse(FigureSvg.write(plain, " Loans & returns ", "A book goes out, and comes back."));
        Element group = parse(FigureSvg.write(linked, "Loans", " "));

        assertEquals("img", image.getAttribute("role"));
        assertEquals("Loans & returns", image.getAttribute("aria-label"));
        assertEquals("desc", children(image).getFirst().getLocalName());
        assertEquals("A book goes out, and comes back.", children(image).getFirst().getTextContent());
        assertEquals("group", group.getAttribute("role"), "a reader must reach the links");
        assertEquals("a", children(group).getFirst().getLocalName(), "a blank description is none");
        assertFalse(FigureSvg.write(plain).contains("role="), "a figure with no name says nothing of one");
        assertFalse(FigureSvg.write(plain, null, null).contains("<desc"));
    }

    @Test
    void aFigureWithNoLinkSaysNothingOfLinks() {
        String written = FigureSvg.write(new Figure(10, 10, "plain",
                List.of(new Text(1, 1, "Plain", 12, false, false, "#000000", "name"))));

        assertFalse(written.contains("xlink"), written);
        assertFalse(written.contains("<a "), written);
        assertFalse(written.contains("underline"), written);
    }

    @Test
    void aLineOfTextIsSetByItsAnchorAndItsBaselineIsUnderItsTop() throws Exception {
        Element svg = svg(new Text(10, 20, "Begins", 10, false, false, "#000000", "start"),
                new Text(10, 20, "Centred", 10, true, false, "#000000", Anchor.MIDDLE, false, "middle", null),
                new Text(10, 20, "Ends", 10, false, true, "#000000", Anchor.END, false, "end", null));

        Element start = children(svg).get(0);
        Element middle = children(svg).get(1);
        Element end = children(svg).get(2);
        assertEquals("10", start.getAttribute("x"));
        assertEquals("28", start.getAttribute("y"), "the baseline is eight tenths of the size under the top");
        assertFalse(start.hasAttribute("text-anchor"));
        assertFalse(start.hasAttribute("transform"));
        assertEquals("middle", middle.getAttribute("text-anchor"));
        assertEquals("bold", middle.getAttribute("font-weight"));
        assertEquals("end", end.getAttribute("text-anchor"));
        assertEquals("italic", end.getAttribute("font-style"));
        assertEquals("Begins", start.getTextContent());
    }

    @Test
    void aTurnedLineIsTurnedAboutItsPlace() throws Exception {
        Element svg = svg(new Text(15, 60, "Upward", 12, false, false, "#000000", Anchor.MIDDLE, true, "turned", null));

        Element turned = children(svg).get(0);
        assertEquals("rotate(-90 15 60)", turned.getAttribute("transform"));
        assertEquals("15", turned.getAttribute("x"));
        assertEquals("69.6", turned.getAttribute("y"));
    }

    @Test
    void aDashedLineHasDashesOfItsLength() throws Exception {
        Element svg = svg(new Polyline(new double[] {0, 0, 50, 0}, new Stroke("#000000", 1.5, 8), "long"),
                new Polyline(new double[] {0, 5, 50, 5}, Stroke.dashed("#000000", 1), "short"),
                new Polyline(new double[] {0, 9, 50, 9}, Stroke.solid("#000000", 1), "whole"));

        assertEquals("8 8", children(svg).get(0).getAttribute("stroke-dasharray"));
        assertEquals("1.5", children(svg).get(0).getAttribute("stroke-width"));
        assertEquals("3 3", children(svg).get(1).getAttribute("stroke-dasharray"));
        assertFalse(children(svg).get(2).hasAttribute("stroke-dasharray"));
        assertEquals("0,0 50,0", children(svg).get(0).getAttribute("points"));
    }

    @Test
    void wordsWithTheMarksOfXmlAreWrittenSafely() throws Exception {
        Element svg = svg(new Text(0, 0, "Fish & <chips> \"today\"", 12, false, false, "#000000", "name"),
                new Polygon(new double[] {0, 0, 5, 0, 5, 5}, "#000000", null, "a\"b"));

        assertEquals("Fish & <chips> \"today\"", children(svg).get(0).getTextContent());
        assertEquals("a\"b", children(svg).get(1).getAttribute("class"));
    }

    @Test
    void theShortFormsOfTheMarksLeadNowhereAndHaveSquareCorners() {
        Rect rect = new Rect(1, 2, 3, 4, null, 1, null, "r");
        Text text = new Text(1, 2, "t", 10, false, false, "#000000", "t");

        assertEquals(0, rect.radius());
        assertNull(rect.link());
        assertNull(new Circle(1, 2, 3, null, null, "c").link());
        assertNull(new Polygon(new double[0], null, null, "p").link());
        assertNull(new Polyline(new double[0], INK, "l").link());
        assertNull(text.link());
        assertEquals(Anchor.START, text.anchor());
        assertFalse(text.turned());
        assertTrue(Stroke.dashed("#000000", 1).dashed());
        assertFalse(INK.dashed());
    }
}
