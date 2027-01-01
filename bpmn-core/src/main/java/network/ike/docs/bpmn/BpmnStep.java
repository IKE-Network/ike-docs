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

import java.util.List;
import java.util.Objects;

/**
 * A step of a process: a task, a sub-process, an event or a gateway, with the flows that leave
 * it.
 *
 * @param id      the step's identifier, given once and never changed; a flow names its target
 *                by it
 * @param kind    the kind of step
 * @param name    the words drawn on the step; empty when it has none. A line break is a line
 *                feed
 * @param link    the process a sub-process is drawn in, with the anchor of the block that shows
 *                it; null when the step is no link
 * @param concept the concept the step is bound to; null when it is bound to none
 * @param request the topic of the request that the step asks, by which the services that may act
 *                are found; null when the text names none
 * @param then    the sequence flows that leave the step, in the order of the text
 * @param sends   the message flows that leave the step, in the order of the text
 */
public record BpmnStep(String id, BpmnStepKind kind, String name, BpmnConcept link, BpmnConcept concept,
                       BpmnConcept request, List<BpmnSequenceFlow> then, List<BpmnMessageFlow> sends) {

    /**
     * Checks the identifier, and keeps the name and the lists as the model keeps them.
     *
     * @throws IllegalArgumentException if the identifier is not one
     */
    public BpmnStep {
        Objects.requireNonNull(kind, "kind");
        BpmnNames.requireIdentifier(id);
        name = BpmnNames.name(name);
        then = then == null ? List.of() : List.copyOf(then);
        sends = sends == null ? List.of() : List.copyOf(sends);
    }

    /**
     * A step that names no topic of a request.
     *
     * @param id      the step's identifier
     * @param kind    the kind of step
     * @param name    the words drawn on the step
     * @param link    the process a sub-process is drawn in; null when the step is no link
     * @param concept the concept the step is bound to; null when it is bound to none
     * @param then    the sequence flows that leave the step
     * @param sends   the message flows that leave the step
     */
    public BpmnStep(String id, BpmnStepKind kind, String name, BpmnConcept link, BpmnConcept concept,
                    List<BpmnSequenceFlow> then, List<BpmnMessageFlow> sends) {
        this(id, kind, name, link, concept, null, then, sends);
    }

    /**
     * A step with no link, no concept and no flows.
     *
     * @param kind the kind of step
     * @param id   the step's identifier
     * @param name the words drawn on the step
     * @return the step
     */
    public static BpmnStep of(BpmnStepKind kind, String id, String name) {
        return new BpmnStep(id, kind, name, null, null, List.of(), List.of());
    }

    /**
     * This step with other sequence flows.
     *
     * @param flows the sequence flows that leave the step
     * @return the step with those flows
     */
    public BpmnStep withThen(List<BpmnSequenceFlow> flows) {
        return new BpmnStep(id, kind, name, link, concept, request, flows, sends);
    }

    /**
     * This step with other message flows.
     *
     * @param flows the message flows that leave the step
     * @return the step with those flows
     */
    public BpmnStep withSends(List<BpmnMessageFlow> flows) {
        return new BpmnStep(id, kind, name, link, concept, request, then, flows);
    }
}
