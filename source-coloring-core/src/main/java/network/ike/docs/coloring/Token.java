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

import java.util.Objects;

/**
 * A stretch of text of one kind. A tokenizer's tokens never contain a line end, so a surface that draws one
 * line at a time, as Komet's text view does, can take each line's tokens alone.
 *
 * @param start the offset of the first character
 * @param end   the offset after the last character
 * @param kind  what the stretch is
 */
public record Token(int start, int end, TokenKind kind) {

    public Token {
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("A token covers at least one character: " + start + ".." + end);
        }
        Objects.requireNonNull(kind, "kind");
    }

    /**
     * The same token at another place.
     *
     * @param by how far to move it
     * @return the moved token
     */
    public Token shifted(int by) {
        return new Token(start + by, end + by, kind);
    }
}
