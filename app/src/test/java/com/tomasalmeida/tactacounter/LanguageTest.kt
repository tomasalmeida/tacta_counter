package com.tomasalmeida.tactacounter

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LanguageTest {
    @Test
    fun textFollowsThePhoneLanguage() {
        mapOf(
            "en-rUS" to "Take photo",
            "es-rMX" to "Tomar foto",
            "pt-rBR" to "Tirar foto",
            "pt-rPT" to "Tirar foto",
            "fr-rFR" to "Take photo",
        ).forEach { (locale, expected) ->
            RuntimeEnvironment.setQualifiers(locale)
            assertEquals(locale, expected, RuntimeEnvironment.getApplication().getString(R.string.take_photo))
        }
    }
}
