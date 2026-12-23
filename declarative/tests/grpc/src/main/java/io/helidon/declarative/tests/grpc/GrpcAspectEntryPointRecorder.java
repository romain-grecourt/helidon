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

package io.helidon.declarative.tests.grpc;

import java.util.concurrent.atomic.AtomicInteger;

import io.helidon.service.registry.Aspect;
import io.helidon.service.registry.Interception;
import io.helidon.service.registry.InterceptionContext;
import io.helidon.service.registry.Service;

@Service.Singleton
class GrpcAspectEntryPointRecorder implements Aspect.EntryPointInterceptor {
    private static final AtomicInteger GREET_CALLS = new AtomicInteger();
    private static final AtomicInteger LEGACY_GREET_CALLS = new AtomicInteger();

    @Override
    public <T> T proceed(InterceptionContext context, Aspect.Interceptor.Chain<T> chain, Object... args) throws Exception {
        if (context.elementInfo().elementName().equals("greet")) {
            GREET_CALLS.incrementAndGet();
        }
        return chain.proceed(args);
    }

    static int greetCallsAndReset() {
        return GREET_CALLS.getAndSet(0);
    }

    static int legacyGreetCallsAndReset() {
        return LEGACY_GREET_CALLS.getAndSet(0);
    }

    @Service.Singleton
    static class Legacy implements Interception.EntryPointInterceptor {
        @Override
        public <T> T proceed(InterceptionContext context, Interception.Interceptor.Chain<T> chain, Object... args)
                throws Exception {
            if (context.elementInfo().elementName().equals("greet")) {
                LEGACY_GREET_CALLS.incrementAndGet();
            }
            return chain.proceed(args);
        }
    }
}
