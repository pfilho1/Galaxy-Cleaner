package br.com.galaxycleaner

import android.os.Environment
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowEnvironment

// Robolectric 4.14 does not implement the Android 15 all-files permission query.
// Replace only this OS boundary; use real temporary files and production UI/core.
@Implements(Environment::class)
class PermissionEnvironmentShadow : ShadowEnvironment() {
    companion object {
        var granted = false
        @JvmStatic @Implementation(minSdk = 30)
        fun isExternalStorageManager() = granted
    }
}
internal object StorageAccess {
    fun setGranted(granted: Boolean) { PermissionEnvironmentShadow.granted = granted }
}
