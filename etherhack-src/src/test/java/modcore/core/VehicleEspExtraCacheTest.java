package modcore.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ESP 附加行的缓存比对: 油/电/引擎三项都可能缺失 (无油箱、无电瓶、无引擎),
 * 比对必须能接受 null, 否则下一帧拆箱即抛空指针, 整趟载具遍历被中断。
 */
class VehicleEspExtraCacheTest {

    @Test
    void aMissingFuelTankDoesNotThrowOnTheNextFrame() {
        // 旧值与新值都是"无油箱": 不抛异常, 且判定为没变化
        assertFalse(CoreAPI.extraLineChanged(null, null, null, null, "a", "b", "c", null, null, null, null, "a", "b", "c"));
        // 单个缺失字段混在有效值里也不抛
        assertFalse(CoreAPI.extraLineChanged(null, null, 1000, null, "a", "b", "c", null, null, 1000, null, "a", "b", "c"));
    }

    @Test
    void unchangedValuesReuseTheCachedLine() {
        assertFalse(CoreAPI.extraLineChanged(62.0f, 800, 1000, 47, "a", "b", "c", 62.0f, 800, 1000, 47, "a", "b", "c"));
    }

    @Test
    void aMissingFuelTankIsStillUnchangedWhenNothingElseMoved() {
        assertFalse(CoreAPI.extraLineChanged(null, 800, 1000, 47, "a", "b", "c", null, 800, 1000, 47, "a", "b", "c"));
    }

    @Test
    void fuelAppearingLaterInvalidatesTheCachedLine() {
        assertTrue(CoreAPI.extraLineChanged(null, 800, 1000, 47, "a", "b", "c", 10.0f, 800, 1000, 47, "a", "b", "c"));
        assertTrue(CoreAPI.extraLineChanged(10.0f, 800, 1000, 47, "a", "b", "c", null, 800, 1000, 47, "a", "b", "c"));
    }

    @Test
    void anUncachedVehicleAlwaysRebuilds() {
        assertTrue(CoreAPI.extraLineChanged(null, 800, 1000, 47, "a", "b", "c", 1.0f, 800, 1000, 47, "a", "b", "c"));
    }
}
