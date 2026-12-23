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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

import io.helidon.common.Weighted;
import io.helidon.common.Weights;
import io.helidon.common.types.Annotation;
import io.helidon.common.types.ResolvedType;
import io.helidon.common.types.TypeName;
import io.helidon.common.types.TypedElementInfo;
import io.helidon.service.registry.ServiceSupplies.ServiceSupply;

/**
 * Builds an invocation from one or more independently resolved interceptor contracts.
 */
abstract class InterceptorInvokers {
    private static final TypeName INTERCEPTION_TRIGGER = TypeName.create(Interception.Intercepted.class);
    private static final TypeName ASPECT_TRIGGER = TypeName.create(Aspect.Intercepted.class);

    private final List<InterceptorProvider<?>> providers;

    InterceptorInvokers(List<InterceptorProvider<?>> providers) {
        this.providers = providers;
    }

    static InterceptorProvider<Interception.Interceptor> legacyProvider(CoreServiceRegistry registry) {
        return new InterceptorProvider<>(registry,
                                         Interception.Interceptor.class,
                                         ResolvedType.create(Interception.ElementInterceptor.class),
                                         INTERCEPTION_TRIGGER,
                                         ASPECT_TRIGGER,
                                         InterceptorInvokers::legacyStep);
    }

    static InterceptorProvider<Aspect.Interceptor> aspectProvider(CoreServiceRegistry registry) {
        return new InterceptorProvider<>(registry,
                                         Aspect.Interceptor.class,
                                         ResolvedType.create(AspectSupport.ElementInterceptor.class),
                                         ASPECT_TRIGGER,
                                         INTERCEPTION_TRIGGER,
                                         InterceptorInvokers::aspectStep);
    }

    public final <T> InterceptionInvoker<T> createInvoker(ServiceInfo descriptor,
                                                          Set<Qualifier> typeQualifiers,
                                                          List<Annotation> typeAnnotations,
                                                          TypedElementInfo element,
                                                          InterceptionInvoker<T> targetInvoker,
                                                          Set<Class<? extends Throwable>> checkedExceptions) {
        return create(null, descriptor, typeQualifiers, typeAnnotations, element, targetInvoker, checkedExceptions);
    }

    public final <T> InterceptionInvoker<T> createInvoker(Object instance,
                                                          ServiceInfo descriptor,
                                                          Set<Qualifier> typeQualifiers,
                                                          List<Annotation> typeAnnotations,
                                                          TypedElementInfo element,
                                                          InterceptionInvoker<T> targetInvoker,
                                                          Set<Class<? extends Throwable>> checkedExceptions) {
        return create(Objects.requireNonNull(instance), descriptor, typeQualifiers, typeAnnotations,
                      element, targetInvoker, checkedExceptions);
    }

    private <T> InterceptionInvoker<T> create(Object instance,
                                               ServiceInfo descriptor,
                                               Set<Qualifier> typeQualifiers,
                                               List<Annotation> typeAnnotations,
                                               TypedElementInfo element,
                                               InterceptionInvoker<T> targetInvoker,
                                               Set<Class<? extends Throwable>> checkedExceptions) {
        Objects.requireNonNull(descriptor);
        Objects.requireNonNull(typeQualifiers);
        Objects.requireNonNull(typeAnnotations);
        Objects.requireNonNull(element);
        Objects.requireNonNull(targetInvoker);
        Objects.requireNonNull(checkedExceptions);
        if (providers.isEmpty()) {
            return targetInvoker;
        }

        var enclosingType = element.enclosingType();
        Set<String> signatures = new LinkedHashSet<>();
        signatures.add(enclosingType.orElse(descriptor.serviceType()).fqName() + "." + element.signature().text());
        if (enclosingType.isEmpty()) {
            for (var contract : descriptor.contracts()) {
                signatures.add(contract.type().fqName() + "." + element.signature().text());
            }
        }

        List<InterceptorStep<T>> interceptors = new ArrayList<>();
        for (var provider : providers) {
            provider.collect(signatures, typeAnnotations, element.annotations(), interceptors);
        }
        if (interceptors.isEmpty()) {
            return targetInvoker;
        }
        if (providers.size() > 1) {
            Weights.sort(interceptors);
        }
        List<Supplier<Invocation.Step<T>>> steps = interceptors.stream().map(InterceptorStep::step).toList();
        return params -> {
            var ctx = InterceptionContext.builder()
                    .serviceInfo(descriptor)
                    .typeAnnotations(typeAnnotations)
                    .elementInfo(element);
            if (instance != null) {
                ctx.serviceInstance(instance);
            }
            return Invocation.invokeInterception(ctx.build(), steps, targetInvoker, params, checkedExceptions);
        };
    }

    private static <T> Invocation.Step<T> legacyStep(Interception.Interceptor interceptor) {
        return (ctx, chain, args) -> interceptor.proceed(ctx, chain::proceed, args);
    }

    private static <T> Invocation.Step<T> aspectStep(Aspect.Interceptor interceptor) {
        return (ctx, chain, args) -> interceptor.proceed(ctx, chain::proceed, args);
    }

    record InterceptorProvider<I>(CoreServiceRegistry registry,
                                  Class<I> contract,
                                  ResolvedType elementContract,
                                  TypeName trigger,
                                  TypeName otherTrigger,
                                  InterceptorAdapter<I> adapter) {
        private <T> void collect(Set<String> signatures,
                                 List<Annotation> typeAnnotations,
                                 List<Annotation> elementAnnotations,
                                 List<InterceptorStep<T>> result) {
            for (var manager : registry.interceptors(contract)) {
                ServiceInfo interceptor = manager.descriptor();
                if (applicable(interceptor, signatures, typeAnnotations, elementAnnotations)) {
                    Supplier<I> supply = new ServiceSupply<>(Lookup.EMPTY, List.of(manager));
                    result.add(new InterceptorStep<>(interceptor.weight(), () -> adapter.bind(supply.get())));
                }
            }
        }

        private boolean applicable(ServiceInfo interceptor,
                                   Set<String> signatures,
                                   List<Annotation> typeAnnotations,
                                   List<Annotation> elementAnnotations) {
            if (interceptor.contracts().contains(elementContract)) {
                for (String signature : signatures) {
                    if (interceptor.qualifiers().contains(Qualifier.createNamed(signature))) {
                        return true;
                    }
                }
                return false;
            }
            return applicable(typeAnnotations, interceptor) || applicable(elementAnnotations, interceptor);
        }

        private boolean applicable(List<Annotation> annotations, ServiceInfo interceptor) {
            for (Annotation annotation : annotations) {
                if (annotation.hasMetaAnnotation(otherTrigger) && !annotation.hasMetaAnnotation(trigger)) {
                    continue;
                }
                if (interceptor.qualifiers().contains(Qualifier.createNamed(annotation.typeName().fqName()))) {
                    return true;
                }
            }
            return false;
        }
    }

    @FunctionalInterface
    private interface InterceptorAdapter<I> {
        <T> Invocation.Step<T> bind(I interceptor);
    }

    private record InterceptorStep<T>(double weight, Supplier<Invocation.Step<T>> step) implements Weighted {
    }
}
