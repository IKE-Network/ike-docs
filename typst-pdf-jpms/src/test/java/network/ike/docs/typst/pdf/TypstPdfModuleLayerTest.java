/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.typst.pdf;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.module.Configuration;
import java.lang.module.ModuleFinder;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The descriptor, checked as Komet uses the jar: as an explicit module in a layer of its own with Chicory's two
 * modules, apart from the class path these tests run on, compiling Typst to PDF from there. A package the descriptor
 * leaves out, a module it fails to require, or a resource the module cannot read fails the compile here.
 */
class TypstPdfModuleLayerTest {

    private static final String TYPST = "fr.yuzutech.typst.pdf";
    private static final String CHICORY_RUNTIME = "com.dylibso.chicory.runtime";
    private static final String CHICORY_WASM = "com.dylibso.chicory.wasm";

    private static ModuleLayer layer;

    @BeforeAll
    static void defineTheLayer() throws Exception {
        // This module's classes, and Chicory's jars: where the build put each of them
        Path typst = locationOf("fr.yuzutech.typst.pdf.TypstCompiler");
        Path runtime = locationOf("com.dylibso.chicory.runtime.Instance");
        Path wasm = locationOf("com.dylibso.chicory.wasm.WasmModule");
        Configuration configuration = ModuleLayer.boot().configuration()
                .resolve(ModuleFinder.of(typst, runtime, wasm), ModuleFinder.of(), Set.of(TYPST));
        // The platform loader as parent, so nothing of typst-pdf or Chicory comes from the class path
        layer = ModuleLayer.boot().defineModulesWithOneLoader(configuration, ClassLoader.getPlatformClassLoader());
    }

    @Test
    void everyModuleIsExplicit() {
        for (String name : List.of(TYPST, CHICORY_RUNTIME, CHICORY_WASM)) {
            assertThat(layer.findModule(name)).as(name).hasValueSatisfying(module ->
                    assertThat(module.getDescriptor().isAutomatic()).as(name + " is automatic").isFalse());
        }
    }

    @Test
    void onlyTheCompilersPackageIsExported() {
        Module typst = layer.findModule(TYPST).orElseThrow();
        assertThat(typst.getDescriptor().exports()).extracting(e -> e.source()).containsExactly("fr.yuzutech.typst.pdf");
        assertThat(typst.getPackages()).contains("fr.yuzutech.typst.pdf.internal");
    }

    @Test
    void typstCompilesToPdfFromTheModule() throws Exception {
        byte[] pdf = compile("#set text(font: \"Libertinus Serif\")\n= A Title\n\nSome *bold* text.");
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    @Test
    void theBundledTypstIsTheOneKometsGoldensPin() throws Exception {
        assertThat(errors("#panic(str(sys.version))")).anySatisfy(message -> assertThat(message).contains("0.15.1"));
    }

    private static byte[] compile(String source) throws Exception {
        Object result = compileResult(source);
        return (byte[]) invoke(result.getClass().getMethod("pdf"), result);
    }

    private static List<String> errors(String source) throws Exception {
        Object result = compileResult(source);
        List<?> errors = (List<?>) invoke(result.getClass().getMethod("errors"), result);
        List<String> messages = new java.util.ArrayList<>();
        for (Object diagnostic : errors) {
            messages.add((String) invoke(diagnostic.getClass().getMethod("message"), diagnostic));
        }
        return messages;
    }

    private static Object compileResult(String source) throws Exception {
        Class<?> compilerType = layer.findLoader(TYPST).loadClass("fr.yuzutech.typst.pdf.TypstCompiler");
        Object compiler = invoke(compilerType.getMethod("create"), null);
        invoke(compilerType.getMethod("addFile", String.class, String.class), compiler, "/main.typ", source);
        return invoke(compilerType.getMethod("compile"), compiler);
    }

    /** Invokes a method, failing with what the method threw, such as a LinkageError from the layer. */
    private static Object invoke(Method method, Object target, Object... arguments) throws Exception {
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException thrown) {
            if (thrown.getCause() instanceof Error error) {
                throw error;
            }
            if (thrown.getCause() instanceof Exception exception) {
                throw exception;
            }
            throw thrown;
        }
    }

    private static Path locationOf(String className) throws ClassNotFoundException, URISyntaxException {
        Class<?> type = Class.forName(className, false, TypstPdfModuleLayerTest.class.getClassLoader());
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
    }
}
