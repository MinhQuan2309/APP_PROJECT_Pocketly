package com.example.pocketly;

import androidx.annotation.NonNull;

public class Wallet {

    public static final String TYPE_CASH = "cash";
    public static final String TYPE_BANK = "bank";
    public static final String TYPE_EWALLET = "ewallet";

    public int id;
    public int userId;
    public String name;
    public String type;
    public long initialBalance;
    public long balance;

    public Wallet() {
    }

    public Wallet(int id, int userId, String name, String type, long initialBalance) {
        this(id, userId, name, type, initialBalance, initialBalance);
    }

    public Wallet(int id, int userId, String name, String type, long initialBalance, long balance) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.type = type;
        this.initialBalance = initialBalance;
        this.balance = balance;
    }

    @NonNull
    @Override
    public String toString() {
        return name != null ? name : "";
    }
}
