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

package io.helidon.service.registry;

import java.util.List;
import java.util.Set;

import io.helidon.common.types.Annotation;
import io.helidon.common.types.TypedElementInfo;

final class InterceptionMetadataImpl extends InterceptorInvokers implements InterceptionMetadata {
    private static final InterceptionMetadata NOOP = new MetadataView(List.of());

    private final AspectMetadata aspects;
    private final InterceptionMetadata combined;

    private InterceptionMetadataImpl(InterceptorProvider<Interception.Interceptor> legacyProvider,
                                     InterceptorProvider<Aspect.Interceptor> aspectProvider) {
        super(List.of(legacyProvider));
        this.aspects = new AspectMetadataImpl(this, List.of(aspectProvider));
        this.combined = new MetadataView(List.of(legacyProvider, aspectProvider));
    }

    static InterceptionMetadata create(CoreServiceRegistry registry) {
        return new InterceptionMetadataImpl(legacyProvider(registry), aspectProvider(registry));
    }

    static InterceptionMetadata noop() {
        return NOOP;
    }

    static InterceptionMetadata combined(AspectMetadata aspects) {
        if (aspects instanceof AspectMetadataImpl view) {
            InterceptionMetadata legacy = view.legacy();
            return legacy instanceof InterceptionMetadataImpl metadata ? metadata.combined : legacy;
        }
        return new AspectAdapter(aspects);
    }

    AspectMetadata aspects() {
        return aspects;
    }

    private static final class MetadataView extends InterceptorInvokers implements InterceptionMetadata {
        private MetadataView(List<InterceptorProvider<?>> providers) {
            super(providers);
        }
    }

    private record AspectAdapter(AspectMetadata aspects) implements InterceptionMetadata {
        @Override
        public <T> InterceptionInvoker<T> createInvoker(ServiceInfo descriptor,
                                                        Set<Qualifier> typeQualifiers,
                                                        List<Annotation> typeAnnotations,
                                                        TypedElementInfo element,
                                                        InterceptionInvoker<T> targetInvoker,
                                                        Set<Class<? extends Throwable>> checkedExceptions) {
            return aspects.createInvoker(descriptor, typeQualifiers, typeAnnotations, element, targetInvoker, checkedExceptions);
        }

        @Override
        public <T> InterceptionInvoker<T> createInvoker(Object instance,
                                                        ServiceInfo descriptor,
                                                        Set<Qualifier> typeQualifiers,
                                                        List<Annotation> typeAnnotations,
                                                        TypedElementInfo element,
                                                        InterceptionInvoker<T> targetInvoker,
                                                        Set<Class<? extends Throwable>> checkedExceptions) {
            return aspects.createInvoker(instance, descriptor, typeQualifiers, typeAnnotations, element,
                                         targetInvoker, checkedExceptions);
        }
    }
}
