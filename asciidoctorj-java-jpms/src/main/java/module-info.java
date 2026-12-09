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
 * AsciidoctorJ 4's Java implementation, with the module descriptor its jar lacks: upstream's classes, unchanged, as
 * an explicit module (IKE-Network/ike-issues#1439). No JRuby.
 *
 * <p>It provides the two services the interface's module uses, as upstream's {@code META-INF/services} files name
 * them. It looks up its own registries of extensions, converters, syntax highlighters and log handlers through the
 * service loader, and an explicit module may only do that for a service it declares it uses. Each {@code jruby}
 * registry extends the registry of the same name in the interface, and is looked up beside it for registries written
 * against AsciidoctorJ 2 and 3; those are deprecated, and the module still declares it uses them. Every package is
 * exported, as an automatic module exports them. AsciidoctorJ is Apache License 2.0, by the Asciidoctor Project.
 */
@SuppressWarnings("deprecation")
module org.asciidoctor.asciidoctorj.java {
    requires java.logging;

    requires transitive org.asciidoctor.asciidoctorj.api;

    exports org.asciidoctor.core;
    exports org.asciidoctor.core.api;
    exports org.asciidoctor.core.api.ast;
    exports org.asciidoctor.core.api.converter;
    exports org.asciidoctor.core.api.extension;
    exports org.asciidoctor.core.api.log;
    exports org.asciidoctor.core.api.syntaxhighlighter;
    exports org.asciidoctor.core.converter;
    exports org.asciidoctor.core.extension;
    exports org.asciidoctor.core.log;
    exports org.asciidoctor.core.syntaxhighlighter;
    exports org.asciidoctor.jruby;
    exports org.asciidoctor.jruby.converter.spi;
    exports org.asciidoctor.jruby.extension.spi;
    exports org.asciidoctor.jruby.syntaxhighlighter.spi;

    provides org.asciidoctor.Asciidoctor with
        org.asciidoctor.core.api.CoreAsciidoctor;
    provides org.asciidoctor.extension.ProcessorFactory with
        org.asciidoctor.core.api.extension.ProcessorFactoryImpl;

    uses org.asciidoctor.extension.spi.ExtensionRegistry;
    uses org.asciidoctor.jruby.extension.spi.ExtensionRegistry;
    uses org.asciidoctor.converter.spi.ConverterRegistry;
    uses org.asciidoctor.jruby.converter.spi.ConverterRegistry;
    uses org.asciidoctor.syntaxhighlighter.spi.SyntaxHighlighterRegistry;
    uses org.asciidoctor.jruby.syntaxhighlighter.spi.SyntaxHighlighterRegistry;
    uses org.asciidoctor.log.LogHandler;
}
