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

import io.micronaut.context.BeanContext;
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
import io.micronaut.inject.qualifiers.Qualifiers;
import io.micronaut.problem.conf.ProblemConfiguration;
import jakarta.inject.Singleton;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.List;

/**
 * Reports an argument that cannot be converted from the request as a violation of that argument when
 * {@link ProblemConfiguration#isConversionErrorsAsViolations()} is enabled. The setting is read from the
 * {@link ProblemConfiguration} bean, so an application that supplies its own configuration bean enables it too.
 *
 * <p>It is the primary handler of conversion errors rather than a replacement of {@link ConversionErrorHandler}, so
 * that bean stays in the context for an application that injects it. With the setting off it hands the error to the
 * other handler of conversion errors in the context: Micronaut's {@link ConversionErrorHandler} or the handler an
 * application replaces it with, so an application keeps its responses. The result is therefore whatever that handler
 * returns, as the result type of this handler says.</p>
 *
 * @since 5.2.0
 */
@Produces
@Singleton
@Primary
public class ProblemConversionErrorExceptionHandler implements ExceptionHandler<ConversionErrorException, Object> {
    private final ErrorResponseProcessor<?> responseProcessor;
    private final HttpStatus violationStatus;
    private final boolean conversionErrorsAsViolations;
    private final BeanContext beanContext;
    private volatile ExceptionHandler<ConversionErrorException, ?> otherHandler;

    /**
     * Constructor.
     * @param responseProcessor Error Response Processor
     * @param configuration Problem configuration
     * @param beanContext The bean context, where the other handler of conversion errors is found
     */
    public ProblemConversionErrorExceptionHandler(ErrorResponseProcessor<?> responseProcessor,
                                                  ProblemConfiguration configuration,
                                                  BeanContext beanContext) {
        this.responseProcessor = responseProcessor;
        this.violationStatus = configuration.getViolationStatus();
        this.conversionErrorsAsViolations = configuration.isConversionErrorsAsViolations();
        this.beanContext = beanContext;
    }

    @Override
    public Object handle(HttpRequest request, ConversionErrorException exception) {
        if (!conversionErrorsAsViolations) {
            return otherHandler().handle(request, exception);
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

    /**
     * The handler of conversion errors that would answer without this one: the application's replacement of
     * {@link ConversionErrorHandler}, or that handler itself. It is looked up on first use, once the context holds
     * every handler.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private ExceptionHandler<ConversionErrorException, ?> otherHandler() {
        ExceptionHandler<ConversionErrorException, ?> handler = otherHandler;
        if (handler == null) {
            Collection<ExceptionHandler> candidates = beanContext.getBeansOfType(
                ExceptionHandler.class, Qualifiers.byTypeArgumentsClosest(ConversionErrorException.class, Object.class)
            );
            ExceptionHandler found = new ConversionErrorHandler(responseProcessor);
            for (ExceptionHandler candidate : candidates) {
                if (!(candidate instanceof ProblemConversionErrorExceptionHandler)) {
                    found = candidate;
                    break;
                }
            }
            handler = (ExceptionHandler<ConversionErrorException, ?>) found;
            otherHandler = handler;
        }
        return handler;
    }
}
