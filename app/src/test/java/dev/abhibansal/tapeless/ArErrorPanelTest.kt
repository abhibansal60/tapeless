package dev.abhibansal.tapeless

import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.FatalException
import com.google.ar.core.exceptions.UnavailableApkTooOldException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException
import org.junit.Assert.assertEquals
import org.junit.Test

class ArErrorPanelTest {
    // Audit L3: "The camera is in use by another app" had no button, so in split screen it stuck until a tab switch.
    @Test fun aBusyCameraOffersTryAgain() {
        assertEquals(ArErrorPanel(R.string.camera_busy, Retry.RESUME), arErrorPanel(CameraNotAvailableException()))
    }

    @Test fun aDeclinedOrOldArCoreAsksForTheInstallAgain() {
        assertEquals(Retry.INSTALL, arErrorPanel(UnavailableUserDeclinedInstallationException()).retry)
        assertEquals(Retry.INSTALL, arErrorPanel(UnavailableApkTooOldException()).retry)
    }

    @Test fun nothingToRetryOnAnUnsupportedPhoneOrAnUnknownError() {
        assertEquals(ArErrorPanel(R.string.ar_unsupported, Retry.NONE), arErrorPanel(UnavailableDeviceNotCompatibleException()))
        assertEquals(ArErrorPanel(R.string.ar_error, Retry.NONE), arErrorPanel(FatalException()))
    }
}
