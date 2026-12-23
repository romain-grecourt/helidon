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

package io.helidon.messaging;

import java.util.List;
import java.util.Objects;

import io.helidon.common.types.Annotation;
import io.helidon.common.types.TypedElementInfo;
import io.helidon.faulttolerance.SupplierException;
import io.helidon.service.registry.Aspect;
import io.helidon.service.registry.AspectSupport;
import io.helidon.service.registry.Interception;
import io.helidon.service.registry.InterceptionContext;
import io.helidon.service.registry.Service;
import io.helidon.service.registry.ServiceDescriptor;
import io.helidon.service.registry.ServiceInstance;

@SuppressWarnings("removal")
@Service.Singleton
class MessagingEntryPointsImpl implements MessagingEntryPoint.EntryPoints {
    private final AspectSupport.EntryPoints entryPoints;

    @Service.Inject
    MessagingEntryPointsImpl(List<ServiceInstance<Interception.EntryPointInterceptor>> legacyEntryPoints,
                             List<ServiceInstance<Aspect.EntryPointInterceptor>> aspectEntryPoints) {
        var builder = AspectSupport.EntryPoints.builder();
        legacyEntryPoints.forEach(it -> builder.add(Interception.aspect(it.get()), it.weight()));
        aspectEntryPoints.forEach(it -> builder.add(it.get(), it.weight()));
        this.entryPoints = builder.build();
    }

    @Override
    public <T> MessagingEntryPoint.Handler<T> handler(ServiceDescriptor<?> descriptor,
                                                      List<Annotation> typeAnnotations,
                                                      TypedElementInfo methodInfo,
                                                      MessagingEntryPoint.Handler<T> actualHandler) {
        ServiceDescriptor<?> actualDescriptor = Objects.requireNonNull(descriptor, "descriptor");
        List<Annotation> actualTypeAnnotations = List.copyOf(
                Objects.requireNonNull(typeAnnotations, "typeAnnotations"));
        TypedElementInfo actualMethodInfo = Objects.requireNonNull(methodInfo, "methodInfo");
        MessagingEntryPoint.Handler<T> targetHandler = Objects.requireNonNull(actualHandler, "actualHandler");
        if (entryPoints.isEmpty()) {
            return targetHandler;
        }

        InterceptionContext baseContext = context(actualDescriptor, actualTypeAnnotations, actualMethodInfo);
        return (serviceInstance, message) -> proceed(context(baseContext, serviceInstance),
                                                     args -> targetHandler.handle(serviceInstance, message(args)),
                                                     actualMethodInfo,
                                                     message);
    }

    @Override
    public <T> MessagingEntryPoint.BatchHandler<T> batchHandler(ServiceDescriptor<?> descriptor,
                                                                List<Annotation> typeAnnotations,
                                                                TypedElementInfo methodInfo,
                                                                MessagingEntryPoint.BatchHandler<T> actualHandler) {
        ServiceDescriptor<?> actualDescriptor = Objects.requireNonNull(descriptor, "descriptor");
        List<Annotation> actualTypeAnnotations = List.copyOf(
                Objects.requireNonNull(typeAnnotations, "typeAnnotations"));
        TypedElementInfo actualMethodInfo = Objects.requireNonNull(methodInfo, "methodInfo");
        MessagingEntryPoint.BatchHandler<T> targetHandler = Objects.requireNonNull(actualHandler, "actualHandler");
        if (entryPoints.isEmpty()) {
            return targetHandler;
        }

        InterceptionContext baseContext = context(actualDescriptor, actualTypeAnnotations, actualMethodInfo);
        return (serviceInstance, messages) -> proceed(context(baseContext, serviceInstance), args -> {
            targetHandler.handle(serviceInstance, messages(args));
            return null;
        }, actualMethodInfo, messages);
    }

    private static InterceptionContext context(ServiceDescriptor<?> descriptor,
                                               List<Annotation> typeAnnotations,
                                               TypedElementInfo methodInfo) {
        return InterceptionContext.builder()
                .typeAnnotations(typeAnnotations)
                .elementInfo(methodInfo)
                .serviceInfo(descriptor)
                .build();
    }

    private static InterceptionContext context(InterceptionContext baseContext, Object serviceInstance) {
        return InterceptionContext.builder(baseContext)
                .serviceInstance(serviceInstance)
                .build();
    }

    private <T> T proceed(InterceptionContext context,
                          Aspect.Interceptor.Chain<T> target,
                          TypedElementInfo methodInfo,
                          Object argument) {
        try {
            return entryPoints.invoke(context, target, argument);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            if (t instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new SupplierException("Messaging entry point failed for " + methodInfo.signature().text(),
                                        t);
        }
    }

    private static Message<?> message(Object[] arguments) {
        if (arguments == null || arguments.length != 1 || !(arguments[0] instanceof Message<?> message)) {
            throw new IllegalArgumentException("Messaging entry point requires exactly one Message argument");
        }
        return message;
    }

    private static MessageBatch<?> messages(Object[] arguments) {
        if (arguments == null || arguments.length != 1 || !(arguments[0] instanceof MessageBatch<?> messages)) {
            throw new IllegalArgumentException("Messaging batch entry point requires exactly one MessageBatch argument");
        }
        for (Object item : messages) {
            if (!(item instanceof Message<?>)) {
                throw new IllegalArgumentException("Messaging batch entry point requires Message elements");
            }
        }
        return messages;
    }
}
