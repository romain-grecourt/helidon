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

package io.helidon.service.codegen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.helidon.codegen.ElementInfoPredicates;
import io.helidon.common.types.TypedElementInfo;

final class InterceptionPlan {
    private final Map<TypedElements.ElementMeta, InvokerCodegen> invokers = new LinkedHashMap<>();

    InterceptionPlan(List<TypedElements.ElementMeta> intercepted, List<TypedElements.ElementMeta> aspects) {
        for (var element : intercepted) {
            invokers.put(element, InvokerCodegen.LEGACY);
        }
        for (var element : aspects) {
            invokers.merge(element, InvokerCodegen.ASPECT, InvokerCodegen::combine);
        }
    }

    List<TypedElements.ElementMeta> elements() {
        return List.copyOf(invokers.keySet());
    }

    InvokerCodegen invoker(TypedElements.ElementMeta element) {
        return invokers.get(element);
    }

    InvokerCodegen invoker(TypedElementInfo field) {
        for (var entry : invokers.entrySet()) {
            // Injection point metadata shares the same element instances.
            if (entry.getKey().element() == field) {
                return entry.getValue();
            }
        }
        return null;
    }

    InvokerCodegen constructorInvoker() {
        InvokerCodegen result = null;
        for (var entry : invokers.entrySet()) {
            if (ElementInfoPredicates.isConstructor(entry.getKey().element())) {
                InvokerCodegen invoker = entry.getValue();
                result = result == null ? invoker : InvokerCodegen.combine(result, invoker);
            }
        }
        return result;
    }
}
