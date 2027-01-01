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
package network.ike.docs.bpmn;

import network.ike.docs.figure.Figure;
import network.ike.docs.figure.Figure.Anchor;
import network.ike.docs.figure.Figure.Circle;
import network.ike.docs.figure.Figure.Mark;
import network.ike.docs.figure.Figure.Polygon;
import network.ike.docs.figure.Figure.Polyline;
import network.ike.docs.figure.Figure.Rect;
import network.ike.docs.figure.Figure.Text;
import network.ike.docs.figure.FigureSvg;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A diagram drawn as a figure (IKE-Network/ike-issues#1519). Most tests draw the diagram of
 * {@link Fixtures}, a book loan, which has every kind of the first set, a pool and a sub-process
 * that name another process, and a layout that begins above and left of nothing in particular:
 * its topmost pool is at 0,-100.
 */
class BpmnFiguresTest {

    /** A small diagram: one pool, a start, an end, and the flow between them. */
    private static final String SMALL = """
            process: k:Small[Small] @id=small
              main pool a: A pool
                start s: Go
                  then e
                end e: Stop
            layout:
              a at %d,%d size 300x100
              s at %d,%d
              e at %d,%d label %d,%d 40x14
              s then e: %d,%d %d,%d
            """;

    private static Figure book() {
        return BpmnFigures.figure(Fixtures.sound(Fixtures.text()));
    }

    /** The small diagram with its pool's corner at a place. */
    private static Figure small(int x, int y) {
        return BpmnFigures.figure(Fixtures.sound(SMALL.formatted(x, y, x + 50, y + 32, x + 200, y + 32, x + 198, y + 72,
                x + 86, y + 50, x + 200, y + 50)));
    }

    private static <M extends Mark> List<M> marks(Figure figure, Class<M> kind, String role) {
        return figure.marks().stream().filter(kind::isInstance).map(kind::cast)
                .filter(mark -> mark.role().equals(role)).toList();
    }

    private static Text text(Figure figure, String words) {
        List<Text> found = figure.marks().stream().filter(Text.class::isInstance).map(Text.class::cast)
                .filter(text -> text.text().equals(words)).toList();
        assertEquals(1, found.size(), "lines that say: " + words);
        return found.getFirst();
    }

    @Test
    void everyPoolLaneAndStepIsDrawn() {
        BpmnDiagram diagram = Fixtures.sound(Fixtures.text());
        Figure figure = BpmnFigures.figure(diagram);
        int activities = 0;
        int gateways = 0;
        int circles = 0;
        for (BpmnPool pool : diagram.process().pools()) {
            for (BpmnStep step : pool.allSteps()) {
                switch (step.kind().family()) {
                    case ACTIVITY -> activities++;
                    case GATEWAY -> gateways++;
                    case EVENT -> circles += switch (step.kind()) {
                        case EVENT, RECEIVE_EVENT, SEND_EVENT -> 2;
                        default -> 1;
                    };
                }
            }
        }

        assertEquals(BpmnFigures.ROLE, figure.role());
        assertEquals(4, marks(figure, Rect.class, "bpmn-pool").size());
        assertEquals(2, marks(figure, Rect.class, "bpmn-lane").size());
        assertEquals(2, marks(figure, Polyline.class, "bpmn-pool-band").size(), "the two pools that have steps");
        assertEquals(activities, marks(figure, Rect.class, "bpmn-activity").size());
        assertEquals(gateways, marks(figure, Polygon.class, "bpmn-gateway").size());
        assertEquals(circles, marks(figure, Circle.class, "bpmn-event").size(), "an event between has two circles");
        assertEquals(19, marks(figure, Polyline.class, "bpmn-sequence-flow").size());
        assertEquals(19, marks(figure, Polygon.class, "bpmn-sequence-flow-end").size());
        assertEquals(6, marks(figure, Polyline.class, "bpmn-message-flow").size());
        assertEquals(6, marks(figure, Circle.class, "bpmn-message-flow-start").size());
        assertEquals(6, marks(figure, Polygon.class, "bpmn-message-flow-end").size());
    }

    @Test
    void theFigureBeginsAtTheMarginWhereverTheLayoutBegins() {
        Figure figure = small(0, 0);

        Rect pool = marks(figure, Rect.class, "bpmn-pool").getFirst();
        assertEquals(6, pool.x(), "a margin of five, and the half of the pool's line made whole");
        assertEquals(6, pool.y());
        assertEquals(300, pool.w());
        assertEquals(312, figure.width());
        assertEquals(112, figure.height());
        assertEquals(FigureSvg.write(figure), FigureSvg.write(small(1000, -500)));
        assertEquals(FigureSvg.write(figure), FigureSvg.write(small(-40, 7000)));
    }

    @Test
    void aPoolWithStepsHasItsNameTurnedInABandAndAPoolWithNoneHasItInTheMiddle() {
        Figure figure = book();

        Text library = text(figure, "Library");
        Text supplier = text(figure, "Supplier");
        Rect supplierPool = marks(figure, Rect.class, "bpmn-pool").stream().filter(pool -> pool.w() == 300).findFirst()
                .orElseThrow();
        assertTrue(library.turned());
        assertEquals(Anchor.MIDDLE, library.anchor());
        assertTrue(text(figure, "Front desk").turned());
        assertEquals("bpmn-lane-name", text(figure, "Front desk").role());
        assertTrue(!supplier.turned());
        assertEquals(supplierPool.x() + 150, supplier.x());
        assertEquals(supplierPool.y() + (60 - 14.4) / 2 + 1.2, supplier.top(), 1e-9,
                "one line of 14.4 in the middle of 60, and the type a tenth of its size beneath");
        assertEquals(BpmnFigures.INK, supplier.colour());
        assertNull(supplier.link());
    }

    @Test
    void aPoolThatNamesAnotherProcessLeadsToItsAnchor() {
        Figure figure = book();

        List<Mark> linked = figure.marks().stream().filter(mark -> "catalogue".equals(mark.link())).toList();
        assertEquals(List.of("bpmn-pool", "bpmn-pool-name"), linked.stream().map(Mark::role).toList());
        Text name = (Text) linked.get(1);
        assertEquals("Catalogue", name.text());
        assertEquals(BpmnFigures.LINK, name.colour());
    }

    @Test
    void aSubProcessThatNamesAnotherProcessLeadsToItsAnchorAndHasAThickOutline() {
        Figure figure = book();

        List<Mark> linked = figure.marks().stream().filter(mark -> "shelving".equals(mark.link())).toList();
        assertEquals(List.of("bpmn-activity", "bpmn-marker", "bpmn-marker", "bpmn-marker", "bpmn-activity-name"),
                linked.stream().map(Mark::role).toList());
        assertEquals(4, ((Rect) linked.getFirst()).stroke().width());
        assertEquals(10, ((Rect) linked.getFirst()).radius());
        assertEquals(BpmnFigures.LINK, text(figure, "Shelve the book").colour());
        Text plain = text(figure, "Record the loan");
        assertNull(plain.link());
        assertEquals(BpmnFigures.INK, plain.colour());
        long thick = marks(figure, Rect.class, "bpmn-activity").stream().filter(rect -> rect.stroke().width() == 4).count();
        assertEquals(1, thick, "only the sub-process that names a process");
    }

    @Test
    void aLinkToAnAnchorThatIsNotKnownIsNotDrawnAsALink() {
        BpmnDiagram diagram = Fixtures.sound(Fixtures.text());

        assertEquals(Map.of("catalogue", "catalogue", "shelve", "shelving"), diagram.links());
        Figure figure = BpmnFigures.figure(diagram, "catalogue"::equals);

        assertEquals(Set.of("catalogue"), figure.marks().stream().map(Mark::link).filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        assertEquals(BpmnFigures.INK, text(figure, "Shelve the book").colour());
        long thick = marks(figure, Rect.class, "bpmn-activity").stream().filter(rect -> rect.stroke().width() == 4).count();
        assertEquals(0, thick, "a sub-process whose process has no anchor is drawn as one that names none");
        assertEquals(BpmnFigures.figure(diagram).marks().size(), figure.marks().size(), "nothing else changes");
    }

    @Test
    void theSvgHasOneLinkForEachElementThatNamesAProcess() {
        String svg = FigureSvg.write(book());

        Set<String> addresses = new TreeSet<>();
        Matcher link = Pattern.compile("<a href=\"([^\"]*)\"").matcher(svg);
        int links = 0;
        while (link.find()) {
            addresses.add(link.group(1));
            links++;
        }
        assertEquals(Set.of("#catalogue", "#shelving"), addresses);
        assertEquals(2, links, "the marks of one element are in one link");
    }

    @Test
    void aNameWithALineBreakIsDrawnOnTwoLinesInTheMiddleOfItsShape() {
        Figure figure = book();

        Text number = text(figure, "1");
        Text words = text(figure, "Check the card");
        Rect check = marks(figure, Rect.class, "bpmn-activity").stream()
                .filter(rect -> rect.x() == number.x() - 55).findFirst().orElseThrow();
        assertEquals(number.x(), words.x());
        assertEquals(14.4, words.top() - number.top(), 1e-9);
        assertEquals(check.y() + (84 - 2 * 14.4) / 2 + 1.2, number.top(), 1e-9);
        assertEquals(Anchor.MIDDLE, words.anchor());
        assertEquals("bpmn-activity-name", words.role());
    }

    @Test
    void aNameOutsideAShapeIsInTheRectangleTheLayoutGives() {
        Figure figure = small(0, 0);

        Text stop = text(figure, "Stop");
        assertEquals(6 + 198 + 20, stop.x(), "the middle of the rectangle, which is 40 wide");
        assertEquals(6 + 72 + 1.1, stop.top(), 1e-9);
        assertEquals(Anchor.MIDDLE, stop.anchor());
        assertEquals(11, stop.size());
        assertEquals("bpmn-event-name", stop.role());
    }

    @Test
    void aNameWithNoPlaceInTheLayoutIsUnderItsShape() {
        Figure figure = small(0, 0);

        Text go = text(figure, "Go");
        assertEquals(6 + 50 + 18, go.x(), "under the middle of the event");
        assertEquals(6 + 32 + 36 + 5 + 1.1, go.top(), 1e-9);
    }

    @Test
    void aSequenceFlowIsALineWithABlackArrowheadAtItsLastPoint() {
        Figure figure = small(0, 0);

        Polyline shaft = marks(figure, Polyline.class, "bpmn-sequence-flow").getFirst();
        Polygon head = marks(figure, Polygon.class, "bpmn-sequence-flow-end").getFirst();
        assertArrayEquals(new double[] {92, 56, 198, 56}, shaft.points(), 1e-9, "the line stops inside the arrowhead");
        assertArrayEquals(new double[] {206, 56, 196, 60.5, 196, 51.5}, head.points(), 1e-9);
        assertEquals(BpmnFigures.INK, head.fill());
        assertTrue(!shaft.stroke().dashed());
    }

    @Test
    void aMessageFlowIsDashedBeginsWithARingAndEndsWithAWhiteArrowhead() {
        Figure figure = book();

        for (Polyline shaft : marks(figure, Polyline.class, "bpmn-message-flow")) {
            assertTrue(shaft.stroke().dashed());
        }
        for (Polygon head : marks(figure, Polygon.class, "bpmn-message-flow-end")) {
            assertEquals(BpmnFigures.PAPER, head.fill());
        }
        // catalogue sends to check: 215,-40 215,38, and the layout's 0,-100 is the figure's 6,106
        Circle ring = marks(figure, Circle.class, "bpmn-message-flow-start").stream()
                .filter(circle -> circle.cx() == 221 && circle.cy() == 70).findFirst().orElseThrow();
        assertEquals(4, ring.r());
        assertEquals(BpmnFigures.PAPER, ring.fill());
    }

    @Test
    void theFlowAGatewayTakesOtherwiseHasASlash() {
        assertEquals(1, marks(book(), Polyline.class, "bpmn-default-marker").size());
        assertEquals(0, marks(small(0, 0), Polyline.class, "bpmn-default-marker").size());
    }

    @Test
    void theConditionAndTheNameOfAFlowAreDrawn() {
        Figure figure = book();

        // valid then fork: … label 340,190 30x14
        Text valid = text(figure, "valid");
        assertEquals("bpmn-flow-name", valid.role());
        assertEquals(6 + 340 + 15, valid.x());
        assertEquals(106 + 190 + 1.1, valid.top(), 1e-9);
        // refuse sends to reader: 475,122 475,440, with no place for its name: beside the middle
        Text refusal = text(figure, "Refusal");
        assertEquals(Anchor.START, refusal.anchor());
        assertEquals(6 + 475 + 6, refusal.x());
        assertEquals(106 + 281 - 13.2 / 2 + 1.1, refusal.top(), 1e-9);
    }

    @Test
    void anEventThatSendsAMessageHasABlackEnvelopeAndOneThatReceivesAWhiteOne() {
        Figure figure = book();

        List<Rect> envelopes = marks(figure, Rect.class, "bpmn-marker").stream()
                .filter(rect -> Math.abs(rect.w() - 0.525 * 36) < 1e-9).toList();
        assertEquals(4, envelopes.size(), "message start, send event, receive event, message end");
        assertEquals(2, envelopes.stream().filter(rect -> BpmnFigures.INK.equals(rect.fill())).count());
        assertEquals(2, envelopes.stream().filter(rect -> BpmnFigures.PAPER.equals(rect.fill())).count());
    }

    @Test
    void anExclusiveGatewayHasACrossAndAParallelOneAPlusSign() {
        Figure figure = book();

        assertEquals(3 * 2, marks(figure, Polyline.class, "bpmn-gateway-marker").size(), "one exclusive, two parallel");
        long level = marks(figure, Polyline.class, "bpmn-gateway-marker").stream()
                .filter(line -> line.points()[1] == line.points()[3]).count();
        assertEquals(2, level, "the level stroke of each plus sign");
    }

    @Test
    void whatHasNoLineOfTheLayoutIsNotDrawn() {
        BpmnText.Parsed parsed = BpmnText.read("""
                process: k:Small[Small] @id=small
                  main pool a: A pool
                    task t: Drawn
                      then u
                    task u: Not drawn
                      then t
                layout:
                  a at 0,0 size 300x100
                  t at 50,8
                  u then t: 200,50 160,50
                """);
        Figure figure = BpmnFigures.figure(parsed.diagram());

        assertEquals(2, parsed.problems().size(), parsed.problems().toString());
        assertEquals(1, marks(figure, Rect.class, "bpmn-activity").size());
        assertEquals(1, marks(figure, Polyline.class, "bpmn-sequence-flow").size(), "the flow that has a line");
        assertTrue(figure.marks().stream().noneMatch(mark -> mark instanceof Text t && t.text().equals("Not drawn")));
    }

    @Test
    void anArrowToAStepThatIsNotThereIsMarkedByAShapeAndAWordAndNotByItsColourAlone() {
        Figure whole = BpmnFigures.figure(Fixtures.sound(Fixtures.REVIEW));
        assertEquals(0, marks(whole, Circle.class, "bpmn-missing").size());

        BpmnText.Parsed parsed = BpmnText.read(Fixtures.REVIEW.replace("    end stopped: Stopped\n", ""));
        Figure figure = BpmnFigures.figure(parsed.diagram());
        List<Circle> rings = marks(figure, Circle.class, "bpmn-missing");
        assertEquals(1, rings.size());
        assertEquals(List.of("?", "missing"), marks(figure, Text.class, "bpmn-missing").stream().map(Text::text).toList());
        List<Polyline> broken = marks(figure, Polyline.class, "bpmn-sequence-flow bpmn-missing");
        assertEquals(1, broken.size());
        assertEquals(BpmnFigures.WRONG, broken.getFirst().stroke().colour());
        // the ring touches the end of the arrow, where the step was
        assertEquals(560 + 14 + 6, rings.getFirst().cx(), 0.01);
        assertEquals(5, marks(figure, Polyline.class, "bpmn-sequence-flow").size(), "the other arrows are as they were");
        assertTrue(rings.getFirst().cy() + 14 < figure.height() && rings.getFirst().cx() + 14 < figure.width());
    }

    @Test
    void aMessageToAPoolThatIsNotThereIsMarkedTheSameWay() {
        BpmnText.Parsed parsed = BpmnText.read(Fixtures.text().replace("  pool reader", "  pool other"));
        Figure figure = BpmnFigures.figure(parsed.diagram());
        assertEquals(3, marks(figure, Circle.class, "bpmn-missing").size(), "one for each message: " + parsed.problems().toString());
    }

    @Test
    void aDiagramWithNoLayoutIsAnEmptyFigure() {
        BpmnDiagram diagram = new BpmnDiagram(Fixtures.sound(Fixtures.text()).process(), null);

        Figure figure = BpmnFigures.figure(diagram);
        assertEquals(List.of(), figure.marks());
        assertEquals(10, figure.width());
        assertEquals(10, figure.height());
    }
}
