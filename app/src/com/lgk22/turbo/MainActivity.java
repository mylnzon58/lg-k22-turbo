package com.lgk22.turbo;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "lg_k22_turbo_prefs";
    private static final String KEY_DARK = "dark_mode";

    private int cCanvas, cSurface, cTrack, cHairline, cTextPrimary, cTextSecondary, cAccent, cOk, cWarn;
    private boolean isDark = false; // Light default + Pure OLED Dark toggle
    private int activeTab = 0; // 0 = Motor 2GB, 1 = Lanzador Rápido

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private TextView tvStatusBadge;
    private TextView tvRamValue, tvRamSub;
    private ProgressBar pbRam;
    private TextView tvStorageValue, tvStorageSub;
    private ProgressBar pbStorage;
    private TextView tvWifiValue, tvWifiSub;
    private TextView tvTempValue, tvTempSub;
    private TextView tvLog;
    private Button btnOptimizeAll, btnWifiTurbo, btnQuickClean, btnThemeToggle;
    private Button btnTabOs, btnTabApps;
    private Button btnProfile2gb, btnProfileNormal;
    private Button btnDnsCf, btnDnsAdguard, btnDnsGoogle, btnDnsAuto;
    private Button btnAnim0, btnAnim025, btnAnim05, btnAnim1;
    private LinearLayout panelOs, panelApps, appsGridContainer;
    private ProgressBar pbBusy;

    private volatile boolean isRunning = false;
    private String lastLogText = "Listo. Pulsa Optimizar todo ahora o toca K22 Turbo en la barra superior desde cualquier app.";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        isDark = prefs.getBoolean(KEY_DARK, false);
        applyThemeTokens();
        renderScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isRunning) {
            refreshDashboard();
            highlightControls();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void applyThemeTokens() {
        if (isDark) {
            cCanvas = 0xFF000000;
            cSurface = 0xFF1C1C1E;
            cTrack = 0xFF2C2C2E;
            cHairline = 0xFF2C2C2E;
            cTextPrimary = 0xFFF5F5F7;
            cTextSecondary = 0xFF98989D;
            cAccent = 0xFF0A84FF;
            cOk = 0xFF30D158;
            cWarn = 0xFFFF9F0A;
        } else {
            cCanvas = 0xFFF5F5F7;
            cSurface = 0xFFFFFFFF;
            cTrack = 0xFFE5E5EA;
            cHairline = 0xFFE5E5EA;
            cTextPrimary = 0xFF1D1D1F;
            cTextSecondary = 0xFF6E6E73;
            cAccent = 0xFF007AFF;
            cOk = 0xFF248A3D;
            cWarn = 0xFFB25000;
        }
        Window w = getWindow();
        w.setStatusBarColor(cCanvas);
        w.setNavigationBarColor(cCanvas);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (!isDark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        decor.setSystemUiVisibility(flags);
    }

    private void renderScreen() {
        setContentView(buildUI());
        tvLog.setText(lastLogText);
        refreshDashboard();
        highlightControls();
        updateTabVisibility();
        if (activeTab == 1) populateAppsGrid();
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable roundBox(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private View buildUI() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cCanvas);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(14), dp(14), dp(22));
        scroll.addView(root);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(12));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("K22 Turbo");
        tvTitle.setTextColor(cTextPrimary);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(tvTitle);

        TextView tvSubtitle = new TextView(this);
        tvSubtitle.setText("LG K22 · Android 10 · Motor 2GB RAM");
        tvSubtitle.setTextColor(cTextSecondary);
        tvSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        titleCol.addView(tvSubtitle);
        header.addView(titleCol);

        btnThemeToggle = new Button(this);
        btnThemeToggle.setText(isDark ? "Claro" : "Oscuro");
        btnThemeToggle.setTextColor(cTextPrimary);
        btnThemeToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnThemeToggle.setAllCaps(false);
        btnThemeToggle.setBackground(roundBox(cSurface, cHairline, 10));
        LinearLayout.LayoutParams themeLp = new LinearLayout.LayoutParams(dp(64), dp(36));
        themeLp.rightMargin = dp(6);
        btnThemeToggle.setLayoutParams(themeLp);
        btnThemeToggle.setPadding(0, 0, 0, 0);
        btnThemeToggle.setOnClickListener(v -> {
            isDark = !isDark;
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putBoolean(KEY_DARK, isDark).apply();
            applyThemeTokens();
            renderScreen();
        });
        header.addView(btnThemeToggle);

        tvStatusBadge = new TextView(this);
        tvStatusBadge.setText("OS OK");
        tvStatusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tvStatusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatusBadge.setPadding(dp(9), dp(6), dp(9), dp(6));
        tvStatusBadge.setOnClickListener(v -> {
            if (!K22Engine.hasSecureSettingsPerm(this)) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("adb", K22Engine.ADB_GRANT_CMD));
                setLog("Permiso nativo pendiente. Ejecuta desde PC:\n" + K22Engine.ADB_GRANT_CMD + "\n(Copiado)");
                Toast.makeText(this, "Comando ADB copiado", Toast.LENGTH_SHORT).show();
            } else {
                refreshDashboard();
                Toast.makeText(this, "Motor nativo Android 10 activo", Toast.LENGTH_SHORT).show();
            }
        });
        header.addView(tvStatusBadge);
        root.addView(header);

        // Segmented Tabs
        LinearLayout tabTrack = new LinearLayout(this);
        tabTrack.setOrientation(LinearLayout.HORIZONTAL);
        tabTrack.setBackground(roundBox(cTrack, 0, 12));
        tabTrack.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams tabTrackLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabTrackLp.bottomMargin = dp(12);
        tabTrack.setLayoutParams(tabTrackLp);

        btnTabOs = makeSegmentTab("Motor 2GB");
        btnTabApps = makeSegmentTab("Lanzador Rápido");
        addEqualRow(tabTrack, btnTabOs, btnTabApps);
        btnTabOs.setOnClickListener(v -> { activeTab = 0; updateTabVisibility(); });
        btnTabApps.setOnClickListener(v -> { activeTab = 1; updateTabVisibility(); populateAppsGrid(); });
        root.addView(tabTrack);

        // ================= TAB 0: MOTOR 2GB =================
        panelOs = new LinearLayout(this);
        panelOs.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams lpLeft = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lpLeft.rightMargin = dp(5);
        LinearLayout.LayoutParams lpRight = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lpRight.leftMargin = dp(5);

        // Metrics Row 1: RAM + zRAM | Storage
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(0, 0, 0, dp(10));

        LinearLayout cardRam = makeMetricCard("RAM libre / zRAM");
        tvRamValue = (TextView) cardRam.getChildAt(1);
        tvRamSub = (TextView) cardRam.getChildAt(2);
        pbRam = makeBar(cAccent);
        cardRam.addView(pbRam);
        cardRam.setLayoutParams(lpLeft);
        row1.addView(cardRam);

        LinearLayout cardStorage = makeMetricCard("Espacio libre");
        tvStorageValue = (TextView) cardStorage.getChildAt(1);
        tvStorageSub = (TextView) cardStorage.getChildAt(2);
        pbStorage = makeBar(cAccent);
        cardStorage.addView(pbStorage);
        cardStorage.setLayoutParams(lpRight);
        row1.addView(cardStorage);
        panelOs.addView(row1);

        // Metrics Row 2: Wi-Fi + Private DNS | Battery + CPU
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, 0, 0, dp(12));

        LinearLayout cardWifi = makeMetricCard("Wi-Fi / DNS");
        tvWifiValue = (TextView) cardWifi.getChildAt(1);
        tvWifiSub = (TextView) cardWifi.getChildAt(2);
        cardWifi.setLayoutParams(lpLeft);
        row2.addView(cardWifi);

        LinearLayout cardTemp = makeMetricCard("Batería / CPU");
        tvTempValue = (TextView) cardTemp.getChildAt(1);
        tvTempSub = (TextView) cardTemp.getChildAt(2);
        cardTemp.setLayoutParams(lpRight);
        row2.addView(cardTemp);
        panelOs.addView(row2);

        // Primary CTA
        btnOptimizeAll = new Button(this);
        btnOptimizeAll.setText("Optimizar todo ahora");
        btnOptimizeAll.setTextColor(0xFFFFFFFF);
        btnOptimizeAll.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        btnOptimizeAll.setTypeface(Typeface.DEFAULT_BOLD);
        btnOptimizeAll.setAllCaps(false);
        btnOptimizeAll.setBackground(roundBox(cAccent, 0, 14));
        LinearLayout.LayoutParams mainBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        mainBtnLp.bottomMargin = dp(10);
        btnOptimizeAll.setLayoutParams(mainBtnLp);
        btnOptimizeAll.setOnClickListener(v -> runFullOptimization());
        panelOs.addView(btnOptimizeAll);

        // Secondary Actions
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actRowLp.bottomMargin = dp(12);
        actRow.setLayoutParams(actRowLp);

        btnWifiTurbo = makeSecondaryButton("Test Red + Mbps");
        btnWifiTurbo.setLayoutParams(lpLeft);
        btnWifiTurbo.setOnClickListener(v -> runWifiTurboAndSpeedTest());
        actRow.addView(btnWifiTurbo);

        btnQuickClean = makeSecondaryButton("Limpiar RAM/Caché");
        btnQuickClean.setLayoutParams(lpRight);
        btnQuickClean.setOnClickListener(v -> runQuickCleanOnly());
        actRow.addView(btnQuickClean);
        panelOs.addView(actRow);

        // Native Android 10 OS Controls Card
        LinearLayout ctrlCard = new LinearLayout(this);
        ctrlCard.setOrientation(LinearLayout.VERTICAL);
        ctrlCard.setBackground(roundBox(cSurface, cHairline, 14));
        ctrlCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams ctrlCardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ctrlCardLp.bottomMargin = dp(12);
        ctrlCard.setLayoutParams(ctrlCardLp);

        ctrlCard.addView(makeSectionLabel("Perfil nativo 2GB RAM (Doze + tope 6 procesos)"));
        LinearLayout profRow = new LinearLayout(this);
        profRow.setOrientation(LinearLayout.HORIZONTAL);
        profRow.setPadding(0, 0, 0, dp(10));
        btnProfile2gb = makeChipButton("2GB Extremo");
        btnProfileNormal = makeChipButton("Normal");
        addEqualRow(profRow, btnProfile2gb, btnProfileNormal);
        btnProfile2gb.setOnClickListener(v -> {
            int n = K22Engine.applyNative2GbProfile(this, true);
            highlightControls();
            setLog(n >= 0 ? "Perfil 2GB Extremo activo: tope 8 procesos en caché, Doze 5x y TCP rwnd=60."
                          : "Falta permiso ADB WRITE_SECURE_SETTINGS.");
        });
        btnProfileNormal.setOnClickListener(v -> {
            K22Engine.applyNative2GbProfile(this, false);
            highlightControls();
            setLog("Perfil cambiado a valores normales de Android 10.");
        });
        ctrlCard.addView(profRow);

        ctrlCard.addView(makeSectionLabel("DNS Privado Android 10 (DNS-over-TLS)"));
        LinearLayout dnsRow = new LinearLayout(this);
        dnsRow.setOrientation(LinearLayout.HORIZONTAL);
        dnsRow.setPadding(0, 0, 0, dp(10));
        btnDnsCf = makeChipButton("1.1.1.1");
        btnDnsAdguard = makeChipButton("AdGuard");
        btnDnsGoogle = makeChipButton("Google");
        btnDnsAuto = makeChipButton("Auto");
        addEqualRow(dnsRow, btnDnsCf, btnDnsAdguard, btnDnsGoogle, btnDnsAuto);
        btnDnsCf.setOnClickListener(v -> applyDns("one.one.one.one", "Cloudflare (1.1.1.1)"));
        btnDnsAdguard.setOnClickListener(v -> applyDns("dns.adguard-dns.com", "AdGuard (bloqueo anuncios)"));
        btnDnsGoogle.setOnClickListener(v -> applyDns("dns.google", "Google DNS"));
        btnDnsAuto.setOnClickListener(v -> applyDns("", "Automático"));
        ctrlCard.addView(dnsRow);

        ctrlCard.addView(makeSectionLabel("Velocidad de animaciones"));
        LinearLayout animRow = new LinearLayout(this);
        animRow.setOrientation(LinearLayout.HORIZONTAL);
        btnAnim0 = makeChipButton("0x");
        btnAnim025 = makeChipButton("0.25x");
        btnAnim05 = makeChipButton("0.5x");
        btnAnim1 = makeChipButton("1x");
        addEqualRow(animRow, btnAnim0, btnAnim025, btnAnim05, btnAnim1);
        btnAnim0.setOnClickListener(v -> setAnimationSpeed("0"));
        btnAnim025.setOnClickListener(v -> setAnimationSpeed("0.25"));
        btnAnim05.setOnClickListener(v -> setAnimationSpeed("0.5"));
        btnAnim1.setOnClickListener(v -> setAnimationSpeed("1"));
        ctrlCard.addView(animRow);
        panelOs.addView(ctrlCard);

        // Busy indicator
        pbBusy = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pbBusy.setIndeterminate(true);
        pbBusy.setVisibility(View.GONE);
        LinearLayout.LayoutParams busyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(6));
        busyLp.bottomMargin = dp(8);
        pbBusy.setLayoutParams(busyLp);
        panelOs.addView(pbBusy);

        // Report Card
        LinearLayout logCard = new LinearLayout(this);
        logCard.setOrientation(LinearLayout.VERTICAL);
        logCard.setBackground(roundBox(cSurface, cHairline, 14));
        logCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams logCardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        logCardLp.bottomMargin = dp(12);
        logCard.setLayoutParams(logCardLp);

        logCard.addView(makeSectionLabel("Resultado"));
        tvLog = new TextView(this);
        tvLog.setTextColor(cTextPrimary);
        tvLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvLog.setTypeface(Typeface.MONOSPACE);
        tvLog.setFontFeatureSettings("tnum");
        tvLog.setLineSpacing(dp(2), 1.0f);
        logCard.addView(tvLog);
        panelOs.addView(logCard);

        Button btnSysStorage = new Button(this);
        btnSysStorage.setText("Abrir almacenamiento del sistema");
        btnSysStorage.setTextColor(cTextSecondary);
        btnSysStorage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnSysStorage.setAllCaps(false);
        btnSysStorage.setBackground(roundBox(cSurface, cHairline, 12));
        btnSysStorage.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));
        btnSysStorage.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
        panelOs.addView(btnSysStorage);
        root.addView(panelOs);

        // ================= TAB 1: LANZADOR RAPIDO =================
        panelApps = new LinearLayout(this);
        panelApps.setOrientation(LinearLayout.VERTICAL);

        TextView tvAppsNote = new TextView(this);
        tvAppsNote.setText("Toca cualquier app para liberar RAM y zRAM antes de abrirla (ideal en 2 GB RAM).");
        tvAppsNote.setTextColor(cTextSecondary);
        tvAppsNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvAppsNote.setPadding(0, 0, 0, dp(12));
        panelApps.addView(tvAppsNote);

        appsGridContainer = new LinearLayout(this);
        appsGridContainer.setOrientation(LinearLayout.VERTICAL);
        panelApps.addView(appsGridContainer);
        root.addView(panelApps);

        return scroll;
    }

    private void updateTabVisibility() {
        panelOs.setVisibility(activeTab == 0 ? View.VISIBLE : View.GONE);
        panelApps.setVisibility(activeTab == 1 ? View.VISIBLE : View.GONE);
        styleSegment(btnTabOs, activeTab == 0);
        styleSegment(btnTabApps, activeTab == 1);
    }

    private Button makeSegmentTab(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        return b;
    }

    private void styleSegment(Button b, boolean active) {
        if (active) {
            b.setBackground(roundBox(cSurface, 0, 9));
            b.setTextColor(cTextPrimary);
        } else {
            b.setBackgroundColor(0x00000000);
            b.setTextColor(cTextSecondary);
        }
    }

    private void populateAppsGrid() {
        appsGridContainer.removeAllViews();
        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);

        List<ResolveInfo> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : resolved) {
            String pkg = ri.activityInfo.packageName;
            if (seen.contains(pkg) || "com.lgk22.turbo".equals(pkg)) continue;
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            boolean isUser = (ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0;
            boolean isDailySys = pkg.equals("com.android.chrome") || pkg.equals("com.google.android.youtube")
                    || pkg.equals("com.google.android.gm") || pkg.equals("com.google.android.apps.maps")
                    || pkg.equals("com.google.android.apps.youtube.music");
            if (isUser || isDailySys) {
                seen.add(pkg);
                apps.add(ri);
            }
        }
        Collections.sort(apps, Comparator.comparing(ri -> ri.loadLabel(pm).toString().toLowerCase(Locale.ROOT)));

        int cols = 3;
        LinearLayout currentRow = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % cols == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(8);
                currentRow.setLayoutParams(rlp);
                appsGridContainer.addView(currentRow);
            }
            ResolveInfo ri = apps.get(i);
            String pkg = ri.activityInfo.packageName;
            String label = ri.loadLabel(pm).toString();
            Drawable icon = ri.loadIcon(pm);

            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setBackground(roundBox(cSurface, cHairline, 12));
            tile.setPadding(dp(8), dp(10), dp(8), dp(8));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            if (i % cols != cols - 1) tlp.rightMargin = dp(8);
            tile.setLayoutParams(tlp);

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
            ilp.bottomMargin = dp(6);
            iv.setLayoutParams(ilp);
            tile.addView(iv);

            TextView tv = new TextView(this);
            tv.setText(label);
            tv.setTextColor(cTextPrimary);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tv.setMaxLines(2);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            tile.addView(tv);

            tile.setOnClickListener(v -> boostAndLaunch(pkg, label));
            currentRow.addView(tile);
        }

        if (currentRow != null && apps.size() % cols != 0) {
            int rem = cols - (apps.size() % cols);
            for (int r = 0; r < rem; r++) {
                View spacer = new View(this);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                if (r < rem - 1) slp.rightMargin = dp(8);
                spacer.setLayoutParams(slp);
                currentRow.addView(spacer);
            }
        }
    }

    private void boostAndLaunch(String pkg, String label) {
        Toast.makeText(this, "Liberando RAM para " + label + "...", Toast.LENGTH_SHORT).show();
        executor.execute(() -> {
            long before = K22Engine.readMemAndZramKb()[0] / 1024;
            K22Engine.killBackgroundApps(this, pkg);
            K22Engine.cleanCachesAndJunk(this);
            K22Engine.applyNative2GbProfile(this, true);
            long after = K22Engine.readMemAndZramKb()[0] / 1024;
            long diff = after - before;

            mainHandler.post(() -> {
                String msg = label + " · " + after + " MB libres" + (diff > 0 ? " (+" + diff + " MB)" : "");
                Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
                Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                }
            });
        });
    }

    private TextView makeSectionLabel(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(cTextSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, dp(6));
        return tv;
    }

    private void addEqualRow(LinearLayout row, Button... buttons) {
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
            if (i < buttons.length - 1) lp.rightMargin = dp(6);
            buttons[i].setLayoutParams(lp);
            row.addView(buttons[i]);
        }
    }

    private LinearLayout makeMetricCard(String label) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundBox(cSurface, cHairline, 14));
        card.setPadding(dp(11), dp(10), dp(11), dp(11));

        TextView tLabel = new TextView(this);
        tLabel.setText(label);
        tLabel.setTextColor(cTextSecondary);
        tLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tLabel.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tLabel);

        TextView tVal = new TextView(this);
        tVal.setText("--");
        tVal.setTextColor(cTextPrimary);
        tVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        tVal.setTypeface(Typeface.DEFAULT_BOLD);
        tVal.setFontFeatureSettings("tnum");
        tVal.setPadding(0, dp(3), 0, dp(2));
        card.addView(tVal);

        TextView tSub = new TextView(this);
        tSub.setText("...");
        tSub.setTextColor(cTextSecondary);
        tSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tSub.setFontFeatureSettings("tnum");
        card.addView(tSub);
        return card;
    }

    private ProgressBar makeBar(int color) {
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        pb.getProgressDrawable().setTint(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(6));
        lp.topMargin = dp(7);
        pb.setLayoutParams(lp);
        return pb;
    }

    private Button makeSecondaryButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(cAccent);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setBackground(roundBox(cSurface, cHairline, 12));
        b.setMinimumHeight(dp(46));
        b.setPadding(dp(6), dp(8), dp(6), dp(8));
        return b;
    }

    private Button makeChipButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(cTextSecondary);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setBackground(roundBox(cTrack, 0, 10));
        b.setPadding(dp(2), 0, dp(2), 0);
        return b;
    }

    private void setBusy(boolean busy) {
        isRunning = busy;
        mainHandler.post(() -> {
            pbBusy.setVisibility(busy ? View.VISIBLE : View.GONE);
            btnOptimizeAll.setEnabled(!busy);
            btnWifiTurbo.setEnabled(!busy);
            btnQuickClean.setEnabled(!busy);
            btnOptimizeAll.setAlpha(busy ? 0.55f : 1f);
            btnWifiTurbo.setAlpha(busy ? 0.55f : 1f);
            btnQuickClean.setAlpha(busy ? 0.55f : 1f);
        });
    }

    private void setLog(String text) {
        lastLogText = text;
        mainHandler.post(() -> tvLog.setText(text));
    }

    private void appendLog(String line) {
        lastLogText = lastLogText + "\n" + line;
        mainHandler.post(() -> tvLog.append("\n" + line));
    }

    private void refreshDashboard() {
        boolean secure = K22Engine.hasSecureSettingsPerm(this);
        if (secure) {
            tvStatusBadge.setText("OS OK");
            tvStatusBadge.setBackground(roundBox(cSurface, cOk, 18));
            tvStatusBadge.setTextColor(cOk);
        } else {
            tvStatusBadge.setText("DAR ADB");
            tvStatusBadge.setBackground(roundBox(cSurface, cWarn, 18));
            tvStatusBadge.setTextColor(cWarn);
        }

        long[] mem = K22Engine.readMemAndZramKb();
        long availMb = mem[0] / 1024;
        long totalMb = Math.max(1, mem[1] / 1024);
        long swapUsedMb = mem[2] / 1024;
        int usedPct = (int) (100 - (availMb * 100 / totalMb));
        tvRamValue.setText(availMb + " MB");
        tvRamSub.setText("zRAM: " + swapUsedMb + " MB · " + usedPct + "% uso");
        pbRam.setProgress(usedPct);

        long[] st = K22Engine.readStorageBytes();
        double availGb = st[0] / (1024.0 * 1024.0 * 1024.0);
        double totalGb = Math.max(0.1, st[1] / (1024.0 * 1024.0 * 1024.0));
        int stUsedPct = (int) (100 - (availGb * 100.0 / totalGb));
        tvStorageValue.setText(String.format(Locale.US, "%.2f GB", availGb));
        tvStorageSub.setText("Usado " + stUsedPct + "% de " + String.format(Locale.US, "%.1f GB", totalGb));
        pbStorage.setProgress(stUsedPct);

        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        String dns = K22Engine.getPrivateDnsLabel(this);
        if (wm != null && wm.isWifiEnabled()) {
            WifiInfo wi = wm.getConnectionInfo();
            int link = wi.getLinkSpeed();
            int rssi = wi.getRssi();
            tvWifiValue.setText(link > 0 ? (link + " Mbps") : "Activo");
            tvWifiSub.setText(rssi + " dBm · " + (dns.contains("adguard") ? "AdGuard" : (dns.contains("one.") ? "1.1.1.1" : dns)));
        } else {
            tvWifiValue.setText("Apagado");
            tvWifiSub.setText("DNS: " + dns);
        }

        Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bat != null) {
            int level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int tempTenths = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            int pct = scale > 0 ? (level * 100 / scale) : level;
            double tempC = tempTenths / 10.0;
            String cpu = K22Engine.readCpuMhz();
            tvTempValue.setText(String.format(Locale.US, "%.1f °C", tempC));
            tvTempSub.setText(cpu != null ? (pct + "% · " + cpu) : ("Batería " + pct + "%"));
        }
    }

    private void highlightControls() {
        boolean ext = K22Engine.isExtreme2GbActive(this);
        styleChip(btnProfile2gb, ext);
        styleChip(btnProfileNormal, !ext);

        String dns = K22Engine.getPrivateDnsLabel(this);
        styleChip(btnDnsCf, dns.equals("one.one.one.one"));
        styleChip(btnDnsAdguard, dns.contains("adguard"));
        styleChip(btnDnsGoogle, dns.equals("dns.google"));
        styleChip(btnDnsAuto, dns.equals("Auto"));

        String val = "0.25";
        try {
            String cur = Settings.Global.getString(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE);
            if (cur != null) val = cur;
        } catch (Exception ignored) {}
        styleChip(btnAnim0, val.startsWith("0.0") || val.equals("0"));
        styleChip(btnAnim025, val.startsWith("0.25"));
        styleChip(btnAnim05, val.startsWith("0.5"));
        styleChip(btnAnim1, val.startsWith("1"));
    }

    private void styleChip(Button b, boolean active) {
        if (active) {
            b.setBackground(roundBox(cAccent, 0, 10));
            b.setTextColor(0xFFFFFFFF);
        } else {
            b.setBackground(roundBox(cTrack, 0, 10));
            b.setTextColor(cTextSecondary);
        }
    }

    private void applyDns(String host, String label) {
        if (K22Engine.setPrivateDns(this, host)) {
            highlightControls();
            refreshDashboard();
            setLog("DNS Privado (DoT) fijado en: " + label);
        } else {
            setLog("Falta permiso WRITE_SECURE_SETTINGS.\nEjecuta:\n" + K22Engine.ADB_GRANT_CMD);
        }
    }

    private void setAnimationSpeed(String scale) {
        if (!K22Engine.hasSecureSettingsPerm(this)) {
            setLog("Falta permiso WRITE_SECURE_SETTINGS.\nEjecuta:\n" + K22Engine.ADB_GRANT_CMD);
            return;
        }
        try {
            Settings.Global.putString(getContentResolver(), Settings.Global.WINDOW_ANIMATION_SCALE, scale);
            Settings.Global.putString(getContentResolver(), Settings.Global.TRANSITION_ANIMATION_SCALE, scale);
            Settings.Global.putString(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, scale);
            highlightControls();
            setLog("Animaciones fijadas en " + scale + "x.");
        } catch (Exception e) {
            setLog("Error cambiando animaciones: " + e.getMessage());
        }
    }

    private void runFullOptimization() {
        if (isRunning) return;
        setBusy(true);
        executor.execute(() -> {
            long[] memBefore = K22Engine.readMemAndZramKb();
            long ramBefore = memBefore[0] / 1024;
            long swapBefore = memBefore[2] / 1024;

            setLog("1/4 Cerrando procesos en segundo plano...");
            int killed = K22Engine.killBackgroundApps(this, null);

            appendLog("2/4 Limpiando cachés externas y miniaturas...");
            long[] cleaned = K22Engine.cleanCachesAndJunk(this);

            appendLog("3/4 Aplicando perfil 2GB Extremo + stack TCP...");
            int tweaks = K22Engine.applyNative2GbProfile(this, true);

            try { Thread.sleep(600); } catch (InterruptedException ignored) {}

            appendLog("4/4 Midiendo latencia real...");
            String p1 = K22Engine.pingHost("1.1.1.1");
            String p8 = K22Engine.pingHost("8.8.8.8");

            long[] memAfter = K22Engine.readMemAndZramKb();
            long ramAfter = memAfter[0] / 1024;
            long swapAfter = memAfter[2] / 1024;
            long ramDiff = ramAfter - ramBefore;

            StringBuilder sb = new StringBuilder();
            sb.append("Optimización 2GB completa\n");
            sb.append("────────────────────\n");
            sb.append("Procesos cerrados: ").append(killed).append("\n");
            sb.append("RAM libre: ").append(ramBefore).append(" -> ").append(ramAfter).append(" MB");
            if (ramDiff > 0) sb.append(" (+").append(ramDiff).append(" MB)");
            sb.append("\n");
            sb.append("zRAM swap: ").append(swapBefore).append(" -> ").append(swapAfter).append(" MB\n");
            sb.append("Caché borrada: ").append(Formatter.formatShortFileSize(this, cleaned[0]))
              .append(" (").append(cleaned[1]).append(" arch.)\n");
            sb.append("Ajustes OS: ").append(tweaks >= 0 ? (tweaks + " activos") : "pendiente ADB").append("\n");
            sb.append("Ping 1.1.1.1: ").append(p1).append("\n");
            sb.append("Ping 8.8.8.8: ").append(p8);

            setLog(sb.toString());
            mainHandler.post(() -> { refreshDashboard(); highlightControls(); });
            setBusy(false);
        });
    }

    private void runQuickCleanOnly() {
        if (isRunning) return;
        setBusy(true);
        executor.execute(() -> {
            long[] mb = K22Engine.readMemAndZramKb();
            setLog("Limpiando RAM y cachés...");
            int killed = K22Engine.killBackgroundApps(this, null);
            long[] cleaned = K22Engine.cleanCachesAndJunk(this);
            try { Thread.sleep(450); } catch (InterruptedException ignored) {}
            long[] ma = K22Engine.readMemAndZramKb();
            long diff = (ma[0] - mb[0]) / 1024;

            String msg = "Limpieza rápida lista\n"
                    + "────────────────────\n"
                    + "Procesos cerrados: " + killed + "\n"
                    + "RAM libre: " + (mb[0] / 1024) + " -> " + (ma[0] / 1024) + " MB"
                    + (diff > 0 ? " (+" + diff + " MB)" : "") + "\n"
                    + "zRAM swap: " + (mb[2] / 1024) + " -> " + (ma[2] / 1024) + " MB\n"
                    + "Caché borrada: " + Formatter.formatShortFileSize(this, cleaned[0]);
            setLog(msg);
            mainHandler.post(this::refreshDashboard);
            setBusy(false);
        });
    }

    private void runWifiTurboAndSpeedTest() {
        if (isRunning) return;
        setBusy(true);
        executor.execute(() -> {
            setLog("Aplicando stack TCP y DNS Privado...");
            K22Engine.applyNative2GbProfile(this, true);

            appendLog("Midiendo ping y velocidad real (2 MB)...");
            String p1 = K22Engine.pingHost("1.1.1.1");
            String p8 = K22Engine.pingHost("8.8.8.8");
            String speed = K22Engine.runQuickDownloadTestMbps();

            String msg = "Test de red completado\n"
                    + "────────────────────\n"
                    + "DNS Privado: " + K22Engine.getPrivateDnsLabel(this) + "\n"
                    + "Descarga real: " + speed + "\n"
                    + "Ping 1.1.1.1: " + p1 + "\n"
                    + "Ping 8.8.8.8: " + p8;
            setLog(msg);
            mainHandler.post(this::refreshDashboard);
            setBusy(false);
        });
    }
}

