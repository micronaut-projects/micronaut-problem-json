package io.micronaut.problem

import io.micronaut.context.annotation.Requires
import io.micronaut.core.type.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.server.exceptions.ConversionErrorHandler
import io.micronaut.http.server.exceptions.ExceptionHandler
import io.micronaut.inject.qualifiers.Qualifiers
import io.micronaut.core.convert.exceptions.ConversionErrorException
import io.micronaut.problem.violations.ProblemConversionErrorExceptionHandler

/**
 * With the default configuration, Micronaut's {@link ConversionErrorHandler} stays a bean an application can inject,
 * while the Problem JSON handler is the one that answers conversion errors.
 */
class ConversionErrorHandlerBeanSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'ConversionErrorHandlerBeanSpec'
    }

    void "the core conversion error handler can still be injected"() {
        expect:
        embeddedServer.applicationContext.getBean(ConversionErrorHandler) != null
        embeddedServer.applicationContext.getBean(ConversionErrorHandlerUser).handler != null
    }

    void "the Problem JSON handler answers conversion errors"() {
        expect:
        embeddedServer.applicationContext.getBean(
            ExceptionHandler, Qualifiers.byTypeArgumentsClosest(ConversionErrorException, Object)
        ) instanceof ProblemConversionErrorExceptionHandler

        when:
        client.exchange(HttpRequest.GET('/default-conversion?pages=abc'), Argument.of(String), Argument.of(Map))

        then:
        HttpClientResponseException e = thrown()
        e.status == HttpStatus.BAD_REQUEST
        // with the setting off, the response is the one Micronaut's handler gives, not a violation
        !e.response.getBody(Argument.of(Map)).get().containsKey('violations')
    }

    @Requires(property = 'spec.name', value = 'ConversionErrorHandlerBeanSpec')
    @jakarta.inject.Singleton
    static class ConversionErrorHandlerUser {
        final ConversionErrorHandler handler

        ConversionErrorHandlerUser(ConversionErrorHandler handler) {
            this.handler = handler
        }
    }

    @Requires(property = 'spec.name', value = 'ConversionErrorHandlerBeanSpec')
    @Controller('/default-conversion')
    static class PagesController {
        @Get
        String pages(int pages) {
            "${pages}"
        }
    }
}
