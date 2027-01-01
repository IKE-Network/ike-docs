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

/**
 * Something wrong with a diagram, said so that a person can correct it.
 *
 * @param line    the line of the text it was found on, counted from 1; 0 when it belongs to no
 *                line, as in a diagram that was not read from text
 * @param message what is wrong, as sentences that name a step as the drawing does
 * @param fault   what it is about, when a program can help to correct it; null for any other
 */
public record BpmnProblem(int line, String message, BpmnFault fault) {

    /**
     * A problem that has a message alone.
     *
     * @param line    the line of the text it was found on; 0 when it belongs to no line
     * @param message what is wrong
     */
    public BpmnProblem(int line, String message) {
        this(line, message, null);
    }

    /**
     * The problem as one line of a report.
     *
     * @return the message, after {@code line N: } when the problem has a line
     */
    @Override
    public String toString() {
        return line > 0 ? "line " + line + ": " + message : message;
    }
}
