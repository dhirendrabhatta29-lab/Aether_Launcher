package com.freelauncher.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Aether", appName)
  }

  @Test
  fun `launch MainActivity without crashing`() {
    org.robolectric.Robolectric.buildActivity(MainActivity::class.java).use { controller ->
      controller.setup()
      val activity = controller.get()
      val vm = androidx.lifecycle.ViewModelProvider(activity)[com.freelauncher.app.ui.viewmodel.LauncherViewModel::class.java]
      val looperShadow = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      looperShadow.idleFor(java.time.Duration.ofMillis(50))
      vm.completeOnboarding()
      looperShadow.idleFor(java.time.Duration.ofMillis(50))
      for (screen in com.freelauncher.app.ui.viewmodel.LauncherScreen.entries) {
        vm.navigateTo(screen)
        looperShadow.idleFor(java.time.Duration.ofMillis(50))
      }
      vm.setSettingsSheetVisible(true)
      looperShadow.idleFor(java.time.Duration.ofMillis(50))
      vm.setWallpaperPickerVisible(true)
      looperShadow.idleFor(java.time.Duration.ofMillis(50))
      vm.setScribbleTunerSheetVisible(true)
      looperShadow.idleFor(java.time.Duration.ofMillis(50))
      vm.setPageManagerSheetVisible(true)
      looperShadow.idleFor(java.time.Duration.ofMillis(50))
    }
  }
}
