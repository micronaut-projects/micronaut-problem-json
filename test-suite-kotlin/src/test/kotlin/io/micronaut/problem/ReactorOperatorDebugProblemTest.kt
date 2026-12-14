package io.micronaut.problem

import io.micronaut.context.annotation.Property
import io.micronaut.context.annotation.Requires
import io.micronaut.http.HttpHeaders.ACCEPT
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.zalando.problem.Problem
import org.zalando.problem.ThrowableProblem
import reactor.core.publisher.Hooks
import reactor.core.publisher.Mono

@Property(name = "spec.name", value = "ReactorOperatorDebugProblemTest")
@MicronautTest
class ReactorOperatorDebugProblemTest {
    @Inject
    @field:Client("/")
    lateinit var httpClient: HttpClient

    @Test
    fun suspendFunctionProblemDoesNotLeakTracebackInOperatorDebugMode() {
        assertNoTracebackLeak("/operator-debug/suspend")
    }

    @Test
    fun monoProblemDoesNotLeakTracebackInOperatorDebugMode() {
        assertNoTracebackLeak("/operator-debug/mono")
    }

    private fun assertNoTracebackLeak(path: String) {
        val client = httpClient.toBlocking()

        Hooks.onOperatorDebug()
        try {
            val request = HttpRequest.GET<Any>(path)
                .header(ACCEPT, MediaType.APPLICATION_JSON_PROBLEM)
            val e = Assertions.assertThrows(HttpClientResponseException::class.java) {
                client.exchange(request, String::class.java)
            }

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, e.status)
            Assertions.assertTrue(e.response.contentType.isPresent)
            Assertions.assertEquals(MediaType.APPLICATION_JSON_PROBLEM, e.response.contentType.get().toString())

            val bodyOptional = e.response.getBody(Map::class.java)
            Assertions.assertTrue(bodyOptional.isPresent)
            val body = bodyOptional.get()
            Assertions.assertEquals("about:blank", body["type"])
            Assertions.assertEquals("Validation error", body["title"])
            Assertions.assertEquals(400, body["status"])
            Assertions.assertFalse(body.containsKey("suppressed"))
        } finally {
            Hooks.resetOnOperatorDebug()
        }
    }

    @Requires(property = "spec.name", value = "ReactorOperatorDebugProblemTest")
    @Controller("/operator-debug")
    class OperatorDebugController {
        @Get(uri = "/suspend", produces = [MediaType.APPLICATION_JSON_PROBLEM])
        suspend fun suspendDebug() {
            withContext(Dispatchers.Default) {
                throw validationProblem()
            }
        }

        @Get(uri = "/mono", produces = [MediaType.APPLICATION_JSON_PROBLEM])
        fun monoDebug(): Mono<String> =
            Mono.just("value")
                .map<String> { throw validationProblem() }

        private fun validationProblem(): ThrowableProblem =
            Problem.builder()
                .withTitle("Validation error")
                .withStatus(HttpStatusType(HttpStatus.BAD_REQUEST))
                .build()
    }
}
