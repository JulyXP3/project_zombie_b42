package modcore.radar;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public final class FurnitureCatalog {
    public record Part(String sprite, int dx, int dy, int dz) {}
    public record Tile(String id, String group, String rawName, String name, List<String> faces,
                       Part member, List<Part> parts) {}
    public record Match(String id, String name, Part member, List<Part> parts) {}
    public record Entry(String id, String name, List<String> sprites) {}

    private final Map<String, Tile> tiles = new TreeMap<>();
    private final Map<String, String> parents = new HashMap<>();
    private final Map<String, Match> matches = new HashMap<>();
    private final Map<String, Entry> entries = new TreeMap<>();
    private Iterator<Tile> remaining;
    private boolean linking;

    public void add(Tile tile) {
        tiles.put(tile.id(), tile);
    }

    public void finishInput() {
        remaining = tiles.values().iterator();
        linking = true;
    }

    public boolean advance() {
        if (remaining.hasNext()) {
            Tile tile = remaining.next();
            if (linking) link(tile); else publish(tile);
            return false;
        }
        if (!linking) return true;
        linking = false;
        remaining = tiles.values().iterator();
        return false;
    }

    private void link(Tile tile) {
        if (tile.member() != null) {
            Tile anchor = tiles.get(tile.parts().getFirst().sprite());
            if (anchor != null && anchor.parts().equals(tile.parts())) join(tile.id(), anchor.id());
        }
        if (tile.rawName().isEmpty()) return;
        for (String id : tile.faces()) {
            Tile face = tiles.get(id);
            if (face != null && tile.group().equals(face.group()) && tile.rawName().equals(face.rawName())
                    && tile.parts().size() == face.parts().size() && face.faces().contains(tile.id())) {
                join(tile.id(), id);
            }
        }
    }

    private String root(String id) {
        for (String parent; (parent = parents.get(id)) != null; ) {
            String grandparent = parents.get(parent);
            if (grandparent != null) parents.put(id, grandparent);
            id = parent;
        }
        return id;
    }

    private void join(String from, String to) {
        String a = root(from), b = root(to);
        int order = a.compareTo(b);
        if (order < 0) parents.put(b, a);
        if (order > 0) parents.put(a, b);
    }

    private void publish(Tile tile) {
        String id = root(tile.id());
        String name = tiles.get(id).name();
        matches.put(tile.id(), new Match(id, name, tile.member(), tile.parts()));
        entries.computeIfAbsent(name.toLowerCase(Locale.ROOT) + '\0' + id,
                key -> new Entry(id, name, new ArrayList<>())).sprites().add(tile.id());
    }

    public Match match(String sprite) {
        return matches.get(sprite);
    }

    public Collection<Entry> entries() {
        return Collections.unmodifiableCollection(entries.values());
    }
}
