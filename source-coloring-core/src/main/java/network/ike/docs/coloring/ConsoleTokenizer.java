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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A console session: the lines after a prompt, and the lines a backslash continues, are shell commands; the
 * other lines are what the commands printed, and stay plain.
 */
final class ConsoleTokenizer implements Tokenizer {

    private static final Pattern PROMPT = Pattern.compile("^([ \\t]*[$%])(?=[ \\t])");

    private final Tokenizer shell;

    ConsoleTokenizer(Tokenizer shell) {
        this.shell = shell;
    }

    @Override
    public String language() {
        return "console";
    }

    @Override
    public List<Token> tokens(CharSequence text) {
        List<Token> out = new ArrayList<>();
        boolean continued = false;
        int start = 0;
        int length = text.length();
        while (start <= length) {
            int end = start;
            while (end < length && text.charAt(end) != '\n') {
                end++;
            }
            String line = text.subSequence(start, end).toString();
            Matcher prompt = PROMPT.matcher(line);
            if (continued || prompt.find()) {
                int command = 0;
                if (!continued) {
                    out.add(new Token(start + prompt.start(1), start + prompt.end(1), TokenKind.PROMPT));
                    command = prompt.end(1);
                }
                for (Token token : shell.tokens(line.substring(command))) {
                    out.add(token.shifted(start + command));
                }
                continued = line.stripTrailing().endsWith("\\");
            }
            start = end + 1;
        }
        return Tokens.tidy(out, text);
    }
}
