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

import io.helidon.codegen.classmodel.ContentBuilder;

import static io.helidon.service.codegen.ServiceCodegenTypes.INTERCEPT_METADATA;

/**
 * Emits the metadata receiver for an intercepted element.
 */
interface InvokerCodegen {
    /**
     * Aspect metadata supplied to the generated descriptor.
     */
    InvokerCodegen ASPECT = ContentBuilder::addContent;
    /**
     * View that resolves Interception interceptors.
     */
    InvokerCodegen LEGACY = new LegacyMetadataReceiver("legacy");
    /**
     * View that resolves both contracts into one chain.
     */
    InvokerCodegen COMBINED = new LegacyMetadataReceiver("combined");

    static InvokerCodegen combine(InvokerCodegen first, InvokerCodegen second) {
        return first == second ? first : COMBINED;
    }

    void addMetadataReceiver(ContentBuilder<?> builder, String aspectMetadata);

    default void addInvokerCall(ContentBuilder<?> builder, String aspectMetadata) {
        addMetadataReceiver(builder, aspectMetadata);
        builder.addContentLine(".createInvoker(");
    }

    default boolean requiresLegacyMetadata() {
        return false;
    }

    record LegacyMetadataReceiver(String accessor) implements InvokerCodegen {
        @Override
        public void addMetadataReceiver(ContentBuilder<?> builder, String aspectMetadata) {
            builder.addContent(INTERCEPT_METADATA)
                    .addContent(".")
                    .addContent(accessor)
                    .addContent("(")
                    .addContent(aspectMetadata)
                    .addContent(")");
        }

        @Override
        public boolean requiresLegacyMetadata() {
            return true;
        }
    }
}
