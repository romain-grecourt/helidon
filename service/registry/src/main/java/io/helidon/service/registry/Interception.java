/*
 * Copyright (c) 2023, 2026 Oracle and/or its affiliates.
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

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Objects;

import io.helidon.common.Api;

/**
 * Interception annotations and types.
 * This is the entry point for any annotation and type related to interception in Helidon Service Registry.
 *
 * @deprecated Use {@link Aspect}. Scheduled for removal in Helidon 31.
 */
@Api.Stable
@Deprecated(since = "28.0.0", forRemoval = true)
public final class Interception {
    private Interception() {
    }

    /**
     * Adapt a legacy entry-point interceptor for an Aspect chain.
     *
     * @param legacy the legacy interceptor
     * @return an Aspect interceptor that invokes the legacy interceptor with the same context and arguments
     * @deprecated Compatibility adapter scheduled for removal in Helidon 31.
     */
    @Api.Internal
    @Deprecated(since = "28.0.0", forRemoval = true)
    public static Aspect.EntryPointInterceptor aspect(EntryPointInterceptor legacy) {
        Objects.requireNonNull(legacy);
        return new Aspect.EntryPointInterceptor() {
            @Override
            public <T> T proceed(InterceptionContext context, Aspect.Interceptor.Chain<T> chain, Object... args)
                    throws Exception {
                return legacy.proceed(context, chain::proceed, args);
            }
        };
    }

    /**
     * Meta-annotation for an annotation that will trigger services annotated with it to become intercepted.
     * This will intercept any method in an annotated type, or an annotated method.
     *
     * @see Interception.Interceptor
     *
     * @deprecated Use {@link Aspect.Intercepted}.
     */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target(ElementType.ANNOTATION_TYPE)
    @Inherited
    @Deprecated(since = "28.0.0", forRemoval = true)
    public @interface Intercepted {
    }

    /**
     * Use this annotation to mark a class ready for interception delegation.
     * The delegates are code generated automatically if a service factory (such as a {@link java.util.function.Supplier})
     * provides an instance of a class (or provides an interface implementation) that has methods
     * annotated with interception trigger(s).
     * <p>
     * Classes are by default not good candidates for interception, so they MUST be annotated either with
     * this annotation, or referenced via {@link Interception.ExternalDelegate}.
     * <p>
     * Implementing a delegate for a class introduces several problems, the biggest one being
     * construction side-effects.
     * <p>
     * If you want delegation for classes to support interception:
     * <ul>
     *     <li>The class must have accessible no-arg constructor (at least package local)</li>
     *     <li>The constructor should have no side effects, as the instance will act only as a wrapper for the delegate</li>
     *     <li>All invoked methods must be accessible (at least package local)</li>
     * </ul>
     *
     * @deprecated Use {@link Aspect.Delegate}.
     */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target(ElementType.TYPE)
    @Deprecated(since = "28.0.0", forRemoval = true)
    public @interface Delegate {
    }

    /**
     * Use this annotation to mark an external class ready for interception delegation.
     * This annotations must be added to the service factory (such as a {@link java.util.function.Supplier})
     * that provides an instance of a class.
     * <p>
     * If the factory provides an interface, this annotation is not needed, as interfaces are safe to delegate.
     *
     * @see Interception.Delegate
     *
     * @deprecated Use {@link Aspect.ExternalDelegate}.
     */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target(ElementType.TYPE)
    @Deprecated(since = "28.0.0", forRemoval = true)
    public @interface ExternalDelegate {
        /**
         * Type provided by this service factory that is a class and should support interception.
         *
         * @return type that should be intercepted, see {@link Interception.Delegate}
         */
        Class<?> value();
    }

    /**
     * Implementors of this contract must be {@link io.helidon.service.registry.Service.Named}
     * according to the {@link Interception.Intercepted} annotation they support.
     *
     * @deprecated Use {@link Aspect.Interceptor}.
     */
    @Service.Contract
    @Deprecated(since = "28.0.0", forRemoval = true)
    public interface Interceptor {

