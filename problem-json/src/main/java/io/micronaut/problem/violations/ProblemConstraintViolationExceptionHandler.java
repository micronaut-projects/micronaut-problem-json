/*
 * Copyright 2017-2021 original authors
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
package io.micronaut.problem.violations;

import io.micronaut.context.annotation.Replaces;
import io.micronaut.context.annotation.Requires;
import org.jspecify.annotations.NonNull;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import io.micronaut.http.server.exceptions.response.ErrorContext;
import io.micronaut.http.server.exceptions.response.ErrorResponseProcessor;
import io.micronaut.problem.HttpStatusType;
import io.micronaut.problem.conf.ProblemConfiguration;
import io.micronaut.validation.exceptions.ConstraintExceptionHandler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;

import java.util.Iterator;

import java.util.stream.Collectors;

/**
 * @author Sergio del Amo
 * @since 1.0
 */
@Produces
@Singleton
@Requires(classes = {ConstraintViolationException.class, ExceptionHandler.class})
@Replaces(ConstraintExceptionHandler.class)
public class ProblemConstraintViolationExceptionHandler implements ExceptionHandler<ConstraintViolationException, HttpResponse<?>> {
    private final ErrorResponseProcessor<?> responseProcessor;
    private final HttpStatus violationStatus;
    private final boolean fieldIncludesMethod;

    /**
     * Constructor.
     * @param responseProcessor Error Response Processor
     * @deprecated Use {@link #ProblemConstraintViolationExceptionHandler(ErrorResponseProcessor, ProblemConfiguration)} instead.
     */
    @Deprecated(since = "5.2.0", forRemoval = true)
    public ProblemConstraintViolationExceptionHandler(ErrorResponseProcessor<?> responseProcessor) {
        this(responseProcessor, () -> false);
    }

    /**
     * Constructor.
     * @param responseProcessor Error Response Processor
     * @param configuration Problem configuration
     * @since 5.2.0
     */
    @Inject
    public ProblemConstraintViolationExceptionHandler(ErrorResponseProcessor<?> responseProcessor,
                                                      ProblemConfiguration configuration) {
        this.responseProcessor = responseProcessor;
        this.violationStatus = configuration.getViolationStatus();
        this.fieldIncludesMethod = configuration.isViolationFieldIncludesMethod();
    }

    @Override
    public HttpResponse<?> handle(HttpRequest request, ConstraintViolationException exception) {
        HttpStatus httpStatus = violationStatus;
        return responseProcessor.processResponse(
                ErrorContext.builder(request)
                        .cause(new ConstraintViolationThrowableProblem(new HttpStatusType(httpStatus),
                                exception.getConstraintViolations()
                                        .stream()
                                        .map(this::createViolation)
                                        .collect(Collectors.toList())))
                        .errorMessage(exception.getMessage())
                        .build(),
                HttpResponse.status(httpStatus)
        );
    }

    /**
     *
     * @param constraintViolation Constraint Violation
     * @return A Violation
     */
    @NonNull
    protected Violation createViolation(@NonNull ConstraintViolation<?> constraintViolation) {
        return new Violation(field(constraintViolation.getPropertyPath()), constraintViolation.getMessage());
    }

    /**
     * The field of a violation: its property path, without the method whose argument was invalid unless
     * {@link ProblemConfiguration#isViolationFieldIncludesMethod()} keeps it.
     *
     * @param propertyPath The property path of the violation
     * @return The field
     * @since 5.2.0
     */
    @NonNull
    protected String field(@NonNull Path propertyPath) {
        String field = propertyPath.toString();
        if (fieldIncludesMethod) {
            return field;
        }
        Iterator<Path.Node> nodes = propertyPath.iterator();
        if (nodes.hasNext()) {
            Path.Node first = nodes.next();
            ElementKind kind = first.getKind();
            String prefix = first.getName() + ".";
            if ((kind == ElementKind.METHOD || kind == ElementKind.CONSTRUCTOR) && field.startsWith(prefix)) {
                return field.substring(prefix.length());
            }
        }
        return field;
    }
}
