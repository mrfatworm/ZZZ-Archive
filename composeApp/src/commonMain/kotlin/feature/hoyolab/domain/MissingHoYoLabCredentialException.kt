/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.domain

/**
 * The session cookies of an account are gone from the platform key store, or the account row
 * itself is, so the account can only be recovered by linking it again.
 */
class MissingHoYoLabCredentialException(uid: Int) : Exception("No HoYoLab credential stored for account $uid")
