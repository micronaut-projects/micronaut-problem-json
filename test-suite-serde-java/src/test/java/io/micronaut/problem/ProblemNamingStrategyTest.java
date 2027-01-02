package io.micronaut.problem;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.annotation.AnnotatedElement;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.client.BlockingHttpClient;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.serde.annotation.Serdeable;
import io.micronaut.serde.config.naming.PropertyNamingStrategy;
import io.micronaut.serde.config.naming.SnakeCaseStrategy;
import jakarta.inject.Singleton;
import org.junit.jupiter.api.Test;
import org.zalando.problem.AbstractThrowableProblem;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Naming strategies and names that problem types declare themselves, which Serde resolves at build time.
 */
class ProblemNamingStrategyTest {

    private static final String SPEC_NAME = "ProblemNamingStrategyTest";

    @Test
    void stackTraceIsNotRenderedForATypeWithABuildTimeNamingStrategy() {
        assertEquals(Set.of("type", "title", "status", "detail", "task_name"),
            problem("/snake-case", null).keySet());
    }

    @Test
    void stackTraceIsNotRenderedForATypeWithACustomNamingStrategy() {
        assertEquals(Set.of("type", "title", "status", "detail", "x-taskName"),
            problem("/custom-strategy", null).keySet());
    }

    @Test
    void aNameGivenToAStandardPropertyIsStillRendered() {
        for (String strategy : new String[] {null, "SNAKE_CASE"}) {
            Map<?, ?> body = problem("/renamed-title", strategy);
            assertEquals(Set.of("type", "title", "heading", "status", "detail"), body.keySet());
            assertEquals("Not found", body.get("heading"));
        }
    }

    private static Map<?, ?> problem(String path, String strategy) {
        Map<String, Object> configuration = new HashMap<>(Map.of("spec.name", SPEC_NAME));
        if (strategy != null) {
            configuration.put("micronaut.serde.property-naming-strategy", strategy);
        }
        try (EmbeddedServer server = ApplicationContext.run(EmbeddedServer.class, configuration);
             HttpClient httpClient = server.getApplicationContext().createBean(HttpClient.class, server.getURL())) {
            BlockingHttpClient client = httpClient.toBlocking();
            HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> client.exchange("/naming" + path, String.class, String.class));
            return e.getResponse().getBody(Map.class).orElseThrow();
        }
    }

    @Requires(property = "spec.name", value = SPEC_NAME)
    @Controller("/naming")
    static class NamingController {

        @Get("/snake-case")
        String snakeCase() {
            throw new SnakeCaseProblem("laundry");
        }

        @Get("/custom-strategy")
        String customStrategy() {
            throw new CustomStrategyProblem("laundry");
        }

        @Get("/renamed-title")
        String renamedTitle() {
            throw new RenamedTitleProblem();
        }
    }

    abstract static class NotFoundProblem extends AbstractThrowableProblem {
        NotFoundProblem() {
            super(URI.create("https://example.org/not-found"), "Not found", new HttpStatusType(HttpStatus.NOT_FOUND), "No such task");
        }
    }

    @Serdeable(naming = SnakeCaseStrategy.class)
    static class SnakeCaseProblem extends NotFoundProblem {
        private final String taskName;

        SnakeCaseProblem(String taskName) {
            this.taskName = taskName;
        }

        public String getTaskName() {
            return taskName;
        }
    }

    @Serdeable(naming = PrefixStrategy.class)
    static class CustomStrategyProblem extends NotFoundProblem {
        private final String taskName;

        CustomStrategyProblem(String taskName) {
            this.taskName = taskName;
        }

        public String getTaskName() {
            return taskName;
        }
    }

    @Serdeable
    static class RenamedTitleProblem extends NotFoundProblem {
        @Override
        @JsonProperty("heading")
        public String getTitle() {
            return super.getTitle();
        }
    }

    @Singleton
    static class PrefixStrategy implements PropertyNamingStrategy {
        @Override
        public String translate(AnnotatedElement element) {
            return "x-" + element.getName();
        }
    }
}
