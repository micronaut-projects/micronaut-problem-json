package io.micronaut.problem

import io.micronaut.context.annotation.Requires
import io.micronaut.context.python.GraalPyExceptionHandler
import io.micronaut.http.HttpHeaders
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.client.exceptions.HttpClientResponseException
import org.zalando.problem.Problem
import org.zalando.problem.ThrowableProblem

class PythonCallSiteSuppressedSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'PythonCallSiteSuppressedSpec'
    }

    void 'the call site that Micronaut Core records on an exception thrown below Python code is not rendered'() {
        when:
        HttpRequest<?> request = HttpRequest.GET('/python-call-site')
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_PROBLEM)
        client.exchange(request, String)

        then:
        HttpClientResponseException e = thrown()
        e.status == HttpStatus.BAD_REQUEST

        when:
        Map body = e.response.getBody(Map).get()

        then:
        body.title == 'Out of Stock'
        body.status == 400
        !body.containsKey('suppressed')
    }

    @Requires(property = 'spec.name', value = 'PythonCallSiteSuppressedSpec')
    @Controller('/python-call-site')
    static class PythonCallSiteController {

        @Get(produces = MediaType.APPLICATION_JSON_PROBLEM)
        String index() {
            ThrowableProblem problem = Problem.builder()
                    .withTitle('Out of Stock')
                    .withStatus(new HttpStatusType(HttpStatus.BAD_REQUEST))
                    .build()
            problem.addSuppressed(new GraalPyExceptionHandler.PythonCallSite())
            throw problem
        }
    }
}
