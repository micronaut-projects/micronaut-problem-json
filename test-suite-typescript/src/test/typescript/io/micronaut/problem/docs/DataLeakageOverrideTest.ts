import { Property, Requires } from "java:io.micronaut.context.annotation";
import { HttpRequest, HttpStatus } from "java:io.micronaut.http";
import { Controller, Get } from "java:io.micronaut.http.annotation";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Map as JavaMap } from "java:java.util";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { FooException } from "./FooException";
import { failure } from "./problems";

@Requires({ property: "spec.name", value: "DataLeakageOverrideTest" })
@Controller("/foo")
export class FooController {

    @Get
    doSomething(): void {
        throw new FooException("foo data");
    }
}

@Property({ name: "spec.name", value: "DataLeakageOverrideTest" })
@MicronautTest
export class DataLeakageOverrideTest {

    @Inject
    @Client("/")
    private client!: HttpClient;

    @Test
    async replacedProviderIncludesTheErrorMessageAsDetail(): Promise<void> {
        const e = await failure(this.client, HttpRequest.GET("/foo"));
        Assertions.assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, e.getStatus());

        const body = e.getResponse().getBody(JavaMap).get();
        Assertions.assertEquals(3, body.size());
        Assertions.assertEquals(500, body.get("status"));
        Assertions.assertEquals("about:blank", body.get("type"));
        Assertions.assertEquals("Internal Server Error: foo data", body.get("detail"));
    }
}
