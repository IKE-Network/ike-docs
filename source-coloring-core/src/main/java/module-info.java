/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

/**
 * Source coloring for IKE documents, as one engine for the doc build and for Komet
 * (IKE-Network/ike-issues#1442). Tokenizers read the languages of source blocks and AsciiDoc itself into
 * tokens of a few kinds, and each kind has one style: the doc build draws the tokens as HTML spans under a
 * stylesheet made from those styles, and Komet draws them as colored runs in the text view of an IKE Document.
 * Plain Java, no dependencies, Java 21.
 */
module network.ike.docs.coloring {
    exports network.ike.docs.coloring;
}
