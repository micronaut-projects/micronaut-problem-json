package io.micronaut.problem

import io.micronaut.context.annotation.Requires
import io.micronaut.core.type.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.client.exceptions.HttpClientResponseException
import org.jspecify.annotations.Nullable

class MissingResourceSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'MissingResourceSpec'
    }

    void "a route that returns no body answers a 404 that says the resource does not exist"() {
        expect:
        notFound('/records/missing') == [type: 'about:blank', status: 404,
                                         detail: ProblemJsonErrorResponseBodyProvider.MISSING_RESOURCE_DETAIL]
    }

    void "a request no route matches answers a 404 without that detail"() {
        expect:
        !notFound('/no-such-route').containsKey('detail')
    }

    void "the default violation settings keep the status and the method"() {
        when:
        client.exchange(HttpRequest.GET('/records/pages?pages=abc'), Argument.of(String), Argument.of(Map))

        then:
        HttpClientResponseException e = thrown()
        e.status == HttpStatus.BAD_REQUEST
        !e.response.getBody(Argument.of(Map)).get().containsKey('violations')
    }

    private Map notFound(String uri) {
        try {
            client.exchange(HttpRequest.GET(uri), Argument.of(String), Argument.of(Map))
        } catch (HttpClientResponseException e) {
            assert e.status == HttpStatus.NOT_FOUND
            return e.response.getBody(Argument.of(Map)).get()
        }
        throw new AssertionError('expected a 404')
    }

    @Requires(property = 'spec.name', value = 'MissingResourceSpec')
    @Controller('/records')
    static class RecordController {

        @Get('/{id}')
        @Nullable
        String find(String id) {
            null
        }

        @Get('/pages')
        String pages(int pages) {
            "${pages}"
        }
    }
}
