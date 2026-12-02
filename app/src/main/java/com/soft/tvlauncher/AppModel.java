package com.soft.tvlauncher;

import android.graphics.drawable.Drawable;

public class AppModel {
    public static final int TYPE_APP = 0;
    public static final int TYPE_ALL_APPS = 1;
    public static final int TYPE_RESTART = 2;

    private String title;
    private String subtitle;
    private String packageName;
    private Drawable icon;
    private int iconRes = 0;
    private int actionType = TYPE_APP;

    public AppModel(String title, String subtitle, String packageName, int iconRes) {
        this.title = title;
        this.subtitle = subtitle;
        this.packageName = packageName;
        this.iconRes = iconRes;
        this.actionType = TYPE_APP;
    }

    public AppModel(String title, String subtitle, String packageName, Drawable icon) {
        this.title = title;
        this.subtitle = subtitle;
        this.packageName = packageName;
        this.icon = icon;
        this.actionType = TYPE_APP;
    }

    public AppModel(String title, String subtitle, int actionType, int iconRes) {
        this.title = title;
        this.subtitle = subtitle;
        this.actionType = actionType;
        this.iconRes = iconRes;
    }

    public String getTitle() { return title; }
    public String getSubtitle() { return subtitle; }
    public String getPackageName() { return packageName; }
    public Drawable getIcon() { return icon; }
    public int getIconRes() { return iconRes; }
    public boolean isAction() { return actionType != TYPE_APP; }
    public int getActionType() { return actionType; }
}
