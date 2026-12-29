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

import java.util.regex.Pattern;

/**
 * The rule for an identifier, and the identifiers that BPMN XML needs and the text does not
 * write: those of a flow, and of the parts of a file.
 */
public final class BpmnIds {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_.-]*");

    private BpmnIds() {
    }

    /**
     * Whether a word can be an identifier: a letter or an underscore, then letters, digits,
     * underscores, full stops and hyphens. Every such word is also an XML id.
     *
     * @param word the word
     * @return whether it is an identifier
     */
    public static boolean isIdentifier(String word) {
        return word != null && IDENTIFIER.matcher(word).matches();
    }

    /**
     * The identifier of a flow that the text gives none: {@code s-source-target} for a sequence
     * flow and {@code m-source-target} for a message flow, as the first five diagrams have them.
     *
     * @param kind   the kind of flow
     * @param source the identifier of the element the flow leaves
     * @param target the identifier of the element the flow reaches
     * @return the flow's identifier
     */
    public static String ofFlow(BpmnFlowKind kind, String source, String target) {
        return (kind == BpmnFlowKind.SEQUENCE ? "s-" : "m-") + source + "-" + target;
    }

    /**
     * The identifier BPMN XML gives the process of a pool that is not the main pool and is not a
     * link: the diagram's identifier, a hyphen, and the pool's identifier.
     *
     * @param diagram the diagram's identifier
     * @param pool    the pool's identifier
     * @return the identifier of the pool's process
     */
    public static String ofPoolProcess(String diagram, String pool) {
        return diagram + "-" + pool;
    }
}
