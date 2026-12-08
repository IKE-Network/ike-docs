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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A tokenizer driven by a table of rules. The lexer is in one state at a time, from a stack of states; at each
 * place it tries the state's rules in order, and the first whose pattern matches there gives the match its kind,
 * or its groups their kinds, and may enter a state or leave one. A character no rule matches takes the state's
 * fill: nothing in code, the comment's kind inside a block comment. Patterns see the whole text, so a look
 * behind and {@code ^} under {@link Pattern#MULTILINE} work as written.
 */
final class RuleLexer implements Tokenizer {

    /** The state every text starts in. */
    static final String ROOT = "root";

    private record Rule(Pattern pattern, TokenKind kind, Words words, TokenKind[] groups, String push, boolean pop) { }

    private record State(TokenKind fill, List<Rule> rules) { }

    private final String language;
    private final Map<String, State> states;
    private final int ruleCount;

    private RuleLexer(String language, Map<String, State> states) {
        this.language = language;
        this.states = states;
        this.ruleCount = states.values().stream().mapToInt(s -> s.rules().size()).sum();
    }

    @Override
    public String language() {
        return language;
    }

    @Override
    public List<Token> tokens(CharSequence text) {
        int length = text.length();
        List<Token> out = new ArrayList<>();
        Map<Rule, Matcher> matchers = new java.util.IdentityHashMap<>(ruleCount * 2);
        Deque<State> stack = new ArrayDeque<>();
        stack.push(states.get(ROOT));
        int at = 0;
        while (at < length) {
            State state = stack.peek();
            boolean matched = false;
            for (Rule rule : state.rules()) {
                Matcher m = matchers.computeIfAbsent(rule, r -> r.pattern().matcher(text)
                        .useTransparentBounds(true).useAnchoringBounds(false));
                m.region(at, length);
                if (!m.lookingAt() || m.end() == at) {
                    continue;
                }
                emit(rule, m, out);
                if (rule.pop() && stack.size() > 1) {
                    stack.pop();
                }
                if (rule.push() != null) {
                    stack.push(states.get(rule.push()));
                }
                at = m.end();
                matched = true;
                break;
            }
            if (!matched) {
                add(out, at, at + 1, state.fill());
                at++;
            }
        }
        return Tokens.tidy(out, text);
    }

    private static void emit(Rule rule, Matcher m, List<Token> out) {
        if (rule.groups() == null) {
            TokenKind kind = rule.words() != null ? rule.words().kind(m.group()) : rule.kind();
            add(out, m.start(), m.end(), kind);
            return;
        }
        int at = m.start();
        for (int g = 1; g <= m.groupCount() && g <= rule.groups().length; g++) {
            if (m.start(g) < 0 || m.start(g) < at) {
                continue;
            }
            add(out, at, m.start(g), rule.kind());
            add(out, m.start(g), m.end(g), rule.groups()[g - 1]);
            at = m.end(g);
        }
        add(out, at, m.end(), rule.kind());
    }

    private static void add(List<Token> out, int start, int end, TokenKind kind) {
        if (kind != null && end > start) {
            out.add(new Token(start, end, kind));
        }
    }

    /**
     * Starts a table of rules.
     *
     * @param language the language's name
     * @return a builder in the root state, whose fill is nothing
     */
    static Builder builder(String language) {
        return new Builder(language);
    }

    /** Builds a table of rules, state by state. */
    static final class Builder {
        private final String language;
        private final Map<String, TokenKind> fills = new LinkedHashMap<>();
        private final Map<String, List<Rule>> rules = new LinkedHashMap<>();
        private int flags = Pattern.MULTILINE;
        private String current = ROOT;

        private Builder(String language) {
            this.language = language;
            fills.put(ROOT, null);
            rules.put(ROOT, new ArrayList<>());
        }

        /**
         * Sets the flags of the patterns that follow.
         *
         * @param flags the {@link Pattern} flags; {@link Pattern#MULTILINE} is always among them
         * @return this builder
         */
        Builder flags(int flags) {
            this.flags = flags | Pattern.MULTILINE;
            return this;
        }

        /**
         * Starts a state; the rules that follow are its own.
         *
         * @param name the state's name
         * @param fill the kind of a character no rule of the state matches, or {@code null} for plain
         * @return this builder
         */
        Builder state(String name, TokenKind fill) {
            fills.put(name, fill);
            rules.putIfAbsent(name, new ArrayList<>());
            current = name;
            return this;
        }

        /**
         * A pattern of one kind.
         *
         * @param regex the pattern
         * @param kind  the kind of what it matches, or {@code null} for plain
         * @return this builder
         */
        Builder rule(String regex, TokenKind kind) {
            return add(new Rule(Pattern.compile(regex, flags), kind, null, null, null, false));
        }

        /**
         * A pattern whose match is a word of a table.
         *
         * @param regex the pattern
         * @param words the table that gives the word its kind
         * @return this builder
         */
        Builder words(String regex, Words words) {
            return add(new Rule(Pattern.compile(regex, flags), null, words, null, null, false));
        }

        /**
         * A pattern whose groups have kinds of their own.
         *
         * @param regex  the pattern
         * @param kind   the kind of the match outside its groups, or {@code null} for plain
         * @param groups the kinds of its groups in order, {@code null} for a plain one
         * @return this builder
         */
        Builder groups(String regex, TokenKind kind, TokenKind... groups) {
            return add(new Rule(Pattern.compile(regex, flags), kind, null, groups, null, false));
        }

        /**
         * A pattern that enters a state.
         *
         * @param regex the pattern
         * @param kind  the kind of what it matches
         * @param state the state it enters
         * @return this builder
         */
        Builder push(String regex, TokenKind kind, String state) {
            return add(new Rule(Pattern.compile(regex, flags), kind, null, null, state, false));
        }

        /**
         * A pattern that leaves the current state.
         *
         * @param regex the pattern
         * @param kind  the kind of what it matches
         * @return this builder
         */
        Builder pop(String regex, TokenKind kind) {
            return add(new Rule(Pattern.compile(regex, flags), kind, null, null, null, true));
        }

        private Builder add(Rule rule) {
            rules.get(current).add(rule);
            return this;
        }

        RuleLexer build() {
            Map<String, State> states = new LinkedHashMap<>();
            rules.forEach((name, list) -> states.put(name, new State(fills.get(name), List.copyOf(list))));
            for (State state : states.values()) {
                for (Rule rule : state.rules()) {
                    if (rule.push() != null && !states.containsKey(rule.push())) {
                        throw new IllegalStateException(language + ": no state " + rule.push());
                    }
                }
            }
            return new RuleLexer(language, Map.copyOf(states));
        }
    }
}
