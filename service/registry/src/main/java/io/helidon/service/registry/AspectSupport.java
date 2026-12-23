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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.helidon.common.Api;
import io.helidon.common.Weighted;
import io.helidon.common.Weights;

/**
 * Support contracts and utilities for implementing Aspect integration.
 */
@Api.Preview
public final class AspectSupport {
    private AspectSupport() {
    }

    /**
     * Interceptor bound to a specific service element.
     * Name the interceptor with {@link Service.Named} using the fully qualified declaring type followed by
     * a period and the element signature.
     */
    public interface ElementInterceptor extends Aspect.Interceptor {
    }

    /**
     * A weighted set of entry-point interceptors. Each invocation has its own chain.
     */
    public static final class EntryPoints {
        private final List<Aspect.EntryPointInterceptor> interceptors;

        private EntryPoints(Builder builder) {
            this.interceptors = builder.interceptors.stream()
                    .sorted(Weights.weightComparator())
                    .map(WeightedInterceptor::interceptor)
                    .toList();
        }

        /**
         * Create a builder for an entry-point interceptor set.
         *
         * @return the builder
         */
        public static Builder builder() {
            return new Builder();
        }

        /**
         * Whether there are any interceptors to invoke.
         *
         * @return whether the interceptor set is empty
         */
        public boolean isEmpty() {
            return interceptors.isEmpty();
        }

        /**
         * Run the interceptors in descending weight order and invoke the target if they proceed to it.
         *
         * @param context the invocation context
         * @param target the callback that handles the entry point
         * @param arguments the arguments to the entry point
         * @param <T> the target result type
         * @return the interceptor chain's result
         * @throws Exception if an interceptor or the target fails
         */
        public <T> T invoke(InterceptionContext context, Aspect.Interceptor.Chain<T> target, Object... arguments)
                throws Exception {
            if (interceptors.isEmpty()) {
                return target.proceed(arguments);
            }
            return new Invocation<>(context, interceptors, target).proceed(arguments);
        }

        /**
         * Builder for a weighted entry-point interceptor set.
         */
        public static final class Builder {
            private final List<WeightedInterceptor> interceptors = new ArrayList<>();

            private Builder() {
            }

            /**
             * Add an interceptor at the given weight. Interceptors with the same weight run in registration order.
             *
             * @param interceptor the interceptor
             * @param weight its weight
             * @return this builder
             */
            public Builder add(Aspect.EntryPointInterceptor interceptor, double weight) {
                interceptors.add(new WeightedInterceptor(Objects.requireNonNull(interceptor), weight));
                return this;
            }

            /**
             * Build the interceptor set.
             *
             * @return the interceptor set
             */
            public EntryPoints build() {
                return new EntryPoints(this);
            }
        }

        private record WeightedInterceptor(Aspect.EntryPointInterceptor interceptor, double weight) implements Weighted {
        }

        private static final class Invocation<T> implements Aspect.Interceptor.Chain<T> {
            private final InterceptionContext context;
            private final List<Aspect.EntryPointInterceptor> interceptors;
            private final Aspect.Interceptor.Chain<T> target;
            private int position;

            private Invocation(InterceptionContext context,
                               List<Aspect.EntryPointInterceptor> interceptors,
                               Aspect.Interceptor.Chain<T> target) {
                this.context = context;
                this.interceptors = interceptors;
                this.target = target;
            }

            @Override
            public T proceed(Object[] arguments) throws Exception {
                if (position < interceptors.size()) {
                    var interceptor = interceptors.get(position++);
                    try {
                        return interceptor.proceed(context, this, arguments);
                    } catch (Exception e) {
                        position--;
                        throw e;
                    }
                }
                return target.proceed(arguments);
            }

            @Override
            public String toString() {
                return String.valueOf(context.elementInfo());
            }
        }
    }
}
