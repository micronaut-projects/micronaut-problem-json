package io.micronaut.problem

import io.micronaut.context.annotation.Prototype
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

import java.util.concurrent.atomic.AtomicInteger

/**
 * An application's {@code @Prototype} replacement of Micronaut's {@link ConversionErrorHandler} keeps its scope while
 * conversion errors as violations are off: each conversion error gets a new instance.
 */
class PrototypeConversionErrorHandlerSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'PrototypeConversionErrorHandlerSpec'
    }

    void "each conversion error is handled by a new instance of a prototype handler"() {
        when:
        List<String> instances = (1..2).collect {
            try {
                client.exchange(HttpRequest.GET('/prototype-conversion?pages=abc'), Argument.of(String), Argument.of(String))
                null
            } catch (HttpClientResponseException e) {
                assert e.status == HttpStatus.I_AM_A_TEAPOT
                e.response.getBody(String).get()
            }
        }

        then:
        instances.size() == 2
        instances.every { it?.startsWith('instance ') }
        instances[0] != instances[1]
    }

    @Requires(property = 'spec.name', value = 'PrototypeConversionErrorHandlerSpec')
    @Replaces(ConversionErrorHandler)
    @Produces(MediaType.TEXT_PLAIN)
    @Prototype
    static class PrototypeHandler implements ExceptionHandler<ConversionErrorException, HttpResponse<?>> {
        static final AtomicInteger CREATED = new AtomicInteger()
        final int number = CREATED.incrementAndGet()

        @Override
        HttpResponse<?> handle(HttpRequest request, ConversionErrorException exception) {
            HttpResponse.status(HttpStatus.I_AM_A_TEAPOT).body('instance ' + number)
        }
    }

    @Requires(property = 'spec.name', value = 'PrototypeConversionErrorHandlerSpec')
    @Controller('/prototype-conversion')
    static class PagesController {
        @Get
        String pages(int pages) {
            "${pages}"
        }
    }
}
