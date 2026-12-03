/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package com.mrfatworm.zzzarchive

import android.app.Application
import com.mrfatworm.zzzarchive.push.AndroidPushTopicClient
import com.mrfatworm.zzzarchive.push.createRedeemCodesChannel
import di.initKoin
import feature.redeem.notification.PushTopicClient
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

class ZzzApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createRedeemCodesChannel(this)
        initKoin {
            androidContext(this@ZzzApplication)
            modules(module { single<PushTopicClient> { AndroidPushTopicClient() } })
        }
    }
}
