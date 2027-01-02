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
package io.micronaut.problem;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import org.jspecify.annotations.NonNull;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.server.exceptions.response.Error;
import io.micronaut.http.server.exceptions.response.ErrorContext;
import io.micronaut.http.server.exceptions.response.JsonErrorResponseBodyProvider;
import io.micronaut.problem.conf.ProblemConfiguration;
import io.micronaut.serde.annotation.Serdeable;
import io.micronaut.web.router.RouteAttributes;
import io.micronaut.web.router.StatusRouteInfo;
import io.micronaut.web.router.RouteMatch;
import io.micronaut.web.router.ErrorRouteInfo;
import io.micronaut.web.router.exceptions.UnsatisfiedRouteException;
import jakarta.inject.Singleton;
import org.zalando.problem.Problem;
import org.zalando.problem.StatusType;
import org.zalando.problem.ThrowableProblem;

import java.net.URI;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

/**
 * {@link JsonErrorResponseBodyProvider} to respond {@link Problem} responses.
 * <ul>
 *   <li>Adds application/problem+json content type</li>
 *   <li>If the cause is a {@link ThrowableProblem}, it returns as the body.</li>
 *   <li>If the cause is not a {@link ThrowableProblem} , it generates a default Problem based on the {@link ErrorContext} and returns it as the HTTP Body.</li>
 * </ul>
 * @author Sergio del Amo
 * @since 1.0
 */
@Singleton
public class ProblemJsonErrorResponseBodyProvider implements JsonErrorResponseBodyProvider<Problem> {

    public static final String APPLICATION_PROBLEM_JSON = "application/problem+json";

    /**
     * The detail of a {@code 404} answered by a route that matched the request but returned no body, which
     * tells it apart from a request no route matches.
     * @since 5.2.0
     */
    public static final String MISSING_RESOURCE_DETAIL = "The requested resource does not exist";

    private final boolean stackTraceConfig;

    /**
     * Constructor.
     * @param config Problem configuration
     */
    public ProblemJsonErrorResponseBodyProvider(ProblemConfiguration config) {
        this.stackTraceConfig = config.isStackTrace();
    }

    @Override
    public String contentType() {
        return APPLICATION_PROBLEM_JSON;
    }

    @Override
    @NonNull
    public Problem body(@NonNull ErrorContext errorContext, @NonNull HttpResponse<?> response) {
        ThrowableProblem throwableProblem = errorContext.getRootCause()
            .filter(ThrowableProblem.class::isInstance)
            .map(t ->  (ThrowableProblem) t)
            .orElseGet(() -> defaultProblem(errorContext, response.getStatus()));
        if (stackTraceConfig) {
            return throwableProblem;
        }
        // constraint violations are wrapped too, so their suppressed exceptions are filtered the same way
        return new ThrowableProblemWithoutStacktrace(throwableProblem);
    }

    /**
     * Creates a {@link ThrowableProblem} when the root cause was not an exception of type {@link ThrowableProblem}.
     * @param errorContext Error Context
     * @param httpStatus HTTP Status
     * @return Default problem
     */
    @NonNull
    protected ThrowableProblem defaultProblem(@NonNull ErrorContext errorContext,
                                              @NonNull HttpStatus httpStatus) {
        org.zalando.problem.ProblemBuilder problemBuilder = Problem.builder().withStatus(new HttpStatusType(httpStatus));
        if (isMissingResource(errorContext, httpStatus)) {
            // a route matched, so the URL is right; the resource it names does not exist
            problemBuilder.withDetail(MISSING_RESOURCE_DETAIL);
        }
        if (!errorContext.getErrors().isEmpty()) {
            Error error = errorContext.getErrors().get(0);
            error.getTitle().ifPresent(problemBuilder::withTitle);
            if (includeErrorMessage(errorContext)) {
                problemBuilder.withDetail(errorMessage(errorContext, error, httpStatus));
            }
            error.getPath().ifPresent(path -> problemBuilder.with("path", path));
        }
        return problemBuilder.build();
    }

    /**
     * Since Micronaut Core 5.1.14 and 5.2.0, the error of an unhandled exception is only {@code Internal Server Error},
     * without the exception message, unless {@code micronaut.server.error-response-include-message} allows it.
     * When the message should be included, it is restored from the root cause, so the detail is the same on every core version.
     *
     * @param errorContext Error Context
     * @param error The first error
     * @param httpStatus HTTP Status
     * @return The error message
     */
    private static String errorMessage(ErrorContext errorContext, Error error, HttpStatus httpStatus) {
        String message = error.getMessage();
        if (httpStatus == HttpStatus.INTERNAL_SERVER_ERROR && httpStatus.getReason().equals(message)) {
            String exceptionMessage = errorContext.getRootCause().map(Throwable::getMessage).orElse(null);
            if (exceptionMessage != null) {
                return message + ": " + exceptionMessage;
            }
        }
        return message;
    }

