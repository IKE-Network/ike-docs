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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * The tokenizers by language, under the names source blocks give them. A name is matched in any case. A
 * language with no tokenizer, plain text among them, is drawn plain.
 */
public final class Tokenizers {

    private static final Map<String, Tokenizer> BY_NAME;

    static {
        Map<String, Tokenizer> names = new TreeMap<>();
        Tokenizer shell = Grammars.shell();
        register(names, Grammars.java(), "java");
        register(names, shell, "bash", "sh", "shell", "zsh", "ksh");
        register(names, new ConsoleTokenizer(shell), "console", "shell-session", "terminal");
        register(names, Grammars.cql(), "cql");
        register(names, Grammars.xml(), "xml", "html", "xhtml", "svg", "xsd", "xsl", "xslt", "pom", "mathml");
        register(names, Grammars.yaml(), "yaml", "yml");
        register(names, Grammars.sql(), "sql", "postgresql", "postgres", "psql", "plsql", "mysql");
        register(names, Grammars.css(), "css");
        register(names, Grammars.python(), "python", "py");
        register(names, Grammars.json(), "json", "jsonc");
        register(names, Grammars.properties(), "properties", "ini", "conf");
        register(names, Grammars.protobuf(), "protobuf", "proto");
        register(names, Grammars.diff(), "diff", "patch", "udiff");
        register(names, Grammars.descriptionLogic(), "description-logic", "manchester", "owl");
        register(names, Grammars.blockNotation(BlockNotation.DEFAULT), BlockNotation.LANGUAGE, "anf");
        register(names, new AsciiDocTokenizer(BlockNotation.DEFAULT), "asciidoc", "adoc");
        BY_NAME = Map.copyOf(names);
    }

    private Tokenizers() {
    }

    private static void register(Map<String, Tokenizer> names, Tokenizer tokenizer, String... aliases) {
        for (String alias : aliases) {
            names.put(alias, tokenizer);
        }
    }

    /**
     * The tokenizer of a language.
     *
     * @param name the language's name as a source block gives it, {@code java} or {@code yml}
     * @return its tokenizer, or empty when the language is drawn plain
     */
    public static Optional<Tokenizer> forLanguage(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_NAME.get(name.strip().toLowerCase(Locale.ROOT)));
    }

    /**
     * An AsciiDoc tokenizer that reads knowledge blocks in a notation of its own, such as the default extended
     * with an open knowledge base's notation. The tokenizer {@link #forLanguage} gives for {@code asciidoc}
     * reads them in {@link BlockNotation#DEFAULT}.
     *
     * @param notation the block styles read in block notation, and its joining words
     * @return a tokenizer for AsciiDoc in that notation
     */
    public static Tokenizer asciiDoc(BlockNotation notation) {
        return new AsciiDocTokenizer(notation);
    }

    /** @return every language name a tokenizer answers to */
    public static Set<String> names() {
        return new java.util.TreeSet<>(BY_NAME.keySet());
    }
}
