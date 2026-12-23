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

package io.helidon.webserver.graphql;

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

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;

@SuppressWarnings("removal")
@Service.Singleton
class GraphQlEntryPointsImpl implements GraphQlEntryPoint.EntryPoints {
    private final AspectSupport.EntryPoints entryPoints;

    @Service.Inject
    GraphQlEntryPointsImpl(List<ServiceInstance<Interception.EntryPointInterceptor>> legacyEntryPoints,
                           List<ServiceInstance<Aspect.EntryPointInterceptor>> aspectEntryPoints,
                           List<ServiceInstance<GraphQlEntryPoint.Interceptor>> graphQlEntryPoints) {
        var builder = AspectSupport.EntryPoints.builder();
        graphQlEntryPoints.forEach(it -> builder.add(asAspect(it.get()), it.weight()));
        legacyEntryPoints.forEach(it -> builder.add(Interception.aspect(it.get()), it.weight()));
        aspectEntryPoints.forEach(it -> builder.add(it.get(), it.weight()));
        this.entryPoints = builder.build();
    }

    @Override
    public DataFetcher<?> dataFetcher(ServiceDescriptor<?> descriptor,
                                      Set<Qualifier> typeQualifiers,
                                      List<Annotation> typeAnnotations,
                                      TypedElementInfo methodInfo,
                                      DataFetcher<?> actualDataFetcher) {
        if (entryPoints.isEmpty()) {
            return actualDataFetcher;
        }

        InterceptionContext ctx = InterceptionContext.builder()
                .typeAnnotations(typeAnnotations)
                .elementInfo(methodInfo)
                .serviceInfo(descriptor)
                .build();

        return environment -> {
            var graphQlContext = environment.getGraphQlContext();
            if (graphQlContext != null) {
                GraphQlService.ResolverInvocation invocation = graphQlContext.get(GraphQlService.RESOLVER_INVOCATION_KEY);
                if (invocation != null) {
                    invocation.markInvoked();
                }
            }
            return entryPoints.invoke(ctx, args -> actualDataFetcher.get((DataFetchingEnvironment) args[0]), environment);
        };
    }

    private static Aspect.EntryPointInterceptor asAspect(GraphQlEntryPoint.Interceptor interceptor) {
        return new Aspect.EntryPointInterceptor() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T proceed(InterceptionContext ctx, Aspect.Interceptor.Chain<T> chain, Object... args) throws Exception {
                return (T) interceptor.proceed(ctx,
                                               environment -> chain.proceed(new Object[] {environment}),
                                               (DataFetchingEnvironment) args[0]);
            }
        };
    }
}
