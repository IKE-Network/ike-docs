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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An SVG drawing as a diagram block places it, made ready the way {@code asciidoctor-diagram}
 * made it ready before the documentation build moved off JRuby (IKE-Network/ike-issues#1442).
 *
 * <p>{@link #of(String)} takes the SVG a diagram server answered and:
 * <ul>
 *   <li>removes every comment, outside CDATA sections;</li>
 *   <li>adds {@code xmlns} and {@code preserveAspectRatio="xMidYMid meet"} to the root element
 *       when it has none;</li>
 *   <li>reads the drawing's size from the root element's {@code width} and {@code height},
 *       a point counted as 1.33 pixels, or else from its {@code viewBox};</li>
 *   <li>adds a {@code viewBox} when the root element has none and its size is known.</li>
 * </ul>
 *
 * The root element is edited as text, so the rest of the drawing keeps the server's bytes.
 *
 * @param text   the SVG, ready to write
 * @param width  the drawing's width in pixels, or {@code null} when the SVG does not give it;
 *               a {@link Long} when the SVG gives a whole number of pixels, otherwise a {@link Double}
 * @param height the drawing's height in pixels, or {@code null}, in the same form as the width
 */
record DiagramSvg(String text, Number width, Number height) {

    /** A comment, or a CDATA section, which may contain what looks like a comment. */
    private static final Pattern COMMENT_OR_CDATA =
            Pattern.compile("<!\\[CDATA\\[.*?]]>|<!--.*?-->", Pattern.DOTALL);

    /** The start tag of the root element. */
    private static final Pattern ROOT_START_TAG = Pattern.compile("<svg(?=[\\s/>])[^>]*>");

    /** One attribute of a start tag. */
    private static final Pattern ATTRIBUTE =
            Pattern.compile("([^\\s=/>]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");

    private static final Pattern WIDTH_HEIGHT =
            Pattern.compile("^\\s*(\\d+(?:\\.\\d+)?)\\s*([a-zA-Z]+)?\\s*$");

    private static final Pattern VIEW_BOX = Pattern.compile(
            "^\\s*(-?\\d+(?:\\.\\d+)?)\\s*(-?\\d+(?:\\.\\d+)?)\\s*(\\d+(?:\\.\\d+)?)\\s*(\\d+(?:\\.\\d+)?)\\s*$");

    /**
     * The drawing a server answered, made ready.
     *
     * @param svg the SVG as the server sent it
     * @return the drawing, ready to write, and its size
     * @throws IllegalArgumentException when the text has no {@code svg} root element
     */
    static DiagramSvg of(String svg) {
        String text = withoutComments(svg);
        Matcher start = ROOT_START_TAG.matcher(text);
        if (!start.find()) {
            throw new IllegalArgumentException("the answer has no svg element");
        }
        String tag = start.group();
        Map<String, String> attributes = attributes(tag);
        StringBuilder added = new StringBuilder();
        if (!attributes.containsKey("xmlns")) {
            added.append(" xmlns=\"http://www.w3.org/2000/svg\"");
        }
        if (!attributes.containsKey("preserveAspectRatio")) {
            added.append(" preserveAspectRatio=\"xMidYMid meet\"");
        }

        Number width = null;
        Number height = null;
        Matcher w = WIDTH_HEIGHT.matcher(attributes.getOrDefault("width", ""));
        Matcher h = WIDTH_HEIGHT.matcher(attributes.getOrDefault("height", ""));
        if (w.matches() && h.matches()) {
            width = inPixels(w.group(1), w.group(2));
            height = inPixels(h.group(1), h.group(2));
        }
        String viewBox = attributes.get("viewBox");
        Matcher v = VIEW_BOX.matcher(viewBox == null ? "" : viewBox);
        if (v.matches() && width == null) {
            // As the gem counts it: the extent less the origin.
            width = minus(numeric(v.group(3)), numeric(v.group(1)));
            height = minus(numeric(v.group(4)), numeric(v.group(2)));
        }
        if (viewBox == null && width != null && height != null) {
            added.append(" viewBox=\"0 0 ").append(width).append(' ').append(height).append('"');
        }

        if (!added.isEmpty()) {
            int end = tag.endsWith("/>") ? tag.length() - 2 : tag.length() - 1;
            String newTag = tag.substring(0, end) + added + tag.substring(end);
            text = text.substring(0, start.start()) + newTag + text.substring(start.end());
        }
        return new DiagramSvg(text, width, height);
    }

    /**
     * A size as the html5 backend writes it on the image block: whole pixels, the fraction dropped.
     *
     * @param size  the size in pixels
     * @param scale the block's scale
     * @return the size in whole pixels
     */
    static long wholePixels(Number size, double scale) {
        if (size instanceof Long whole && scale == 1.0) {
            return whole;
        }
        return (long) (size.doubleValue() * scale);
    }

    private static String withoutComments(String svg) {
        Matcher m = COMMENT_OR_CDATA.matcher(svg);
        StringBuilder out = new StringBuilder(svg.length());
        int last = 0;
        while (m.find()) {
            if (m.group().startsWith("<!--")) {
                out.append(svg, last, m.start());
                last = m.end();
            }
        }
        return out.append(svg, last, svg.length()).toString();
    }

    private static Map<String, String> attributes(String tag) {
        Map<String, String> attributes = new LinkedHashMap<>();
        Matcher m = ATTRIBUTE.matcher(tag);
        while (m.find()) {
            attributes.put(m.group(1), m.group(2) != null ? m.group(2) : m.group(3));
        }
        return attributes;
    }

    private static Number inPixels(String value, String unit) {
        Number n = numeric(value);
        if ("pt".equals(unit)) {
            return n.doubleValue() * 1.33;
        }
        return n;
    }

    private static Number numeric(String text) {
        return text.contains(".") ? (Number) Double.parseDouble(text) : (Number) Long.parseLong(text);
    }

    private static Number minus(Number a, Number b) {
        if (a instanceof Long x && b instanceof Long y) {
            return x - y;
        }
        return a.doubleValue() - b.doubleValue();
    }
}
