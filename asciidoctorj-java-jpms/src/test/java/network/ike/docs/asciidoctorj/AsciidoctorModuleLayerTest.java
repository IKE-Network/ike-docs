/*
 * Copyright 2026 IKE Network
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package network.ike.docs.asciidoctorj;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.module.Configuration;
import java.lang.module.ModuleFinder;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.ServiceLoader;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The two descriptors, checked as Komet uses the two jars: as explicit modules in a layer of their own, apart from
 * the class path these tests run on, with Asciidoctor found through the service loader and rendering from there. A
 * package in both modules fails the layer here, and a service the implementation looks up without declaring that it
 * uses it fails the render.
 */
class AsciidoctorModuleLayerTest {

    private static final String API = "org.asciidoctor.asciidoctorj.api";
    private static final String JAVA = "org.asciidoctor.asciidoctorj.java";

    private static ModuleLayer layer;

    @BeforeAll
    static void defineTheLayer() throws Exception {
        // This module's classes, and asciidoctorj-api-jpms's: the classes the build put beside each descriptor
        Path java = locationOf("org.asciidoctor.core.api.CoreAsciidoctor");
        Path api = locationOf("org.asciidoctor.Asciidoctor");
        Configuration configuration = ModuleLayer.boot().configuration()
                .resolveAndBind(ModuleFinder.of(api, java), ModuleFinder.of(), Set.of(API, JAVA));
        // The platform loader as parent, so nothing of AsciidoctorJ comes from the class path
        layer = ModuleLayer.boot().defineModulesWithOneLoader(configuration, ClassLoader.getPlatformClassLoader());
    }

    @Test
    void bothJarsAreExplicitModules() {
        for (String name : Set.of(API, JAVA)) {
            assertThat(layer.findModule(name)).as(name).hasValueSatisfying(module ->
                    assertThat(module.getDescriptor().isAutomatic()).as(name + " is automatic").isFalse());
        }
    }

    @Test
    void theInterfacesServiceLoaderFindsTheJavaImplementation() throws Exception {
        Object asciidoctor = asciidoctor();
        try {
            assertThat(asciidoctor.getClass().getModule().getName()).isEqualTo(JAVA);
        } finally {
            ((AutoCloseable) asciidoctor).close();
        }
    }

    @Test
    void asciidoctorRendersFromTheModules() throws Exception {
        assertThat(convert("Some *bold* text.", false)).contains("<strong>bold</strong>");
    }

    @Test
    void asciidoctorReadsItsStylesheetFromItsModule() throws Exception {
        // A standalone page embeds the default stylesheet, which the implementation reads from its own module
        assertThat(convert("= A Title\n\nSome text.", true)).contains("Asciidoctor default stylesheet");
    }

    private static Object asciidoctor() throws ClassNotFoundException {
        Class<?> service = layer.findLoader(API).loadClass("org.asciidoctor.Asciidoctor");
        return ServiceLoader.load(layer, service).findFirst().orElseThrow();
    }

    private static String convert(String source, boolean standalone) throws Exception {
        ClassLoader loader = layer.findLoader(API);
        Class<?> asciidoctorType = loader.loadClass("org.asciidoctor.Asciidoctor");
        Class<?> optionsType = loader.loadClass("org.asciidoctor.Options");
        Class<?> builderType = loader.loadClass("org.asciidoctor.OptionsBuilder");
        Class<?> safeModeType = loader.loadClass("org.asciidoctor.SafeMode");

        Object builder = invoke(optionsType.getMethod("builder"), null);
        invoke(builderType.getMethod("standalone", boolean.class), builder, standalone);
        // SAFE rather than the default SECURE, under which a standalone page links its stylesheet
        invoke(builderType.getMethod("safe", safeModeType), builder, safeModeType.getField("SAFE").get(null));
        Object options = invoke(builderType.getMethod("build"), builder);

        Object asciidoctor = asciidoctor();
        try {
            return (String) invoke(asciidoctorType.getMethod("convert", String.class, optionsType),
                    asciidoctor, source, options);
        } finally {
            ((AutoCloseable) asciidoctor).close();
        }
    }

    /** Invokes a method, failing with what the method threw, such as a ServiceConfigurationError. */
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
        Class<?> type = Class.forName(className, false, AsciidoctorModuleLayerTest.class.getClassLoader());
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
    }
}
