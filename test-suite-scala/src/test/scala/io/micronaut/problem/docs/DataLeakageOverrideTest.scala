package io.micronaut.problem.docs

import io.micronaut.context.annotation.{Property, Requires}
import io.micronaut.http.HttpRequest
import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertEquals, assertThrows}
import org.junit.jupiter.api.Test

@Property(name = "spec.name", value = "DataLeakageOverrideTest")
@MicronautTest
class DataLeakageOverrideTest(@Client("/") httpClient: HttpClient):

  @Test
  def replacedProviderIncludesTheErrorMessageAsDetail(): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => httpClient.toBlocking.exchange(HttpRequest.GET("/foo"))
    )

    assertEquals(
      java.util.Map.of(
        "type", "about:blank",
        "status", 500,
        "detail", "Internal Server Error: foo data"
      ),
      e.getResponse.getBody(classOf[java.util.Map[?, ?]]).get
    )

@Requires(property = "spec.name", value = "DataLeakageOverrideTest")
@Controller("/foo")
class FooController:

  @Get
  def doSomething(): Unit = throw FooException("foo data")
