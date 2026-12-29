package echo.music.iad1tya.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePerformanceGovernorTierTest {
  @Test
  fun lowRamDeviceSelectsLowTierBudgets() {
    val state =
      DevicePerformanceGovernor.PerformanceState(
        isLowRamDevice = true,
        memoryClassMb = 192,
      )
    assertEquals(DevicePerformanceGovernor.PerformanceTier.LOW, state.tier)
    assertEquals(32L * 1024L * 1024L, state.coilMemoryCacheBytes)
    assertEquals(15_000, state.exoMinBufferMs)
    assertEquals(30_000, state.exoMaxBufferMs)
    assertEquals(0, state.exoBackBufferMs)
    assertEquals(2, state.maxConcurrentImageLoads)
    assertFalse(state.allowLiveBlur)
    assertFalse(state.allowShimmerAnimation)
    assertFalse(state.allowParticles)
    assertFalse(state.allowSharedElements)
  }

  @Test
  fun memoryPressureDropsHighEndDeviceToLowTier() {
    val state =
      DevicePerformanceGovernor.PerformanceState(
        isLowRamDevice = false,
        memoryClassMb = 512,
        isUnderMemoryPressure = true,
      )
    assertEquals(DevicePerformanceGovernor.PerformanceTier.LOW, state.tier)
    assertFalse(state.allowLiveBlur)
    assertFalse(state.allowCanvas)
  }

  @Test
  fun balancedDeviceScalesMidBudgets() {
    val state =
      DevicePerformanceGovernor.PerformanceState(
        isLowRamDevice = false,
        memoryClassMb = 256,
      )
    assertEquals(DevicePerformanceGovernor.PerformanceTier.BALANCED, state.tier)
    assertEquals(64L * 1024L * 1024L, state.coilMemoryCacheBytes)
    assertEquals(30_000, state.exoMinBufferMs)
    assertEquals(60_000, state.exoMaxBufferMs)
    assertEquals(4, state.maxConcurrentImageLoads)
    assertFalse(state.allowLiveBlur)
    assertTrue(state.allowShimmerAnimation)
    assertTrue(state.allowSharedElements)
  }

  @Test
  fun highRamDeviceAllowsFullBudgetsUnlessPowerSave() {
    val high = DevicePerformanceGovernor.PerformanceState(memoryClassMb = 512)
    assertEquals(DevicePerformanceGovernor.PerformanceTier.HIGH, high.tier)
    assertEquals(96L * 1024L * 1024L, high.coilMemoryCacheBytes)
    assertEquals(60_000, high.exoMinBufferMs)
    assertEquals(120_000, high.exoMaxBufferMs)
    assertTrue(high.allowLiveBlur)

    val powerSave = high.copy(isPowerSaveMode = true)
    assertEquals(DevicePerformanceGovernor.PerformanceTier.BALANCED, powerSave.tier)
    assertFalse(powerSave.allowLiveBlur)
    assertFalse(powerSave.allowShimmerAnimation)
  }
}
