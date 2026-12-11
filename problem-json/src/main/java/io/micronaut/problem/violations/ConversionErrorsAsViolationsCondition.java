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
import io.micronaut.context.condition.Condition;
import io.micronaut.context.condition.ConditionContext;
import io.micronaut.core.annotation.Internal;
import io.micronaut.problem.conf.ProblemConfiguration;

/**
 * Whether {@link ProblemConversionErrorExceptionHandler} is a candidate: the {@link ProblemConfiguration} bean, the
 * application's own when it supplies one, enables {@link ProblemConfiguration#isConversionErrorsAsViolations()}.
 *
 * <p>A condition, unlike a bean-property requirement, is evaluated when the server looks for the handler of a
 * conversion error, so with the setting off the server never selects this handler.</p>
 *
 * @since 5.2.0
 */
@Internal
public final class ConversionErrorsAsViolationsCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context) {
        if (!(context.getBeanContext() instanceof BeanContext beanContext)) {
            return false;
        }
        return beanContext.findBean(ProblemConfiguration.class)
            .map(ProblemConfiguration::isConversionErrorsAsViolations)
            .orElse(false);
    }
}
