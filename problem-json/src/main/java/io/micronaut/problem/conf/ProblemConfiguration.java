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
package io.micronaut.problem.conf;


import io.micronaut.core.util.Toggleable;
import io.micronaut.http.HttpStatus;

/**
 * Configuration for problem.
 * @author Sergio del Amo
 * @since 1.0.0
 */
public interface ProblemConfiguration extends Toggleable {

    /**
     *
     * @return Whether the HTTP Response should include the stack trace for instances of {@link org.zalando.problem.ThrowableProblem}
     */
    boolean isStackTrace();

    /**
     * The status of a response that reports violations: a constraint violation and, when
     * {@link #isConversionErrorsAsViolations()} is enabled, a conversion error.
     *
     * @return The status, {@link HttpStatus#BAD_REQUEST} unless configured
     * @since 5.2.0
     */
    default HttpStatus getViolationStatus() {
        return HttpStatus.BAD_REQUEST;
    }

    /**
     * Whether the field of a violation starts with the name of the method whose argument was invalid, as
     * in {@code save.contact.name}. The method is an implementation detail a client cannot act on, so it
     * can be left out: {@code contact.name}.
     *
     * @return Whether the field includes the method name, true unless configured
     * @since 5.2.0
     */
    default boolean isViolationFieldIncludesMethod() {
        return true;
    }

    /**
     * Whether an argument that cannot be converted from the request (a query value that is not a number,
     * a body that does not match its type) is reported as a violation of the
     * argument, with {@link #getViolationStatus()} as the status, instead of a problem without detail. The
     * message of the violation names the argument only ({@code Failed to convert argument [pages]}): the
     * conversion error is left out, because it carries the message of its cause, which may describe the
     * application's internals.
     *
     * @return Whether conversion errors are reported as violations, false unless configured
     * @since 5.2.0
     */
    default boolean isConversionErrorsAsViolations() {
        return false;
    }
}
