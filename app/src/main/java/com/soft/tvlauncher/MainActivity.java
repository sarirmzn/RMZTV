package com.soft.tvlauncher;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private RecyclerView rvMainApps;
    private View allAppsContainer;
    private RecyclerView rvAllApps;
    private TextView tvDeviceIp;
    private View autoLaunchBanner;
    private TextView autoLaunchText;
    private View btnRestart;
    private TextView restartText;

    // Açılış Splash Ekranı
    private FrameLayout splashOverlay;
    private View splashContent;
    private TextView splashStatus;
    private static boolean hasShownSplash = false;

    private CountDownTimer autoLaunchTimer;
    private boolean isAutoLaunchCancelled = false;
    private static final String TV_PLUS_PACKAGE = "com.turkcell.ott";

    // TV her kumandadan açıldığında (veya fişten açıldığında) 1 KEZ otomatik başlatılır
    // Ancak kullanıcı TV açıkken geri tuşuyla menüye döndüğünde tekrar başlamaz
    private static boolean hasAutoLaunchedOnce = false;

    private BroadcastReceiver screenReceiver;
    private BroadcastReceiver packageReceiver;

    private final Handler networkCheckHandler = new Handler(Looper.getMainLooper());
    private final Handler splashHandler = new Handler(Looper.getMainLooper());
    private int networkWaitRetryCount = 0;
    private static final int MAX_NETWORK_WAIT_RETRIES = 5; // 5 * 500ms = 2.5s bekleme

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        rvMainApps = findViewById(R.id.rv_main_apps);
        allAppsContainer = findViewById(R.id.all_apps_container);
        rvAllApps = findViewById(R.id.rv_all_apps);
        tvDeviceIp = findViewById(R.id.tv_device_ip);
        autoLaunchBanner = findViewById(R.id.auto_launch_banner);
        autoLaunchText = findViewById(R.id.auto_launch_text);

        btnRestart = findViewById(R.id.btn_restart);
        restartText = findViewById(R.id.restart_text);

        splashOverlay = findViewById(R.id.splash_overlay);
        splashContent = findViewById(R.id.splash_content);
        splashStatus = findViewById(R.id.splash_status);

        setupMainApps();
        setupRestartButton();
        setupAllAppsDrawer();
        registerScreenStateReceiver();
        registerPackageReceiver();
    }

    private void registerPackageReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        packageReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                runOnUiThread(() -> {
                    setupMainApps();
                    setupAllAppsDrawer();
                });
            }
        };
        registerReceiver(packageReceiver, filter);
    }

    private void registerScreenStateReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    hasAutoLaunchedOnce = false;
                    hasShownSplash = false;
                    isAutoLaunchCancelled = false;
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    if (!hasAutoLaunchedOnce) {
                        runOnUiThread(() -> showSplashAndStart());
                    }
                }
            }
        };
        registerReceiver(screenReceiver, filter);
    }

    private List<AppModel> queryInstalledApps() {
        PackageManager pm = getPackageManager();
        List<AppModel> result = new ArrayList<>();
        Set<String> addedPackages = new HashSet<>();

        Intent leanbackIntent = new Intent(Intent.ACTION_MAIN, null);
        leanbackIntent.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        List<ResolveInfo> activities = new ArrayList<>(pm.queryIntentActivities(leanbackIntent, 0));

        Intent launcherIntent = new Intent(Intent.ACTION_MAIN, null);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        activities.addAll(pm.queryIntentActivities(launcherIntent, 0));

        for (ResolveInfo ri : activities) {
            String pkg = ri.activityInfo.packageName;
            if (!pkg.equals(getPackageName()) && !addedPackages.contains(pkg)) {
                addedPackages.add(pkg);
                String label = ri.loadLabel(pm).toString();
                result.add(new AppModel(label, pkg, pkg, ri.loadIcon(pm)));
            }
        }

        Collections.sort(result, (a, b) -> a.getTitle().compareToIgnoreCase(b.getTitle()));
        return result;
    }

    private void setupMainApps() {
        List<AppModel> installedApps = queryInstalledApps();
        List<AppModel> mainApps = new ArrayList<>();
        Set<String> addedToDashboard = new HashSet<>();

        // Öncelikli uygulamalar (yüklüyse gerçek logolarıyla en başa eklenir)
        String[][] prioritySpecs = {
            {TV_PLUS_PACKAGE, "TV+", "Canlı TV & Kanallar"},
            {"com.netflix.ninja", "Netflix", "Dizi & Filmler"},
            {"com.google.android.youtube.tv", "YouTube", "Videolar & Müzik"},
            {"com.kick.mobile", "Kick", "Canlı Yayınlar"}
        };

        for (String[] spec : prioritySpecs) {
            for (AppModel app : installedApps) {
                if (spec[0].equals(app.getPackageName())) {
                    mainApps.add(new AppModel(spec[1], spec[2], app.getPackageName(), app.getIcon()));
                    addedToDashboard.add(app.getPackageName());
                    break;
                }
            }
        }

        // Cihaza yüklenen diğer tüm uygulamaları da gerçek logolarıyla otomatik ekle
        for (AppModel app : installedApps) {
            String pkg = app.getPackageName();
            if (!addedToDashboard.contains(pkg) && !"com.android.tv.settings".equals(pkg)) {
                mainApps.add(new AppModel(app.getTitle(), "Uygulama", pkg, app.getIcon()));
                addedToDashboard.add(pkg);
            }
        }

        // Sistem & Tüm Uygulamalar Tablosu
        mainApps.add(new AppModel("Ayarlar", "Cihaz & Ağ", "com.android.tv.settings", R.drawable.ic_settings));
        mainApps.add(new AppModel("Uygulamalar", "Tüm Uygulamalar", AppModel.TYPE_ALL_APPS, R.drawable.ic_apps));

        LinearLayoutManager layoutManager = new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        rvMainApps.setLayoutManager(layoutManager);

        AppAdapter adapter = new AppAdapter(mainApps, app -> {
            cancelAutoLaunch();
            hasAutoLaunchedOnce = true;
            if (app.getActionType() == AppModel.TYPE_ALL_APPS) {
                showAllAppsDrawer();
            } else {
                if (TV_PLUS_PACKAGE.equals(app.getPackageName())) {
                    if (!isNetworkConnected()) {
                        Toast.makeText(this, "Önce bir ağa bağlanmalısınız!", Toast.LENGTH_SHORT).show();
                        openNetworkSettings();
                        return;
                    }
                    TvPlusAutomatorService.triggerAutomation();
                }
                launchApp(app.getPackageName());
            }
        });

        rvMainApps.setAdapter(adapter);

        // İlk açılışta 1. karta (TV+) odaklan
        rvMainApps.post(() -> {
            View firstCard = layoutManager.findViewByPosition(0);
            if (firstCard != null) {
                firstCard.requestFocus();
            }
        });
    }

    private void setupRestartButton() {
        if (btnRestart != null) {
            btnRestart.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).start();
                    if (restartText != null) {
                        restartText.setTextColor(0xFFFFFFFF);
                    }
                } else {
                    v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(120).start();
                    if (restartText != null) {
                        restartText.setTextColor(getResources().getColor(R.color.text_secondary));
                    }
                }
            });

            btnRestart.setOnClickListener(v -> {
                cancelAutoLaunch();
                hasAutoLaunchedOnce = true;
                showRestartConfirmation();
            });
        }
    }

    private void showRestartConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Cihazı Yeniden Başlat")
                .setMessage("Mi TV Stick yeniden başlatılsın mı?")
                .setPositiveButton("Yeniden Başlat", (dialog, which) -> {
                    Toast.makeText(this, "Yeniden başlatılıyor...", Toast.LENGTH_SHORT).show();
                    TvPlusAutomatorService.requestRestart();
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void setupAllAppsDrawer() {
        List<AppModel> allAppsList = queryInstalledApps();

        rvAllApps.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false));
        AppTableAdapter allAppsAdapter = new AppTableAdapter(allAppsList, app -> {
            hasAutoLaunchedOnce = true;
            hideAllAppsDrawer();
            launchApp(app.getPackageName());
        });
        rvAllApps.setAdapter(allAppsAdapter);
    }

    private boolean isNetworkConnected() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
                return activeNetwork != null && activeNetwork.isConnected();
            }
        } catch (Exception ignored) {}
        return false;
    }

    public void openNetworkSettings() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.android.tv.settings", "com.android.tv.settings.connectivity.NetworkActivity"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            try {
                Intent fallback = new Intent(Settings.ACTION_WIFI_SETTINGS);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(fallback);
            } catch (Exception ignored) {}
        }
    }

    private void showSplashAndStart() {
        splashOverlay.setVisibility(View.VISIBLE);
        splashOverlay.setAlpha(1f);
        if (splashContent != null) {
            splashContent.setAlpha(0f);
            splashContent.animate().alpha(1f).setDuration(300).start();
        }

        splashHandler.removeCallbacksAndMessages(null);

        splashHandler.postDelayed(() -> {
            if (!hasShownSplash && !isFinishing()) {
                dismissSplashAndProceed();
            }
        }, 1600);
    }

    private void dismissSplashAndProceed() {
        hasShownSplash = true;
        if (splashOverlay != null && splashOverlay.getVisibility() == View.VISIBLE) {
            splashOverlay.animate().alpha(0f).setDuration(250).withEndAction(() -> {
                splashOverlay.setVisibility(View.GONE);
                checkNetworkAndStart();
            }).start();
        } else {
            checkNetworkAndStart();
        }
    }

    private void dismissSplashImmediately() {
        splashHandler.removeCallbacksAndMessages(null);
        hasShownSplash = true;
        if (splashOverlay != null) {
            splashOverlay.setVisibility(View.GONE);
        }
    }

    private void checkNetworkAndStart() {
        if (isAutoLaunchCancelled || isFinishing() || hasAutoLaunchedOnce) return;

        if (isNetworkConnected()) {
            startAutoLaunchCountdown();
        } else {
            autoLaunchBanner.setVisibility(View.VISIBLE);
            autoLaunchText.setText("🌐 Ağ bağlantısı kontrol ediliyor...");

            if (networkWaitRetryCount < MAX_NETWORK_WAIT_RETRIES) {
                networkWaitRetryCount++;
                networkCheckHandler.postDelayed(this::checkNetworkAndStart, 500);
            } else {
                autoLaunchText.setText("⚠️ Ağa bağlı değil! Ağ menüsü açılıyor...");
                networkCheckHandler.postDelayed(() -> {
                    if (!isNetworkConnected() && !isFinishing() && !isAutoLaunchCancelled && !hasAutoLaunchedOnce) {
                        openNetworkSettings();
                    }
                }, 800);
            }
        }
    }

    private void startAutoLaunchCountdown() {
        if (isAutoLaunchCancelled || isFinishing() || hasAutoLaunchedOnce) return;

        autoLaunchBanner.setVisibility(View.VISIBLE);
        if (autoLaunchTimer != null) {
            autoLaunchTimer.cancel();
        }

        autoLaunchTimer = new CountDownTimer(3000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (isAutoLaunchCancelled || hasAutoLaunchedOnce) return;
                long seconds = (millisUntilFinished / 1000) + 1;
                autoLaunchText.setText("⚡ TV+ başlatılıyor (" + seconds + "s)... İptal için kumandaya dokunun");
            }

            @Override
            public void onFinish() {
                proceedToLaunchTvPlus();
            }
        };
        autoLaunchTimer.start();
    }

    private void proceedToLaunchTvPlus() {
        if (isAutoLaunchCancelled || isFinishing() || hasAutoLaunchedOnce) return;

        if (!isNetworkConnected()) {
            openNetworkSettings();
            return;
        }

        hasAutoLaunchedOnce = true;
        autoLaunchBanner.setVisibility(View.GONE);
        TvPlusAutomatorService.triggerAutomation();
        launchApp(TV_PLUS_PACKAGE);
    }

    private void cancelAutoLaunch() {
        hasAutoLaunchedOnce = true;
        if (!isAutoLaunchCancelled) {
            isAutoLaunchCancelled = true;
            networkCheckHandler.removeCallbacksAndMessages(null);
            if (autoLaunchTimer != null) {
                autoLaunchTimer.cancel();
            }
            autoLaunchBanner.animate().alpha(0f).setDuration(200).withEndAction(() -> {
                autoLaunchBanner.setVisibility(View.GONE);
            }).start();
        }
    }

    private void launchApp(String packageName) {
        try {
            if ("com.android.tv.settings".equals(packageName)) {
                Intent settingsIntent = new Intent(Settings.ACTION_SETTINGS);
                settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(settingsIntent);
                return;
            }

            Intent intent = getPackageManager().getLeanbackLaunchIntentForPackage(packageName);
            if (intent == null) {
                intent = getPackageManager().getLaunchIntentForPackage(packageName);
            }
            if (intent == null) {
                Intent queryIntent = new Intent(Intent.ACTION_MAIN);
                queryIntent.setPackage(packageName);
                queryIntent.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
                List<ResolveInfo> list = getPackageManager().queryIntentActivities(queryIntent, 0);
                if (list == null || list.isEmpty()) {
                    queryIntent = new Intent(Intent.ACTION_MAIN);
                    queryIntent.setPackage(packageName);
                    queryIntent.addCategory(Intent.CATEGORY_LAUNCHER);
                    list = getPackageManager().queryIntentActivities(queryIntent, 0);
                }
                if (list != null && !list.isEmpty()) {
                    android.content.pm.ActivityInfo ai = list.get(0).activityInfo;
                    intent = new Intent(Intent.ACTION_MAIN);
                    intent.setComponent(new ComponentName(ai.packageName, ai.name));
                }
            }

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(intent);
            } else {
                Toast.makeText(this, "Uygulama bulunamadı: " + packageName, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Hata: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private String getDeviceIpAddress() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
                if (cm != null) {
                    Network activeNetwork = cm.getActiveNetwork();
                    if (activeNetwork != null) {
                        LinkProperties lp = cm.getLinkProperties(activeNetwork);
                        if (lp != null) {
                            for (LinkAddress la : lp.getLinkAddresses()) {
                                InetAddress addr = la.getAddress();
                                if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                                    return addr.getHostAddress();
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        try {
            for (NetworkInterface iface : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (iface.isLoopback() || !iface.isUp()) continue;
                for (InetAddress addr : Collections.list(iface.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}

        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wm != null) {
                int ipInt = wm.getConnectionInfo().getIpAddress();
                if (ipInt != 0) {
                    return (ipInt & 0xff) + "." + ((ipInt >> 8) & 0xff) + "."
                            + ((ipInt >> 16) & 0xff) + "." + ((ipInt >> 24) & 0xff);
                }
            }
        } catch (Exception ignored) {}

        return "Bağlı değil";
    }

    private void showAllAppsDrawer() {
        if (tvDeviceIp != null) {
            tvDeviceIp.setText("IP: " + getDeviceIpAddress());
        }
        allAppsContainer.setVisibility(View.VISIBLE);
        allAppsContainer.setAlpha(0f);
        allAppsContainer.animate().alpha(1f).setDuration(200).start();
        rvAllApps.post(() -> {
            View first = rvAllApps.getLayoutManager().findViewByPosition(0);
            if (first != null) first.requestFocus();
        });
    }

    private void hideAllAppsDrawer() {
        allAppsContainer.animate().alpha(0f).setDuration(200).withEndAction(() -> {
            allAppsContainer.setVisibility(View.GONE);
            View firstCard = rvMainApps.getLayoutManager().findViewByPosition(0);
            if (firstCard != null) firstCard.requestFocus();
        }).start();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (!hasShownSplash && splashOverlay != null && splashOverlay.getVisibility() == View.VISIBLE) {
                dismissSplashImmediately();
            }
            cancelAutoLaunch();
        }

        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
            if (allAppsContainer.getVisibility() == View.VISIBLE) {
                hideAllAppsDrawer();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!hasShownSplash) {
            showSplashAndStart();
        } else if (!hasAutoLaunchedOnce) {
            isAutoLaunchCancelled = false;
            networkWaitRetryCount = 0;
            networkCheckHandler.removeCallbacksAndMessages(null);
            if (autoLaunchTimer != null) {
                autoLaunchTimer.cancel();
            }
            checkNetworkAndStart();
        } else {
            if (splashOverlay != null) {
                splashOverlay.setVisibility(View.GONE);
            }
            if (autoLaunchBanner != null) {
                autoLaunchBanner.setVisibility(View.GONE);
            }
        }

        rvMainApps.post(() -> {
            View firstCard = rvMainApps.getLayoutManager().findViewByPosition(0);
            if (firstCard != null) {
                firstCard.requestFocus();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {}
        }
        if (packageReceiver != null) {
            try {
                unregisterReceiver(packageReceiver);
            } catch (Exception ignored) {}
        }
        splashHandler.removeCallbacksAndMessages(null);
        networkCheckHandler.removeCallbacksAndMessages(null);
        if (autoLaunchTimer != null) {
            autoLaunchTimer.cancel();
        }
    }
}
