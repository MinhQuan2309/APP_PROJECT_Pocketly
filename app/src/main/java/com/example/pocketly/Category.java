package com.example.pocketly;

import androidx.annotation.NonNull;

public class Category {

    public static final String TYPE_EXPENSE = "expense";
    public static final String TYPE_INCOME = "income";

    public int id;
    public int userId;
    public String name;
    public String type;
    public String icon;
    public String color;

    public Category() {
    }

    public Category(int id, int userId, String name, String type, String icon, String color) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.type = type;
        this.icon = icon;
        this.color = color;
    }

    @NonNull
    @Override
    public String toString() {
        return name != null ? name : "";
    }
}
