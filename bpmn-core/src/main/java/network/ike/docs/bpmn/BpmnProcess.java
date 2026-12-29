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
 * The process part of a diagram: the process as a concept, and its pools with all they hold.
 *
 * @param concept the process as a concept. Its identifier is the anchor of the block, the target
 *                of a link to this diagram, and the stem of every identifier that BPMN XML needs
 *                and the text does not write
 * @param pools   the pools, in the order of the text
 */
public record BpmnProcess(BpmnConcept concept, List<BpmnPool> pools) {

    /**
     * Keeps the list as the model keeps it.
     *
     * @throws IllegalArgumentException if the concept has no identifier
     */
    public BpmnProcess {
        Objects.requireNonNull(concept, "concept");
        if (concept.identifier() == null) {
            throw new IllegalArgumentException("A process has an identifier, written @id=");
        }
        pools = pools == null ? List.of() : List.copyOf(pools);
    }

    /**
     * The diagram's identifier.
     *
     * @return the identifier of the process concept
     */
    public String id() {
        return concept.identifier();
    }
}
