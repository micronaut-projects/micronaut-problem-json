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

import io.micronaut.context.annotation.ConfigurationProperties;
import io.micronaut.http.HttpStatus;

/**
 * {@link ConfigurationProperties} implementation of {@link ProblemConfiguration}.
 * @author Sergio del Amo
 * @since 1.0
 */
@ConfigurationProperties(ProblemConfigurationProperties.PREFIX)
public class ProblemConfigurationProperties implements ProblemConfiguration {

    @SuppressWarnings("WeakerAccess")
    public static final String PREFIX = "problem";

    /**
     * The default enable value.
     */
    @SuppressWarnings("WeakerAccess")
    public static final boolean DEFAULT_ENABLED = true;

    /**
     * The default stackTrace value.
     */
    @SuppressWarnings("WeakerAccess")
    public static final boolean DEFAULT_STACK_TRACKE = false;

    /**
     * The default violation status.
     */
    @SuppressWarnings("WeakerAccess")
    public static final HttpStatus DEFAULT_VIOLATION_STATUS = HttpStatus.BAD_REQUEST;

    /**
     * The default violationFieldIncludesMethod value.
     */
    @SuppressWarnings("WeakerAccess")
    public static final boolean DEFAULT_VIOLATION_FIELD_INCLUDES_METHOD = true;

    /**
     * The default conversionErrorsAsViolations value.
     */
    @SuppressWarnings("WeakerAccess")
    public static final boolean DEFAULT_CONVERSION_ERRORS_AS_VIOLATIONS = false;

    private HttpStatus violationStatus = DEFAULT_VIOLATION_STATUS;
    private boolean violationFieldIncludesMethod = DEFAULT_VIOLATION_FIELD_INCLUDES_METHOD;
    private boolean conversionErrorsAsViolations = DEFAULT_CONVERSION_ERRORS_AS_VIOLATIONS;
    private boolean enabled = DEFAULT_ENABLED;

    private boolean stackTrace = DEFAULT_STACK_TRACKE;

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether the configuration is enabled. Default value {@value #DEFAULT_ENABLED}.
     *
     * @param enabled True if it is enabled
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public boolean isStackTrace() {
        return stackTrace;
    }

    /**
     *
     * @param stackTrace Whether the HTTP Response should include the stack trace for instances of {@link org.zalando.problem.ThrowableProblem}. Default value ({@value #DEFAULT_STACK_TRACKE}).
     */
    public void setStackTrace(boolean stackTrace) {
        this.stackTrace = stackTrace;
    }

    @Override
    public HttpStatus getViolationStatus() {
        return violationStatus;
    }

    /**
     * Sets the status of a response that reports violations, such as {@code UNPROCESSABLE_ENTITY} (422).
     * Default value {@code BAD_REQUEST} (400).
     *
     * @param violationStatus The status
     * @since 5.2.0
     */
    public void setViolationStatus(HttpStatus violationStatus) {
        this.violationStatus = violationStatus;
    }

    @Override
    public boolean isViolationFieldIncludesMethod() {
        return violationFieldIncludesMethod;
    }

    /**
     * Sets whether the field of a violation starts with the name of the method whose argument was invalid
     * ({@code save.contact.name}) or with the argument ({@code contact.name}). Default value
     * ({@value #DEFAULT_VIOLATION_FIELD_INCLUDES_METHOD}).
     *
     * @param violationFieldIncludesMethod Whether the field includes the method name
     * @since 5.2.0
     */
    public void setViolationFieldIncludesMethod(boolean violationFieldIncludesMethod) {
        this.violationFieldIncludesMethod = violationFieldIncludesMethod;
    }

    @Override
    public boolean isConversionErrorsAsViolations() {
        return conversionErrorsAsViolations;
    }

    /**
     * Sets whether an argument that cannot be converted from the request is reported as a violation of the
     * argument, with the violation status and a message that names the argument only, not the conversion error.
     * Default value
     * ({@value #DEFAULT_CONVERSION_ERRORS_AS_VIOLATIONS}).
     *
     * @param conversionErrorsAsViolations Whether conversion errors are reported as violations
     * @since 5.2.0
     */
    public void setConversionErrorsAsViolations(boolean conversionErrorsAsViolations) {
        this.conversionErrorsAsViolations = conversionErrorsAsViolations;
    }
}
