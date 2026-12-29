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
 * What a step is, whatever its kind: the three families that an edit never moves a step between.
 * Each has the size its shape usually has, which the layout need not write.
 */
public enum BpmnStepFamily {
    /** A task or a sub-process. */
    ACTIVITY(110, 84),
    /** A start, intermediate or end event. */
    EVENT(36, 36),
    /** A gateway. */
    GATEWAY(50, 50);

    private final double usualWidth;
    private final double usualHeight;

    BpmnStepFamily(double usualWidth, double usualHeight) {
        this.usualWidth = usualWidth;
        this.usualHeight = usualHeight;
    }

    /**
     * The usual width of a shape of this family.
     *
     * @return the width, in points
     */
    public double usualWidth() {
        return usualWidth;
    }

    /**
     * The usual height of a shape of this family.
     *
     * @return the height, in points
     */
    public double usualHeight() {
        return usualHeight;
    }
}
