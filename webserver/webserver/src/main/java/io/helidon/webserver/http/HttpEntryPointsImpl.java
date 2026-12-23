/*
 * Copyright (c) 2025, 2026 Oracle and/or its affiliates.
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

package io.helidon.webserver.http;

import java.util.List;
import java.util.Set;

import io.helidon.common.types.Annotation;
import io.helidon.common.types.TypedElementInfo;
import io.helidon.service.registry.Aspect;
import io.helidon.service.registry.AspectSupport;
import io.helidon.service.registry.Interception;
import io.helidon.service.registry.InterceptionContext;
import io.helidon.service.registry.Qualifier;
import io.helidon.service.registry.Service;
import io.helidon.service.registry.ServiceDescriptor;
import io.helidon.service.registry.ServiceInstance;

@SuppressWarnings("removal")
@Service.Singleton
class HttpEntryPointsImpl implements HttpEntryPoint.EntryPoints {
    private final AspectSupport.EntryPoints entryPoints;
    private final AspectSupport.EntryPoints authorizationEntryPoints;

    @Service.Inject
    HttpEntryPointsImpl(List<ServiceInstance<Interception.EntryPointInterceptor>> legacyEntryPoints,
                        List<ServiceInstance<Aspect.EntryPointInterceptor>> aspectEntryPoints,
                        List<ServiceInstance<HttpEntryPoint.Interceptor>> httpEntryPoints,
                        List<ServiceInstance<HttpEntryPoint.AuthorizationInterceptor>> authorizationInterceptors) {
        var builder = AspectSupport.EntryPoints.builder();
        httpEntryPoints.forEach(it -> builder.add(asAspect(it.get()), it.weight()));
        legacyEntryPoints.forEach(it -> builder.add(Interception.aspect(it.get()), it.weight()));
        aspectEntryPoints.forEach(it -> builder.add(it.get(), it.weight()));
        this.entryPoints = builder.build();

        var authorizationBuilder = AspectSupport.EntryPoints.builder();
        authorizationInterceptors.forEach(it -> authorizationBuilder.add(asAspect(it.get()::authorize), it.weight()));
        this.authorizationEntryPoints = authorizationBuilder.build();
    }

    @Override
    public Handler handler(ServiceDescriptor<?> descriptor,
                           Set<Qualifier> typeQualifiers,
                           List<Annotation> typeAnnotations,
                           TypedElementInfo methodInfo,
                           Handler actualHandler) {
        return handler(entryPoints, descriptor, typeAnnotations, methodInfo, actualHandler);
    }

    @Override
    public Handler authorizationHandler(ServiceDescriptor<?> descriptor,
                                        Set<Qualifier> typeQualifiers,
                                        List<Annotation> typeAnnotations,
                                        TypedElementInfo methodInfo,
                                        Handler actualHandler) {
        return handler(authorizationEntryPoints, descriptor, typeAnnotations, methodInfo, actualHandler);
    }

    private static Handler handler(AspectSupport.EntryPoints entryPoints,
                                   ServiceDescriptor<?> descriptor,
                                   List<Annotation> typeAnnotations,
                                   TypedElementInfo methodInfo,
                                   Handler actualHandler) {
        if (entryPoints.isEmpty()) {
            return actualHandler;
        }
        InterceptionContext ctx = InterceptionContext.builder()
                .typeAnnotations(typeAnnotations)
                .elementInfo(methodInfo)
                .serviceInfo(descriptor)
                .build();
        return (request, response) -> entryPoints.invoke(ctx, args -> {
            actualHandler.handle((ServerRequest) args[0], (ServerResponse) args[1]);
            return null;
        }, request, response);
    }

    private static Aspect.EntryPointInterceptor asAspect(HttpEntryPoint.Interceptor interceptor) {
        return new Aspect.EntryPointInterceptor() {
            @Override
            public <T> T proceed(InterceptionContext ctx, Aspect.Interceptor.Chain<T> chain, Object... args) throws Exception {
                interceptor.proceed(ctx,
                                    (request, response) -> chain.proceed(new Object[] {request, response}),
                                    (ServerRequest) args[0],
                                    (ServerResponse) args[1]);
                return null;
            }
        };
    }
}
