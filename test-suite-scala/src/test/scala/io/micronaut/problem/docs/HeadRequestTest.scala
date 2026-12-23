package io.micronaut.problem.docs

import io.micronaut.core.`type`.Argument
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.{assertFalse, assertThrows}
import org.junit.jupiter.api.Test

@MicronautTest
class HeadRequestTest(@Client("/") httpClient: HttpClient):

  @Test
  def headRequestHasNoBodyNorContentType(): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () =>
        httpClient.toBlocking.exchange(
          HttpRequest.HEAD("/task/3"),
          Argument.of(classOf[String]),
          Argument.of(classOf[java.util.Map[?, ?]])
        )
    )

    assertFalse(e.getResponse.getContentType.isPresent)
    assertFalse(e.getResponse.getBody.isPresent)
