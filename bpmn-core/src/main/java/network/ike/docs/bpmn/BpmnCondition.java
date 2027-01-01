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

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A condition of a sequence flow that a kernel reads, one of a fixed set of forms. In the text it
 * stands after the word {@code if}. What a person reads is the flow's words, and a kernel never
 * reads those.
 */
public sealed interface BpmnCondition {

    /**
     * The condition as the text writes it after {@code if}.
     *
     * @return the text, on one line
     */
    String text();

    /** The person who did the step chose this way: {@code chosen}. */
    record Chosen() implements BpmnCondition {
        @Override
        public String text() {
            return "chosen";
        }
    }

    /**
     * A step has been done fewer times than a number: {@code draft done fewer than 3 times}.
     *
     * @param step  the identifier of the step that is counted
     * @param times the number, which is one or more
     */
    record DoneFewerTimes(String step, int times) implements BpmnCondition {

        /**
         * Checks the parts.
         *
         * @throws IllegalArgumentException if the identifier is not one, or the number is below one
         */
        public DoneFewerTimes {
            Objects.requireNonNull(step, "step");
            BpmnNames.requireIdentifier(step);
            if (times < 1) {
                throw new IllegalArgumentException("The number of times is one or more, and not " + times + ".");
            }
        }

        @Override
        public String text() {
            return step + " done fewer than " + times + " times";
        }
    }

    /**
     * The condition that a text writes.
     *
     * @param text what stands after {@code if}
     * @return the condition
     * @throws IllegalArgumentException if the text is none of the forms; the message says why
     */
    static BpmnCondition of(String text) {
        String words = text.strip();
        if (words.equals("chosen")) {
            return new Chosen();
        }
        Matcher counted = Forms.DONE_FEWER_TIMES.matcher(words);
        if (counted.matches() && BpmnIds.isIdentifier(counted.group(1))) {
            return new DoneFewerTimes(counted.group(1), Integer.parseInt(counted.group(2)));
        }
        throw new IllegalArgumentException("\"" + words + "\" is not a condition that a program can check. "
                + "After if stands chosen, or step done fewer than number times.");
    }

    /** The pattern of the form that has parts. */
    final class Forms {
        private static final Pattern DONE_FEWER_TIMES =
                Pattern.compile("(\\S+)\\s+done\\s+fewer\\s+than\\s+(\\d{1,9})\\s+times");

        private Forms() {
        }
    }
}
