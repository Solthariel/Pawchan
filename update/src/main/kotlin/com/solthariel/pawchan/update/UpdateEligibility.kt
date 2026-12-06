package com.solthariel.pawchan.update

import android.content.Context
import android.content.pm.PackageManager
import java.util.Locale

/**
 * Встроенный обновлятор включается только в сборке, подписанной официальным ключом автора и
 * установленной не через клиент F-Droid. В сборках F-Droid (со своим ключом или воспроизводимых)
 * кнопка обновления скрывается, чтобы обновлениями управлял сам каталог.
 */
public fun isSelfUpdateAvailable(
    context: Context,
    officialSignerSha256: String,
): Boolean {
    val signers = readInstalledSigners(context) ?: return false
    return isSelfUpdateAllowed(signers, readInstallSourcePackages(context), officialSignerSha256)
}

internal fun isSelfUpdateAllowed(
    installedSigners: Set<String>,
    installerPackages: Set<String>,
    officialSignerSha256: String,
): Boolean {
    val expected = normalizeHash(officialSignerSha256)
    val official = SHA_256_PATTERN.matches(expected) && installedSigners == setOf(expected)
    return official && installerPackages.none { it.lowercase(Locale.ROOT) in STORE_MANAGED_INSTALLERS }
}

/** Null when the installed package cannot be inspected: the updater then stays hidden. */
private fun readInstalledSigners(context: Context): Set<String>? =
    try {
        UpdateVerifier(context).installedSigners()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: IllegalStateException) {
        null
    } catch (_: ReflectiveOperationException) {
        null
    }

private fun readInstallSourcePackages(context: Context): Set<String> =
    try {
        val source = context.packageManager.getInstallSourceInfo(context.packageName)
        listOfNotNull(
            source.installingPackageName,
            source.initiatingPackageName,
            source.originatingPackageName,
        ).mapTo(mutableSetOf()) { it.lowercase(Locale.ROOT) }
    } catch (_: PackageManager.NameNotFoundException) {
        emptySet()
    }

private val STORE_MANAGED_INSTALLERS =
    setOf(
        "org.fdroid.fdroid",
        "org.fdroid.basic",
        "org.fdroid.fdroid.privileged",
        "com.looker.droidify",
        "com.machiav3lli.fdroid",
        "com.machiav3lli.fdroid.neo",
        "in.sunilpaulmathew.izzyondroid",
        "nya.kitsunyan.foxydroid",
        "org.gdroid.gdroid",
        "com.aurora.adroid",
    )
