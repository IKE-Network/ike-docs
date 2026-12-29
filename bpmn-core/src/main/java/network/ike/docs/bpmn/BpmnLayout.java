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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The layout part of a diagram: where every pool, lane and step is drawn, and the points of
 * every flow. Every position is kept, and none is worked out.
 *
 * <p>Two layouts are equal when they place the same things in the same places, in whatever order
 * they were given. The text is written in the order of the process.
 *
 * @param shapes the shape of each pool, lane and step, by the element's identifier
 * @param flows  the path of each flow, by its kind and its two ends
 */
public record BpmnLayout(Map<String, BpmnShape> shapes, Map<BpmnFlowEnds, BpmnPath> flows) {

    /** Keeps the maps so that they cannot change. */
    public BpmnLayout {
        shapes = shapes == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(shapes));
        flows = flows == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(flows));
    }

    /**
     * A layout that places nothing.
     *
     * @return the empty layout
     */
    public static BpmnLayout empty() {
        return new BpmnLayout(Map.of(), Map.of());
    }
}
