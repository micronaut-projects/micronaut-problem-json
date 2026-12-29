import { HttpStatus } from "java:io.micronaut.http";
import { Controller, Get, Status } from "java:io.micronaut.http.annotation";
import { HttpStatusType } from "java:io.micronaut.problem";
import { URI } from "java:java.net";
import { Problem } from "java:org.zalando.problem";

@Controller("/product")
export class ProductController {

    @Get
    @Status(HttpStatus.OK)
    index(): void {
        throw Problem.builder()
            .withType(URI.create("https://example.org/out-of-stock"))
            .withTitle("Out of Stock")
            .withStatus(new HttpStatusType(HttpStatus.BAD_REQUEST))
            .withDetail("Item B00027Y5QG is no longer available")
            .with("product", "B00027Y5QG")
            .build();
    }
}
