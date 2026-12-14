package io.micronaut.problem

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import io.micronaut.context.annotation.Requires
import io.micronaut.http.HttpHeaders
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.problem.violations.ConstraintViolationThrowableProblem
import io.micronaut.problem.violations.Violation
import io.micronaut.serde.annotation.Serdeable
import org.zalando.problem.Problem
import org.zalando.problem.ThrowableProblem
import reactor.core.publisher.Hooks
import reactor.core.publisher.Mono

class ReactorOperatorDebugSuppressedSpec extends EmbeddedServerSpecification {

    static final String APPLICATION_DETAIL = 'application detail'

    @Override
    Map<String, Object> getConfiguration() {
        super.configuration + [
                'problem.stack-trace': false
        ]
    }

    @Override
    String getSpecName() {
        'ReactorOperatorDebugSuppressedSpec'
    }

    void setup() {
        Hooks.onOperatorDebug()
    }

    void cleanup() {
        Hooks.resetOnOperatorDebug()
    }

    void 'the reactor traceback is not rendered as a suppressed exception'() {
        when:
        Map body = problemBody('/operator-debug/problem')

        then:
        body.type == 'about:blank'
        body.title == 'Validation error'
        body.status == 400
        !body.containsKey('suppressed')
    }

    void 'an application suppressed exception is rendered without the reactor traceback'() {
        when:
        Map body = problemBody('/operator-debug/problem-with-suppressed')

        then:
        body.title == 'Validation error'
        body.suppressed instanceof List
        body.suppressed.size() == 1
        body.suppressed[0].message == APPLICATION_DETAIL
    }

    void 'the reactor traceback is not rendered for a constraint violation problem'() {
        when:
        Map body = problemBody('/operator-debug/violation')

        then:
        body.type == ConstraintViolationThrowableProblem.TYPE_VALUE
        body.title == 'Constraint Violation'
        body.status == 400
        body.violations == [[field: 'name', message: 'must not be blank']]
        !body.containsKey('suppressed')
    }

    private Map problemBody(String path) {
        HttpRequest<?> request = HttpRequest.GET(path)
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_PROBLEM)
        try {
            client.exchange(request, String)
        } catch (HttpClientResponseException e) {
            assert e.status == HttpStatus.BAD_REQUEST
            assert e.response.contentType.isPresent()
            assert e.response.contentType.get().toString() == MediaType.APPLICATION_JSON_PROBLEM
            Optional<Map> body = e.response.getBody(Map)
            assert body.isPresent()
            return body.get()
        }
        throw new AssertionError("Expected a problem response from $path")
    }

    @Requires(property = 'spec.name', value = 'ReactorOperatorDebugSuppressedSpec')
    @Controller('/operator-debug')
    static class OperatorDebugController {

        @Get(uri = '/problem', produces = MediaType.APPLICATION_JSON_PROBLEM)
        Mono<String> problem() {
            Mono.just('value').map { throw validationProblem() }
        }

        @Get(uri = '/problem-with-suppressed', produces = MediaType.APPLICATION_JSON_PROBLEM)
        Mono<String> problemWithSuppressed() {
            Mono.just('value').map {
                ThrowableProblem problem = validationProblem()
                problem.addSuppressed(new ApplicationException(APPLICATION_DETAIL))
                throw problem
            }
        }

        @Get(uri = '/violation', produces = MediaType.APPLICATION_JSON_PROBLEM)
        Mono<String> violation() {
            Mono.just('value').map {
                throw new ConstraintViolationThrowableProblem(new HttpStatusType(HttpStatus.BAD_REQUEST),
                        [new Violation('name', 'must not be blank')])
            }
        }

        private static ThrowableProblem validationProblem() {
            Problem.builder()
                    .withTitle('Validation error')
                    .withStatus(new HttpStatusType(HttpStatus.BAD_REQUEST))
                    .build()
        }
    }

    @Serdeable
    @JsonIgnoreProperties(['stackTrace', 'localizedMessage', 'cause', 'suppressed'])
    static class ApplicationException extends RuntimeException {
        ApplicationException(String message) {
            super(message)
        }
    }
}
