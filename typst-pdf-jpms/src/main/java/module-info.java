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
 * typst-pdf, with the module descriptor its jar lacks: upstream's classes, unchanged, as an explicit module, so that
 * it reads only what it requires. As an automatic module it would read every module of its layer and the layers
 * below, which fails Komet's plugin layer (IKE-Network/ike-issues#1439).
 *
 * <p>{@code fr.yuzutech.typst.pdf.TypstCompiler} compiles a Typst project held in memory to PDF: Typst 0.15.1 with its
 * default fonts, compiled to WebAssembly and translated to JVM bytecode by Chicory, so nothing native runs and
 * nothing is read from the file system or the network. Only that package is exported: the translated module, in
 * {@code fr.yuzutech.typst.pdf.internal}, is reached through it. typst-pdf is Apache License 2.0, by Guillaume
 * Grossetie; Typst is Apache License 2.0; its fonts are under their own licences (SIL Open Font License for
 * Libertinus and New Computer Modern, the Bitstream Vera licence for DejaVu Sans Mono).
 */
module fr.yuzutech.typst.pdf {
    requires com.dylibso.chicory.runtime;

    exports fr.yuzutech.typst.pdf;
}
