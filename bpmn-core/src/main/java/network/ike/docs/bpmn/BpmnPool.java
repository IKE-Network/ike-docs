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

import java.util.ArrayList;
import java.util.List;

/**
 * A pool: a party to the process. It holds lanes and steps, or it is drawn closed, and a closed
 * pool can be a link to the diagram of its own process.
 *
 * @param id      the pool's identifier
 * @param name    the pool's name; empty when it has none
 * @param main    whether this is the main pool, whose process BPMN XML gives the diagram's own
 *                identifier
 * @param link    the process a closed pool stands for, with the anchor of the block that shows
 *                it; null when the pool is no link
 * @param concept the concept of the party; null when it has none
 * @param lanes   the pool's lanes, in the order of the text
 * @param steps   the steps that are in the pool and in no lane, in the order of the text
 * @param sends   the message flows that leave the pool itself, in the order of the text
 */
public record BpmnPool(String id, String name, boolean main, BpmnConcept link, BpmnConcept concept,
                       List<BpmnLane> lanes, List<BpmnStep> steps, List<BpmnMessageFlow> sends) {

    /**
     * Checks the identifier, and keeps the name and the lists as the model keeps them.
     *
     * @throws IllegalArgumentException if the identifier is not one
     */
    public BpmnPool {
        BpmnNames.requireIdentifier(id);
        name = BpmnNames.name(name);
        lanes = lanes == null ? List.of() : List.copyOf(lanes);
        steps = steps == null ? List.of() : List.copyOf(steps);
        sends = sends == null ? List.of() : List.copyOf(sends);
    }

    /**
     * Every step of the pool: those of each lane, then those in no lane.
     *
     * @return the steps, in the order BPMN XML writes them
     */
    public List<BpmnStep> allSteps() {
        List<BpmnStep> all = new ArrayList<>();
        for (BpmnLane lane : lanes) {
            all.addAll(lane.steps());
        }
        all.addAll(steps);
        return List.copyOf(all);
    }

    /**
     * Whether the pool is drawn closed: it has no lanes and no steps.
     *
     * @return whether the pool is closed
     */
    public boolean closed() {
        return lanes.isEmpty() && steps.isEmpty();
    }
}
