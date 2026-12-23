/*
 * Copyright (c) 2024, 2026 Oracle and/or its affiliates.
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

import io.helidon.common.Api;
import io.helidon.common.types.Annotation;
import io.helidon.common.types.TypedElementInfo;

/**
 * Provides a service descriptor, or an intercepted instance with information
 * whether to, and how to intercept elements.
 * <p>
 * Used (mostly) by generated code (passed as a parameter to
 * {@link
 * ServiceDescriptor#inject(io.helidon.service.registry.DependencyContext,
 * InterceptionMetadata, java.util.Set, Object)}, and
 * {@link
 * ServiceDescriptor#instantiate(io.helidon.service.registry.DependencyContext,
 * InterceptionMetadata)}).
 *
 * @deprecated Use {@link AspectMetadata}. Scheduled for removal in Helidon 31.
 */
@Service.Describe
@Api.Stable
@Deprecated(since = "28.0.0", forRemoval = true)
public interface InterceptionMetadata {
    /**
     * Create an invoker that handles interception if needed, for constructors.
     *
     * @param descriptor        metadata of the service being intercepted
     * @param typeQualifiers    qualifiers on the type
     * @param typeAnnotations   annotations on the type
     * @param element           element being intercepted
     * @param targetInvoker     invoker of the element
     * @param checkedExceptions expected checked exceptions that can be thrown by the invoker
     * @param <T>               type of the result of the invoker
     * @return an invoker that handles interception if enabled and if there are matching interceptors, any checkedException
     *         will
     *         be re-thrown, any runtime exception will be re-thrown
     *
     * @deprecated Use the constructor invoker in {@link AspectMetadata}.
     */
    @Deprecated(since = "28.0.0", forRemoval = true)
    <T> InterceptionInvoker<T> createInvoker(ServiceInfo descriptor,
                                             Set<Qualifier> typeQualifiers,
                                             List<Annotation> typeAnnotations,
                                             TypedElementInfo element,
                                             InterceptionInvoker<T> targetInvoker,
                                             Set<Class<? extends Throwable>> checkedExceptions);

    /**
     * Create an invoker that handles interception if needed.
     *
     * @param serviceInstance   instance of the service that is being intercepted
     * @param descriptor        metadata of the service being intercepted
     * @param typeQualifiers    qualifiers on the type
     * @param typeAnnotations   annotations on the type
     * @param element           element being intercepted
     * @param targetInvoker     invoker of the element
     * @param checkedExceptions expected checked exceptions that can be thrown by the invoker
     * @param <T>               type of the result of the invoker
     * @return an invoker that handles interception if enabled and if there are matching interceptors, any checkedException
     *         will
     *         be re-thrown, any runtime exception will be re-thrown
     *
     * @deprecated Use the instance invoker in {@link AspectMetadata}.
     */
    @Deprecated(since = "28.0.0", forRemoval = true)
    <T> InterceptionInvoker<T> createInvoker(Object serviceInstance,
                                             ServiceInfo descriptor,
                                             Set<Qualifier> typeQualifiers,
                                             List<Annotation> typeAnnotations,
                                             TypedElementInfo element,
                                             InterceptionInvoker<T> targetInvoker,
                                             Set<Class<? extends Throwable>> checkedExceptions);

    /**
     * Obtain the Aspect metadata associated with a legacy invoker factory.
     *
     * @param legacy the legacy metadata
     * @return the Aspect view
     *
     * @deprecated Compatibility bridge for legacy descriptors.
     */
    @Api.Internal
    @Deprecated(since = "28.0.0", forRemoval = true)
    static AspectMetadata aspects(InterceptionMetadata legacy) {
        if (legacy instanceof InterceptionMetadataImpl metadata) {
            return metadata.aspects();
        }
        return new AspectMetadataImpl(legacy, List.of());
    }

    /**
     * Obtain the legacy metadata associated with an Aspect invoker factory.
     *
     * @param aspects the Aspect metadata
     * @return the legacy view
     *
     * @deprecated Compatibility bridge for legacy interceptors.
     */
    @Api.Internal
    @Deprecated(since = "28.0.0", forRemoval = true)
    static InterceptionMetadata legacy(AspectMetadata aspects) {
        if (aspects instanceof AspectMetadataImpl metadata) {
            return metadata.legacy();
        }
        return InterceptionMetadataImpl.noop();
    }

    /**
     * Obtain a metadata view that resolves both interceptor contracts into one invocation chain.
     *
     * @param aspects the Aspect metadata
     * @return metadata for elements that use both interception namespaces
     *
     * @deprecated Compatibility bridge for invocations using both interceptor contracts.
     */
    @Api.Internal
    @Deprecated(since = "28.0.0", forRemoval = true)
    static InterceptionMetadata combined(AspectMetadata aspects) {
        return InterceptionMetadataImpl.combined(aspects);
    }
}
