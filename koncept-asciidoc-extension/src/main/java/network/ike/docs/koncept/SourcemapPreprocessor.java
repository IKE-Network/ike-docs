/*
 * Copyright © 2026 IKE Network (support@ike.network)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.koncept;

import org.asciidoctor.ast.Document;
import org.asciidoctor.extension.Preprocessor;
import org.asciidoctor.extension.PreprocessorReader;
import org.asciidoctor.extension.Reader;

/**
 * Has Asciidoctor keep, for every block and section, the file and the line it was read from.
 * The checks on the links of a {@code [bpmn]} block need it: a link leads to an anchor, and
 * {@link BpmnLinkTreeprocessor} looks in the file that holds the anchor for a cross reference
 * back (IKE-Network/ike-issues#1520). Nothing that is written changes.
 */
public final class SourcemapPreprocessor extends Preprocessor {

    /** Creates the preprocessor. */
    public SourcemapPreprocessor() {
    }

    @Override
    public Reader process(Document document, PreprocessorReader reader) {
        document.setSourcemap(true);
        return reader;
    }
}
