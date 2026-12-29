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

/**
 * The model of a BPMN diagram, with no knowledge base (IKE-Network/ike-issues#1518): the diagram as
 * Java records, the reader and writer of the text of a {@code [bpmn]} block, and the reader and
 * writer of BPMN 2.0 XML with its diagram interchange, and the drawing of a diagram as a figure
 * (IKE-Network/ike-issues#1519), with the figure's writers for a page and for print. The
 * documentation build and Komet both use it.
 */
module network.ike.docs.bpmn {
    requires java.xml;

    exports network.ike.docs.bpmn;
    exports network.ike.docs.figure;
}
