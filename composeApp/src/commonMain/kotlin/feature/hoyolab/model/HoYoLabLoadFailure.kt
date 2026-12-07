/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.model

import feature.hoyolab.domain.MissingHoYoLabCredentialException

/** Why a HoYoLab screen has nothing to show, as far as what the user can do about it goes. */
enum class HoYoLabLoadFailure {
    /** A request that may well succeed if sent again. */
    Retryable,

    /** The account or its credential is gone: only linking it again helps, retrying never will. */
    RelinkRequired
}

fun Throwable.toHoYoLabLoadFailure(): HoYoLabLoadFailure = if (this is MissingHoYoLabCredentialException) {
    HoYoLabLoadFailure.RelinkRequired
} else {
    HoYoLabLoadFailure.Retryable
}
