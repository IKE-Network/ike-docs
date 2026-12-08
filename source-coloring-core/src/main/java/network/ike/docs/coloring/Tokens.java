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

import java.util.ArrayList;
import java.util.List;

/** Works on the tokens of a text: by line, as a surface that draws one line at a time takes them. */
public final class Tokens {

    private Tokens() {
    }

    /**
     * Cuts a text's tokens by line.
     *
     * @param text   the text, its lines ended by {@code \n}
     * @param tokens its tokens in order, none containing a line end
     * @return for each line of the text, its tokens, at offsets from the line's start
     */
    public static List<List<Token>> byLine(CharSequence text, List<Token> tokens) {
        List<List<Token>> lines = new ArrayList<>();
        int lineStart = 0;
        int next = 0;
        int length = text.length();
        for (int i = 0; i <= length; i++) {
            if (i < length && text.charAt(i) != '\n') {
                continue;
            }
            List<Token> line = new ArrayList<>();
            while (next < tokens.size() && tokens.get(next).start() < i) {
                Token token = tokens.get(next++);
                if (token.end() > lineStart) {
                    line.add(new Token(Math.max(token.start(), lineStart) - lineStart, Math.min(token.end(), i) - lineStart, token.kind()));
                }
            }
            lines.add(List.copyOf(line));
            lineStart = i + 1;
        }
        return List.copyOf(lines);
    }

    /**
     * Puts tokens in their final form: each cut at line ends, which no token contains, and touching tokens of
     * one kind joined.
     *
     * @param tokens tokens in order, none overlapping
     * @param text   the text they are of
     * @return the tokens, ready to return from a tokenizer
     */
    static List<Token> tidy(List<Token> tokens, CharSequence text) {
        List<Token> out = new ArrayList<>(tokens.size());
        for (Token token : tokens) {
            int from = token.start();
            for (int i = token.start(); i <= token.end(); i++) {
                boolean lineEnd = i < token.end() && (text.charAt(i) == '\n' || text.charAt(i) == '\r');
                if (i == token.end() || lineEnd) {
                    if (i > from) {
                        join(out, new Token(from, i, token.kind()));
                    }
                    from = i + 1;
                }
            }
        }
        return List.copyOf(out);
    }

    private static void join(List<Token> out, Token token) {
        if (!out.isEmpty()) {
            Token last = out.getLast();
            if (last.end() == token.start() && last.kind() == token.kind()) {
                out.set(out.size() - 1, new Token(last.start(), token.end(), token.kind()));
                return;
            }
        }
        out.add(token);
    }
}
