package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.PhoneLoginHelper
import com.example.data.repository.VibeReelRepository
import com.example.ui.components.formatWalletAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Elijah", appName)
  }

  @Test
  fun `phone normalization maps Uganda local numbers to E164`() {
    assertEquals("+256732884316", PhoneLoginHelper.toE164Phone("0732884316"))
    assertEquals("+256732884316", PhoneLoginHelper.toE164Phone("0732 884 316"))
    assertEquals("+256732884316", PhoneLoginHelper.toE164Phone("+256732884316"))
    assertEquals("+15550102030", PhoneLoginHelper.toE164Phone("+1 555 010 2030"))
    assertTrue(PhoneLoginHelper.isValidE164Phone(PhoneLoginHelper.toE164Phone("0732884316")))
    assertFalse(PhoneLoginHelper.isValidE164Phone("+12"))
  }

  @Test
  fun `vip phone matcher and owner check recognize 0732884316`() {
    assertTrue(PhoneLoginHelper.isVipPhoneNumber("0732884316"))
    assertTrue(PhoneLoginHelper.isVipPhoneNumber("+256732884316"))
    assertFalse(PhoneLoginHelper.isVipPhoneNumber("0712345678"))
    assertTrue(VibeReelRepository.isVipUgxOwner("+256732884316", null))
    assertTrue(VibeReelRepository.isVipUgxOwner("0732884316", null))
    assertTrue(VibeReelRepository.isVipUgxOwner(null, "elijahnabimanya80@gmail.com"))
    assertFalse(VibeReelRepository.isVipUgxOwner("+256712345678", "other@example.com"))
  }

  @Test
  fun `formatWalletAmount formats UGX and USD accurately`() {
    assertEquals("UGX 500,000,000", formatWalletAmount(500_000_000.0, "UGX"))
    assertEquals("$10,000.00", formatWalletAmount(10_000.0, "USD"))
  }
}
