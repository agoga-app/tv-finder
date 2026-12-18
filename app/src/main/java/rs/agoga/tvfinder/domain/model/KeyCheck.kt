package rs.agoga.tvfinder.domain.model

/** Ishod dugmeta „Check“ na ekranu Keys (5.6; priče 2.1 i 2.3). Nikad ne nosi ključ ni poruku izuzetka. */
enum class KeyCheckResult {
    OK, REJECTED, NOT_SET, NETWORK, SERVICE, LIMIT_OFF, LIMIT_REACHED;

    companion object {
        fun from(result: AppResult<Unit>): KeyCheckResult = when (result) {
            is AppResult.Ok -> OK
            is AppResult.Err -> when (result.error) {
                is AppError.KeyRejected -> REJECTED
                is AppError.KeyMissing -> NOT_SET
                AppError.NoNetwork, is AppError.Timeout -> NETWORK
                AppError.LimitOff -> LIMIT_OFF
                AppError.SpendLimitReached -> LIMIT_REACHED
                is AppError.RateLimited, is AppError.ServiceDown, is AppError.BadResponse -> SERVICE
            }
        }
    }
}
