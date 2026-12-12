from dataclasses import dataclass
from typing import Annotated

from jakarta.inject import Inject
from jakarta.validation import Valid
from jakarta.validation.constraints import NotBlank, Positive
from java.lang import String
from java.util import Map
from micronaut.context.annotation import Property, Requires
from micronaut.serde.annotation import Serdeable
from micronaut.core.type import Argument
from micronaut.http import HttpRequest, HttpStatus, MediaType
from micronaut.http.annotation import Body, Controller, Get, Post, QueryValue, Status
from micronaut.http.client import HttpClient
from micronaut.http.client.annotation import Client
from micronaut.http.client.exceptions import HttpClientResponseException
from micronaut.test.extensions.junit5.annotation import MicronautTest
from org.junit.jupiter.api import Test


@Serdeable
@dataclass
class ContactForm:
    name: Annotated[str, NotBlank]
    age: int = 0


@Requires(property="spec.name", value="ViolationsTest")
@Controller("/contacts")
class ContactController:

    @Post
    @Status(HttpStatus.CREATED)
    def save(self, contact: Annotated[ContactForm, Body, Valid]) -> None:
        pass

    @Get("/pages")
    def pages(self, pages: Annotated[int, QueryValue, Positive]) -> str:
        return str(pages)

    @Get("/{contact_id}")
    def find(self, contact_id: str) -> ContactForm | None:
        return None


@Property(name="spec.name", value="ViolationsTest")
@Property(name="problem.violation-status", value="UNPROCESSABLE_ENTITY")
@Property(name="problem.violation-field-includes-method", value="false")
@Property(name="problem.conversion-errors-as-violations", value="true")
@MicronautTest
class ViolationsTest:

    http_client: Annotated[HttpClient, Inject, Client("/")]

    def problem(self, request, status):
        try:
            self.http_client.toBlocking().exchange(request, Argument.of(String), Argument.of(Map))
        except HttpClientResponseException as e:
            body = e.getResponse().getBody(Map).orElse(None)
            assert e.getStatus() == status, f"{e.getStatus()}: {body}"
            assert e.getResponse().getContentType().get().toString() == "application/problem+json"
            return body
        assert False, f"a {status} was expected"

    @Test
    def an_invalid_body_answers_422_with_the_field_of_the_argument(self) -> None:
        request = HttpRequest.POST("/contacts", '{"name": ""}').contentType(MediaType.APPLICATION_JSON_TYPE)
        body = self.problem(request, HttpStatus.UNPROCESSABLE_ENTITY)
        assert body.get("status") == 422
        assert body.get("type") == "https://zalando.github.io/problem/constraint-violation"
        violations = body.get("violations")
        assert violations.size() == 1
        assert violations.get(0).get("field") == "contact.name"
        assert violations.get(0).get("message") == "must not be blank"

    @Test
    def a_query_value_that_is_not_a_number_is_a_violation(self) -> None:
        body = self.problem(HttpRequest.GET("/contacts/pages?pages=abc"), HttpStatus.UNPROCESSABLE_ENTITY)
        violations = body.get("violations")
        assert violations.size() == 1
        assert violations.get(0).get("field") == "pages"

    @Test
    def a_body_field_of_the_wrong_type_is_a_violation_of_the_body(self) -> None:
        request = HttpRequest.POST("/contacts", '{"name": "Fred", "age": "abc"}').contentType(MediaType.APPLICATION_JSON_TYPE)
        body = self.problem(request, HttpStatus.UNPROCESSABLE_ENTITY)
        violations = body.get("violations")
        assert violations.size() == 1
        assert violations.get(0).get("field") == "contact"

    @Test
    def a_route_that_returns_none_says_the_resource_does_not_exist(self) -> None:
        missing = self.problem(HttpRequest.GET("/contacts/42"), HttpStatus.NOT_FOUND)
        assert missing.get("detail") == "The requested resource does not exist"
        unknown = self.problem(HttpRequest.GET("/no-such-route"), HttpStatus.NOT_FOUND)
        assert not unknown.containsKey("detail")
