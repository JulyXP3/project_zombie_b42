package modcore.core;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

/** Owns one item and one in-flight action for the current client connection. */
final class VehicleRepairState {
    enum Status {
        IDLE("idle"), PENDING("pending"), DONE("done"), REJECTED("rejected"), MISSING("missing");

        final String code;

        Status(String code) { this.code = code; }
    }

    private Object owner;
    private Object connection;
    private Object part;
    private int itemId;
    private String fullType;
    private Object action;
    private byte actionId;
    private Status status = Status.IDLE;
    private boolean quarantined;
    private final Set<Object> quarantinedParts = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<String> quarantinedItems = new HashSet<>();

    private static String itemKey(int itemId, String fullType) {
        return itemId + "\u0000" + fullType;
    }

    void connect(Object owner, Object connection) {
        if (this.owner == owner && this.connection == connection) return;
        this.owner = owner;
        this.connection = connection;
        part = null;
        fullType = null;
        action = null;
        actionId = 0;
        status = Status.IDLE;
        quarantined = false;
        quarantinedParts.clear();
        quarantinedItems.clear();
    }

    boolean claim(Object part, int itemId, String fullType) {
        if (owner == null || connection == null || this.part != null || part == null
                || fullType == null || fullType.isEmpty()) return false;
        if (isBlocked(part, itemId, fullType)) return false;
        this.part = part;
        this.itemId = itemId;
        this.fullType = fullType;
        return true;
    }

    boolean isBlocked(Object part, int itemId, String fullType) {
        return quarantinedParts.contains(part) || quarantinedItems.contains(itemKey(itemId, fullType));
    }

    boolean owns(Object part, int itemId, String fullType) {
        return this.part == part && blocks(itemId, fullType);
    }

    boolean blocks(int itemId, String fullType) {
        return this.part != null && this.itemId == itemId && this.fullType.equals(fullType)
                || quarantinedItems.contains(itemKey(itemId, fullType));
    }

    boolean startAction(byte id, Object action) {
        if (part == null || status != Status.IDLE || id == 0 || action == null) return false;
        actionId = id;
        this.action = action;
        status = Status.PENDING;
        return true;
    }

    Status observeAction(Object action, boolean done, boolean rejected) {
        if (status == Status.IDLE || status == Status.DONE || status == Status.REJECTED) return status;
        if (action == null || action != this.action) return status = Status.MISSING;
        status = done ? Status.DONE : rejected ? Status.REJECTED : Status.PENDING;
        return status;
    }

    boolean completeAction() {
        if (status != Status.DONE && status != Status.REJECTED) return false;
        action = null;
        actionId = 0;
        status = Status.IDLE;
        return true;
    }

    boolean release() {
        if (status != Status.IDLE || part == null) return false;
        part = null;
        fullType = null;
        return true;
    }

    void quarantine() {
        if (part != null) {
            quarantinedParts.add(part);
            quarantinedItems.add(itemKey(itemId, fullType));
            quarantined = true;
        }
        part = null;
        fullType = null;
        itemId = 0;
        action = null;
        actionId = 0;
        status = Status.IDLE;
    }

    boolean isQuarantined() { return quarantined; }
    boolean isClaimed() { return part != null; }
    Status status() { return status; }
    byte actionId() { return actionId; }
    Object action() { return action; }
}
