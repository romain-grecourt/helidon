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

package io.helidon.webserver.grpc;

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

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import io.grpc.StatusException;
import io.grpc.StatusRuntimeException;

@SuppressWarnings("removal")
@Service.Singleton
class GrpcEntryPointsImpl implements GrpcEntryPoint.EntryPoints {
    private static final System.Logger LOGGER = System.getLogger(GrpcEntryPointsImpl.class.getName());
    private static final ServerInterceptor NOOP = new NoopServerInterceptor();

    private final AspectSupport.EntryPoints entryPoints;

    @Service.Inject
    GrpcEntryPointsImpl(List<ServiceInstance<Interception.EntryPointInterceptor>> legacyEntryPoints,
                        List<ServiceInstance<Aspect.EntryPointInterceptor>> aspectEntryPoints,
                        List<ServiceInstance<GrpcEntryPoint.Interceptor>> grpcEntryPoints) {
        var builder = AspectSupport.EntryPoints.builder();
        grpcEntryPoints.forEach(it -> builder.add(asAspect(it.get()), it.weight()));
        legacyEntryPoints.forEach(it -> builder.add(Interception.aspect(it.get()), it.weight()));
        aspectEntryPoints.forEach(it -> builder.add(it.get(), it.weight()));
        this.entryPoints = builder.build();
    }

    @Override
    public boolean hasInterceptors() {
        return !entryPoints.isEmpty();
    }

    @Override
    public ServerInterceptor interceptor(ServiceDescriptor<?> descriptor,
                                         Set<Qualifier> typeQualifiers,
                                         List<Annotation> typeAnnotations,
                                         TypedElementInfo methodInfo) {

        if (entryPoints.isEmpty()) {
            return NOOP;
        }

        InterceptionContext ctx = InterceptionContext.builder()
                .typeAnnotations(typeAnnotations)
                .elementInfo(methodInfo)
                .serviceInfo(descriptor)
                .build();

        return new EntryPointInterceptor(ctx, entryPoints);
    }

    static Aspect.EntryPointInterceptor asAspect(GrpcEntryPoint.Interceptor interceptor) {
        return new Aspect.EntryPointInterceptor() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T proceed(InterceptionContext ctx, Aspect.Interceptor.Chain<T> chain, Object... args) throws Exception {
                return (T) interceptor.intercept(ctx,
                                                 (call, headers) -> (ServerCall.Listener<Object>)
                                                         chain.proceed(new Object[] {call, headers}),
                                                 (ServerCall<Object, Object>) args[0],
                                                 (Metadata) args[1]);
            }
        };
    }

    private static class NoopServerInterceptor implements ServerInterceptor {
        @Override
        public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call,
                                                                     Metadata headers,
                                                                     ServerCallHandler<ReqT, RespT> next) {
            return next.startCall(call, headers);
        }
    }

    static final class EntryPointInterceptor implements ServerInterceptor {
        private final InterceptionContext ctx;
        private final AspectSupport.EntryPoints entryPoints;

        EntryPointInterceptor(InterceptionContext ctx, AspectSupport.EntryPoints entryPoints) {
            this.ctx = ctx;
            this.entryPoints = entryPoints;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call,
                                                                     Metadata headers,
                                                                     ServerCallHandler<ReqT, RespT> next) {
            try {
                return entryPoints.invoke(ctx,
                                          args -> next.startCall((ServerCall<ReqT, RespT>) args[0], (Metadata) args[1]),
                                          call,
                                          headers);
            } catch (Exception e) {
                Throwable current = e;
                boolean grpcStatus = false;
                while (current != null) {
                    if (current instanceof StatusException || current instanceof StatusRuntimeException) {
                        grpcStatus = true;
                        break;
                    }
                    current = current.getCause();
                }
                if (grpcStatus) {
                    Metadata trailers = Status.trailersFromThrowable(e);
                    call.close(Status.fromThrowable(e), trailers == null ? new Metadata() : trailers);
                } else {
                    LOGGER.log(System.Logger.Level.DEBUG, "gRPC entry point interceptor failed", e);
                    call.close(Status.INTERNAL.withCause(e), new Metadata());
                }
                return new ServerCall.Listener<>() {
                };
            }
        }
    }
}
