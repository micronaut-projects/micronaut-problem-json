import { Argument } from "java:io.micronaut.core.type";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { HttpClientResponseException } from "java:io.micronaut.http.client.exceptions";
import { Map as JavaMap } from "java:java.util";
import { String as JavaString } from "java:java.lang";
import { Assertions } from "java:org.junit.jupiter.api";

/** Sends a request that has to fail, and returns the error response as the exception that carries it. */
export async function failure(client: HttpClient, request: HttpRequest<any>): Promise<HttpClientResponseException> {
    try {
        await client.exchange(request, Argument.of(JavaString), Argument.of(JavaMap));
    } catch (e) {
        if (e instanceof HttpClientResponseException) {
            return e;
        }
        throw e;
    }
    return Assertions.fail("The request should have failed");
}
