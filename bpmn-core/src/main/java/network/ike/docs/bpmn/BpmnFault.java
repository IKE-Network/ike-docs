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
 * What a problem is about, for the mistakes that a program can help a person correct
 * ({@link BpmnFixes}). A problem of any other kind has a message alone.
 */
public sealed interface BpmnFault {

    /**
     * A step or a pool that flows reach and the process does not have. One fault stands for the
     * step, however many flows reach it, since it is one mistake.
     *
     * @param id    the identifier the flows name
     * @param flows the flows that reach it, in the order of the text; at least one
     */
    record MissingStep(String id, List<BpmnFlowEnds> flows) implements BpmnFault {
        /** Keeps the list so that it cannot change. */
        public MissingStep {
            Objects.requireNonNull(id, "id");
            flows = List.copyOf(flows);
        }

        /**
         * Whether every flow that reaches it is a sequence flow, so that it is a step and no pool.
         *
         * @return whether no message flow reaches it
         */
        public boolean isStep() {
            return flows.stream().allMatch(flow -> flow.kind() == BpmnFlowKind.SEQUENCE);
        }
    }

    /**
     * A place in the layout for something the process does not have, and that no flow names.
     *
     * @param id the identifier the layout places
     */
    record LeftoverPlace(String id) implements BpmnFault {
    }

    /**
     * A line of the layout for a flow the process does not have.
     *
     * @param flow the flow the layout draws
     */
    record LeftoverPath(BpmnFlowEnds flow) implements BpmnFault {
    }

    /**
     * A pool, a lane or a step that the layout does not place.
     *
     * @param id its identifier
     */
    record NotPlaced(String id) implements BpmnFault {
    }

    /**
     * A flow that the layout does not draw.
     *
     * @param flow the flow
     */
    record NotDrawn(BpmnFlowEnds flow) implements BpmnFault {
    }
}
