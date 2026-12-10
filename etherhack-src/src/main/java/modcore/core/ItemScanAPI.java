package modcore.core;

import modcore.radar.GameItemScanWorld;
import modcore.radar.ItemScanBridge;
import modcore.radar.ItemScanRuntime;
import se.krka.kahlua.integration.annotations.LuaMethod;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.LuaManager;

/** Lua-facing batch entry points; no ASM types or manual environment writes. */
public final class ItemScanAPI {
    private ItemScanAPI() {}
    private static final class Holder {
        static final GameItemScanWorld WORLD=new GameItemScanWorld();
        static final ItemScanBridge BRIDGE=new ItemScanBridge(WORLD,System::nanoTime,()->LuaManager.platform.newTable());
    }
    @LuaMethod(name="furnitureTrackingAvailable",global=true)
    public static boolean furnitureAvailable(){return Holder.WORLD.furnitureAllowed();}
    @LuaMethod(name="furnitureCatalogStep",global=true)
    public static KahluaTable furnitureCatalogStep(){return Holder.WORLD.furnitureCatalog(()->LuaManager.platform.newTable());}
    @LuaMethod(name="furnitureScanBegin",global=true)
    public static double beginFurniture(KahluaTable targets,String mode,int radius,KahluaTable dirty,int patrolCells,int layerMode){
        return Holder.BRIDGE.begin(targets,mode,radius,dirty,patrolCells,layerMode,ItemScanRuntime.Source.FURNITURE);
    }
    @LuaMethod(name="getFurnitureWatchlist",global=true)
    public static String getFurnitureWatchlist(){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        return config==null?"":config.furnitureWatchlist;
    }
    @LuaMethod(name="setFurnitureWatchlist",global=true)
    public static void setFurnitureWatchlist(String raw){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        if(config==null)return;
        config.furnitureWatchlist=CoreAPI.normalizeWatchlist(raw);
        LuaMethods.saveConfig("startup");
    }
    @LuaMethod(name="getFurnitureScanLayerMode",global=true)
    public static int getFurnitureScanLayerMode(){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        return config==null?ItemScanRuntime.LAYER_CURRENT:config.furnitureScanLayerMode;
    }
    @LuaMethod(name="setFurnitureScanLayerMode",global=true)
    public static void setFurnitureScanLayerMode(int mode){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        if(config==null||mode<0||mode>2||config.furnitureScanLayerMode==mode)return;
        config.furnitureScanLayerMode=mode;
        LuaMethods.saveConfig("startup");
    }
    @LuaMethod(name="getVehicleWatchlist",global=true)
    public static String getVehicleWatchlist(){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        return config==null?"":config.vehicleWatchlist;
    }
    @LuaMethod(name="setVehicleWatchlist",global=true)
    public static void setVehicleWatchlist(String raw){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        if(config==null)return;
        config.vehicleWatchlist=CoreAPI.normalizeWatchlist(raw);
        LuaMethods.saveConfig("startup");
    }
    @LuaMethod(name="getVehicleScanLayerMode",global=true)
    public static int getVehicleScanLayerMode(){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        return config==null?ItemScanRuntime.LAYER_ALL:config.vehicleScanLayerMode;
    }
    @LuaMethod(name="setVehicleScanLayerMode",global=true)
    public static void setVehicleScanLayerMode(int mode){
        CoreAPI config=CoreMain.getInstance().CoreAPI;
        if(config==null||mode<0||mode>2||config.vehicleScanLayerMode==mode)return;
        config.vehicleScanLayerMode=mode;
        LuaMethods.saveConfig("startup");
    }
    @LuaMethod(name="itemScanBegin",global=true)
    public static double begin(KahluaTable targets,String mode,int radius,KahluaTable dirty,int patrolCells,int layerMode){return Holder.BRIDGE.begin(targets,mode,radius,dirty,patrolCells,layerMode);}
    @LuaMethod(name="itemScanStep",global=true)
    public static KahluaTable step(double ticket,double budgetMs){return Holder.BRIDGE.step(ticket,budgetMs);}
    @LuaMethod(name="itemScanCancel",global=true)
    public static void cancel(){Holder.BRIDGE.cancel();}
}
