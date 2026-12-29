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

/**
 * A rectangle of the drawing, in points.
 *
 * @param x      the distance of its left side from the left of the diagram
 * @param y      the distance of its top from the top of the diagram
 * @param width  its width
 * @param height its height
 */
public record BpmnBounds(double x, double y, double width, double height) {

    /**
     * Refuses a number that is not one, and a size below zero.
     *
     * @throws IllegalArgumentException if a number is not finite, or a size is negative
     */
    public BpmnBounds {
        x = BpmnNumbers.finite(x);
        y = BpmnNumbers.finite(y);
        width = BpmnNumbers.finite(width);
        height = BpmnNumbers.finite(height);
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("A size is not below zero: " + width + " by " + height);
        }
    }
}
