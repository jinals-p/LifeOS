package com.lifeos.domain.model

/** A local persistence operation failed. The underlying database exception is retained as the cause. */
class LocalDataException(message: String, cause: Throwable) : RuntimeException(message, cause)
