package com.soft.tvlauncher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

public class TvPlusAutomatorService extends AccessibilityService {

    private static final String TAG = "TvPlusAutomator";
    private static TvPlusAutomatorService instance;
    private static boolean isAutomationRequested = false;
    private static long automationRequestTime = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean profileClicked = false;
    private boolean liveTvClicked = false;
    private boolean channelClicked = false;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (instance == this) {
            instance = null;
        }
    }

    public static void triggerAutomation() {
        isAutomationRequested = true;
        automationRequestTime = System.currentTimeMillis();
        Log.d(TAG, "Automation triggered!");
    }

    public static void requestRestart() {
        if (instance != null) {
            instance.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                AccessibilityNodeInfo root = instance.getRootInActiveWindow();
                if (root != null) {
                    List<AccessibilityNodeInfo> list = root.findAccessibilityNodeInfosByText("Yeniden başlat");
                    if (list == null || list.isEmpty()) {
                        list = root.findAccessibilityNodeInfosByText("Restart");
                    }
                    if (list != null && !list.isEmpty()) {
                        instance.clickNodeOrParent(list.get(0));
                    }
                }
            }, 600);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!isAutomationRequested || (System.currentTimeMillis() - automationRequestTime > 30000)) {
            isAutomationRequested = false;
            resetState();
            return;
        }

        CharSequence pkg = event.getPackageName();
        if (pkg == null || !"com.turkcell.ott".equals(pkg.toString())) {
            return;
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        // 0. Olası Güncelleme Diyaloğunu Otomatik Atla/Kapat
        List<AccessibilityNodeInfo> updateDialogs = root.findAccessibilityNodeInfosByText("Güncelleme");
        if (updateDialogs != null && !updateDialogs.isEmpty()) {
            Log.d(TAG, "Update dialog detected! Bypassing...");
            List<AccessibilityNodeInfo> laterButtons = root.findAccessibilityNodeInfosByText("Daha Sonra");
            if (laterButtons != null && !laterButtons.isEmpty()) {
                clickNodeOrParent(laterButtons.get(0));
            } else {
                List<AccessibilityNodeInfo> cancelButtons = root.findAccessibilityNodeInfosByText("İptal");
                if (cancelButtons != null && !cancelButtons.isEmpty()) {
                    clickNodeOrParent(cancelButtons.get(0));
                } else {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                }
            }
        }

        // 1. Profil Seçim Ekranı ("Kim izliyor?") -> "rmzn" profilini tıkla
        if (!profileClicked) {
            List<AccessibilityNodeInfo> rmznNodes = root.findAccessibilityNodeInfosByText("rmzn");
            if (rmznNodes != null && !rmznNodes.isEmpty()) {
                AccessibilityNodeInfo rmznNode = rmznNodes.get(0);
                boolean clicked = clickNodeOrParent(rmznNode);
                if (!clicked) {
                    tap(640, 512); // Ortadaki rmzn profili
                }
                profileClicked = true;
                Log.d(TAG, "Profile rmzn clicked!");
                return;
            }

            List<AccessibilityNodeInfo> whoIsWatching = root.findAccessibilityNodeInfosByText("Kim izliyor");
            if (whoIsWatching != null && !whoIsWatching.isEmpty()) {
                tap(640, 512);
                profileClicked = true;
                Log.d(TAG, "Kim izliyor detected, tapped center profile (640, 512)");
                return;
            }
        }

        // 2. Ana Menü Açıldığında -> "Canlı TV" sekmesine tıkla
        if (profileClicked && !liveTvClicked) {
            List<AccessibilityNodeInfo> liveTvNodes = root.findAccessibilityNodeInfosByText("Canlı TV");
            if (liveTvNodes != null && !liveTvNodes.isEmpty()) {
                boolean clicked = clickNodeOrParent(liveTvNodes.get(0));
                if (!clicked) {
                    tap(28, 350); // Sol menü Canlı TV simgesi
                }
                liveTvClicked = true;
                Log.d(TAG, "Canlı TV clicked!");
                scheduleChannelClick();
                return;
            }

            if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                handler.postDelayed(() -> {
                    if (!liveTvClicked && isAutomationRequested) {
                        tap(28, 350);
                        liveTvClicked = true;
                        Log.d(TAG, "Tapped Canlı TV coordinate (28, 350)");
                        scheduleChannelClick();
                    }
                }, 800);
            }
        }
    }

    private void scheduleChannelClick() {
        handler.postDelayed(() -> {
            if (!channelClicked && isAutomationRequested) {
                AccessibilityNodeInfo rootNode = getRootInActiveWindow();
                if (rootNode != null) {
                    List<AccessibilityNodeInfo> posters = rootNode.findAccessibilityNodeInfosByViewId("card_horizontal_poster_0");
                    if (posters == null || posters.isEmpty()) {
                        posters = rootNode.findAccessibilityNodeInfosByViewId("com.turkcell.ott:id/card_horizontal_poster_0");
                    }
                    if (posters != null && !posters.isEmpty()) {
                        clickNodeOrParent(posters.get(0));
                        Log.d(TAG, "First channel clicked via poster viewId!");
                    } else {
                        AccessibilityNodeInfo focused = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
                        if (focused != null) {
                            clickNodeOrParent(focused);
                        }
                    }
                }
                tap(160, 600); // İlk canlı kanal kartı
                channelClicked = true;
                isAutomationRequested = false;
                resetState();
                Log.d(TAG, "Channel clicked & automation completed!");
            }
        }, 1200);
    }

    private boolean clickNodeOrParent(AccessibilityNodeInfo node) {
        if (node == null) return false;
        AccessibilityNodeInfo current = node;
        while (current != null) {
            if (current.isClickable()) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
            current = current.getParent();
        }
        return false;
    }

    private void tap(int x, int y) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 80);
        builder.addStroke(stroke);
        dispatchGesture(builder.build(), null, null);
    }

    private void resetState() {
        profileClicked = false;
        liveTvClicked = false;
        channelClicked = false;
    }

    @Override
    public void onInterrupt() {
        resetState();
    }
}
