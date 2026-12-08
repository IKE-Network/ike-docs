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
 * The {@code [plantuml]} block, drawn by a Kroki server (IKE-Network/ike-issues#1442).
 *
 * <pre>
 * [plantuml, five-channel-architecture, svg]
 * ----
 * Alice -> Bob: hello
 * ----
 * </pre>
 *
 * A text without {@code @start} and {@code @end} lines is sent between {@code @startuml} and
 * {@code @enduml}, as the {@code asciidoctor-diagram} gem sent it. The server reads the themes in
 * PlantUML's own library, such as {@code !theme plain}; it cannot include a file from the build
 * machine. See {@link KrokiBlockProcessor} for what the block becomes.
 */
@Name("plantuml")
@Contexts({Contexts.LISTING, Contexts.LITERAL, Contexts.OPEN})
@ContentModel(ContentModel.RAW)
@PositionalAttributes({"target", "format"})
public class PlantUmlBlockProcessor extends KrokiBlockProcessor {

    /** Creates the processor; AsciidoctorJ creates one for each registration. */
    public PlantUmlBlockProcessor() {
    }

    @Override
    protected String diagramType() {
        return "plantuml";
    }

    @Override
    protected String codeForServer(String code) {
        if (code.contains("@start") && code.contains("@end")) {
            return code;
        }
        return "@startuml\n" + code + "\n@enduml";
    }
}
