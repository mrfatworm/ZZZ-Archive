/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.banner.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Only what a banner cannot be shown without is required. Everything else has a default, so a
 * field dropped from the asset JSON does not stop installed versions from reading the file.
 */
@Serializable
data class BannerResponse(
    @SerialName("banner_id")
    val id: Int,
    val title: String,
    val url: String = "",
    @SerialName("url_desc")
    val urlDesc: String = "",
    val route: String = "",
    @SerialName("route_desc")
    val routeDesc: String = "",
    val level: String = "",
    val ignorable: Boolean = true
) {
    fun getBannerLevel(): BannerLevel = when (level) {
        "warning" -> BannerLevel.Warning
        "alert" -> BannerLevel.Alert
        else -> BannerLevel.Normal
    }
}

enum class BannerLevel {
    Normal,
    Warning,
    Alert
}

@Suppress("ktlint:standard:max-line-length")
val stubBannerResponse =
    BannerResponse(
        id = 2,
        title = "The app is still under development. If you encounter any issues, please feel free to report them to us.",
        url = "https://github.com/mrfatworm/ZZZ-Archive",
        urlDesc = "View on GitHub",
        route = "feedback",
        routeDesc = "Setting > Feedback",
        level = "warning",
        ignorable = true
    )
