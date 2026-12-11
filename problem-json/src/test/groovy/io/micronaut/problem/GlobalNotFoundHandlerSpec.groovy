package io.micronaut.problem

import io.micronaut.context.annotation.Requires
import io.micronaut.core.type.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Error
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.server.exceptions.response.ErrorContext
import io.micronaut.http.server.exceptions.response.ErrorResponseProcessor

/**
 * A global 404 handler is the route of the request for a URL that no route matches; its problem must not
 * say that the resource does not exist.
 */
class GlobalNotFoundHandlerSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'GlobalNotFoundHandlerSpec'
    }

    void "a global 404 handler that delegates without a cause answers without the missing resource detail"() {
        when:
        client.exchange(HttpRequest.GET('/no-such-route'), Argument.of(String), Argument.of(Map))

        then:
        HttpClientResponseException e = thrown()
        e.status == HttpStatus.NOT_FOUND
        Map body = e.response.getBody(Argument.of(Map)).get()
        body['status'] == 404
        !body.containsKey('detail')
    }

    @Requires(property = 'spec.name', value = 'GlobalNotFoundHandlerSpec')
    @Controller
    static class NotFoundController {
        private final ErrorResponseProcessor<?> errorResponseProcessor

        NotFoundController(ErrorResponseProcessor<?> errorResponseProcessor) {
            this.errorResponseProcessor = errorResponseProcessor
        }

        @Error(status = HttpStatus.NOT_FOUND, global = true)
        HttpResponse<?> notFound(HttpRequest<?> request) {
            errorResponseProcessor.processResponse(ErrorContext.builder(request).build(), HttpResponse.notFound())
        }
    }
}
