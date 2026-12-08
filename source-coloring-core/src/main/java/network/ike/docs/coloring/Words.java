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

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * The kinds of a language's words: its keywords, types and constants by name, and a rule for the rest. A table
 * of words reads a word faster than a pattern of alternatives, and keeps a grammar's word lists readable.
 */
final class Words {

    private final Map<String, TokenKind> named;
    private final boolean ignoreCase;
    private final Function<String, TokenKind> otherwise;

    private Words(Map<String, TokenKind> named, boolean ignoreCase, Function<String, TokenKind> otherwise) {
        this.named = Map.copyOf(named);
        this.ignoreCase = ignoreCase;
        this.otherwise = otherwise;
    }

    /**
     * The kind of a word.
     *
     * @param word the word
     * @return its kind, or {@code null} to draw it plain
     */
    TokenKind kind(String word) {
        TokenKind kind = named.get(ignoreCase ? word.toLowerCase(Locale.ROOT) : word);
        return kind != null ? kind : otherwise.apply(word);
    }

    /** @return a table whose names match in any case */
    static Builder ignoringCase() {
        return new Builder(true);
    }

    /** @return a table whose names match only as written */
    static Builder matchingCase() {
        return new Builder(false);
    }

    /** A word whose first letter is a capital and that is not all capitals, as a type's name is written. */
    static TokenKind capitalizedAsType(String word) {
        if (word.isEmpty() || !Character.isUpperCase(word.charAt(0))) {
            return null;
        }
        for (int i = 1; i < word.length(); i++) {
            if (Character.isLowerCase(word.charAt(i))) {
                return TokenKind.TYPE;
            }
        }
        return word.length() > 1 ? TokenKind.CONSTANT : TokenKind.TYPE;
    }

    /** Builds a table of words. */
    static final class Builder {
        private final Map<String, TokenKind> named = new HashMap<>();
        private final boolean ignoreCase;
        private Function<String, TokenKind> otherwise = word -> null;

        private Builder(boolean ignoreCase) {
            this.ignoreCase = ignoreCase;
        }

        /**
         * Names words of one kind.
         *
         * @param kind  their kind
         * @param words the words, separated by white space
         * @return this builder
         */
        Builder add(TokenKind kind, String words) {
            for (String word : words.trim().split("\\s+")) {
                named.put(ignoreCase ? word.toLowerCase(Locale.ROOT) : word, kind);
            }
            return this;
        }

        /**
         * Says the kind of a word the table does not name.
         *
         * @param rule the kind of such a word, or {@code null} to draw it plain
         * @return this builder
         */
        Builder otherwise(Function<String, TokenKind> rule) {
            this.otherwise = rule;
            return this;
        }

        Words build() {
            return new Words(named, ignoreCase, otherwise);
        }
    }
}
