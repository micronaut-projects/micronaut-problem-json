import { Replaces, Requires } from "java:io.micronaut.context.annotation";
import { ErrorContext } from "java:io.micronaut.http.server.exceptions.response";
import { ProblemJsonErrorResponseBodyProvider } from "java:io.micronaut.problem";
import { ProblemConfiguration } from "java:io.micronaut.problem.conf";
import { UnsatisfiedRouteException } from "java:io.micronaut.web.router.exceptions";
import { Singleton } from "java:jakarta.inject";
import { FooException } from "./FooException";

@Requires({ property: "spec.name", value: "DataLeakageOverrideTest" })
//tag::clazz[]
@Replaces(ProblemJsonErrorResponseBodyProvider)
@Singleton
export class ProblemErrorResponseProcessorReplacement extends ProblemJsonErrorResponseBodyProvider {

    constructor(config: ProblemConfiguration) {
        super(config);
    }

    protected override includeErrorMessage(errorContext: ErrorContext): boolean {
        return errorContext.getRootCause()
            .map(cause => cause instanceof FooException || cause instanceof UnsatisfiedRouteException)
            .orElse(false);
    }
}
//end::clazz[]
