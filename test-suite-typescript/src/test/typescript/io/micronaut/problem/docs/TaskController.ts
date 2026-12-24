import { HttpStatus } from "java:io.micronaut.http";
import { Controller, Get, PathVariable, Status } from "java:io.micronaut.http.annotation";
import type { long } from "micronaut";
import { taskNotFoundProblem } from "./TaskNotFoundProblem";

@Controller("/task")
export class TaskController {

    @Get("/{taskId}")
    @Status(HttpStatus.OK)
    index(@PathVariable taskId: long): void {
        throw taskNotFoundProblem(taskId);
    }
}
