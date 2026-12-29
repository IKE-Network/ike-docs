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

/** What the records share: how a name is kept, and the check of an identifier. */
final class BpmnNames {

    private BpmnNames() {
    }

    /**
     * A name as the model keeps it: never null, its line breaks as line feeds, and no white space at
     * either end of the name or of a line of it.
     */
    static String name(String name) {
        if (name == null) {
            return "";
        }
        String lines = name.replace("\r\n", "\n").replace('\r', '\n');
        if (lines.indexOf('\n') < 0) {
            return lines.strip();
        }
        StringBuilder kept = new StringBuilder(lines.length());
        for (String line : lines.split("\n", -1)) {
            if (!kept.isEmpty()) {
                kept.append('\n');
            }
            kept.append(line.strip());
        }
        return kept.toString().strip();
    }

    static void requireIdentifier(String word) {
        if (!BpmnIds.isIdentifier(word)) {
            throw new IllegalArgumentException("Not an identifier: " + word);
        }
    }
}
