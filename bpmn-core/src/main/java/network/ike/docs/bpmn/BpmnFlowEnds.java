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
 * What the layout knows a flow by: its kind and its two ends, as in {@code asked then check}
 * and {@code done sends to reader}, and the identifier the text gives the flow, if it gives
 * one. Two flows of one kind between the same two ends are told apart by that identifier.
 *
 * @param kind   the kind of flow
 * @param source the identifier of the element the flow leaves
 * @param target the identifier of the element the flow reaches
 * @param id     the identifier the text gives the flow with {@code @id=}; null when it gives none
 */
public record BpmnFlowEnds(BpmnFlowKind kind, String source, String target, String id) {

    /** Refuses a missing kind or end. */
    public BpmnFlowEnds {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
    }

    /**
     * A sequence flow as the layout knows it.
     *
     * @param source the identifier of the step that holds the flow
     * @param flow   the flow
     * @return the flow's kind, ends and given identifier
     */
    public static BpmnFlowEnds of(String source, BpmnSequenceFlow flow) {
        return new BpmnFlowEnds(BpmnFlowKind.SEQUENCE, source, flow.target(), flow.id());
    }

    /**
     * A message flow as the layout knows it.
     *
     * @param source the identifier of the step or the pool that holds the flow
     * @param flow   the flow
     * @return the flow's kind, ends and given identifier
     */
    public static BpmnFlowEnds of(String source, BpmnMessageFlow flow) {
        return new BpmnFlowEnds(BpmnFlowKind.MESSAGE, source, flow.target(), flow.id());
    }

    /**
     * The same kind and ends with no identifier, which is what flows between the same two ends
     * share.
     *
     * @return the kind and the two ends
     */
    public BpmnFlowEnds ends() {
        return id == null ? this : new BpmnFlowEnds(kind, source, target, null);
    }

    /**
     * The flow as a line of the layout begins.
     *
     * @return the source, the words of the kind, the target, and {@code @id=} with the identifier
     *         when the flow has one
     */
    public String words() {
        String words = source + " " + kind.words() + " " + target;
        return id == null ? words : words + " @id=" + id;
    }
}
