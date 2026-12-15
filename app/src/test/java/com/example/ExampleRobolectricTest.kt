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
    assertEquals("+256732884216", PhoneLoginHelper.toE164Phone("0732884216"))
    assertEquals("+256732884216", PhoneLoginHelper.toE164Phone("0732 884 216"))
    assertEquals("+256732884216", PhoneLoginHelper.toE164Phone("+256732884216"))
    assertEquals("+15550102030", PhoneLoginHelper.toE164Phone("+1 555 010 2030"))
    assertTrue(PhoneLoginHelper.isValidE164Phone(PhoneLoginHelper.toE164Phone("0732884216")))
    assertFalse(PhoneLoginHelper.isValidE164Phone("+12"))
  }

  @Test
  fun `vip phone matcher and owner check recognize 0732884216`() {
    assertTrue(PhoneLoginHelper.isVipPhoneNumber("0732884216"))
    assertTrue(PhoneLoginHelper.isVipPhoneNumber("+256732884216"))
    assertFalse(PhoneLoginHelper.isVipPhoneNumber("0712345678"))
    assertTrue(VibeReelRepository.isVipUgxOwner("+256732884216", null))
    assertTrue(VibeReelRepository.isVipUgxOwner("0732884216", null))
    assertTrue(VibeReelRepository.isVipUgxOwner(null, "elijahnabimanya80@gmail.com"))
    assertFalse(VibeReelRepository.isVipUgxOwner("+256712345678", "other@example.com"))
  }

  @Test
  fun `country currency resolution and formatting work across countries`() {
    assertEquals("UGX", com.example.data.model.CountryCurrencyHelper.resolveFromPhone("0732884216").currencyCode)
    assertEquals("KES", com.example.data.model.CountryCurrencyHelper.resolveFromPhone("+254712345678").currencyCode)
    assertEquals("NGN", com.example.data.model.CountryCurrencyHelper.resolveFromPhone("+2348012345678").currencyCode)
    assertEquals("GBP", com.example.data.model.CountryCurrencyHelper.resolveFromPhone("+447700900123").currencyCode)
    assertEquals("USD", com.example.data.model.CountryCurrencyHelper.resolveFromPhone("+15550102030").currencyCode)
    assertEquals("UGX 500,000,000", formatWalletAmount(500_000_000.0, "UGX"))
    assertEquals("KSh 12,500", formatWalletAmount(12_500.0, "KES"))
    assertEquals("$10,000.00", formatWalletAmount(10_000.0, "USD"))
  }
}
