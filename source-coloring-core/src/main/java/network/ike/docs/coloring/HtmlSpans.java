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

import java.util.List;

/**
 * Draws tokens as HTML: the text escaped, each token a span of its kind's class, and the stylesheet that colors
 * the classes. A span never contains a line end, so a line of the HTML is a line of the source, as Asciidoctor
 * needs when it puts callouts back at the ends of lines.
 */
public final class HtmlSpans {

    /** The background of a colored listing, as CodeRay's stylesheet gave it. */
    public static final String BACKGROUND = "#f7f7f8";

    private HtmlSpans() {
    }

    /**
     * Draws a text.
     *
     * @param text   the text
     * @param tokens its tokens in order
     * @return the HTML, the text escaped and the tokens wrapped in spans
     */
    public static String render(CharSequence text, List<Token> tokens) {
        StringBuilder out = new StringBuilder(text.length() + tokens.size() * 28);
        int at = 0;
        for (Token token : tokens) {
            escape(text, at, token.start(), out);
            out.append("<span class=\"").append(token.kind().cssClass()).append("\">");
            escape(text, token.start(), token.end(), out);
            out.append("</span>");
            at = token.end();
        }
        escape(text, at, text.length(), out);
        return out.toString();
    }

    /**
     * The stylesheet of the token classes.
     *
     * @param scope the selector of the element the spans are inside, {@code pre.ike}
     * @return the CSS: the element's background, then one rule per kind
     */
    public static String stylesheet(String scope) {
        StringBuilder css = new StringBuilder();
        css.append("/* Source coloring of IKE documents: network.ike.docs.coloring */\n");
        css.append(scope).append("{background:").append(BACKGROUND).append("}\n");
        for (TokenKind kind : TokenKind.values()) {
            css.append(scope).append(" .").append(kind.cssClass()).append('{').append(kind.style().css()).append("}\n");
        }
        return css.toString();
    }

    private static void escape(CharSequence text, int from, int to, StringBuilder out) {
        for (int i = from; i < to; i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                default -> out.append(c);
            }
        }
    }
}
