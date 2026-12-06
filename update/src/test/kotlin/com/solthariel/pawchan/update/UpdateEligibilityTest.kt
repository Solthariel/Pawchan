package com.solthariel.pawchan.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class UpdateEligibilityTest {
    @Test fun officialSignerOutsideStoreClientsAllowsSelfUpdate() {
        assertTrue(isSelfUpdateAllowed(setOf(OFFICIAL), emptySet(), OFFICIAL))
        assertTrue(
            isSelfUpdateAllowed(
                setOf(OFFICIAL),
                setOf("com.android.packageinstaller", "com.android.shell"),
                OFFICIAL.uppercase(Locale.ROOT).chunked(2).joinToString(":"),
            ),
        )
    }

    @Test fun differentOrExtraSignerDisablesSelfUpdate() {
        assertFalse(isSelfUpdateAllowed(setOf(OTHER), emptySet(), OFFICIAL))
        assertFalse(isSelfUpdateAllowed(setOf(OFFICIAL, OTHER), emptySet(), OFFICIAL))
        assertFalse(isSelfUpdateAllowed(emptySet(), emptySet(), OFFICIAL))
        assertFalse(isSelfUpdateAllowed(setOf(OFFICIAL), emptySet(), ""))
        assertFalse(isSelfUpdateAllowed(setOf(OFFICIAL), emptySet(), "not-a-sha256"))
    }

    @Test fun fdroidStoreClientsDisableSelfUpdateEvenWithOfficialSigner() {
        val clients =
            listOf(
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
        clients.forEach { installer ->
            assertFalse(installer, isSelfUpdateAllowed(setOf(OFFICIAL), setOf(installer), OFFICIAL))
            val upper = installer.uppercase(Locale.ROOT)
            assertFalse(upper, isSelfUpdateAllowed(setOf(OFFICIAL), setOf(upper), OFFICIAL))
        }
    }

    private companion object {
        const val OFFICIAL = "72ee17e4c5f8cd61a5dfcab7ac9936f787b3483b6c05d2f90b8f5da05288fd9c"
        const val OTHER = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    }
}
