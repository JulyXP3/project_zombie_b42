package modcore.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 残骸判定边界: ESP 载具信息、载具雷达与小地图载具层共用。
 * 判据与游戏 isBurnt/isSmashed 同口径 (脚本名含 Burnt/Smashed, 大小写不敏感)。
 */
class VehicleWreckRuleTest {

    @Test
    void realWreckScriptsAreSkipped() {
        assertTrue(modcore.utils.VehicleUtils.isWreckScript("Base.VanBurnt"));
        assertTrue(modcore.utils.VehicleUtils.isWreckScript("Base.PickupBurnt"));
        assertTrue(modcore.utils.VehicleUtils.isWreckScript("Base.CarLuxurySmashedRear"));
        assertTrue(modcore.utils.VehicleUtils.isWreckScript("Base.ModernCarSmashedFront"));
    }

    @Test
    void normalVehiclesAreNeverTreatedAsWrecks() {
        // 截图里那台军卡一类: 正常脚本, 必须画马力/极速
        assertFalse(modcore.utils.VehicleUtils.isWreckScript("Base.Van"));
        assertFalse(modcore.utils.VehicleUtils.isWreckScript("Base.PickUpVan"));
        assertFalse(modcore.utils.VehicleUtils.isWreckScript("Base.VanRadio"));
        assertFalse(modcore.utils.VehicleUtils.isWreckScript("Base.SUV"));
        assertFalse(modcore.utils.VehicleUtils.isWreckScript("Base.TrailerM1082"));
    }

    @Test
    void missingScriptNameIsNotAWreck() {
        assertFalse(modcore.utils.VehicleUtils.isWreckScript(null));
        assertFalse(modcore.utils.VehicleUtils.isWreckScript(""));
    }

    @Test
    void caseDifferenceDoesNotHideARealVehicle() {
        assertTrue(modcore.utils.VehicleUtils.isWreckScript("Base.vanBURNT"));
    }
}
