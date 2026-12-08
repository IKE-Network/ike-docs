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

import org.asciidoctor.extension.ContentModel;
import org.asciidoctor.extension.Contexts;
import org.asciidoctor.extension.Name;
import org.asciidoctor.extension.PositionalAttributes;

/**
 * The {@code [graphviz]} block, drawn by a Kroki server (IKE-Network/ike-issues#1442).
 *
 * <pre>
 * [graphviz, ike-layer-stack, svg]
 * ----
 * digraph { a -> b }
 * ----
 * </pre>
 *
 * See {@link KrokiBlockProcessor} for what the block becomes.
 */
@Name("graphviz")
@Contexts({Contexts.LISTING, Contexts.LITERAL, Contexts.OPEN})
@ContentModel(ContentModel.RAW)
@PositionalAttributes({"target", "format"})
public class GraphvizBlockProcessor extends KrokiBlockProcessor {

    /** Creates the processor; AsciidoctorJ creates one for each registration. */
    public GraphvizBlockProcessor() {
    }

    @Override
    protected String diagramType() {
        return "graphviz";
    }
}
