package com.solthariel.pawchan.settings

import com.solthariel.pawchan.BuildConfig
import com.solthariel.pawchan.update.UpdateConfiguration

/** Публичный SHA-256 сертификата официальных GitHub-релизов Pawchan (начиная с 0.1.49). */
internal const val OFFICIAL_RELEASE_SIGNER_SHA256 =
    "72ee17e4c5f8cd61a5dfcab7ac9936f787b3483b6c05d2f90b8f5da05288fd9c"

/** Anonymous updates only. A private feed is expected to fail without prompting for credentials. */
internal fun releaseUpdateConfiguration(): UpdateConfiguration =
    UpdateConfiguration(
        manifestUrl = BuildConfig.UPDATE_MANIFEST_URL,
        currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
        currentVersionName = BuildConfig.VERSION_NAME,
    )
