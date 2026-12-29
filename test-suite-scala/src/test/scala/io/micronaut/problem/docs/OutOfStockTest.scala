package io.micronaut.problem.docs

import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.{HttpRequest, HttpStatus}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertEquals, assertThrows}
import org.junit.jupiter.api.Test

@MicronautTest
class OutOfStockTest(@Client("/") httpClient: HttpClient):

  @Test
  def customProblemIsRendered(): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => httpClient.toBlocking.exchange(HttpRequest.GET("/product"))
    )

    assertEquals(HttpStatus.BAD_REQUEST, e.getStatus)
    assertEquals("application/problem+json", e.getResponse.getContentType.get.toString)
    assertEquals(
      java.util.Map.of(
        "type", "https://example.org/out-of-stock",
        "title", "Out of Stock",
        "status", 400,
        "detail", "Item B00027Y5QG is no longer available",
        "parameters", java.util.Map.of("product", "B00027Y5QG")
      ),
      e.getResponse.getBody(classOf[java.util.Map[?, ?]]).get
    )
