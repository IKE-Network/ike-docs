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
 * Asciidoctor, on the Java implementation of AsciidoctorJ 4, as the authority the one engine of semantic line
 * breaks asks what a document's prose is and whether a change leaves its render as it was. The Maven tool and Komet
 * both use it.
 *
 * <p>It requires AsciidoctorJ's interface by the name its jar gives itself, {@code org.asciidoctor.asciidoctorj.api};
 * the interface's service loader finds the Java implementation, which must be on the same module path or in the same
 * layer. Upstream's jars are automatic modules, which the Maven tools use. Komet loads asciidoctorj-api-jpms and
 * asciidoctorj-java-jpms instead, the same classes as explicit modules under the same names: an automatic module
 * reads every module of its layer and the layers below, which failed Komet's plugin layer.
 */
module network.ike.docs.linebreak.asciidoctor {
    requires transitive network.ike.docs.linebreak;
    requires org.asciidoctor.asciidoctorj.api;
    requires java.logging;

    exports network.ike.docs.linebreak.asciidoctor;
}