    /**
     * Whether a {@code 404} without a cause was answered by a route that matched the request: one that
     * returned no body, as for a record that does not exist. An error or status route, such as a global
     * {@code 404} handler that answers a URL no route matches, does not count: it is not the route the
     * client asked for.
     *
     * @param errorContext Error Context
     * @param httpStatus HTTP Status
     * @return Whether the problem is a missing resource rather than a missing route
     */
    private static boolean isMissingResource(ErrorContext errorContext, HttpStatus httpStatus) {
        return httpStatus == HttpStatus.NOT_FOUND
            && errorContext.getRootCause().isEmpty()
            && RouteAttributes.getRouteMatch(errorContext.getRequest())
                .map(RouteMatch::getRouteInfo)
                .filter(route -> !(route instanceof ErrorRouteInfo) && !(route instanceof StatusRouteInfo))
                .isPresent();
    }

    /**
     * Whether {@link ThrowableProblem}, created when the root cause is not an exception of type {@link ThrowableProblem}, should
     * contain Error::getMessage in the problem detail.
     *
     * To avoid accidental information leakage defaults to false unless the root cause is of type {@link UnsatisfiedRouteException}
     * which contains helpful information to diagnose the issue (e.g. missing required query value) in the details.
     *
     * @param errorContext Error Context
     * @return To avoid accidental information leakage defaults to false unless the root cause is of type {@link UnsatisfiedRouteException}
     */
    protected boolean includeErrorMessage(@NonNull ErrorContext errorContext) {
        return errorContext.getRootCause()
            .map(UnsatisfiedRouteException.class::isInstance)
            .orElse(false);
    }

    @Serdeable
    static final class ThrowableProblemWithoutStacktrace implements Problem {
        /**
         * Suppressed exceptions that runtimes attach to record where an exception travelled, rather than errors of
         * the application: Reactor's traceback in operator debug mode, the guest language stack trace of Truffle
         * languages such as GraalPy, and the Python call site that Micronaut records since Core 5.3.2.
         */
        private static final Set<String> RUNTIME_TRACEBACKS = Set.of(
            "reactor.core.publisher.FluxOnAssembly$OnAssemblyException",
            "com.oracle.truffle.api.TruffleStackTrace$LazyStackTrace",
            "io.micronaut.context.python.GraalPyExceptionHandler$PythonCallSite");

        final ThrowableProblem problem;

        ThrowableProblemWithoutStacktrace(ThrowableProblem problem) {
            this.problem = problem;
        }

        @JsonUnwrapped
        // leaves the names below out whatever the property naming strategy turns them into
        @Serdeable.Serializable(using = ProblemExtensionsSerializer.class)
        @JsonIgnoreProperties(value = {"stackTrace", "localizedMessage", "message", "type", "title", "status", "detail", "instance", "parameters", "suppressed"})
        public ThrowableProblem getProblem() {
            return problem;
        }

        /**
         * The suppressed exceptions of the problem, without the tracebacks that runtimes such as Reactor add,
         * which describe the server's internals. Omitted from the response when empty.
         *
         * @return The suppressed exceptions to render
         */
        @JsonProperty("suppressed")
        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        public Throwable[] getSuppressed() {
            return Arrays.stream(problem.getSuppressed())
                .filter(throwable -> !isRuntimeTraceback(throwable))
                .toArray(Throwable[]::new);
        }

        private static boolean isRuntimeTraceback(Throwable throwable) {
            return RUNTIME_TRACEBACKS.contains(throwable.getClass().getName());
        }

        // delegate Problem methods for best compatibility

        @Override
        public URI getType() {
            return problem.getType();
        }

        @Override
        public String getTitle() {
            return problem.getTitle();
        }

        @Override
        public StatusType getStatus() {
            return problem.getStatus();
        }

        @Override
        public String getDetail() {
            return problem.getDetail();
        }

        @Override
        public URI getInstance() {
            return problem.getInstance();
        }

        @Override
        public Map<String, Object> getParameters() {
            return problem.getParameters();
        }
    }
}
