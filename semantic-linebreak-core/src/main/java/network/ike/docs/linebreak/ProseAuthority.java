/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.linebreak;

import java.util.List;
import java.util.Map;

/**
 * The authority on what a document's prose is and on what a reader sees: Asciidoctor, set up as the documentation
 * build sets it up (decision 7 of design-2026-12-04-semantic-line-breaks, KEC's requirement of 2026-12-04 that the
 * Asciidoctor parser decides what is prose). The engine touches only the passages the authority names, and gives back
 * any change after which the authority sees the document differently.
 *
 * <p>{@code semantic-linebreak-asciidoctor} implements it on the Java implementation of AsciidoctorJ 4, for the Maven
 * tool and Komet alike.
 */
public interface ProseAuthority {

    /**
     * The passages of prose in a document whose lines the authority can confirm in the file: each paragraph, list
     * item's text and admonition paragraph whose text is exactly the file's lines from its first line on.
     *
     * @param lines the document's lines, line 1 first
     * @return the first line of each passage, 1-based, mapped to its number of lines
     */
    Map<Integer, Integer> prose(List<String> lines);

    /**
     * Whether a reader sees the same document in both versions: their renders are the same once every run of
     * whitespace is one space.
     *
     * @param before the document's lines before a change
     * @param after  its lines after it
     * @return whether the renders are the same
     */
    boolean rendersSame(List<String> before, List<String> after);
}
