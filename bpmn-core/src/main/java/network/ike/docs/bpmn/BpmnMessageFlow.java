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
 * A message flow, held by the step or the pool that sends: {@code sends to target} or
 * {@code sends to target: name}.
 *
 * @param id     the identifier the text gives with {@code @id=}; null when the text gives none,
 *               and the identifier is then the one made from the two ends
 * @param target the identifier of the step or the pool the message reaches
 * @param name   the name of what is sent; empty when it has none
 */
public record BpmnMessageFlow(String id, String target, String name) {

    /**
     * Checks the parts and gives an absent name as the empty string.
     *
     * @throws IllegalArgumentException if an identifier is not one
     */
    public BpmnMessageFlow {
        Objects.requireNonNull(target, "target");
        name = BpmnNames.name(name);
        BpmnNames.requireIdentifier(target);
        if (id != null) {
            BpmnNames.requireIdentifier(id);
        }
    }

    /**
     * A flow with no name and the identifier made from its ends.
     *
     * @param target the identifier of the step or the pool the message reaches
     * @return the flow
     */
    public static BpmnMessageFlow to(String target) {
        return new BpmnMessageFlow(null, target, "");
    }

    /**
     * The flow's identifier in BPMN XML.
     *
     * @param source the identifier of the step or the pool that holds the flow
     * @return the identifier given, or else the one made from the two ends
     */
    public String idFrom(String source) {
        return id != null ? id : BpmnIds.ofFlow(BpmnFlowKind.MESSAGE, source, target);
    }
}
