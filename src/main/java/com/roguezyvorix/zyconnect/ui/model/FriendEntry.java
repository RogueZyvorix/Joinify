package com.roguezyvorix.zyconnect.ui.model;

public class FriendEntry {
    private final String name;
    private final boolean online;

    public FriendEntry(String name, boolean online) {
        this.name = name;
        this.online = online;
    }

    public String getName() {
        return name;
    }

    public boolean isOnline() {
        return online;
    }
}
