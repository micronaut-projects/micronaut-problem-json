package io.micronaut.problem.docs

import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.http.{HttpRequest, HttpStatus}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertEquals, assertThrows}
import org.junit.jupiter.api.Test

@MicronautTest
class TaskNotFoundProblemTest(@Client("/") httpClient: HttpClient):

  @Test
  def customProblemIsRendered(): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => httpClient.toBlocking.exchange(HttpRequest.GET("/task/3"))
    )

    assertEquals(HttpStatus.NOT_FOUND, e.getStatus)
    assertEquals("application/problem+json", e.getResponse.getContentType.get.toString)
    assertEquals(
      java.util.Map.of(
        "type", "https://example.org/not-found",
        "title", "Not found",
        "status", 404,
        "detail", "Task '3' not found"
      ),
      e.getResponse.getBody(classOf[java.util.Map[?, ?]]).get
    )
