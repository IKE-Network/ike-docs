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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A BPMN diagram as a {@code [bpmn]} block holds it: the process, and where it is drawn.
 *
 * @param process what there is, and what flows to what
 * @param layout  where each thing is drawn
 */
public record BpmnDiagram(BpmnProcess process, BpmnLayout layout) {

    /** Refuses a diagram with no process, and gives a diagram with no layout an empty one. */
    public BpmnDiagram {
        Objects.requireNonNull(process, "process");
        layout = layout == null ? BpmnLayout.empty() : layout;
    }

    /**
     * What is wrong with the diagram: an identifier used twice, a flow that reaches nothing, a
     * sequence flow that leaves its pool, a message flow that stays in one, a thing the layout
     * does not place, and a place for a thing the process does not have.
     *
     * @return the problems, none of which has a line; empty when the diagram is sound
     */
    public List<BpmnProblem> problems() {
        return BpmnChecks.check(this, BpmnChecks.Lines.NONE);
    }

    /**
     * What a pool, a lane or a step is called in a message to a person: the words drawn on it in
     * quotation marks, or its kind and its identifier when nothing is drawn on it.
     *
     * @param id its identifier
     * @return what it is called; the identifier itself when the process has none of it
     */
    public String called(String id) {
        return new BpmnChecks.Names(process).of(id);
    }

    /**
     * The links of the diagram to other processes: each pool and each step that names a process
     * by an anchor, with that anchor. A drawing leads from the pool or the step to the block
     * with the anchor.
     *
     * @return the anchors by the identifier of the pool or the step, in the order of the text;
     *         empty when the diagram names no other process
     */
    public Map<String, String> links() {
        Map<String, String> links = new LinkedHashMap<>();
        for (BpmnPool pool : process.pools()) {
            if (pool.link() != null && pool.link().identifier() != null) {
                links.put(pool.id(), pool.link().identifier());
            }
            for (BpmnStep step : pool.allSteps()) {
                if (step.link() != null && step.link().identifier() != null) {
                    links.put(step.id(), step.link().identifier());
                }
            }
        }
        return links;
    }

    /**
     * The step with an identifier, in whatever pool or lane it is.
     *
     * @param id the identifier
     * @return the step, or null when the process has no step with that identifier
     */
    public BpmnStep step(String id) {
        for (BpmnPool pool : process.pools()) {
            for (BpmnStep step : pool.allSteps()) {
                if (step.id().equals(id)) {
                    return step;
                }
            }
        }
        return null;
    }
}
