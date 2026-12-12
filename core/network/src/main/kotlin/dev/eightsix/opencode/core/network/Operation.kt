package dev.eightsix.opencode.core.network

/** Marks an [OpenCodeApi] member as the implementation of one openapi `operationId` (11 §2.5). */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Operation(
    val id: String,
)
