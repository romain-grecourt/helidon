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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.helidon.common.Weight;
import io.helidon.service.registry.Aspect;
import io.helidon.service.registry.Interception;
import io.helidon.service.registry.InterceptionContext;
import io.helidon.service.registry.Service;

final class MixedInterceptors {
    private MixedInterceptors() {
    }

    @Interception.Intercepted
    @Retention(RetentionPolicy.CLASS)
    @Target(ElementType.METHOD)
    @interface LegacyTrigger {
    }

    @Aspect.Intercepted
    @Retention(RetentionPolicy.CLASS)
    @Target(ElementType.METHOD)
    @interface AspectTrigger {
    }

    @Service.Singleton
    static class TargetService {
        @LegacyTrigger
        String legacyOnly() {
            return "target";
        }

        @AspectTrigger
        String aspectOnly() {
            return "target";
        }

        @AspectTrigger
        @LegacyTrigger
        String both() {
            return "target";
        }
    }

    @Service.Singleton
    @Service.NamedByType(LegacyTrigger.class)
    @Weight(300)
    static class OuterLegacyInterceptor implements Interception.Interceptor {
        @Override
        @SuppressWarnings("unchecked")
        public <T> T proceed(InterceptionContext ctx, Chain<T> chain, Object... args) throws Exception {
            return (T) ("outerLegacy(" + chain.proceed(args) + ")");
        }
    }

    @Service.Singleton
    @Service.NamedByType(LegacyTrigger.class)
    @Weight(100)
    static class LegacyInterceptor implements Interception.Interceptor {
        @Override
        @SuppressWarnings("unchecked")
        public <T> T proceed(InterceptionContext ctx, Chain<T> chain, Object... args) throws Exception {
            return (T) ("legacy(" + chain.proceed(args) + ")");
        }
    }

    @Service.Singleton
    @Service.NamedByType(AspectTrigger.class)
    @Weight(200)
    static class AspectInterceptor implements Aspect.Interceptor {
        @Override
        @SuppressWarnings("unchecked")
        public <T> T proceed(InterceptionContext ctx, Chain<T> chain, Object... args) throws Exception {
            return (T) ("aspect(" + chain.proceed(args) + ")");
        }
    }

    @Service.Singleton
    @Service.NamedByType(AspectTrigger.class)
    static class LegacyInterceptorWithAspectName implements Interception.Interceptor {
        @Override
        public <T> T proceed(InterceptionContext ctx, Chain<T> chain, Object... args) {
            throw new AssertionError("Legacy interceptor received an Aspect trigger");
        }
    }

    @Service.Singleton
    @Service.NamedByType(LegacyTrigger.class)
    static class AspectInterceptorWithLegacyName implements Aspect.Interceptor {
        @Override
        public <T> T proceed(InterceptionContext ctx, Chain<T> chain, Object... args) {
            throw new AssertionError("Aspect interceptor received a legacy trigger");
        }
    }
}
