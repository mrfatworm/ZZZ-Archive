/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.domain

import feature.feedback.data.GoogleDocRepository
import feature.feedback.model.feedbackIssueTypes
import feature.setting.domain.AppInfoUseCase
import feature.setting.domain.LanguageUseCase
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.incorrect_content
import zzzarchive.composeapp.generated.resources.suggestion

/**
 * Sends redeem-code reports through the existing feedback Google Form, so they land in the same
 * sheet as every other piece of feedback without a backend of their own. Each report starts with
 * a fixed tag ([INVALID_PREFIX], [NEW_PREFIX]) that the sheet can be filtered on.
 */
class ReportRedeemCodeUseCase(
    private val googleDocRepository: GoogleDocRepository,
    private val appInfoUseCase: AppInfoUseCase,
    private val languageUseCase: LanguageUseCase
) {
    suspend fun reportInvalid(codes: List<String>): Result<Unit> =
        submit(Res.string.incorrect_content, "$INVALID_PREFIX ${codes.joinToString(", ")}")

    suspend fun reportNew(
        code: String,
        note: String
    ): Result<Unit> = submit(
        Res.string.suggestion,
        if (note.isBlank()) "$NEW_PREFIX $code" else "$NEW_PREFIX $code｜${note.trim()}"
    )

    private suspend fun submit(
        issueType: StringResource,
        content: String
    ): Result<Unit> = googleDocRepository.submitFeedbackForm(
        // The form's issue-type question only takes the values the feedback screen sends, so
        // reuse those rather than invent an option the form might reject.
        issueType = feedbackIssueTypes.first { it.localStringRes == issueType }.chtString,
        language = languageUseCase.getLanguage().first().code,
        issueDesc = content,
        email = "",
        appVersion = appInfoUseCase.getAppVersion(),
        deviceName = appInfoUseCase.getDeviceInfo(),
        operatingSystem = appInfoUseCase.getDeviceOs()
    )

    companion object {
        const val INVALID_PREFIX = "[兌換碼無效]"
        const val NEW_PREFIX = "[新兌換碼]"
    }
}
