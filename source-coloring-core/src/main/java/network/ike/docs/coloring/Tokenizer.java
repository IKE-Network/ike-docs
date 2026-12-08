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

/** Reads a text of one language into tokens. Every tokenizer is stateless and safe to share between threads. */
public interface Tokenizer {

    /** @return the language's name, as {@link Tokenizers#forLanguage} knows it */
    String language();

    /**
     * Reads a whole text. Text no token covers is drawn plain.
     *
     * @param text the text, its lines ended by {@code \n}
     * @return the tokens in order, none overlapping and none containing a line end
     */
    List<Token> tokens(CharSequence text);
}
