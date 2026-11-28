package de.dasuku.synocourier.network

import java.io.IOException

class NasException(
    message: String,
    val retryable: Boolean,
    cause: Throwable? = null
) : IOException(message, cause)
