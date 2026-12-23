/*
 * Copyright (c) 2026 Oracle and/or its affiliates.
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

package io.helidon.service.tests.aspect;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import io.helidon.common.types.TypeName;
import io.helidon.service.registry.Aspect;
import io.helidon.service.registry.AspectMetadata;
import io.helidon.service.registry.DependencyContext;
import io.helidon.service.registry.ExistingInstanceDescriptor;
import io.helidon.service.registry.Interception;
import io.helidon.service.registry.InterceptionMetadata;
import io.helidon.service.registry.ServiceDescriptor;
import io.helidon.service.registry.ServiceRegistryConfig;
import io.helidon.service.registry.ServiceRegistryManager;

import org.junit.jupiter.api.Test;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;

class AspectDescriptorTest {
    @Test
    void marksTheLegacyTypesAndDescriptorBridgesForRemoval() throws NoSuchMethodException {
        for (Class<?> type : Set.of(Interception.class,
                                    Interception.Intercepted.class,
                                    Interception.Delegate.class,
                                    Interception.ExternalDelegate.class,
                                    Interception.Interceptor.class,
                                    Interception.Interceptor.Chain.class,
                                    Interception.ElementInterceptor.class,
                                    Interception.EntryPointInterceptor.class,
                                    InterceptionMetadata.class)) {
            assertDeprecatedForRemoval(type);
        }

        assertDeprecatedForRemoval(Interception.class.getDeclaredMethod("aspect", Interception.EntryPointInterceptor.class));
        assertDeprecatedForRemoval(ServiceDescriptor.class.getDeclaredMethod("instantiate",
                                                                            DependencyContext.class,
                                                                            InterceptionMetadata.class));
        assertDeprecatedForRemoval(ServiceDescriptor.class.getDeclaredMethod("inject",
                                                                            DependencyContext.class,
                                                                            InterceptionMetadata.class,
                                                                            Set.class,
                                                                            Object.class));
        assertDeprecatedForRemoval(ExistingInstanceDescriptor.class.getDeclaredMethod("instantiate",
                                                                                     DependencyContext.class,
                                                                                     InterceptionMetadata.class));
        assertDeprecatedForRemoval(AspectInjectionChild__ServiceDescriptor.class.getDeclaredMethod("instantiate",
                                                                                                  DependencyContext.class,
                                                                                                  InterceptionMetadata.class));
        assertThat(Aspect.class.isAnnotationPresent(Deprecated.class), is(false));
        assertThat(AspectMetadata.class.isAnnotationPresent(Deprecated.class), is(false));
    }

    @Test
    void generatesIndependentMetadataSignatures() {
        assertThat(InterceptionMetadata.class.isAssignableFrom(AspectMetadata.class), is(false));
        assertThat(hasInstantiate(FieldInjectedDependency__ServiceDescriptor.class, AspectMetadata.class), is(true));
        assertThat(hasInstantiate(FieldInjectedDependency__ServiceDescriptor.class, InterceptionMetadata.class), is(false));
        assertThat(hasInstantiate(FieldInjectionService__ServiceDescriptor.class, AspectMetadata.class), is(true));
        assertThat(hasInstantiate(FieldInjectionService__ServiceDescriptor.class, InterceptionMetadata.class), is(false));
        assertThat(Arrays.stream(FieldInjectionService__ServiceDescriptor.class.getDeclaredMethods())
                           .filter(it -> it.getName().equals("inject"))
                           .noneMatch(it -> it.getParameterTypes()[1] == InterceptionMetadata.class),
                   is(true));
    }

    @Test
    void callsAspectDescriptorOverloadsDirectly() {
        var manager = ServiceRegistryManager.create();
        try {
            var descriptor = FieldInjectionService__ServiceDescriptor.INSTANCE;
            var context = DependencyContext.create(Map.of(FieldInjectionService__ServiceDescriptor.DEP_0,
                                                          new FieldInjectedDependency()));
            var metadata = manager.registry().get(AspectMetadata.class);

            ModifyingInterceptor.lastCall();
            var service = descriptor.instantiate(context, metadata);
            descriptor.inject(context, metadata, new HashSet<>(), service);

            assertThat(service.dependencyMessage(), is("field injected"));
            assertThat(ModifyingInterceptor.lastCall(), notNullValue());
        } finally {
            manager.shutdown();
        }
    }

    @Test
    void aspectDescriptorCreatesItsOwnServiceAndInjectsThroughLegacySuperclass() {
        var manager = ServiceRegistryManager.create();
        try {
            var service = manager.registry().get(AspectInjectionChild.class);
            assertThat(service.legacyInjections, is(1));
            assertThat(service.message(), is("aspect(field injected)"));
        } finally {
            manager.shutdown();
        }
    }

    @Test
    void legacySubclassDispatchesThroughAspectSuperclassWithoutRepeatingInjection() {
        var manager = ServiceRegistryManager.create(ServiceRegistryConfig.builder()
                                                            .addServiceDescriptor(new LegacyChildDescriptor())
                                                            .build());
        try {
            var service = manager.registry().get(LegacyChild.class);
            assertThat(service.legacyInjections, is(1));
            assertThat(service.message(), is("field injected"));
            assertThat(service.childInjections, is(1));
        } finally {
            manager.shutdown();
        }
    }

    private static void assertDeprecatedForRemoval(AnnotatedElement element) {
        var marker = element.getAnnotation(Deprecated.class);
        assertThat(element.toString(), marker, notNullValue());
        assertThat(marker.since(), is("28.0.0"));
        assertThat(marker.forRemoval(), is(true));
    }

    private static boolean hasInstantiate(Class<?> descriptor, Class<?> metadata) {
        return Arrays.stream(descriptor.getDeclaredMethods())
                .filter(it -> it.getName().equals("instantiate"))
                .map(Method::getParameterTypes)
                .anyMatch(it -> it[1] == metadata);
    }

    private static class LegacyChild extends AspectInjectionChild {
        private int childInjections;
    }

    private static class LegacyChildDescriptor extends AspectInjectionChild__ServiceDescriptor<LegacyChild> {
        @Override
        public TypeName serviceType() {
            return TypeName.create(LegacyChild.class);
        }

        @Override
        public TypeName descriptorType() {
            return TypeName.create(LegacyChildDescriptor.class);
        }

        @Override
        public LegacyChild instantiate(DependencyContext ctx, InterceptionMetadata metadata) {
            return new LegacyChild();
        }

        @Override
        public void inject(DependencyContext ctx, InterceptionMetadata metadata, Set<String> injected, LegacyChild instance) {
            super.inject(ctx, metadata, injected, instance);
            instance.childInjections++;
        }
    }
}
