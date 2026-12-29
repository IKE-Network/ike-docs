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
 * A BPMN diagram as a {@code [bpmn]} block holds it (IKE-Network/ike-issues#1518).
 *
 * <p>The model is {@link network.ike.docs.bpmn.BpmnDiagram}: a
 * {@link network.ike.docs.bpmn.BpmnProcess}, which says what there is and what flows to what, and
 * a {@link network.ike.docs.bpmn.BpmnLayout}, which says where each thing is drawn. The two are
 * kept apart so that a change to a drawing is not a change to a process.
 *
 * <ul>
 *   <li>{@link network.ike.docs.bpmn.BpmnText} reads and writes the text of the block.</li>
 *   <li>{@link network.ike.docs.bpmn.BpmnXml} reads and writes BPMN 2.0 XML, for other BPMN
 *       tools.</li>
 *   <li>{@link network.ike.docs.bpmn.BpmnFigures} draws a diagram as a
 *       {@link network.ike.docs.figure.Figure}, from the positions in its layout
 *       (IKE-Network/ike-issues#1519).</li>
 * </ul>
 *
 * <p>The first set of elements: pool, lane, the five kinds of task, collapsed sub-process, start,
 * intermediate and end events with or without a message, exclusive and parallel gateways,
 * sequence flow with an optional condition, message flow, and the link to another process.
 *
 * <p>Nothing here knows a knowledge base, a document or a drawing surface.
 */
package network.ike.docs.bpmn;
