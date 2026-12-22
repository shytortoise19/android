package com.zenflow.app.data.local

const val DATABASE_RECOVERY_NOTICE =
    "The encrypted database could not be opened. A copy of the previous file was kept in app storage, and a new empty database was created."

class DatabaseRecoveryException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Encryption and file-header failures are safe to quarantine. Migration and schema errors are not:
 * those files may still hold the user's journal and should stay in place.
 */
internal fun isRecoverableOpenFailure(error: Throwable): Boolean {
    val message = generateSequence(error) { it.cause }
        .joinToString("\n") { "${it.javaClass.name}: ${it.message.orEmpty()}" }
        .lowercase()
    if (
        message.contains("migration") ||
        message.contains("duplicate column") ||
        message.contains("no such table") ||
        message.contains("no such column")
    ) {
        return false
    }
    return message.contains("code 26") ||
        message.contains("not a database") ||
        message.contains("hmac") ||
        message.contains("encrypted") ||
        message.contains("code 11") ||
        message.contains("malformed")
}
