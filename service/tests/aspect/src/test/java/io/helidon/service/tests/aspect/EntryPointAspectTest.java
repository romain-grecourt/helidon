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

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.helidon.common.types.ElementKind;
import io.helidon.common.types.TypeName;
import io.helidon.common.types.TypedElementInfo;
import io.helidon.service.registry.Aspect;
import io.helidon.service.registry.AspectSupport;
import io.helidon.service.registry.Interception;
import io.helidon.service.registry.InterceptionContext;

import org.junit.jupiter.api.Test;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

@SuppressWarnings("removal")
class EntryPointAspectTest {
    @Test
    void preservesEqualWeightOrderAndRestartsEachCall() throws Exception {
        var calls = new ArrayList<String>();
        var legacy = new Interception.EntryPointInterceptor() {
            @Override
            public <T> T proceed(InterceptionContext ctx, Interception.Interceptor.Chain<T> chain, Object... args)
                    throws Exception {
                calls.add("legacy");
                try {
                    return chain.proceed(args);
                } catch (IOException e) {
                    calls.add("retry");
                    return chain.proceed(args);
                }
            }
        };
        var aspects = AspectSupport.EntryPoints.builder()
                .add(recording(calls, "low"), 50)
                .add(Interception.aspect(legacy), 100)
                .add(recording(calls, "equal"), 100)
                .add(recording(calls, "high"), 200)
                .build();
        var context = InterceptionContext.builder()
                .serviceInfo(FieldInjectionService__ServiceDescriptor.INSTANCE)
                .elementInfo(TypedElementInfo.builder()
                                     .kind(ElementKind.METHOD)
                                     .elementName("test")
                                     .typeName(TypeName.create(String.class))
                                     .build())
                .build();

        var result = aspects.invoke(context, args -> {
            if (calls.getLast().equals("low") && !calls.contains("retry")) {
                throw new IOException("try again");
            }
            return (String) args[0];
        }, "first");
        assertThat(result, is("first"));
        assertThat(calls, is(List.of("high", "legacy", "equal", "low", "retry", "equal", "low")));

        calls.clear();
        assertThat(aspects.invoke(context, args -> (String) args[0], "second"), is("second"));
        assertThat(calls, is(List.of("high", "legacy", "equal", "low")));
    }

    private static Aspect.EntryPointInterceptor recording(List<String> calls, String label) {
        return new Aspect.EntryPointInterceptor() {
            @Override
            public <T> T proceed(InterceptionContext ctx, Aspect.Interceptor.Chain<T> chain, Object... args) throws Exception {
                calls.add(label);
                return chain.proceed(args);
            }
        };
    }
}
