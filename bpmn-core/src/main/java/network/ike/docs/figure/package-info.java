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
 * A drawing as marks on a page, and its writers (IKE-Network/ike-issues#1519).
 *
 * <p>A {@link network.ike.docs.figure.Figure} is a list of rectangles, circles, polygons,
 * polylines and runs of text, each at a place in the figure's own units and each with its paint.
 * A builder decides every place and every colour. A writer translates the marks and decides
 * nothing, so every medium shows the same drawing:
 *
 * <ul>
 *   <li>{@link network.ike.docs.figure.FigureSvg} writes an SVG document, for a page.</li>
 *   <li>{@link network.ike.docs.figure.FigureTypst} writes Typst code, for print.</li>
 * </ul>
 *
 * <p>{@link network.ike.docs.figure.FigureText} says how wide a run of text is without a font
 * engine, so that a builder breaks a name into the same lines on every machine.
 *
 * <p>The marks are those of the decision tree's figure, {@code DecisionFigure} in
 * {@code koncept-asciidoc-extension}, with four additions: a mark can lead to an anchor, a
 * rectangle can have round corners, a run of text can be centred or end at its place, and a run
 * of text can be turned to read upward. The package knows nothing of BPMN.
 */
package network.ike.docs.figure;
