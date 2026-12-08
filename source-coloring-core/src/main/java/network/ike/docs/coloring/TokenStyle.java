/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.coloring;

/**
 * How a kind of token is drawn, on every surface alike.
 *
 * @param color      the text color as {@code #rrggbb}, or {@code null} to keep the surrounding text's color
 * @param bold       whether the text is bold
 * @param italic     whether the text is italic
 * @param background the background color as {@code #rrggbb}, or {@code null} for none
 */
public record TokenStyle(String color, boolean bold, boolean italic, String background) {

    /**
     * A style of text color alone.
     *
     * @param color the text color as {@code #rrggbb}
     * @return the style
     */
    public static TokenStyle color(String color) {
        return new TokenStyle(color, false, false, null);
    }

    /** @return the same style in bold */
    public TokenStyle inBold() {
        return new TokenStyle(color, true, italic, background);
    }

    /** @return the same style in italic */
    public TokenStyle inItalic() {
        return new TokenStyle(color, bold, true, background);
    }

    /**
     * The CSS declarations of this style.
     *
     * @return the declarations, each ending in a semicolon
     */
    public String css() {
        StringBuilder out = new StringBuilder();
        if (color != null) {
            out.append("color:").append(color).append(';');
        }
        if (background != null) {
            out.append("background:").append(background).append(';');
        }
        if (bold) {
            out.append("font-weight:bold;");
        }
        if (italic) {
            out.append("font-style:italic;");
        }
        return out.toString();
    }
}
