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
 * AsciidoctorJ 4's interface, with the module descriptor its jar lacks: upstream's classes, unchanged, as an explicit
 * module, so that it reads only what it requires. As an automatic module it read every module of its layer and the
 * layers below, which failed Komet's plugin layer (IKE-Network/ike-issues#1439).
 *
 * <p>Every package is exported, as an automatic module exports them. The interface finds its implementation, and
 * the implementation's processor factory, through the service loader: the module uses both services, and
 * {@code org.asciidoctor.asciidoctorj.java} provides them. AsciidoctorJ is Apache License 2.0, by the Asciidoctor
 * Project.
 */
module org.asciidoctor.asciidoctorj.api {
    exports org.asciidoctor;
    exports org.asciidoctor.ast;
    exports org.asciidoctor.converter;
    exports org.asciidoctor.converter.spi;
    exports org.asciidoctor.extension;
    exports org.asciidoctor.extension.spi;
    exports org.asciidoctor.log;
    exports org.asciidoctor.syntaxhighlighter;
    exports org.asciidoctor.syntaxhighlighter.spi;
    exports org.asciidoctor.util;

    uses org.asciidoctor.Asciidoctor;
    uses org.asciidoctor.extension.ProcessorFactory;
}
