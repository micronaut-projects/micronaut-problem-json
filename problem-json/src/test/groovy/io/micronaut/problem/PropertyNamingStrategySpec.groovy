package io.micronaut.problem

import io.micronaut.context.ApplicationContext
import io.micronaut.context.annotation.Requires
import io.micronaut.core.annotation.AnnotatedElement
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.client.BlockingHttpClient
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.problem.violations.ConstraintViolationThrowableProblem
import io.micronaut.problem.violations.Violation
import io.micronaut.runtime.server.EmbeddedServer
import io.micronaut.serde.annotation.Serdeable
import io.micronaut.serde.config.naming.PropertyNamingStrategy
import org.zalando.problem.AbstractThrowableProblem
import org.zalando.problem.Problem
import spock.lang.AutoCleanup
import spock.lang.Issue
import spock.lang.Specification

@Issue('https://github.com/micronaut-projects/micronaut-problem-json/issues/456')
class PropertyNamingStrategySpec extends Specification {

    private static final String SPEC_NAME = 'PropertyNamingStrategySpec'

    @AutoCleanup
    EmbeddedServer server

    void 'a built problem has only its own properties with the #strategy naming strategy'() {
        given:
        startServer(strategy)

        expect:
        problemBody('/built').keySet() == ['type', 'title', 'status', 'detail', 'parameters'].collect(name) as Set

        where:
        [strategy, name] << strategies()
    }

    void 'a custom problem has only its own properties with the #strategy naming strategy'() {
        given:
        startServer(strategy)

        when:
        Map body = problemBody('/custom')

        then: 'the property that the problem adds is still rendered with the strategy'
        body.keySet() == ['type', 'title', 'status', 'detail', 'taskName'].collect(name) as Set
        body[name('taskName')] == 'laundry'

        where:
        [strategy, name] << strategies()
    }

    void 'the problem of an unhandled exception has only its own properties with the #strategy naming strategy'() {
        given:
        startServer(strategy)

        expect:
        problemBody('/unhandled').keySet() == ['type', 'status'].collect(name) as Set

        where:
        [strategy, name] << strategies()
    }

    void 'a constraint violation has only its own properties with the #strategy naming strategy'() {
        given:
        startServer(strategy)

        expect:
        problemBody('/violation').keySet() == ['type', 'title', 'status', 'violations'].collect(name) as Set

        where:
        [strategy, name] << strategies()
    }

    void 'the stack trace is rendered with a naming strategy when it is turned on'() {
        given:
        startServer('SNAKE_CASE', ['problem.stack-trace': true])

        expect:
        problemBody('/custom').containsKey('stack_trace')
    }

    private static List<List> strategies() {
        [
            [null, { String it -> it }],
            ['SNAKE_CASE', { String it -> PropertyNamingStrategy.SNAKE_CASE.translate(AnnotatedElementOf.name(it)) }],
            ['KEBAB_CASE', { String it -> PropertyNamingStrategy.KEBAB_CASE.translate(AnnotatedElementOf.name(it)) }],
            ['LOWER_CASE', { String it -> it.toLowerCase() }],
            ['LOWER_DOT_CASE', { String it -> PropertyNamingStrategy.LOWER_DOT_CASE.translate(AnnotatedElementOf.name(it)) }],
            ['UPPER_CAMEL_CASE', { String it -> it.capitalize() }],
            ['UPPER_CAMEL_CASE_WITH_SPACES', { String it -> PropertyNamingStrategy.UPPER_CAMEL_CASE_WITH_SPACES.translate(AnnotatedElementOf.name(it)) }],
        ]
    }

    private void startServer(String strategy, Map<String, Object> configuration = [:]) {
        Map<String, Object> properties = ['spec.name': SPEC_NAME] + configuration
        if (strategy != null) {
            properties['micronaut.serde.property-naming-strategy'] = strategy
        }
        server = ApplicationContext.run(EmbeddedServer, properties)
    }

    private Map problemBody(String path) {
        BlockingHttpClient client = server.applicationContext.createBean(HttpClient, server.URL).toBlocking()
        try {
            client.exchange('/naming' + path, String, String)
        } catch (HttpClientResponseException e) {
            return e.response.getBody(Map).get()
        } finally {
            client.close()
        }
        throw new AssertionError("Expected a problem response from $path")
    }

    static class AnnotatedElementOf implements AnnotatedElement {
        String name

        static AnnotatedElement name(String name) {
            new AnnotatedElementOf(name: name)
        }
    }

    @Requires(property = 'spec.name', value = SPEC_NAME)
    @Controller('/naming')
    static class NamingController {

        @Get('/built')
        String built() {
            throw Problem.builder()
                    .withTitle('Out of Stock')
                    .withStatus(new HttpStatusType(HttpStatus.BAD_REQUEST))
                    .withDetail('Item B00027Y5QG is no longer available')
                    .with('product', 'B00027Y5QG')
                    .build()
        }

        @Get('/custom')
        String custom() {
            throw new NamedTaskProblem('laundry')
        }

        @Get('/unhandled')
        String unhandled() {
            throw new IllegalStateException('internal')
        }

        @Get('/violation')
        String violation() {
            throw new ConstraintViolationThrowableProblem(new HttpStatusType(HttpStatus.BAD_REQUEST),
                    [new Violation('name', 'must not be blank')])
        }
    }

    @Serdeable
    static class NamedTaskProblem extends AbstractThrowableProblem {
        final String taskName

        NamedTaskProblem(String taskName) {
            super(URI.create('https://example.org/not-found'), 'Not found', new HttpStatusType(HttpStatus.NOT_FOUND), 'No such task')
            this.taskName = taskName
        }
    }
}
