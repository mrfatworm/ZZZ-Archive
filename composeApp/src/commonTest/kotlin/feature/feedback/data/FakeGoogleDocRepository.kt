/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.feedback.data

class FakeGoogleDocRepository : GoogleDocRepository {
    private var isError = false

    /** `issueType` to `issueDesc` of every successful submission, in order. */
    val submissions = mutableListOf<Pair<String, String>>()

    fun setError(isError: Boolean) {
        this.isError = isError
    }

    override suspend fun submitFeedbackForm(
        issueType: String,
        language: String,
        issueDesc: String,
        email: String,
        appVersion: String,
        deviceName: String,
        operatingSystem: String
    ): Result<Unit> = if (isError) {
        Result.failure(Exception("Fake Error"))
    } else {
        submissions += issueType to issueDesc
        Result.success(Unit)
    }
}
