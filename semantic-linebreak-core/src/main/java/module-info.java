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
 * Semantic line breaks for AsciiDoc prose, as one engine for the Maven tool and for Komet
 * (design-2026-12-04-semantic-line-breaks). It holds the IKE dialect reader that Komet uses to read an IKE Document,
 * moved here from stamp-adoc-core as it was, and the rules of the one form. Plain Java, no dependencies, Java 21, so
 * that Komet, the IntelliJ plugin and the Maven tool can all load it.
 */
module network.ike.docs.linebreak {
    exports design.knowledge.stamp.adoc.dialect;
    exports network.ike.docs.linebreak;
}
