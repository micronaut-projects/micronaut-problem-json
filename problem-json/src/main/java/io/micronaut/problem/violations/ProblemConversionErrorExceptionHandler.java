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

import io.micronaut.context.annotation.Primary;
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
import jakarta.inject.Singleton;
import org.jspecify.annotations.NonNull;

import java.util.List;

/**
 * Reports an argument that cannot be converted from the request as a violation of that argument when
 * {@link ProblemConfiguration#isConversionErrorsAsViolations()} is enabled, and answers as Micronaut's
 * {@link ConversionErrorHandler} does otherwise. The setting is read from the {@link ProblemConfiguration} bean,
 * so an application that supplies its own configuration bean enables it too.
 *
 * <p>It is the primary handler of conversion errors rather than a replacement of {@link ConversionErrorHandler}, so
 * that bean stays in the context for an application that injects it, whatever the setting.</p>
 *
 * @since 5.2.0
 */
@Produces
@Singleton
@Primary
public class ProblemConversionErrorExceptionHandler implements ExceptionHandler<ConversionErrorException, HttpResponse<?>> {
    private final ErrorResponseProcessor<?> responseProcessor;
    private final HttpStatus violationStatus;
    private final boolean conversionErrorsAsViolations;
    private final ConversionErrorHandler defaultHandler;

    /**
     * Constructor.
     * @param responseProcessor Error Response Processor
     * @param configuration Problem configuration
     */
    public ProblemConversionErrorExceptionHandler(ErrorResponseProcessor<?> responseProcessor,
                                                  ProblemConfiguration configuration) {
        this.responseProcessor = responseProcessor;
        this.violationStatus = configuration.getViolationStatus();
        this.conversionErrorsAsViolations = configuration.isConversionErrorsAsViolations();
        this.defaultHandler = new ConversionErrorHandler(responseProcessor);
    }

    @Override
    public HttpResponse<?> handle(HttpRequest request, ConversionErrorException exception) {
        if (!conversionErrorsAsViolations) {
            return defaultHandler.handle(request, exception);
        }
        Violation violation = createViolation(exception);
        return responseProcessor.processResponse(
            ErrorContext.builder(request)
                .cause(new ConstraintViolationThrowableProblem(new HttpStatusType(violationStatus), List.of(violation)))
                .errorMessage(violation.getMessage())
                .build(),
            HttpResponse.status(violationStatus)
        );
    }

    /**
     * The violation names the argument only. The message of the conversion error is left out: it carries the
     * message of the exception that caused it, which may describe the application's internals. Override this
     * method to report more.
     *
     * @param exception The conversion error
     * @return The violation of the argument that could not be converted
     */
    @NonNull
    protected Violation createViolation(@NonNull ConversionErrorException exception) {
        String argument = exception.getArgument().getName();
        return new Violation(argument, "Failed to convert argument [" + argument + "]");
    }
}
