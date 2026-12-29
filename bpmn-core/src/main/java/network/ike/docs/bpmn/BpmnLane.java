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

/**
 * A lane: a division of a pool, with the steps in it.
 *
 * @param id    the lane's identifier
 * @param name  the lane's name; empty when it has none
 * @param steps the steps in the lane, in the order of the text
 */
public record BpmnLane(String id, String name, List<BpmnStep> steps) {

    /**
     * Checks the identifier, and keeps the name and the list as the model keeps them.
     *
     * @throws IllegalArgumentException if the identifier is not one
     */
    public BpmnLane {
        BpmnNames.requireIdentifier(id);
        name = BpmnNames.name(name);
        steps = steps == null ? List.of() : List.copyOf(steps);
    }
}
