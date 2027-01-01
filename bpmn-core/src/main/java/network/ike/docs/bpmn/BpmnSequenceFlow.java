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

/**
 * A sequence flow, held by the step it leaves: {@code then target}, {@code then target when
 * "words"} or {@code then target otherwise "words"}, with {@code if} and a condition when a kernel
 * is to decide it.
 *
 * @param id        the identifier the text gives with {@code @id=}; null when the text gives
 *                  none, and the identifier is then the one made from the two ends
 * @param target    the identifier of the step the flow reaches
 * @param condition the words that say to a person when the flow is taken, or that name the default
 *                  flow; empty when it has none. A line break is a line feed
 * @param otherwise whether this is the default flow, taken when no condition holds
 * @param test      the condition that a kernel reads; null when the flow has none
 */
public record BpmnSequenceFlow(String id, String target, String condition, boolean otherwise, BpmnCondition test) {

    /**
     * Checks the parts and gives an absent condition as the empty string.
     *
     * @throws IllegalArgumentException if an identifier is not one
     */
    public BpmnSequenceFlow {
        Objects.requireNonNull(target, "target");
        condition = BpmnNames.name(condition);
        BpmnNames.requireIdentifier(target);
        if (id != null) {
            BpmnNames.requireIdentifier(id);
        }
    }

    /**
     * A flow with no condition that a kernel reads.
     *
     * @param id        the identifier the text gives; null when it gives none
     * @param target    the identifier of the step the flow reaches
     * @param condition the words of the flow; empty when it has none
     * @param otherwise whether this is the default flow
     */
    public BpmnSequenceFlow(String id, String target, String condition, boolean otherwise) {
        this(id, target, condition, otherwise, null);
    }

    /**
     * A flow with no condition and the identifier made from its ends.
     *
     * @param target the identifier of the step the flow reaches
     * @return the flow
     */
    public static BpmnSequenceFlow to(String target) {
        return new BpmnSequenceFlow(null, target, "", false);
    }

    /**
     * The words drawn beside the flow: its own, or the condition that a kernel reads when it has
     * none of its own.
     *
     * @return the words; empty when nothing is drawn
     */
    public String label() {
        return condition.isEmpty() && test != null ? test.text() : condition;
    }

    /**
     * The flow's identifier in BPMN XML.
     *
     * @param source the identifier of the step that holds the flow
     * @return the identifier given, or else the one made from the two ends
     */
    public String idFrom(String source) {
        return id != null ? id : BpmnIds.ofFlow(BpmnFlowKind.SEQUENCE, source, target);
    }
}
