/*
 * Copyright 2017-2026 original authors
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
import io.micronaut.core.convert.exceptions.ConversionErrorException;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ConversionErrorHandler;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import io.micronaut.http.server.exceptions.response.ErrorContext;
import io.micronaut.http.server.exceptions.response.ErrorResponseProcessor;
import io.micronaut.problem.HttpStatusType;
import io.micronaut.problem.conf.ProblemConfiguration;
import io.micronaut.problem.conf.ProblemConfigurationProperties;
import jakarta.inject.Singleton;
import org.jspecify.annotations.NonNull;

import java.util.List;

/**
 * Reports an argument that cannot be converted from the request as a violation of that argument, with the
 * conversion error as its message, when {@code problem.conversion-errors-as-violations} is enabled.
 *
 * @since 5.2.0
 */
@Produces
@Singleton
@Requires(property = ProblemConfigurationProperties.PREFIX + ".conversion-errors-as-violations", value = "true")
@Replaces(ConversionErrorHandler.class)
public class ProblemConversionErrorExceptionHandler implements ExceptionHandler<ConversionErrorException, HttpResponse<?>> {
    private final ErrorResponseProcessor<?> responseProcessor;
    private final HttpStatus violationStatus;

    /**
     * Constructor.
     * @param responseProcessor Error Response Processor
     * @param configuration Problem configuration
     */
    public ProblemConversionErrorExceptionHandler(ErrorResponseProcessor<?> responseProcessor,
                                                  ProblemConfiguration configuration) {
        this.responseProcessor = responseProcessor;
        this.violationStatus = configuration.getViolationStatus();
    }

    @Override
    public HttpResponse<?> handle(HttpRequest request, ConversionErrorException exception) {
        return responseProcessor.processResponse(
            ErrorContext.builder(request)
                .cause(new ConstraintViolationThrowableProblem(new HttpStatusType(violationStatus), List.of(createViolation(exception))))
                .errorMessage(exception.getMessage())
                .build(),
            HttpResponse.status(violationStatus)
        );
    }

    /**
     * @param exception The conversion error
     * @return The violation of the argument that could not be converted
     */
    @NonNull
    protected Violation createViolation(@NonNull ConversionErrorException exception) {
        return new Violation(exception.getArgument().getName(), exception.getMessage());
    }
}
