package io.micronaut.problem

import io.micronaut.context.annotation.Replaces
import io.micronaut.context.annotation.Requires
import io.micronaut.core.type.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.problem.conf.ProblemConfiguration
import io.micronaut.problem.conf.ProblemConfigurationProperties
import jakarta.inject.Singleton

/**
 * An application that supplies its own {@link ProblemConfiguration} enables conversion errors as violations
 * through that bean, without the property.
 */
class ConversionErrorsFromConfigurationBeanSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'ConversionErrorsFromConfigurationBeanSpec'
    }

    void "the configuration bean enables conversion errors as violations"() {
        when:
        client.exchange(HttpRequest.GET('/bean-conversion?pages=abc'), Argument.of(String), Argument.of(Map))

        then:
        HttpClientResponseException e = thrown()
        e.status == HttpStatus.BAD_REQUEST
        Map body = e.response.getBody(Argument.of(Map)).get()
        body['violations'] == [[field: 'pages', message: 'Failed to convert argument [pages]']]
    }

    @Requires(property = 'spec.name', value = 'ConversionErrorsFromConfigurationBeanSpec')
    @Replaces(ProblemConfigurationProperties)
    @Singleton
    static class ApplicationProblemConfiguration implements ProblemConfiguration {
        @Override
        boolean isStackTrace() {
            false
        }

        @Override
        boolean isConversionErrorsAsViolations() {
            true
        }
    }

    @Requires(property = 'spec.name', value = 'ConversionErrorsFromConfigurationBeanSpec')
    @Controller('/bean-conversion')
    static class PagesController {
        @Get
        String pages(int pages) {
            "${pages}"
        }
    }
}
