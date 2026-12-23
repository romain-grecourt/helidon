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

import java.util.Set;

import io.helidon.common.Api;
import io.helidon.common.types.ResolvedType;
import io.helidon.common.types.TypeName;

/**
 * A descriptor of a service. In addition to providing service metadata, this also allows instantiation
 * of the service instance, with dependent services as parameters.
 *
 * @param <T> type of the described service
 */
@Api.Stable
public interface ServiceDescriptor<T> extends ServiceInfo {
    /**
     * Create a new service instance.
     *
     * @param ctx                  dependency context with all dependencies of this service
     * @param interceptionMetadata metadata handler for interception
     * @return a new instance, must be of the type T or a subclass
     *
     * @deprecated Use {@link #instantiate(DependencyContext, AspectMetadata)}.
     */
    // we cannot return T, as it does not allow us to correctly handle inheritance
    @Deprecated(since = "28.0.0", forRemoval = true)
    default Object instantiate(DependencyContext ctx, InterceptionMetadata interceptionMetadata) {
        return instantiate(ctx, InterceptionMetadata.aspects(interceptionMetadata));
    }

    /**
     * Create a new service instance.
     *
     * @param ctx dependency context with all dependencies of this service
     * @param aspectMetadata metadata handler for aspects
     * @return a new instance, must be of the type T or a subclass
     */
    default Object instantiate(DependencyContext ctx, AspectMetadata aspectMetadata) {
        throw new IllegalStateException("Cannot instantiate type " + serviceType().fqName() + ", as it is either abstract,"
                                                + " or an interface.");
    }

    /**
     * Inject fields and methods.
     *
     * @param ctx                  injection context
     * @param interceptionMetadata interception metadata to support interception of field injection
     * @param injected             mutable set of already injected methods from subtypes
     * @param instance             instance to update
     *
     * @deprecated Use {@link #inject(DependencyContext, AspectMetadata, Set, Object)}.
     */
    @Deprecated(since = "28.0.0", forRemoval = true)
    default void inject(DependencyContext ctx,
                        InterceptionMetadata interceptionMetadata,
                        Set<String> injected,
                        T instance) {
        inject(ctx, InterceptionMetadata.aspects(interceptionMetadata), injected, instance);
    }

    /**
     * Inject fields and methods.
     *
     * @param ctx injection context
     * @param aspectMetadata metadata handler for aspects
     * @param injected mutable set of already injected methods from subtypes
     * @param instance instance to update
     */
    default void inject(DependencyContext ctx, AspectMetadata aspectMetadata, Set<String> injected, T instance) {
    }

    /**
     * Invoke the direct superclass descriptor's injection entry point.
     *
     * @param descriptor the direct superclass descriptor
     * @param ctx injection context of the service instance
     * @param aspectMetadata metadata handler for aspects
     * @param injected mutable set of already injected methods from subtypes
     * @param instance instance to update
     * @param <S> superclass type
     */
    @Api.Internal
    static <S> void injectSupertype(ServiceDescriptor<S> descriptor,
                                    DependencyContext ctx,
                                    AspectMetadata aspectMetadata,
                                    Set<String> injected,
                                    S instance) {
        if (aspectMetadata instanceof AspectMetadataImpl metadata) {
            // Use the exact descriptor instance so this bridge cannot redispatch to a subclass.
            descriptor.inject(ctx, metadata.legacy(), injected, instance);
        } else {
            descriptor.inject(ctx, aspectMetadata, injected, instance);
        }
    }

    /**
     * Invoke {@link io.helidon.service.registry.Service.PostConstruct} annotated method(s).
     *
     * @param instance instance to use
     */
    default void postConstruct(T instance) {
    }

    /**
     * Invoke {@link io.helidon.service.registry.Service.PreDestroy} annotated method(s).
     *
     * @param instance instance to use
     */
    default void preDestroy(T instance) {
    }

    /**
     * Scope of this service.
     *
     * @return scope of the service
     */
    default TypeName scope() {
        return Service.Singleton.TYPE;
    }

    /**
     * Provide a mapping of a contracts of this service to its contract type set.
     * If the result is empty, it will be ignored.
     *
     * @param contract contract to get types for
     * @return type map for each type that is a contract of this service
     */
    default Set<ResolvedType> typeSet(ResolvedType contract) {
        /*
        When user calls Services.set(Config.class, config); we must set the instance for all contracts Config class
        provides.

        The registry needs a way to find out that `io.helidon.config.Config` has multiple contracts.
        This method should provide a set of resolved types for each contract implemented by this service, so registry
        can create the full tree
         */
        return Set.of();
    }
}
