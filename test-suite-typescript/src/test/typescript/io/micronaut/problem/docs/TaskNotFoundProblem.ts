import { HttpStatus } from "java:io.micronaut.http";
import { HttpStatusType } from "java:io.micronaut.problem";
import { URI } from "java:java.net";
import { Problem, ThrowableProblem } from "java:org.zalando.problem";
import type { long } from "micronaut";

const TYPE = URI.create("https://example.org/not-found");

export function taskNotFoundProblem(taskId: long): ThrowableProblem {
    return Problem.builder()
        .withType(TYPE)
        .withTitle("Not found")
        .withStatus(new HttpStatusType(HttpStatus.NOT_FOUND))
        .withDetail(`Task '${taskId}' not found`)
        .build();
}
