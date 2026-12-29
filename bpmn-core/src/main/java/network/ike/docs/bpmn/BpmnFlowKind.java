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

/** The two kinds of flow, each with the words that write it in the text. */
public enum BpmnFlowKind {
    /** A sequence flow: what happens next, inside one pool. */
    SEQUENCE("then"),
    /** A message flow: something sent from one pool to another. */
    MESSAGE("sends to");

    private final String words;

    BpmnFlowKind(String words) {
        this.words = words;
    }

    /**
     * The words that write a flow of this kind in the text.
     *
     * @return {@code then} or {@code sends to}
     */
    public String words() {
        return words;
    }
}
