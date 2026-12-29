package io.micronaut.problem.docs

import io.micronaut.context.annotation.{Replaces, Requires}
import io.micronaut.http.server.exceptions.response.ErrorContext
import io.micronaut.problem.ProblemJsonErrorResponseBodyProvider
import io.micronaut.problem.conf.ProblemConfiguration
import io.micronaut.web.router.exceptions.UnsatisfiedRouteException
import jakarta.inject.Singleton

import scala.jdk.OptionConverters.*

@Requires(property = "spec.name", value = "DataLeakageOverrideTest")
//tag::clazz[]
@Replaces(classOf[ProblemJsonErrorResponseBodyProvider])
@Singleton
class ProblemErrorResponseProcessorReplacement(config: ProblemConfiguration)
    extends ProblemJsonErrorResponseBodyProvider(config):

  override protected def includeErrorMessage(errorContext: ErrorContext): Boolean =
    errorContext.getRootCause.toScala.exists:
      case _: FooException | _: UnsatisfiedRouteException => true
      case _                                              => false
//end::clazz[]
