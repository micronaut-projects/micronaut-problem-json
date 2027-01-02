/*
 * Copyright 2017-2027 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.problem;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.micronaut.context.annotation.Bean;
import io.micronaut.core.annotation.AnnotationMetadata;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.beans.BeanIntrospection;
import io.micronaut.core.beans.BeanReadProperty;
import io.micronaut.core.type.Argument;
import io.micronaut.inject.annotation.MutableAnnotationMetadata;
import io.micronaut.serde.Encoder;
import io.micronaut.serde.ObjectSerializer;
import io.micronaut.serde.SerdeIntrospections;
import io.micronaut.serde.Serializer;
import io.micronaut.serde.config.SerdeConfiguration;
import io.micronaut.serde.config.annotation.SerdeConfig;
import io.micronaut.serde.config.naming.PropertyNamingStrategy;
import io.micronaut.serde.exceptions.SerdeException;
import io.micronaut.serde.util.CustomizableSerializer;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.zalando.problem.ThrowableProblem;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serializes the properties that a {@link ThrowableProblem} adds to the standard ones, leaving out those named by the
 * {@link JsonIgnoreProperties} of the property it is used for.
 *
 * <p>Serde compares the ignored names of a property with the names after the naming strategy was applied, so
 * {@code stackTrace} does not match {@code stack_trace}, and the stack trace would be sent to the client. This
 * serializer translates the ignored names with the strategy of each property before it delegates to Serde.</p>
 *
 * <p>The bean is exposed only as its own type, so it is never selected to serialize other {@link ThrowableProblem}s.</p>
 */
@Internal
@Singleton
@Bean(typed = ProblemExtensionsSerializer.class)
final class ProblemExtensionsSerializer implements CustomizableSerializer<ThrowableProblem> {

    private final SerdeIntrospections introspections;

    ProblemExtensionsSerializer(SerdeIntrospections introspections) {
        this.introspections = introspections;
    }

    @Override
    public Serializer<ThrowableProblem> createSpecific(EncoderContext context, Argument<? extends ThrowableProblem> type) {
        Set<String> ignored = Set.of(type.getAnnotationMetadata().stringValues(SerdeConfig.SerIgnored.class));
        return new SpecificSerializer(introspections, context, ignored);
    }

    private static final class SpecificSerializer implements ObjectSerializer<ThrowableProblem> {

        private final SerdeIntrospections introspections;
        private final EncoderContext creationContext;
        private final Set<String> ignored;
        private final Map<Class<?>, Delegate> delegates = new ConcurrentHashMap<>();

        SpecificSerializer(SerdeIntrospections introspections, EncoderContext creationContext, Set<String> ignored) {
            this.introspections = introspections;
            this.creationContext = creationContext;
            this.ignored = ignored;
        }

        @Override
        public void serialize(Encoder encoder, EncoderContext context, Argument<? extends ThrowableProblem> type, ThrowableProblem value) throws IOException {
            Delegate delegate = delegate(value);
            delegate.serializer.serialize(encoder, context, delegate.type, value);
        }

        @Override
        public void serializeInto(Encoder encoder, EncoderContext context, Argument<? extends ThrowableProblem> type, ThrowableProblem value) throws IOException {
            Delegate delegate = delegate(value);
            if (delegate.serializer instanceof ObjectSerializer<ThrowableProblem> objectSerializer) {
                objectSerializer.serializeInto(encoder, context, delegate.type, value);
            } else {
                throw new SerdeException("Serializer for type: " + delegate.type + " doesn't support serializing into an existing object");
            }
        }

        private Delegate delegate(ThrowableProblem problem) throws SerdeException {
            Delegate delegate = delegates.get(problem.getClass());
            if (delegate == null) {
                delegate = createDelegate(problem.getClass());
                delegates.put(problem.getClass(), delegate);
            }
            return delegate;
        }

        @SuppressWarnings("unchecked")
        private Delegate createDelegate(Class<? extends ThrowableProblem> problemType) throws SerdeException {
            MutableAnnotationMetadata annotationMetadata = new MutableAnnotationMetadata();
            annotationMetadata.addDeclaredAnnotation(
                SerdeConfig.SerIgnored.class.getName(),
                Map.of(AnnotationMetadata.VALUE_MEMBER, ignoredNames(problemType).toArray(String[]::new))
            );
            Argument<ThrowableProblem> type = Argument.of((Class<ThrowableProblem>) problemType, annotationMetadata);
            Serializer<ThrowableProblem> serializer = (Serializer<ThrowableProblem>) creationContext.findSerializer(type);
            return new Delegate(type, serializer.createSpecific(creationContext, type));
        }

        /**
         * @param problemType The type of the problem
         * @return The ignored names, as declared and as rendered for the type
         */
        private Set<String> ignoredNames(Class<? extends ThrowableProblem> problemType) throws SerdeException {
            Set<String> names = new LinkedHashSet<>(ignored);
            BeanIntrospection<? extends ThrowableProblem> introspection = introspections.getSerializableIntrospection(Argument.of(problemType));
            PropertyNamingStrategy typeStrategy = namingStrategy(
                introspection,
                creationContext.getSerdeConfiguration().map(SerdeConfiguration::getPropertyNamingStrategy).orElse(null)
            );
            for (BeanReadProperty<? extends ThrowableProblem, Object> property : introspection.getBeanReadProperties()) {
                if (ignored.contains(property.getName())) {
                    String name = renderedName(property, namingStrategy(property, typeStrategy));
                    // a name that the application gave to the property itself is a choice to render it
                    if (!name.equals(property.stringValue(JsonProperty.class).orElse(null))) {
                        names.add(name);
                    }
                }
            }
            return names;
        }

        @Nullable
        private PropertyNamingStrategy namingStrategy(AnnotationMetadata annotationMetadata,
                                                      @Nullable PropertyNamingStrategy defaultStrategy) throws SerdeException {
            Class<? extends PropertyNamingStrategy> strategy = annotationMetadata
                .<PropertyNamingStrategy>classValue(SerdeConfig.class, SerdeConfig.RUNTIME_NAMING)
                .orElse(null);
            return strategy == null ? defaultStrategy : creationContext.findNamingStrategy(strategy);
        }

        private static String renderedName(BeanReadProperty<?, ?> property, @Nullable PropertyNamingStrategy strategy) {
            // the same order as Serde: a name known at build time, the naming strategy, then the declared name
            return property.stringValue(SerdeConfig.class, SerdeConfig.PROPERTY)
                .or(() -> Optional.ofNullable(strategy).map(s -> s.translate(property)))
                .or(() -> property.stringValue(JsonProperty.class))
                .orElseGet(property::getName);
        }

        private record Delegate(Argument<ThrowableProblem> type, Serializer<ThrowableProblem> serializer) {
        }
    }
}
