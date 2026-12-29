package io.micronaut.problem

import io.micronaut.context.annotation.{Property, Requires}
import io.micronaut.http.annotation.{Body, Controller, Post}
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.{HttpRequest, HttpResponse}
import io.micronaut.serde.annotation.Serdeable
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.junit.jupiter.api.Assertions.{assertEquals, assertThrows}
import org.junit.jupiter.api.Test

import java.util

@Property(name = "spec.name", value = "ProblemConstraintsTest")
@MicronautTest
class ProblemConstraintsTest(@Client("/") httpClient: HttpClient):

  @Test
  def thatViolationsAreSerializedOnConstraintViolations(): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => httpClient.toBlocking.exchange(HttpRequest.POST("/product", Widget("")))
    )

    assertEquals(
      util.Map.of(
        "type", "https://zalando.github.io/problem/constraint-violation",
        "title", "Constraint Violation",
        "status", 400,
        "violations", util.List.of(util.Map.of("field", "add.item.item", "message", "must not be blank"))
      ),
      e.getResponse.getBody(classOf[util.Map[?, ?]]).get
    )

@Serdeable
case class Widget(@NotBlank item: String)

@Requires(property = "spec.name", value = "ProblemConstraintsTest")
@Controller("/product")
class WidgetController:

  @Post
  def add(@Valid @Body item: Widget): HttpResponse[String] = HttpResponse.ok(item.item)
