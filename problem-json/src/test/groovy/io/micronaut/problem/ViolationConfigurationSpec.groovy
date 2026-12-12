package io.micronaut.problem

import io.micronaut.context.annotation.Requires
import io.micronaut.core.type.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.QueryValue
import io.micronaut.http.annotation.Status
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.jspecify.annotations.NonNull
import org.jspecify.annotations.Nullable

class ViolationConfigurationSpec extends EmbeddedServerSpecification {

    @Override
    String getSpecName() {
        'ViolationConfigurationSpec'
    }

    @Override
    Map<String, Object> getConfiguration() {
        ['spec.name': specName,
            'problem.violation-status': 'UNPROCESSABLE_ENTITY',
            'problem.violation-field-includes-method': false,
            'problem.conversion-errors-as-violations': true,
        ]
    }

    void "a constraint violation answers the configured status, with a field that leaves out the method"() {
        when:
        Map body = problem(HttpRequest.POST('/violations', [name: '']), HttpStatus.UNPROCESSABLE_ENTITY)

        then:
        body['status'] == 422
        body['type'] == 'https://zalando.github.io/problem/constraint-violation'
        body['violations'] == [[field: 'contact.name', message: 'must not be blank']]
    }

    void "a query value that cannot be converted is a violation of its argument"() {
        when:
        Map body = problem(HttpRequest.GET('/violations/pages?pages=abc'), HttpStatus.UNPROCESSABLE_ENTITY)

        then:
        body['status'] == 422
        body['type'] == 'https://zalando.github.io/problem/constraint-violation'
        body['violations'].size() == 1
        body['violations'][0]['field'] == 'pages'
        // names the argument, without the value or the message of the conversion error's cause
        body['violations'][0]['message'] == 'Failed to convert argument [pages]'
        !body.toString().contains('For input string')
    }

    void "a constraint on a query value leaves out the method too"() {
        when:
        Map body = problem(HttpRequest.GET('/violations/pages?pages=0'), HttpStatus.UNPROCESSABLE_ENTITY)

        then:
        body['violations'] == [[field: 'pages', message: 'must be greater than 0']]
    }

    void "a body that does not match its type is a violation of the body argument"() {
        when:
        Map body = problem(HttpRequest.POST('/violations', '{"name": "Fred", "age": "abc"}').contentType(MediaType.APPLICATION_JSON_TYPE), HttpStatus.UNPROCESSABLE_ENTITY)

        then:
        body['status'] == 422
        body['violations'].size() == 1
        body['violations'][0]['field'] == 'contact'
        body['violations'][0]['message']
    }

    private Map problem(HttpRequest<?> request, HttpStatus status) {
        try {
            client.exchange(request, Argument.of(String), Argument.of(Map))
        } catch (HttpClientResponseException e) {
            assert e.status == status
            assert e.response.contentType.get().toString() == 'application/problem+json'
            return e.response.getBody(Argument.of(Map)).get()
        }
        throw new AssertionError("expected a ${status}")
    }

    @Requires(property = 'spec.name', value = 'ViolationConfigurationSpec')
    @Controller('/violations')
    static class ViolationController {

        @Post
        @Status(HttpStatus.CREATED)
        void save(@Body @NonNull @NotNull @Valid ContactForm contact) {
        }

        @Get('/pages')
        String pages(@QueryValue @Positive int pages) {
            "${pages}"
        }
    }

    @Serdeable
    static class ContactForm {
        @NonNull
        @NotBlank
        String name

        @Nullable
        Integer age
    }
}
