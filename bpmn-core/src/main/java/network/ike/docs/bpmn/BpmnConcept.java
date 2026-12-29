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

import java.util.Objects;

/**
 * A concept as a block's text names it: {@code k:Key[Label] @id=identifier}, the token every
 * block of an IKE Document uses.
 *
 * @param key        the name after {@code k:}; never null, and without white space or a bracket
 * @param label      the words between the brackets; empty when the token has none
 * @param identifier the name after {@code @id=}; null when the token has none. For a process and
 *                   for a link to a process it is the anchor of the block that shows the process
 */
public record BpmnConcept(String key, String label, String identifier) {

    /**
     * Checks the parts and gives an absent label as the empty string.
     *
     * @throws IllegalArgumentException if the key has white space or a bracket, or the label a
     *                                  line break
     */
    public BpmnConcept {
        Objects.requireNonNull(key, "key");
        label = label == null ? "" : label.strip();
        if (key.chars().anyMatch(c -> Character.isWhitespace(c) || c == '[' || c == ']')) {
            throw new IllegalArgumentException("A concept's key has no white space and no bracket: " + key);
        }
        if (label.indexOf('\n') >= 0 || label.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("A concept's label is one line: " + label);
        }
        if (identifier != null && !BpmnIds.isIdentifier(identifier)) {
            throw new IllegalArgumentException("Not an identifier: " + identifier);
        }
    }

    /**
     * The concept as the text writes it.
     *
     * @return {@code k:Key[Label]}, followed by {@code @id=identifier} when it has one
     */
    public String token() {
        String token = "k:" + key + "[" + label + "]";
        return identifier == null ? token : token + " @id=" + identifier;
    }
}
