package io.micronaut.problem

import io.micronaut.context.annotation.{Property, Requires}
import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.{HttpRequest, HttpStatus}
import io.micronaut.serde.annotation.Serdeable
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertEquals, assertThrows}
import org.junit.jupiter.api.Test
import org.zalando.problem.AbstractThrowableProblem

@Property(name = "spec.name", value = "ProblemCustomTest")
@MicronautTest
class ProblemCustomTest(@Client("/") httpClient: HttpClient):

  @Test
  def customProblemAreSerialized(): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => httpClient.toBlocking.exchange(HttpRequest.GET("/product/problem"))
    )

    assertEquals(
      java.util.Map.of(
        "type", "about:blank",
        "title", "Internal Server Error",
        "status", 500,
        "field", "random"
      ),
      e.getResponse.getBody(classOf[java.util.Map[?, ?]]).get
    )

@Requires(property = "spec.name", value = "ProblemCustomTest")
@Controller("/product")
class ProductProblemController:

  @Get("/problem")
  def problem(): Unit = throw ProductProblem()

// The field is not a constructor parameter, because Micronaut Scala 1.0.0-M3 cannot introspect an exception class that
// has constructor parameters
@Serdeable
class ProductProblem
    extends AbstractThrowableProblem(
      null,
      HttpStatus.INTERNAL_SERVER_ERROR.getReason,
      HttpStatusType(HttpStatus.INTERNAL_SERVER_ERROR)
    ):
  val field: String = "random"
