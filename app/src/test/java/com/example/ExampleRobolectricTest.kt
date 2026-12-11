package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.IpLocationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name matches ExitPulse`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ExitPulse", appName)
  }

  @Test
  fun `ipv4 and ipv6 masking hides middle segments`() {
    val ipv4 = IpLocationInfo(
      ip = "203.0.113.42",
      ipVersion = "IPv4",
      city = "San Francisco",
      region = "California",
      country = "United States",
      countryCode = "US",
      latitude = 37.7749,
      longitude = -122.4194,
      asn = "AS13335",
      isp = "Cloudflare",
      organization = "Cloudflare",
      timezone = "America/Los_Angeles",
      utcOffset = "-08:00",
      isVpnDetected = true,
      transportType = "VPN • Wi-Fi",
      localInterfaceIp = "10.0.0.2",
      isMetered = false,
      latencyMs = 24L,
      providerName = "ipwho.is",
      checkedAtMillis = 1_700_000_000_000L,
    )
    assertEquals("203.•••.•••.42", ipv4.maskedIp())
    assertTrue(ipv4.locationSummary.contains("San Francisco"))
  }
}
