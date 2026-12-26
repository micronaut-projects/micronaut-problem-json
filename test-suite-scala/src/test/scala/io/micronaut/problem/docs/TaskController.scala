package io.micronaut.problem.docs

import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.{Controller, Get, PathVariable, Status}

@Controller("/task")
class TaskController:

  @Get("/{taskId}")
  @Status(HttpStatus.OK)
  def index(@PathVariable taskId: Long): Unit =
    throw TaskNotFoundProblem(taskId)
