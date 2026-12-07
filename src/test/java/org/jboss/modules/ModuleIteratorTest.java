/*
 * JBoss, Home of Professional Open Source.
 * Copyright 2014 Red Hat, Inc., and individual contributors
 * as indicated by the @author tags.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.jboss.modules;

import org.jboss.modules.filter.PathFilter;
import org.jboss.modules.filter.PathFilters;
import org.jboss.modules.util.TestModuleLoader;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 *
 *
 * @author Thomas.Diesler@jboss.com
 */
public class ModuleIteratorTest extends AbstractModuleTestCase {

    private static final String MODULE_A = "a";
    private static final String MODULE_B = "b";

    @Test
    public void testMetaInfServicesIterator() throws Exception {
        TestModuleLoader moduleLoader = new TestModuleLoader();

        ModuleSpec.Builder builder = ModuleSpec.build(MODULE_A);
        builder.addDependency(new ModuleDependencySpecBuilder()
            .setName(MODULE_B)
            .build());
        PathFilter importFilter = PathFilters.getMetaInfServicesFilter();
        builder.addDependency(new ModuleDependencySpecBuilder()
            .setImportFilter(importFilter)
            .setExport(true)
            .setModuleLoader(moduleLoader)
            .setName(MODULE_B)
            .build());
        moduleLoader.addModuleSpec(builder.create());

        builder = ModuleSpec.build(MODULE_B);
        ResourceLoader resB = new JarFileResourceLoader("jarB", buildModuleBJarFile());
        builder.addResourceRoot(ResourceLoaderSpec.createResourceLoaderSpec(resB));
        builder.addDependency(DependencySpec.createLocalDependencySpec());
        moduleLoader.addModuleSpec(builder.create());

        Module moduleA = moduleLoader.loadModule(MODULE_A);
        Iterator<Resource> itres = moduleA.iterateResources(PathFilters.getMetaInfServicesFilter());
        assertTrue(itres.hasNext(), "Found a resource");
        assertEquals("META-INF/services/org/apache/camel/component/jms", itres.next().getName());
        assertFalse(itres.hasNext(), "No other resource");
    }

    @Test
    public void testIterateModules() throws Exception {
        IterableModuleFinder fakeFinder = new IterableModuleFinder() {
            private String[] modules = { "a", "b"};

            @Override
            public Iterator<String> iterateModules(String baseIdentifier, boolean recursive, final ModuleLoader delegateLoader) {
                return new Iterator<String>() {
                    private int pos = 0;

                    @Override
                    public boolean hasNext() {
                        return pos < modules.length;
                    }

                    @Override
                    public String next() {
                        return modules[pos++];
                    }

                    @Override
                    public void remove() {
                        throw new UnsupportedOperationException();
                    }
                };
            }

            @Override
            public ModuleSpec findModule(String name, ModuleLoader delegateLoader)
                throws ModuleLoadException {
                for (String m : modules) {
                    if (m.equals(name)) {
                        return ModuleSpec.build(m).create();
                    }
                }
                return null;
            }
        };

        ModuleLoader loader = new ModuleLoader(new ModuleFinder[]{fakeFinder});

        Iterator<String> it = loader.iterateModules((String) null, true);
        int count = 0;
        while (it.hasNext()) {
            it.next();
            count++;
        }

        assertEquals(2, count);
    }

    /**
     * Build the jar file for module {@code b} and open it for reading.  The jar file contains exactly one entry, a
     * (fictitious) service registration under {@code META-INF/services} whose only purpose is to be found by the
     * services path filter.
     *
     * @return the opened jar file
     * @throws IOException if the jar file could not be written or opened
     */
    private JarFile buildModuleBJarFile() throws IOException {
        final Path targetFile = Path.of("target", "test-jars", MODULE_B);
        Files.createDirectories(targetFile.getParent());
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(targetFile))) {
            jar.putNextEntry(new JarEntry("META-INF/services/org/apache/camel/component/jms"));
            jar.write("someContent".getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();
        }
        return new JarFile(targetFile.toFile());
    }
}
