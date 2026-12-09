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

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The notation IKE Documents write knowledge blocks in, as far as coloring needs it: the block styles whose
 * bodies are read in it, and its joining words. Everything else is read by form, the same for every block: a
 * word followed by {@code ::}, {@code :} or {@code =} heads a line, and a Koncept reference, a candidate, an
 * identifier, a statement reference, a measure, a qualifier and quoted text each have a form of their own
 * (design topics {@code dev-block-notation} and {@code dev-block-notation-colour} in ike-lab-documents,
 * IKE-Network/ike-issues#1442).
 *
 * <p>{@link #DEFAULT} is a copy of the starter set's notation, written by hand until the starter set's build
 * writes the notation as a file, so a document is colored well with no knowledge base. Komet, with a knowledge
 * base open, extends it with the knowledge base's own notation through {@link #extendedBy} and colors with
 * {@link Tokenizers#asciiDoc(BlockNotation)}, so a block style or a joining word a knowledge engineer adds is
 * colored at once.
 *
 * @param styles       the block styles read in block notation, matched in any case
 * @param joiningWords the words that join the values of a line, such as {@code from} and {@code in}
 */
public record BlockNotation(Set<String> styles, Set<String> joiningWords) {

    /** The language name block notation is read under, as {@link Tokenizers#forLanguage} knows it. */
    public static final String LANGUAGE = "block-notation";

    /**
     * The notation of the starter set, copied by hand. The styles are the knowledge blocks of Komet's document
     * surface and of the documentation build's Koncept extension, including those whose body is empty because
     * they show a model another block defines. The joining words are the ones the documents of the Komet
     * document library and ike-lab-documents use in those blocks on 2026-12-08.
     */
    public static final BlockNotation DEFAULT = new BlockNotation(
            Set.of("anf", "complex-concept", "decision-tree", "graphlet-model", "tornado", "calculator",
                    "calculate", "device-record", "findings", "findings-lookup", "value-tree", "effects-table",
                    "forest-plot", "koncept-tree", "koncept-definition"),
            Set.of("from", "in", "of", "when", "domain", "values", "required", "focused", "presence", "assume",
                    "when-missing", "plausible", "latest", "within", "by", "convert-from", "supported-by"));

    /** Keeps the styles in lower case and both sets unmodifiable. */
    public BlockNotation {
        Objects.requireNonNull(styles, "styles");
        Objects.requireNonNull(joiningWords, "joiningWords");
        styles = styles.stream().map(s -> s.strip().toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        joiningWords = Set.copyOf(joiningWords);
    }

    /**
     * Whether a block of a style is read in block notation.
     *
     * @param style the block's style, as its attribute line gives it
     * @return whether it is one of {@link #styles}
     */
    public boolean reads(String style) {
        return style != null && styles.contains(style.strip().toLowerCase(Locale.ROOT));
    }

    /**
     * This notation with another's added, as a knowledge base's notation extends the default. A notation that
     * should stand alone, with nothing of the default, is given to {@link Tokenizers#asciiDoc} as it is.
     *
     * @param other the notation to add, such as a knowledge base's
     * @return the styles and joining words of both
     */
    public BlockNotation extendedBy(BlockNotation other) {
        return new BlockNotation(union(styles, other.styles), union(joiningWords, other.joiningWords));
    }

    private static Set<String> union(Set<String> a, Set<String> b) {
        return Stream.concat(a.stream(), b.stream()).collect(Collectors.toCollection(TreeSet::new));
    }
}
