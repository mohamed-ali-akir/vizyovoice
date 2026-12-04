package dev.vizyovoice.remote.data

/** Result of a call to VizyoHub. Failures are values, never exceptions thrown to the UI. */
sealed interface ApiResult<out T> {
    data class Success<T>(
        val value: T,
    ) : ApiResult<T>

    data class Failure(
        val error: ApiError,
    ) : ApiResult<Nothing>
}

/**
 * Everything that can go wrong when talking to the projector.
 * [message] fields carry the server `ErrorDto.message`, already written in French.
 */
sealed interface ApiError {
    /** No answer in time, connection refused, Wi-Fi off… */
    data object Unreachable : ApiError

    /** The phone holds no pairing (forgotten in the meantime). */
    data object NotPaired : ApiError

    /** 401 on an authenticated route: the token is unknown, the pairing must be redone. */
    data object Unauthorized : ApiError

    /** 401 on the pairing route: wrong PIN. */
    data class InvalidPin(
        val message: String?,
    ) : ApiError

    /** 409 on the pairing route: pin_expired, no_pairing_in_progress, pairing_locked. */
    data class PairingConflict(
        val code: String?,
        val message: String?,
    ) : ApiError

    /** 403: the phone address is not on a private network. */
    data class Forbidden(
        val message: String?,
    ) : ApiError

    /** 422 with an `ErrorDto` (macro refused by the domain). */
    data class Rejected(
        val message: String?,
    ) : ApiError

    /** 404: unknown macro. */
    data class NotFound(
        val message: String?,
    ) : ApiError

    /** 429: more than 10 requests per second. */
    data object RateLimited : ApiError

    /** Any other status, or an unreadable body. */
    data class Unexpected(
        val status: Int?,
    ) : ApiError
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> =
    when (this) {
        is ApiResult.Success -> ApiResult.Success(transform(value))
        is ApiResult.Failure -> this
    }
