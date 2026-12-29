import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest, HttpStatus } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Map as JavaMap } from "java:java.util";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { failure } from "./problems";

@Property({ name: "spec.name", value: "TaskNotFoundProblemSpec" })
@MicronautTest
export class TaskNotFoundProblemTest {

    @Inject
    @Client("/")
    private client!: HttpClient;

    @Test
    async customProblemIsRendered(): Promise<void> {
        const e = await failure(this.client, HttpRequest.GET("/task/3"));
        Assertions.assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        Assertions.assertEquals("application/problem+json", e.getResponse().getContentType().get().toString());

        const body = e.getResponse().getBody(JavaMap).get();
        Assertions.assertEquals(4, body.size());
        Assertions.assertEquals(404, body.get("status"));
        Assertions.assertEquals("Not found", body.get("title"));
        Assertions.assertEquals("Task '3' not found", body.get("detail"));
        Assertions.assertEquals("https://example.org/not-found", body.get("type"));
    }
}
