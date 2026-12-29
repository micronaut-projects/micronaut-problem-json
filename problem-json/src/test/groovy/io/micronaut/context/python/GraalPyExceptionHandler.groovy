package io.micronaut.context.python

/**
 * Stands in for the class of Micronaut Core, which is internal and not on the classpath of these tests: only the name
 * of {@link PythonCallSite} matters.
 */
class GraalPyExceptionHandler {

    static class PythonCallSite extends RuntimeException {
        PythonCallSite() {
            super('Python call site')
        }
    }
}
