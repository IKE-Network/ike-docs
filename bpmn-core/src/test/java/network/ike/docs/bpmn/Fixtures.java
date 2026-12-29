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
