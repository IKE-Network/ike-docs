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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The hand-made diagram of the tests, which has every element of the first set: once as text, once as BPMN XML. */
final class Fixtures {

    private Fixtures() {
    }

    /** The trial process: a person's choice, a count, the words of a default flow, and two topics. */
    static final String REVIEW = """
            process: k:TrialReview[Review of a draft] @id=trial-review
              main pool review: Review
                start begins: Review begins
                  then draft
                user task draft: Author writes the draft
                  request = k:DraftWriting[Draft writing]
                  then check when "Hand in"
                user task check: Reviewer decides
                  concept = k:Deciding[Deciding]
                  request = k:DraftReview[Draft review]
                  then accepted when "Accept" if chosen
                  then again otherwise "Send back"
                exclusive again: Is a round left?
                  then draft when "fewer than three drafts" if draft done fewer than 3 times
                  then stopped otherwise
                end accepted: Accepted
                end stopped: Stopped
            layout:
              review at 0,0 size 700x260
              begins at 40,42
              draft at 120,18
              check at 280,18
              again at 440,39
              accepted at 300,180
              stopped at 560,42
              begins then draft: 76,60 120,60
              draft then check: 230,60 280,60
              check then accepted: 335,102 335,180
              check then again: 390,60 440,60
              again then draft: 460,39 460,10 175,10 175,18
              again then stopped: 482,60 560,60
            """;

    /** The diagram as the text of a block, in the form the writer gives. */
    static String text() {
        return resource("first-set.txt");
    }

    /** The same diagram as a BPMN file, written apart from the text, with other prefixes and another order. */
    static String xml() {
        return resource("first-set.bpmn");
    }

    private static String resource(String name) {
        try (InputStream in = Fixtures.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("no test resource " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The diagram of a text that must be sound. */
    static BpmnDiagram sound(String text) {
        BpmnText.Parsed parsed = BpmnText.read(text);
        if (!parsed.sound()) {
            throw new AssertionError("the text is not sound: " + parsed.problems());
        }
        return parsed.diagram();
    }

    /** How many steps, sequence flows and message flows a diagram has, for the tests that count. */
    record Census(int pools, int lanes, int steps, int sequenceFlows, int messageFlows) {

        static Census of(BpmnDiagram diagram) {
            int lanes = 0;
            int steps = 0;
            int sequence = 0;
            int message = 0;
            for (BpmnPool pool : diagram.process().pools()) {
                lanes += pool.lanes().size();
                message += pool.sends().size();
                for (BpmnStep step : pool.allSteps()) {
                    steps++;
                    sequence += step.then().size();
                    message += step.sends().size();
                }
            }
            return new Census(diagram.process().pools().size(), lanes, steps, sequence, message);
        }
    }
}
