import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest, HttpStatus } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Map as JavaMap } from "java:java.util";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { failure } from "./problems";

@Property({ name: "spec.name", value: "OutOfStockTest" })
@MicronautTest
export class OutOfStockTest {

    @Inject
    @Client("/")
    private client!: HttpClient;

    @Test
    async customProblemIsRendered(): Promise<void> {
        const e = await failure(this.client, HttpRequest.GET("/product"));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        Assertions.assertEquals("application/problem+json", e.getResponse().getContentType().get().toString());

        const body = e.getResponse().getBody(JavaMap).get();
        Assertions.assertEquals(5, body.size());
        Assertions.assertEquals(400, body.get("status"));
        Assertions.assertEquals("Out of Stock", body.get("title"));
        Assertions.assertEquals("Item B00027Y5QG is no longer available", body.get("detail"));
        Assertions.assertEquals("https://example.org/out-of-stock", body.get("type"));
        Assertions.assertEquals("B00027Y5QG", body.get("parameters").get("product"));
    }
}
