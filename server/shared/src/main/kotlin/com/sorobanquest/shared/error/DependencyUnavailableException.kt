package com.sorobanquest.shared.error

class DependencyUnavailableException(
    message: String,
    cause: Throwable,
) : RuntimeException(message, cause)
