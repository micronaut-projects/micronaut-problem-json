package io.micronaut.problem

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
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
import io.micronaut.problem.violations.ConstraintViolationThrowableProblem
import io.micronaut.problem.violations.Violation
import io.micronaut.serde.annotation.Serdeable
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
        val body = problemBody("/operator-debug/suspend")
        assertValidationProblem(body)
        Assertions.assertFalse(body.containsKey("suppressed"))
    }

    @Test
    fun monoProblemDoesNotLeakTracebackInOperatorDebugMode() {
        val body = problemBody("/operator-debug/mono")
        assertValidationProblem(body)
        Assertions.assertFalse(body.containsKey("suppressed"))
    }

    @Test
    fun applicationSuppressedExceptionIsKeptInOperatorDebugMode() {
        val body = problemBody("/operator-debug/mono-with-suppressed")
        assertValidationProblem(body)
        val suppressed = body["suppressed"] as List<*>
        Assertions.assertEquals(1, suppressed.size)
        Assertions.assertEquals(APPLICATION_DETAIL, (suppressed[0] as Map<*, *>)["message"])
    }

    @Test
    fun constraintViolationProblemDoesNotLeakTracebackInOperatorDebugMode() {
        val body = problemBody("/operator-debug/violation")
        Assertions.assertEquals(ConstraintViolationThrowableProblem.TYPE_VALUE, body["type"])
        Assertions.assertEquals("Constraint Violation", body["title"])
        Assertions.assertEquals(400, body["status"])
        Assertions.assertEquals(listOf(mapOf("field" to "name", "message" to "must not be blank")), body["violations"])
        Assertions.assertFalse(body.containsKey("suppressed"))
    }

    private fun problemBody(path: String): Map<*, *> {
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
            return bodyOptional.get()
        } finally {
            Hooks.resetOnOperatorDebug()
        }
    }

    private fun assertValidationProblem(body: Map<*, *>) {
        Assertions.assertEquals("about:blank", body["type"])
        Assertions.assertEquals("Validation error", body["title"])
        Assertions.assertEquals(400, body["status"])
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

        @Get(uri = "/mono-with-suppressed", produces = [MediaType.APPLICATION_JSON_PROBLEM])
        fun monoWithSuppressedDebug(): Mono<String> =
            Mono.just("value")
                .map<String> {
                    val problem = validationProblem()
                    problem.addSuppressed(ApplicationException(APPLICATION_DETAIL))
                    throw problem
                }

        @Get(uri = "/violation", produces = [MediaType.APPLICATION_JSON_PROBLEM])
        fun violationDebug(): Mono<String> =
            Mono.just("value")
                .map<String> {
                    throw ConstraintViolationThrowableProblem(
                        HttpStatusType(HttpStatus.BAD_REQUEST),
                        listOf(Violation("name", "must not be blank"))
                    )
                }

        private fun validationProblem(): ThrowableProblem =
            Problem.builder()
                .withTitle("Validation error")
                .withStatus(HttpStatusType(HttpStatus.BAD_REQUEST))
                .build()
    }

    companion object {
        const val APPLICATION_DETAIL = "application detail"
    }
}

@Serdeable
@JsonIgnoreProperties("stackTrace", "localizedMessage", "cause", "suppressed")
class ApplicationException(message: String) : RuntimeException(message)