        /**
         * Called during interception of the target V. The implementation typically should finish with the call to
         * {@link Interception.Interceptor.Chain#proceed}.
         *
         * @param ctx   the invocation context
         * @param chain the chain to call proceed on
         * @param args  the arguments to the call
         * @param <V>   the return value type (or {@link Void} for void method elements)
         * @return the return value to the caller
         * @throws Exception if there are any checked exceptions thrown by the underlying method, or any runtime exception thrown
         */
        <V> V proceed(InterceptionContext ctx, Chain<V> chain, Object... args) throws Exception;

        /**
         * Represents the next in line for interception, terminating with a call to the service instance.
         *
         * @param <V> the return value
         *
         * @deprecated Use {@link Aspect.Interceptor.Chain}.
         */
        @Deprecated(since = "28.0.0", forRemoval = true)
        interface Chain<V> {
            /**
             * Call the next interceptor in line, or finish with the call to the service being intercepted.
             * Note that that arguments are passed by reference to each interceptor ultimately leading up to the final
             * call to the underlying intercepted target. Callers can mutate the arguments passed directly on the provided array
             * instance.
             *
             * @param args the arguments passed
             * @return the result of the call
             * @throws Exception may throw any checked exceptions thrown by the underlying method, or any runtime exception
             *                   thrown
             */
            V proceed(Object[] args) throws Exception;
        }
    }

    /**
     * Interceptor for a specific element and annotation.
     * Implementations of this interface are {@link io.helidon.service.registry.Service.Named} by the
     * fully qualified target type + "." + element signature.
     *
     * @deprecated Use {@link AspectSupport.ElementInterceptor}.
     */
    @Deprecated(since = "28.0.0", forRemoval = true)
    public interface ElementInterceptor extends Interceptor {
    }

    /**
     * Interceptor around initial entry into the Helidon system.
     * <p>
     * The following should be considered entry points:
     * <ul>
     *     <li>HTTP Request on the WebServer (includes grpc, initial web-socket request, graphQL)</li>
     *     <li>Messaging inbound message handled by Helidon component</li>
     *     <li>WebSocket message</li>
     *     <li>Scheduling trigger</li>
     * </ul>
     * The exceptional behavior of this interceptor is that it is invoked exactly once for each entry
     * point. This can be used for resource management, such as when there is a requirement to close
     * resources after the request finishes.
     * <p>
     * Important note: entry point interceptors only trigger for entry points fully managed by Helidon, such as when
     * using Helidon Declarative. This is not triggered when using injection without declarative endpoint (i.e. when setting
     * up WebServer using routing imperatively).
     *
     * @deprecated Use {@link Aspect.EntryPointInterceptor}.
     */
    @Api.Preview
    @Api.Since("4.3.0")
    @Service.Contract
    @Deprecated(since = "28.0.0", forRemoval = true)
    public interface EntryPointInterceptor {
        /*
        Developer note:
        This cannot be handled using regular interceptors on the generated methods, as we would lose the annotations
        defined on the endpoint type and method
         */

        /**
         * Handle entry point interception.
         *
         * @param invocationContext invocation context to access type and method information
         * @param chain             interceptor chain, you must call
         *                          {@link io.helidon.service.registry.Interception.Interceptor.Chain#proceed(Object[])} to
         *                          continue
         * @param args              original parameters of the intercepted method, to be passed to proceed method
         * @param <T>               type of the returned value
         * @return result of the proceed method
         * @throws java.lang.Exception in case the proceed method throws an exception, or the interceptor encounters a problem
         *                             that should finish regular processing of the request
         */
        <T> T proceed(InterceptionContext invocationContext,
                      Interception.Interceptor.Chain<T> chain,
                      Object... args) throws Exception;
    }
}
