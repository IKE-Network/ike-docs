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
 * "condition"} or {@code then target otherwise}.
 *
 * @param id        the identifier the text gives with {@code @id=}; null when the text gives
 *                  none, and the identifier is then the one made from the two ends
 * @param target    the identifier of the step the flow reaches
 * @param condition when the flow is taken; empty when it has no condition. A line break is a line
 *                  feed
 * @param otherwise whether this is the default flow, taken when no condition holds
 */
public record BpmnSequenceFlow(String id, String target, String condition, boolean otherwise) {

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
     * A flow with no condition and the identifier made from its ends.
     *
     * @param target the identifier of the step the flow reaches
     * @return the flow
     */
    public static BpmnSequenceFlow to(String target) {
        return new BpmnSequenceFlow(null, target, "", false);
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
