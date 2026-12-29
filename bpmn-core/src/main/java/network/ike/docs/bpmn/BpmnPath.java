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
 * Where a flow is drawn.
 *
 * @param points the points of the arrow, from its start to its end; two or more
 * @param label  the rectangle of the flow's words, its condition or its name; null when the
 *               layout gives none
 */
public record BpmnPath(List<BpmnPoint> points, BpmnBounds label) {

    /** Keeps the list as the model keeps it. */
    public BpmnPath {
        points = points == null ? List.of() : List.copyOf(points);
    }
}
