package modcore.radar;

import modcore.radar.FurnitureCatalog.Entry;
import modcore.radar.FurnitureCatalog.Part;
import modcore.radar.FurnitureCatalog.Tile;
import se.krka.kahlua.vm.KahluaTable;
import zombie.core.Translator;
import zombie.iso.IsoObject;
import zombie.iso.IsoMovingObject;
import zombie.iso.objects.IsoWorldInventoryObject;
import zombie.iso.sprite.IsoSprite;
import zombie.iso.sprite.IsoSpriteManager;
import zombie.core.properties.IsoPropertyType;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

final class GameFurnitureCatalog {
    private static final long BUDGET_NS = 3_000_000, TIMEOUT_NS = 120_000_000_000L;
    private static final List<String> DIRECTIONS = List.of("N", "W", "S", "E");
    private WeakReference<Object> owner = new WeakReference<>(null);
    private IsoSpriteManager manager;
    private Object language;
    private FurnitureCatalog catalog;
    private Iterator<IsoSprite> sprites;
    private Iterator<Entry> entries;
    private KahluaTable frame, rows, bySprite;
    private int sourceSize, emitted;
    private boolean ready;
    private long started;

    KahluaTable step(Object cell, Supplier<KahluaTable> tables) {
        long now = System.nanoTime();
        if (owner.get() != cell || manager != IsoSpriteManager.instance || language != Translator.getLanguage()) {
            owner = new WeakReference<>(cell);
            start(tables, now);
        } else if (!ready && sourceSize != manager.getNamedMap().size()) {
            start(tables, started);
        }
        if (ready) return frame;
        if (now - started >= TIMEOUT_NS) {
            frame.rawset("state", "timeout");
            manager = null;
            return frame;
        }
        try {
            do {
                if (sprites != null) {
                    if (sprites.hasNext()) {
                        Tile tile = describe(sprites.next());
                        if (tile != null) catalog.add(tile);
                    } else {
                        sprites = null;
                        catalog.finishInput();
                    }
                } else if (entries == null) {
                    if (catalog.advance()) entries = catalog.entries().iterator();
                } else if (entries.hasNext()) {
                    Entry entry = entries.next();
                    KahluaTable row = tables.get();
                    row.rawset("full", entry.id());
                    row.rawset("name", entry.name());
                    row.rawset("lname", entry.name().toLowerCase(Locale.ROOT));
                    row.rawset("lfid", String.join(";", entry.sprites()).toLowerCase(Locale.ROOT));
                    rows.rawset((double) ++emitted, row);
                    for (String sprite : entry.sprites()) bySprite.rawset(sprite, row);
                } else {
                    ready = true;
                    frame.rawset("state", "ready");
                    frame.rawset("rows", rows);
                    frame.rawset("bySprite", bySprite);
                    break;
                }
            } while (System.nanoTime() - now < BUDGET_NS);
        } catch (ConcurrentModificationException change) {
            start(tables, started);
        }
        return frame;
    }

    private void start(Supplier<KahluaTable> tables, long now) {
        manager = IsoSpriteManager.instance;
        language = Translator.getLanguage();
        sourceSize = manager.getNamedMap().size();
        sprites = manager.getNamedMap().values().iterator();
        catalog = new FurnitureCatalog();
        started = now;
        entries = null;
        frame = tables.get();
        frame.rawset("state", "running");
        rows = tables.get();
        bySprite = tables.get();
        emitted = 0;
        ready = false;
    }

    FurnitureCatalog.Match match(String sprite) {
        return ready ? catalog.match(sprite) : null;
    }

    static String placedSprite(Object value) {
        if (!(value instanceof IsoObject object) || object instanceof IsoWorldInventoryObject || object instanceof IsoMovingObject) return null;
        IsoSprite sprite = object.getSprite();
        return sprite == null ? null : sprite.getName();
    }

    static Tile describe(IsoSprite sprite) {
        if (sprite == null) return null;
        String id = sprite.getName();
        var properties = sprite.getProperties();
        if (id == null || id.isEmpty() || properties == null || !properties.has("IsMoveAble")) return null;
        String type = properties.get("MoveType");
        if ("FloorTile".equals(type) || "Vegitation".equals(type)) return null;
        String raw = properties.get(IsoPropertyType.CUSTOM_NAME);
        String group = properties.get(IsoPropertyType.GROUP_NAME);
        if (raw == null) raw = "";
        if (group == null) group = "";
        String key = group.isEmpty() ? raw : group + " " + raw;
        String name = raw.isEmpty() ? id : Translator.getMoveableDisplayName(key);
        if (name == null || name.isEmpty()) name = key;
        var faces = new ArrayList<String>(3);
        int split = id.lastIndexOf('_');
        String facing = properties.get("Facing");
        if (split >= 0 && DIRECTIONS.contains(facing == null ? "" : facing)) {
            try {
                int number = Integer.parseInt(id.substring(split + 1));
                for (String direction : DIRECTIONS) {
                    if (direction.equals(facing)) continue;
                    String offset = properties.get(direction + "offset");
                    if (offset == null) continue;
                    try {
                        int delta = Integer.parseInt(offset);
                        if (delta != 0) faces.add(id.substring(0, split + 1) + ((long) number + delta));
                    } catch (NumberFormatException ignored) {
                        // Malformed rotation metadata does not identify an alias.
                    }
                }
            } catch (NumberFormatException ignored) {
                // Non-numbered sprites have no numeric rotation offsets.
            }
        }
        var grid = sprite.getSpriteGrid();
        Part member = null;
        List<Part> parts = List.of();
        if (grid != null && grid.getSpriteCount() <= 64) {
            IsoSprite anchor = grid.getAnchorSprite();
            if (anchor != null) {
                int width = grid.getWidth(), area = width * grid.getHeight(), first = grid.getSpriteIndex(anchor);
                var found = new ArrayList<Part>();
                for (int i = first; i < grid.getSpriteCount(); i++) {
                    IsoSprite part = grid.getSpriteFromIndex(i);
                    if (part == null) continue;
                    if (part.getName() == null || part.getName().isEmpty()) {member = null;break;}
                    var pos = new Part(part.getName(), i % width - first % width, i % area / width - first / width, i / area);
                    if (part == sprite) member = pos;
                    found.add(pos);
                }
                if (member != null) parts = List.copyOf(found);
            }
        }
        return new Tile(id, group, raw, name, faces, member, parts);
    }
}
