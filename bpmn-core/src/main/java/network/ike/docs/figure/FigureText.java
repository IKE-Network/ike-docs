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
package network.ike.docs.figure;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a builder of figures knows about text without a font engine: an estimate of the width of a
 * run from the average widths of a Helvetica-like sans face, so that the lines a builder breaks a
 * name into are the same on every machine and in every medium.
 *
 * <p>The estimate, the breaking of lines and the printing of a length are those of the decision
 * tree's figure, {@code DecisionFigureText} in {@code koncept-asciidoc-extension}.
 */
public final class FigureText {

    private FigureText() {
    }

    /** The font family the writers name, whose average widths the estimate is of. */
    public static final String FAMILY = "Helvetica, Arial, sans-serif";

    /**
     * The height of a line of text, as a builder spaces lines that have no spacing of their own.
     *
     * @param size the size of the type
     * @return the height of a line
     */
    public static double lineHeight(double size) {
        return Math.ceil(size * 1.35);
    }

    /**
     * Where the baseline of a line of text sits beneath its top.
     *
     * @param size the size of the type
     * @return the distance from the top of the line to its baseline
     */
    public static double ascent(double size) {
        return size * 0.8;
    }

    /**
     * The estimated width of a run of text: each character by its class in a Helvetica-like face,
     * bold a twentieth wider.
     *
     * @param text the run; null counts as empty
     * @param size the size of the type
     * @param bold whether the type is bold
     * @return the estimated width
     */
    public static double width(String text, double size, boolean bold) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        double ems = 0;
        for (int i = 0; i < text.length(); i++) {
            ems += em(text.charAt(i));
        }
        return ems * size * (bold ? 1.05 : 1);
    }

    private static double em(char c) {
        if (c == ' ') {
            return 0.28;
        }
        if ("il.,:;'|!".indexOf(c) >= 0) {
            return 0.25;
        }
        if ("jtfrI()[]-".indexOf(c) >= 0) {
            return 0.33;
        }
        if ("mwMW".indexOf(c) >= 0) {
            return 0.86;
        }
        if (Character.isUpperCase(c)) {
            return 0.68;
        }
        if (Character.isDigit(c)) {
            return 0.56;
        }
        if (c > 0x2000) {
            return 0.9; // an arrow, a check, a dagger: drawn wide in most faces
        }
        return 0.54;
    }

    /**
     * The text, or as much of it as fits a width, with an ellipsis.
     *
     * @param text     the text
     * @param size     the size of the type
     * @param bold     whether the type is bold
     * @param maxWidth the width to fit
     * @return the text when it fits, and otherwise its beginning and an ellipsis
     */
    public static String fit(String text, double size, boolean bold, double maxWidth) {
        if (width(text, size, bold) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        String kept = text;
        while (!kept.isEmpty() && width(kept + ellipsis, size, bold) > maxWidth) {
            kept = kept.substring(0, kept.length() - 1);
        }
        return kept.stripTrailing() + ellipsis;
    }

    /**
     * The text broken into lines no wider than a width. A line is broken at a space. A word wider
     * than the width has a line to itself and is not broken.
     *
     * @param text     the text, of one line
     * @param size     the size of the type
     * @param maxWidth the width of a line
     * @return the lines; none for an empty text
     */
    public static List<String> wrap(String text, double size, double maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && width(candidate, size, false) > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(candidate);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    /**
     * A length as the writers print it: at most two decimals, and no zeros at the end.
     *
     * @param value the length
     * @return the length as text
     */
    public static String length(double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        String text = String.format(Locale.ROOT, "%.2f", value);
        if (text.contains(".")) {
            text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return text;
    }
}
