package de.dasuku.synocourier.network

import java.io.IOException

class NasException(
    message: String,
    val retryable: Boolean,
    cause: Throwable? = null,
    /** DSM-Fehlercode; dann ist [message] bereits eine vollständige, verständliche Meldung. */
    val code: Int? = null
) : IOException(message, cause)
