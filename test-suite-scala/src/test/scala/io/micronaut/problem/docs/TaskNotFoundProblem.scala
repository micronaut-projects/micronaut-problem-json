package io.micronaut.problem.docs

import io.micronaut.http.HttpStatus
import io.micronaut.problem.HttpStatusType
import org.zalando.problem.AbstractThrowableProblem

import java.net.URI

class TaskNotFoundProblem(taskId: Long)
    extends AbstractThrowableProblem(
      URI.create("https://example.org/not-found"),
      "Not found",
      HttpStatusType(HttpStatus.NOT_FOUND),
      s"Task '$taskId' not found"
    )
