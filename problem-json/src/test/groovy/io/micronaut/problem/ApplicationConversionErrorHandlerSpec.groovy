package io.micronaut.problem

import io.micronaut.context.annotation.Replaces
import io.micronaut.context.annotation.Requires
import io.micronaut.core.convert.exceptions.ConversionErrorException
import io.micronaut.core.type.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.Produces
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.server.exceptions.ConversionErrorHandler
import io.micronaut.http.server.exceptions.ExceptionHandler
import io.micronaut.scheduling.TaskExecutors
import io.micronaut.scheduling.annotation.ExecuteOn
import jakarta.inject.Singleton

/**
 * An application that replaces Micronaut's {@link ConversionErrorHandler} keeps its own responses while conversion
 * errors as violations are off, which they are by default.
 */
class ApplicationConversionErrorHandlerSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'ApplicationConversionErrorHandlerSpec'
    }

    void "the application's handler answers conversion errors with the default configuration"() {
        when:
        client.exchange(HttpRequest.GET('/application-conversion?pages=abc'), Argument.of(String), Argument.of(String))

        then:
        HttpClientResponseException e = thrown()
        e.status == HttpStatus.I_AM_A_TEAPOT
        // dispatched as usual: on the executor the application's handler names, not the request's event loop
        String body = e.response.getBody(String).get()
        body.startsWith('application conversion error on ')
        !body.substring('application conversion error on '.length()).toLowerCase().contains('eventloop')
    }

    @Requires(property = 'spec.name', value = 'ApplicationConversionErrorHandlerSpec')
    @Replaces(ConversionErrorHandler)
    @Produces(MediaType.TEXT_PLAIN)
    @Singleton
    static class ApplicationConversionErrorHandler implements ExceptionHandler<ConversionErrorException, HttpResponse<?>> {
        @Override
        @ExecuteOn(TaskExecutors.BLOCKING)
        HttpResponse<?> handle(HttpRequest request, ConversionErrorException exception) {
            HttpResponse.status(HttpStatus.I_AM_A_TEAPOT).body('application conversion error on ' + Thread.currentThread().name)
        }
    }

    @Requires(property = 'spec.name', value = 'ApplicationConversionErrorHandlerSpec')
    @Controller('/application-conversion')
    static class PagesController {
        @Get
        String pages(int pages) {
            "${pages}"
        }
    }
}
