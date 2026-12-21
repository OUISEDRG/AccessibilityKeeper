package com.terence.accessibilitykeeper;

import android.Manifest;
import android.animation.Animator;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public class MainActivity extends Activity {

    private static final int IMPORT_REQ = 41;
    private static final int EXPORT_REQ = 42;
    private static final String APP_VER = "1.0.0-alpha.11";

    private enum SubPage { NONE, DETAIL, PERMISSIONS, APPEARANCE, DIAGNOSTICS, ONBOARDING, ABOUT }

    private UiTheme th;
    private FrameLayout rootStack;
    private FrameLayout mainLayer;
    private FrameLayout subLayer;
    private LinearLayout topBar;
    private TextView topTitle;
    private TextView topSub;
    private LinearLayout topActions;
    private ScrollView mainScroll;
    private LinearLayout body;
    private UiWidgets.FlBottomNav bottomNav;
    private boolean floatingNav = true;
    private UiWidgets.FlBottomSheet activeSheet;

    private int page = 0;
    private int serviceFilter = 0;
    private int logFilter = 0;
    private int onboardingStep = 0;
    private String query = "";
    private SubPage subPage = SubPage.NONE;
    private String detailId = null;
    private String exportText = "";

    private int insetTop = 0;
    private int insetBottom = 0;
    private int insetLeft = 0;
    private int insetRight = 0;

    // Live-bound Home views for flicker-free incremental refresh
    private View homeHeroCard;
    private View homeHeroHalo;
    private View homeHeroDot;
    private TextView homeHeroState;
    private TextView homeHeroSub;
    private TextView homeHeroFooter;
    private TextView homePauseText;
    private UiWidgets.FlSwitch homeMasterSwitch;
    private TextView homeModeSub;
    private TextView homeStatTargets;
    private TextView homeStatIssues;
    private TextView homeStatChecks;
    private TextView homeStatRepairs;
    private LinearLayout homeAlertSlot;
    private Animator homeHeroPulse;

    private List<AccessibilityUtils.ServiceEntry> entries = new ArrayList<>();
    private AccessibilityUtils.BoundState boundState;
    private final Map<String, Drawable> iconCache = new HashMap<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable refreshTick = new Runnable() {
        @Override public void run() {
            if (page == 0 && subPage == SubPage.NONE && activeSheet == null) {
                updateHomeLive();
            }
            ui.postDelayed(this, 5000);
        }
    };

    // ---- Localization ----
    private String t(String cn, String en, String tw) {
        String pref = KeeperState.p(this).getString("language", "system");
        if ("zh-CN".equals(pref)) return cn;
        if ("zh-TW".equals(pref)) return tw;
        if ("en".equals(pref)) return en;
        String tag = getResources().getConfiguration().getLocales().get(0).toLanguageTag();
        if (tag.startsWith("zh")) {
            return (tag.contains("TW") || tag.contains("HK") || tag.contains("Hant")) ? tw : cn;
        }
        return en;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::onBackPressed);
        }
        scan();
        buildRootScaffold();
        if (!KeeperState.p(this).getBoolean("welcome", false)) {
            openSubPage(SubPage.ONBOARDING, null, false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        scan();
        if (subPage != SubPage.NONE) {
            renderSubPage(false);
        } else if (page == 0) {
            updateHomeLive();
        } else {
            renderMainTab(false);
        }
        ui.removeCallbacks(refreshTick);
        ui.postDelayed(refreshTick, 5000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(refreshTick);
        stopHomePulse();
    }

    @Override
    public void onBackPressed() {
        if (activeSheet != null) {
            activeSheet.dismiss();
            return;
        }
        if (subPage != SubPage.NONE) {
            closeSubPage();
            return;
        }
        if (subLayer != null && subLayer.getVisibility() == View.VISIBLE) return;
        if (page != 0) {
            page = 0;
            bottomNav.setActive(0, true);
            renderMainTab(true);
            return;
        }
        moveTaskToBack(true);
    }

    private void applySystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        View decor = w.getDecorView();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController ctrl = w.getInsetsController();
            if (ctrl != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ctrl.setSystemBarsAppearance(th.dark ? 0 : mask, mask);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (!th.dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private void buildRootScaffold() {
        stopHomePulse();

        th = UiTheme.resolve(this);
        applySystemBars();

        rootStack = new FrameLayout(this);
        rootStack.setBackgroundColor(th.bg);

        // Layer 0: 1st-level scaffold
        mainLayer = new FrameLayout(this);
        mainLayer.setBackgroundColor(th.bg);

        LinearLayout mainCol = column();

        // Top App Bar
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = column();
        topTitle = UiWidgets.label(this, "", 24f, th.fg, true);
        topSub = UiWidgets.label(this, "", 12.5f, th.muted, false);
        titleCol.addView(topTitle);
        titleCol.addView(topSub);
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));
        topActions = new LinearLayout(this);
        topActions.setOrientation(LinearLayout.HORIZONTAL);
        topActions.setGravity(Gravity.CENTER_VERTICAL);
        topBar.addView(topActions, new LinearLayout.LayoutParams(-2, -2));
        mainCol.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        // Body ScrollView
        mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        mainScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body = column();
        body.setClipChildren(false);
        body.setClipToPadding(false);
        mainScroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        mainCol.addView(mainScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Bottom Navigation Bar
        String[] navTitles = {
            t("首页", "Home", "首頁"),
            t("守护", "Services", "守護"),
            t("日志", "Logs", "日誌"),
            t("设置", "Settings", "設定")
        };
        floatingNav = KeeperState.p(this).getInt("nav_style", 1) == 1;
        bottomNav = new UiWidgets.FlBottomNav(this, th, navTitles, page, floatingNav, idx -> {
            if (idx == page) return;
            page = idx;
            renderMainTab(true);
        });
        LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(-1, -2);
        if (floatingNav) {
            navLp.leftMargin = dp(16);
            navLp.rightMargin = dp(16);
            navLp.bottomMargin = dp(4);
        }
        mainCol.addView(bottomNav, navLp);
        mainLayer.addView(mainCol, new FrameLayout.LayoutParams(-1, -1));


        rootStack.addView(mainLayer, new FrameLayout.LayoutParams(-1, -1));

        // Layer 1: 2nd-level page container
        subLayer = new FrameLayout(this);
        subLayer.setVisibility(View.GONE);
        subLayer.setClickable(true);
        rootStack.addView(subLayer, new FrameLayout.LayoutParams(-1, -1));

        setContentView(rootStack);

        rootStack.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                insetTop = sys.top;
                insetBottom = sys.bottom;
                insetLeft = sys.left;
                insetRight = sys.right;
            } else {
                insetTop = insets.getSystemWindowInsetTop();
                insetBottom = insets.getSystemWindowInsetBottom();
                insetLeft = insets.getSystemWindowInsetLeft();
                insetRight = insets.getSystemWindowInsetRight();
            }
            applyInsets();
            return insets;
        });

        applyInsets();
        renderMainTab(false);
        if (subPage != SubPage.NONE) {
            renderSubPage(false);
        }
    }

    private void applyInsets() {
        if (topBar != null) {
            topBar.setPadding(dp(18) + insetLeft, dp(10) + insetTop, dp(16) + insetRight, dp(10));
        }
        if (bottomNav != null) {
            if (floatingNav) {
                bottomNav.setPadding(insetLeft, dp(4), insetRight, dp(8) + insetBottom);
            } else {
                bottomNav.setPadding(insetLeft, 0, insetRight, insetBottom);
            }
        }
        if (subLayer != null && subLayer.getChildCount() > 0) {
            View subRoot = subLayer.getChildAt(0);
            subRoot.setPadding(insetLeft, 0, insetRight, 0);
        }
    }

    private void rebuildThemeLive() {
        SubPage savedSub = subPage;
        String savedDetail = detailId;
        buildRootScaffold();
        if (savedSub != SubPage.NONE) {
            subPage = savedSub;
            detailId = savedDetail;
            renderSubPage(false);
        }
    }

    // ---- 1st-Level Tab Routing ----
    private void renderMainTab(boolean animate) {
        stopHomePulse();
        topActions.removeAllViews();
        body.removeAllViews();
        homeMasterSwitch = null;
        body.setPadding(dp(16) + insetLeft, dp(6), dp(16) + insetRight,
                page == 0 ? dp(24) : dp(20));
        mainScroll.scrollTo(0, 0);

        if (page == 0) {
            topTitle.setText(t("首页", "Home", "首頁"));
            topSub.setVisibility(View.GONE);
            topActions.addView(UiWidgets.iconButton(
                    this, th, UiIcons.REFRESH, th.fg, th.surface,
                    t("立即检查", "Check now", "立即檢查"),
                    () -> { if (KeeperState.enabled(this)) { GuardService.request(this, GuardService.CHECK); updateHomeLive(); } else { toast(t("请先启动守护", "Start protection first", "請先啟動守護")); } }));
            buildHomePage();
        } else if (page == 1) {
            topTitle.setText(t("守护", "Services", "守護"));
            topSub.setText(t("管理并监控无障碍服务状态", "Monitor & manage accessibility services", "管理並監控無障礙服務狀態"));
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(dp(42), dp(42));
            gap.rightMargin = dp(8);
            FrameLayout refBtn = UiWidgets.iconButton(
                    this, th, UiIcons.REFRESH, th.fgSecondary, th.surfaceHigh,
                    t("刷新", "Refresh", "重新整理"), () -> { scan(); renderMainTab(false); toast(t("已刷新服务列表", "List refreshed", "已重新整理")); });
            topActions.addView(refBtn, gap);
            topActions.addView(UiWidgets.iconButton(
                    this, th, UiIcons.PLUS, th.primary, th.primarySoft,
                    t("手动添加", "Add component", "手動新增"), this::showManualAddSheet));
            buildServicesPage();
        } else if (page == 2) {
            topTitle.setText(t("日志", "Logs", "日誌"));
            topSub.setText(t("点击单条日志可展开详情与复制", "Tap any entry to expand & copy", "點擊單筆日誌可展開詳情與複製"));
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(dp(42), dp(42));
            gap.rightMargin = dp(8);
            FrameLayout diagBtn = UiWidgets.iconButton(
                    this, th, UiIcons.INFO, th.fgSecondary, th.surfaceHigh,
                    t("诊断报告", "Diagnostics", "診斷報告"),
                    () -> openSubPage(SubPage.DIAGNOSTICS, null, true));
            topActions.addView(diagBtn, gap);
            topActions.addView(UiWidgets.iconButton(
                    this, th, UiIcons.EXPORT, th.primary, th.primarySoft,
                    t("导出日志", "Export logs", "匯出日誌"), this::showExportLogsSheet));
            buildLogsPage();
        } else {
            topTitle.setText(t("设置", "Settings", "設定"));
            topSub.setText(t("权限、外观、数据与关于", "Permissions, theme, data & about", "權限、外觀、資料與關於"));
            buildSettingsPage();
        }

        topSub.setVisibility(View.GONE);
        if (animate) {
            UiMotion.animateFadeThrough(body);
        }
    }

    // ==================== PAGE 0: HOME (FlClash Bento Dashboard) ====================
    private void buildHomePage() {
        LinearLayout hero = column();
        hero.setPadding(dp(16), dp(16), dp(16), dp(14));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, -2);
        heroLp.bottomMargin = dp(10);
        homeHeroCard = hero;

        LinearLayout heroTop = row();
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        ImageView heroIcon = new ImageView(this);
        heroIcon.setBackground(th.rounded(th.primaryContainer, dp(10)));
        heroIcon.setPadding(dp(7), dp(7), dp(7), dp(7));
        heroIcon.setImageDrawable(UiIcons.get(this, UiIcons.SHIELD, th.primary, 20));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        iconLp.rightMargin = dp(10);
        heroTop.addView(heroIcon, iconLp);
        heroTop.addView(UiWidgets.label(this, t("守护状态", "Protection", "守護狀態"), 16f, th.fg, true));
        LinearLayout statusPill = row();
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPill.setPadding(dp(8), dp(4), dp(8), dp(4));
        homeHeroHalo = new View(this);
        homeHeroDot = new View(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotLp.rightMargin = dp(5);
        statusPill.addView(homeHeroDot, dotLp);
        homeHeroState = UiWidgets.label(this, "", 11.5f, th.ok, true);
        statusPill.addView(homeHeroState, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-2, -2);
        statusLp.leftMargin = dp(8);
        heroTop.addView(statusPill, statusLp);
        hero.addView(heroTop);

        LinearLayout runtimeRow = row();
        runtimeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout runtimeCol = column();
        runtimeCol.addView(UiWidgets.label(this, t("累计守护时长", "Total protection time", "累計守護時長"), 12f, th.muted, false));
        homeHeroSub = UiWidgets.label(this, "00:00:00", 30f, th.fg, true);
        homeHeroSub.setPadding(0, dp(3), 0, dp(2));
        runtimeCol.addView(homeHeroSub);
        runtimeCol.addView(UiWidgets.label(this, t("本地运行 · 无需联网", "Local · offline", "本地執行 · 無需連網"), 11.5f, th.muted, false));
        runtimeRow.addView(runtimeCol, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout switchCol = column();
        switchCol.setGravity(Gravity.CENTER);
        homeMasterSwitch = new UiWidgets.FlSwitch(this, th, KeeperState.enabled(this));
        homeMasterSwitch.setContentDescription(t("全局守护开关", "Global protection switch", "全域守護開關"));
        homeMasterSwitch.setOnClickListener(v -> toggleGlobalProtection());
        switchCol.addView(homeMasterSwitch, new LinearLayout.LayoutParams(dp(50), dp(30)));
        TextView switchLabel = UiWidgets.label(this, t("守护开关", "Protection switch", "守護開關"), 11f, th.muted, false);
        switchLabel.setGravity(Gravity.CENTER);
        switchCol.addView(switchLabel, new LinearLayout.LayoutParams(-2, -2));
        runtimeRow.addView(switchCol, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams runtimeLp = new LinearLayout.LayoutParams(-1, -2);
        runtimeLp.topMargin = dp(16);
        hero.addView(runtimeRow, runtimeLp);

        LinearLayout actions = row();
        actions.setGravity(Gravity.CENTER_VERTICAL);
        homeHeroFooter = UiWidgets.label(this, "", 11.5f, th.muted, false);
        actions.addView(homeHeroFooter, new LinearLayout.LayoutParams(0, -2, 1f));
        homePauseText = UiWidgets.label(this, t("暂停守护", "Pause", "暫停守護"), 13f, th.primary, true);
        homePauseText.setGravity(Gravity.CENTER);
        homePauseText.setMinimumHeight(dp(44));
        homePauseText.setPadding(dp(12), 0, 0, 0);
        homePauseText.setOnClickListener(v -> showPauseSheet("*"));
        actions.addView(homePauseText, new LinearLayout.LayoutParams(-2, -2));
        hero.addView(actions);
        body.addView(hero, heroLp);

        // 2. Mode Quick-Switch Card (FlClash Outbound Mode style)
        LinearLayout modeCard = column();
        modeCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        modeCard.setBackground(th.roundedStroke(th.surface, th.outlineVariant, dp(1), dp(16)));
        LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(-1, -2);
        mcLp.bottomMargin = dp(12);

        LinearLayout modeHeader = row();
        modeHeader.setGravity(Gravity.CENTER_VERTICAL);
        ImageView modeIcon = new ImageView(this);
        modeIcon.setImageDrawable(UiIcons.get(this, UiIcons.CLOCK, th.primary, 17));
        LinearLayout.LayoutParams miLp = new LinearLayout.LayoutParams(dp(17), dp(17));
        miLp.rightMargin = dp(7);
        modeHeader.addView(modeIcon, miLp);
        modeHeader.addView(UiWidgets.label(this, t("守护模式", "Guard Mode", "守護模式"), 14.5f, th.fg, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        homeModeSub = UiWidgets.label(this, "", 12f, th.muted, false);
        modeCard.addView(modeHeader);

        String[] modeLabels = {
            t("省电", "Battery", "省電"),
            t("均衡", "Balanced", "均衡"),
            t("高可靠", "High", "高可靠")
        };
        UiWidgets.SegmentedControl modeSeg = new UiWidgets.SegmentedControl(
                this, th, modeLabels, KeeperState.mode(this), idx -> {
                    KeeperState.p(this).edit().putInt("mode", idx).apply();
                    if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                    updateHomeLive();
                });
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(-1, dp(44));
        segLp.topMargin = dp(10);
        modeCard.addView(modeSeg, segLp);
        homeModeSub.setPadding(0, dp(10), 0, 0);
        modeCard.addView(homeModeSub);
        // Metrics precede mode selection in the approved dashboard.

        // 3. 2-Column Bento Metric Cards
        LinearLayout bentoRow = row();
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(-1, -2);
        brLp.bottomMargin = dp(12);

        // Left Bento: Targets & Issues
        LinearLayout leftCard = column();
        leftCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        leftCard.setBackground(th.rippleSurface(this, 16));
        leftCard.setClickable(true);
        UiMotion.attachPressSpring(leftCard);
        leftCard.setOnClickListener(v -> {
            page = 1;
            bottomNav.setActive(1, true);
            renderMainTab(true);
        });
        LinearLayout lHead = row();
        lHead.setGravity(Gravity.CENTER_VERTICAL);
        ImageView lIc = new ImageView(this);
        lIc.setImageDrawable(UiIcons.get(this, UiIcons.SHIELD, th.primary, 17));
        LinearLayout.LayoutParams licLp = new LinearLayout.LayoutParams(dp(17), dp(17));
        licLp.rightMargin = dp(6);
        lHead.addView(lIc, licLp);
        lHead.addView(UiWidgets.label(this, t("守护对象", "Protected", "守護對象"), 12f, th.muted, false));
        leftCard.addView(lHead);
        homeStatTargets = UiWidgets.label(this, "0", 28f, th.fg, true);
        homeStatTargets.setPadding(0, dp(6), 0, dp(2));
        leftCard.addView(homeStatTargets);
        homeStatIssues = UiWidgets.label(this, "", 12f, th.muted, false);
        leftCard.addView(homeStatIssues);
        LinearLayout.LayoutParams lcLp = new LinearLayout.LayoutParams(0, -2, 1f);
        lcLp.rightMargin = dp(6);
        bentoRow.addView(leftCard, lcLp);

        // Right Bento: Checks & Repairs
        LinearLayout rightCard = column();
        rightCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        rightCard.setBackground(th.rippleSurface(this, 16));
        rightCard.setClickable(true);
        UiMotion.attachPressSpring(rightCard);
        rightCard.setOnClickListener(v -> {
            page = 2;
            bottomNav.setActive(2, true);
            renderMainTab(true);
        });
        LinearLayout rHead = row();
        rHead.setGravity(Gravity.CENTER_VERTICAL);
        ImageView rIc = new ImageView(this);
        rIc.setImageDrawable(UiIcons.get(this, UiIcons.LOGS, th.primary, 17));
        LinearLayout.LayoutParams ricLp = new LinearLayout.LayoutParams(dp(17), dp(17));
        ricLp.rightMargin = dp(6);
        rHead.addView(rIc, ricLp);
        rHead.addView(UiWidgets.label(this, t("累计检查", "Total checks", "累計檢查"), 12f, th.muted, false));
        rightCard.addView(rHead);
        homeStatChecks = UiWidgets.label(this, "0", 28f, th.fg, true);
        homeStatChecks.setPadding(0, dp(6), 0, dp(2));
        rightCard.addView(homeStatChecks);
        homeStatRepairs = UiWidgets.label(this, "", 12f, th.muted, false);
        rightCard.addView(homeStatRepairs);
        LinearLayout.LayoutParams rcLp = new LinearLayout.LayoutParams(0, -2, 1f);
        rcLp.leftMargin = dp(6);
        bentoRow.addView(rightCard, rcLp);
        body.addView(bentoRow, brLp);
        body.addView(modeCard, mcLp);

        // 4. Alerts / Permission Health Slot
        homeAlertSlot = column();
        body.addView(homeAlertSlot, new LinearLayout.LayoutParams(-1, -2));

        updateHomeLive();
        // The root transition is sufficient; no staggered re-entry of every card.
    }

    private void updateHomeLive() {
        if (homeHeroCard == null) return;
        boundState = AccessibilityUtils.getBoundState(this);
        boolean enabled = KeeperState.enabled(this);
        boolean allowed = KeeperState.allowed(this);
        boolean globalOn = KeeperState.globallyOn(this);
        boolean globalPaused = KeeperState.pause(this, "*") > System.currentTimeMillis();
        boolean running = GuardService.isRunning();
        Set<String> targets = KeeperState.targets(this);

        boolean issue = enabled && (!allowed || !globalOn);
        boolean activeOk = enabled && allowed && globalOn && !globalPaused && running;

        String stateText = !enabled ? t("守护未开启", "Stopped", "守護未開啟")
                : !allowed ? t("缺少写入权限", "Permission required", "缺少寫入權限")
                : !globalOn ? t("系统无障碍已关闭", "Accessibility off", "系統無障礙已關閉")
                : globalPaused ? t("全局已暂停", "Paused", "全域已暫停")
                : running ? t("守护运行中", "Monitoring", "守護執行中")
                : t("后台待唤醒", "Standby", "背景待喚醒");

        int dotColor = issue ? th.error : activeOk ? th.ok : globalPaused ? th.warn : th.muted;
        homeHeroCard.setBackground(th.heroGradient(this, activeOk, issue));
        homeHeroDot.setBackground(th.rounded(dotColor, dp(99)));
        stopHomePulse();
        homeHeroHalo.setVisibility(View.GONE);

        homeHeroState.setText(activeOk ? t("运行中", "Running", "執行中") : stateText);
        homeHeroState.setTextColor(dotColor);
        ((View) homeHeroState.getParent()).setBackground(th.rounded(activeOk ? th.okContainer : issue ? th.errorContainer : th.surfaceHigh, dp(20)));
        homeHeroFooter.setText(activeOk ? t("监控正常", "Monitoring", "監控正常") : stateText);
        homePauseText.setText(globalPaused ? t("恢复守护", "Resume", "恢復守護") : t("暂停守护", "Pause", "暫停守護"));
        if (homeMasterSwitch != null) homeMasterSwitch.setChecked(enabled, true);
        long runtimeSec = Math.max(0, KeeperState.stat(this, "runtime_ms") / 1000L);
        homeHeroSub.setText(String.format(Locale.ROOT, "%02d:%02d:%02d", runtimeSec / 3600, (runtimeSec / 60) % 60, runtimeSec % 60));

        int m = KeeperState.mode(this);
        int onSec = KeeperState.PERIODS[m][0];
        int offSec = KeeperState.PERIODS[m][1];
        homeModeSub.setText(t("亮屏 " + onSec + "s · 锁屏 " + offSec + "s",
                "On " + onSec + "s · Off " + offSec + "s",
                "亮屏 " + onSec + "s · 鎖屏 " + offSec + "s"));

        List<String> abnormal = new ArrayList<>();
        AccessibilityUtils.BoundState runtime = currentBoundState();
        for (String id : targets) {
            boolean enabledInSettings = KeeperState.enabledService(this, id);
            boolean notConnected = enabledInSettings
                    && (!runtime.reliable || !AccessibilityUtils.isBound(runtime, id));
            if (KeeperState.failed(this, id) || !KeeperState.valid(this, id)
                    || !enabledInSettings || KeeperState.paused(this, id)
                    || !KeeperState.identityMatches(this, id) || notConnected) {
                abnormal.add(id);
            }
        }
        homeStatTargets.setText(String.valueOf(targets.size()));
        homeStatIssues.setText(abnormal.isEmpty()
                ? t("全部状态正常", "All healthy", "全部狀態正常")
                : t(abnormal.size() + " 项需关注", abnormal.size() + " need attention", abnormal.size() + " 項需關注"));
        homeStatIssues.setTextColor(abnormal.isEmpty() ? th.ok : th.warn);

        long checks = KeeperState.stat(this, "checks");
        long repairs = KeeperState.stat(this, "repairs");
        homeStatChecks.setText(String.valueOf(checks));
        homeStatRepairs.setText(t("已修复 " + repairs + " 次", repairs + " repaired", "已修復 " + repairs + " 次"));



        // Rebuild Alerts / Permission Health Slot cleanly
        homeAlertSlot.removeAllViews();
        if (!allowed) {
            LinearLayout card = UiWidgets.groupedCard(this, th);
            card.setBackground(th.roundedStroke(th.errorContainer, UiTheme.withAlpha(th.error, 110), dp(1), dp(20)));
            card.addView(UiWidgets.settingRow(
                    this, th, UiIcons.KEY, th.error, UiTheme.withAlpha(th.error, 34),
                    t("尚未授予 WRITE_SECURE_SETTINGS", "WRITE_SECURE_SETTINGS missing", "尚未授予 WRITE_SECURE_SETTINGS"),
                    t("点击前往权限与兼容中心，支持 Shizuku 或 ADB 一键配置",
                            "Open Permission Center for Shizuku or ADB setup",
                            "點擊前往權限與相容中心，支援 Shizuku 或 ADB 設定"),
                    t("去配置", "Setup", "去設定"), null,
                    () -> openSubPage(SubPage.PERMISSIONS, null, true)));
            homeAlertSlot.addView(card);
        } else {
            LinearLayout strip = UiWidgets.groupedCard(this, th);
            strip.addView(UiWidgets.settingRow(
                    this, th, UiIcons.CHECK_CIRCLE, th.ok, th.okContainer,
                    t("授权就绪", "Permissions Ready", "授權就緒"),
                    "WRITE_SECURE_SETTINGS · " + ShizukuGrant.status(),
                    null, null,
                    () -> openSubPage(SubPage.PERMISSIONS, null, true)));
            homeAlertSlot.addView(strip);
        }

        if (!abnormal.isEmpty()) {
            homeAlertSlot.addView(UiWidgets.sectionLabel(this, th,
                    t("异常与暂停项 (" + abnormal.size() + ")", "Alerts (" + abnormal.size() + ")", "異常與暫停項 (" + abnormal.size() + ")")));
            LinearLayout box = UiWidgets.groupedCard(this, th);
            Map<String, String> labels = buildLabelMap();
            for (int i = 0; i < abnormal.size(); i++) {
                String id = abnormal.get(i);
                if (i > 0) box.addView(UiWidgets.insetDivider(this, th, 62));
                StatusInfo st = statusInfo(id);
                box.addView(UiWidgets.settingRow(
                        this, th, st.icon, st.fg, st.bg,
                        labels.containsKey(id) ? labels.get(id) : shortComponent(id),
                        st.text, null, null,
                        () -> openSubPage(SubPage.DETAIL, id, true)));
            }
            homeAlertSlot.addView(box);
        }
    }

    private void stopHomePulse() {
        if (homeHeroPulse != null) {
            homeHeroPulse.cancel();
            homeHeroPulse = null;
        }
    }

    private void toggleGlobalProtection() {
        boolean active = KeeperState.enabled(this);
        if (!active && !KeeperState.allowed(this)) {
            openSubPage(SubPage.PERMISSIONS, null, true);
            return;
        }
        KeeperState.p(this).edit().putBoolean("enabled", !active).apply();
        if (active) {
            stopService(new Intent(this, GuardService.class));
        } else {
            GuardService.request(this, GuardService.CHECK);
            RecoveryJob.schedule(this);
        }
        updateHomeLive();
    }

    // ==================== PAGE 1: SERVICES ====================
    private void buildServicesPage() {
        // Integrated Search Bar
        LinearLayout searchWrap = row();
        searchWrap.setGravity(Gravity.CENTER_VERTICAL);
        searchWrap.setPadding(dp(14), dp(4), dp(8), dp(4));
        searchWrap.setBackground(th.roundedStroke(th.surface, th.outlineVariant, dp(1), dp(16)));
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(-1, dp(48));
        swLp.bottomMargin = dp(10);

        ImageView sIc = new ImageView(this);
        sIc.setImageDrawable(UiIcons.get(this, UiIcons.SEARCH, th.muted, 18));
        LinearLayout.LayoutParams sicLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        sicLp.rightMargin = dp(10);
        searchWrap.addView(sIc, sicLp);

        EditText searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setTextColor(th.fg);
        searchInput.setHintTextColor(th.muted);
        searchInput.setTextSize(14.5f);
        searchInput.setHint(t("搜索应用名称或服务组件", "Search app or service component", "搜尋應用程式或服務元件"));
        searchInput.setText(query);
        searchWrap.addView(searchInput, new LinearLayout.LayoutParams(0, -1, 1f));

        FrameLayout clearBtn = UiWidgets.iconButton(
                this, th, UiIcons.CLOSE, th.muted, Color.TRANSPARENT, "Clear", () -> searchInput.setText(""));
        clearBtn.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        searchWrap.addView(clearBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        body.addView(searchWrap, swLp);

        // Count summary for filter badges
        TreeMap<String, String> map = buildLabelMap();
        int totalAll = map.size();
        int totalSel = 0;
        int totalDis = 0;
        for (String id : map.keySet()) {
            if (KeeperState.selected(this, id)) totalSel++;
            if (!KeeperState.enabledService(this, id)) totalDis++;
        }

        String[] filterLabels = {
            t("全部", "All", "全部") + " " + totalAll,
            t("已守护", "Protected", "已守護") + " " + totalSel,
            t("已关闭", "Disabled", "已關閉") + " " + totalDis
        };
        LinearLayout listBox = column();
        UiWidgets.SegmentedControl seg = new UiWidgets.SegmentedControl(
                this, th, filterLabels, serviceFilter, idx -> {
                    serviceFilter = idx;
                    populateServicesList(listBox, map);
                });
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(-1, dp(44));
        segLp.bottomMargin = dp(12);
        body.addView(seg, segLp);
        body.addView(UiWidgets.sectionLabel(this, th, t("服务列表", "Services", "服務列表")));
        body.addView(listBox, new LinearLayout.LayoutParams(-1, -2));
        populateServicesList(listBox, map);
        body.addView(UiWidgets.pillButton(this, th, UiIcons.PLUS,
                t("手动添加组件", "Add component", "手動新增元件"), th.primary, th.onPrimary, 0, this::showManualAddSheet));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString();
                clearBtn.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                populateServicesList(listBox, map);
            }
            @Override public void afterTextChanged(Editable e) {}
        });
    }

    private void populateServicesList(LinearLayout container, TreeMap<String, String> map) {
        container.removeAllViews();
        List<String> ids = new ArrayList<>(map.keySet());
        ids.sort((a, b) -> {
            int c = Boolean.compare(KeeperState.selected(this, b), KeeperState.selected(this, a));
            return c != 0 ? c : map.get(a).compareToIgnoreCase(map.get(b));
        });

        String q = query.toLowerCase(Locale.ROOT).trim();
        int shown = 0;
        LinearLayout grouped = UiWidgets.groupedCard(this, th);
        for (String id : ids) {
            boolean sel = KeeperState.selected(this, id);
            if (serviceFilter == 1 && !sel) continue;
            if (serviceFilter == 2 && KeeperState.enabledService(this, id)) continue;
            if (!q.isEmpty() && !(map.get(id) + " " + id).toLowerCase(Locale.ROOT).contains(q)) continue;

            shown++;
            LinearLayout card = row();
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(11), dp(14), dp(11));
            card.setBackground(th.rippleRounded(Color.TRANSPARENT, 0, 0, dp(12)));
            card.setClickable(true);
            card.setFocusable(true);
            UiMotion.attachPressSpring(card);
            card.setOnClickListener(v -> openSubPage(SubPage.DETAIL, id, true));


            // Real App Icon
            ImageView appIcon = new ImageView(this);
            Drawable d = loadAppIcon(id);
            if (d != null) {
                appIcon.setImageDrawable(d);
            } else {
                appIcon.setBackground(th.rounded(th.primarySoft, dp(12)));
                appIcon.setPadding(dp(8), dp(8), dp(8), dp(8));
                appIcon.setImageDrawable(UiIcons.get(this, UiIcons.SHIELD, th.primary, 22));
            }
            LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            icLp.rightMargin = dp(12);
            card.addView(appIcon, icLp);

            LinearLayout info = column();
            TextView nameTv = UiWidgets.label(this, map.get(id), 14.5f, th.fg, true);
            nameTv.setMaxLines(2);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(nameTv);
            String desc = KeeperState.enabledService(this, id)
                    ? t("系统已启用", "System enabled", "系統已啟用")
                    : t("系统未启用", "System disabled", "系統未啟用");
            desc += " · " + (sel ? t("守护中", "Protected", "守護中") : t("未加入守护", "Not protected", "未加入守護"));
            TextView sub = UiWidgets.label(this, desc, 11.5f, th.muted, false);
            sub.setPadding(0, dp(3), 0, 0);
            info.addView(sub);
            card.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));
            StatusInfo st = statusInfo(id);
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(-2, -2);
            badgeLp.leftMargin = dp(5);
            card.addView(UiWidgets.statusBadge(this, th, st.icon, st.text, st.fg, st.bg), badgeLp);
            ImageView chev = new ImageView(this);
            chev.setImageDrawable(UiIcons.get(this, UiIcons.CHEVRON_RIGHT, th.muted, 18));
            LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(dp(18), dp(18));
            chLp.leftMargin = dp(8);
            card.addView(chev, chLp);

            if (shown > 1) grouped.addView(UiWidgets.insetDivider(this, th, 66));
            grouped.addView(card, new LinearLayout.LayoutParams(-1, -2));
        }

        if (shown > 0) container.addView(grouped);
        if (shown == 0) {
            container.addView(emptyCard(t("没有匹配的无障碍服务", "No matching services", "沒有符合的無障礙服務")));
        }
    }

    // ==================== PAGE 2: LOGS ====================
    private void buildLogsPage() {
        LinearLayout summary = UiWidgets.groupedCard(this, th);
        summary.setPadding(dp(14), dp(14), dp(14), dp(12));
        long bytes = getDatabasePath("keeper.db").length() + getDatabasePath("keeper.db-wal").length();
        int cap = Math.max(5, KeeperState.p(this).getInt("mb", 10));
        int days = KeeperState.p(this).getInt("days", 30);
        LinearLayout heading = row();
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(UiWidgets.label(this, t("运行记录", "Activity", "執行記錄"), 16f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1f));
        heading.addView(UiWidgets.label(this, String.format(Locale.ROOT, "%.2f MB", bytes / 1048576.0), 15f, th.primary, true));
        summary.addView(heading);
        summary.addView(UiWidgets.label(this, t("本地存储 · 保留 ", "Local storage · Retention ", "本地儲存 · 保留 ") + (days == 0 ? t("永久", "Forever", "永久") : days + t(" 天", " days", " 天")), 11.5f, th.muted, false));
        LinearLayout track = row(); track.setBackground(th.rounded(th.surfaceHighest, dp(4)));
        float ratio = Math.min(1f, Math.max(0.005f, bytes / (cap * 1048576f)));
        View fill = new View(this); fill.setBackground(th.rounded(th.primary, dp(4)));
        track.addView(fill, new LinearLayout.LayoutParams(0, -1, ratio));
        track.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 1f - ratio));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(-1, dp(5));
        trackLp.topMargin = dp(12); trackLp.bottomMargin = dp(12); summary.addView(track, trackLp);
        String[] lvls = {t("全部", "All", "全部"), "INFO", "WARN", "ERROR"};
        LinearLayout listBox = column();
        UiWidgets.SegmentedControl seg = new UiWidgets.SegmentedControl(this, th, lvls, logFilter, idx -> {
            logFilter = idx; populateLogsList(listBox, null, 4);
        });
        summary.addView(seg, new LinearLayout.LayoutParams(-1, dp(42)));
        body.addView(summary);
        body.addView(listBox, new LinearLayout.LayoutParams(-1, -2));
        populateLogsList(listBox, null, 4);
        body.addView(UiWidgets.pillButton(this, th, 0, t("导出日志", "Export logs", "匯出日誌"), th.primary, th.onPrimary, 0, this::showExportLogsSheet));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2); dl.topMargin = dp(8);
        body.addView(UiWidgets.pillButton(this, th, 0, t("生成诊断报告", "Diagnostics", "產生診斷報告"), th.primaryContainer, th.primary, 0, () -> openSubPage(SubPage.DIAGNOSTICS, null, true)), dl);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2); ml.topMargin = dp(8);
        body.addView(UiWidgets.pillButton(this, th, 0, t("查看更多日志", "Show more", "查看更多日誌"), th.surface, th.primary, th.outlineVariant, () -> populateLogsList(listBox, null, 150)), ml);
    }

    private String eventTitle(String msg) {
        switch (msg) {
            case "CONNECTED": return t("服务已连接", "Service connected", "服務已連線");
            case "ENABLED_NOT_CONNECTED": return t("尚未建立连接", "Not connected", "尚未建立連線");
            case "CONNECTION_UNREADABLE": return t("连接状态不可读取", "Connection unavailable", "連線狀態無法讀取");
            case "DISABLED": return t("服务已关闭", "Service disabled", "服務已關閉");
            case "PAUSED": return t("守护已暂停", "Protection paused", "守護已暫停");
            case "FAILED": return t("修复失败", "Repair failed", "修復失敗");
            case "MISSING": return t("组件不可用", "Component unavailable", "元件無法使用");
            case "Accessibility service connection verified after restore": return t("恢复后连接已验证", "Connection verified after restore", "恢復後連線已驗證");
            case "Restore requested; awaiting verification": return t("已请求恢复，等待验证", "Restore requested", "已請求恢復，等待驗證");
            case "Accessibility service enabled manually from Keeper": return t("手动开启无障碍服务", "Service manually enabled", "手動開啟無障礙服務");
            default: return msg;
        }
    }

    private void populateLogsList(LinearLayout container, String componentFilter, int limit) {
        container.removeAllViews();
        String lvl = (componentFilter != null || logFilter == 0) ? null : new String[]{"", "INFO", "WARN", "ERROR"}[logFilter];
        JSONArray arr = KeeperState.logs(this, lvl, componentFilter, limit);
        if (arr.length() == 0) { container.addView(emptyCard(t("暂无运行日志", "No events yet", "暫無執行日誌"))); return; }
        Map<String, String> names = buildLabelMap();
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        String currentDay = "";
        LinearLayout grouped = null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject j = arr.optJSONObject(i); if (j == null) continue;
            String lv = j.optString("level", "INFO"), comp = j.optString("component", ""), msg = j.optString("message", "");
            Date date = new Date(j.optLong("time"));
            String day = dayFmt.format(date);
            if (!day.equals(currentDay)) { currentDay = day; container.addView(UiWidgets.sectionLabel(this, th, day)); grouped = UiWidgets.groupedCard(this, th); container.addView(grouped); }
            int fg = "ERROR".equals(lv) ? th.error : "WARN".equals(lv) ? th.warn : th.primary;
            int bg = "ERROR".equals(lv) ? th.errorContainer : "WARN".equals(lv) ? th.warnContainer : th.primaryContainer;
            int icon = "ERROR".equals(lv) ? UiIcons.ERROR : "WARN".equals(lv) ? UiIcons.WARN : UiIcons.CHECK;
            LinearLayout card = column(); card.setPadding(dp(12), dp(10), dp(12), dp(10));
            card.setBackground(th.rippleRounded(Color.TRANSPARENT, 0, 0, dp(12)));
            LinearLayout line = row(); line.setGravity(Gravity.CENTER_VERTICAL);
            ImageView iv = new ImageView(this); iv.setPadding(dp(8), dp(8), dp(8), dp(8)); iv.setBackground(th.rounded(bg, dp(11))); iv.setImageDrawable(UiIcons.get(this, icon, fg, 18));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36)); ilp.rightMargin = dp(10); line.addView(iv, ilp);
            LinearLayout info = column(); String name = names.get(comp);
            TextView nameTv = UiWidgets.label(this, (name == null || name.isEmpty() ? "" : name + " · ") + eventTitle(msg), 13f, th.fg, true);
            nameTv.setMaxLines(2); nameTv.setEllipsize(TextUtils.TruncateAt.END); info.addView(nameTv);
            info.addView(UiWidgets.label(this, timeFmt.format(date), 11f, th.muted, false));
            line.addView(info, new LinearLayout.LayoutParams(0, -2, 1f)); line.addView(UiWidgets.label(this, lv, 10.5f, fg, false)); card.addView(line);
            LinearLayout detail = column(); detail.setVisibility(View.GONE); detail.setPadding(dp(46), dp(8), 0, 0);
            TextView raw = UiWidgets.label(this, (comp.isEmpty() ? "" : comp + "\n") + msg, 12f, th.fgSecondary, false); raw.setTextIsSelectable(true); detail.addView(raw);
            detail.addView(UiWidgets.pillButton(this, th, UiIcons.COPY, t("复制该条日志", "Copy entry", "複製此筆日誌"), th.surfaceHigh, th.fg, 0, () -> copyText("Log", day + " " + timeFmt.format(date) + " [" + lv + "] " + comp + " " + msg)));
            card.addView(detail); card.setOnClickListener(v -> UiMotion.animateExpandCollapse(detail, detail.getVisibility() != View.VISIBLE));
            if (grouped.getChildCount() > 0) grouped.addView(UiWidgets.insetDivider(this, th, 58)); grouped.addView(card);
        }
    }

    // ==================== PAGE 3: SETTINGS ====================
    private void roseRow(LinearLayout card, int icon, String title, String value, Runnable action) {
        if (card.getChildCount() > 0) card.addView(UiWidgets.insetDivider(this, th, 46));
        card.addView(UiWidgets.settingRow(this, th, icon, th.fgSecondary, th.primaryContainer, title, null, value, null, action));
    }

    private String modeName() {
        return new String[]{t("省电","Battery","省電"),t("均衡","Balanced","均衡"),t("高可靠","High","高可靠")}[KeeperState.mode(this)];
    }

    private void chooseMode() {
        showOptionSheet(t("守护模式","Guard mode","守護模式"), null,
                new String[]{t("省电","Battery","省電"),t("均衡","Balanced","均衡"),t("高可靠","High","高可靠")},
                KeeperState.mode(this), idx -> {
                    KeeperState.p(this).edit().putInt("mode", idx).apply();
                    if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                    renderMainTab(false);
                });
    }

    private void openBackupChoices() {
        showOptionSheet(t("配置备份","Configuration backup","設定備份"), null,
                new String[]{t("导出配置","Export configuration","匯出設定"),t("导入配置","Import configuration","匯入設定")}, -1, idx -> {
                    if (idx == 0) {
                        try { exportFile("keeper-config.json", "application/json", KeeperState.backup(this).toString(2)); }
                        catch (Exception e) { toast(e.toString()); }
                    } else {
                        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json")
                                .addCategory(Intent.CATEGORY_OPENABLE), IMPORT_REQ);
                    }
                });
    }

    private void buildSettingsPage() {
        body.addView(UiWidgets.sectionLabel(this, th, t("权限与系统","Permissions & system","權限與系統")));
        LinearLayout g1 = UiWidgets.groupedCard(this, th);
        roseRow(g1, UiIcons.KEY, t("权限管理","Permissions","權限管理"),
                KeeperState.allowed(this) ? t("已授权","Granted","已授權") : t("未授权","Missing","未授權"),
                () -> openSubPage(SubPage.PERMISSIONS, null, true));
        roseRow(g1, UiIcons.SHIELD, t("后台运行设置","Background settings","背景執行設定"), t("推荐","Recommended","推薦"),
                () -> openIntent(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        String brand = KeeperState.p(this).getString("brand","auto");
        roseRow(g1, UiIcons.PHONE, t("系统品牌","System brand","系統品牌"), "auto".equals(brand) ? Build.BRAND : brand, this::showBrandSheet);
        roseRow(g1, UiIcons.CHECK, t("首次配置向导","Setup wizard","首次設定精靈"), null,
                () -> { onboardingStep = 0; openSubPage(SubPage.ONBOARDING, null, true); });
        body.addView(g1);
        body.addView(UiWidgets.sectionLabel(this, th, t("个性化","Personalization","個人化")));
        LinearLayout g2 = UiWidgets.groupedCard(this, th);
        roseRow(g2, UiIcons.PALETTE, t("外观设置","Appearance","外觀設定"), currentThemeSummary(), () -> openSubPage(SubPage.APPEARANCE, null, true));
        roseRow(g2, UiIcons.SHIELD, t("守护模式","Guard mode","守護模式"), modeName(), this::chooseMode);
        roseRow(g2, UiIcons.LOGS, t("语言","Language","語言"), currentLanguageLabel(), this::showLanguageSheet);
        body.addView(g2);
        body.addView(UiWidgets.sectionLabel(this, th, t("数据与维护","Data & maintenance","資料與維護")));
        LinearLayout g3 = UiWidgets.groupedCard(this, th);
        int days = KeeperState.p(this).getInt("days",30);
        roseRow(g3, UiIcons.CLOCK, t("日志保留","Log retention","日誌保留"), days == 0 ? t("永久","Forever","永久") : days + t(" 天"," days"," 天"), this::showLogDaysSheet);
        roseRow(g3, UiIcons.EXPORT, t("配置备份","Configuration backup","設定備份"), null, this::openBackupChoices);
        roseRow(g3, UiIcons.INFO, t("诊断报告","Diagnostics","診斷報告"), null, () -> openSubPage(SubPage.DIAGNOSTICS,null,true));
        roseRow(g3, UiIcons.LOGS, t("日志容量上限","Log capacity","日誌容量上限"), KeeperState.p(this).getInt("mb",10) + " MB", this::showLogCapSheet);
        roseRow(g3, UiIcons.TRASH, t("分类重置数据","Reset data","分類重設資料"), null, this::showResetSheet);
        body.addView(g3);
        body.addView(UiWidgets.sectionLabel(this, th, t("关于","About","關於")));
        LinearLayout g4 = UiWidgets.groupedCard(this, th);
        roseRow(g4, UiIcons.SHIELD, t("关于无障碍守护","About Accessibility Keeper","關於無障礙守護"), APP_VER, () -> openSubPage(SubPage.ABOUT,null,true));
        body.addView(g4);
    }

    // ==================== 2ND-LEVEL SUB-PAGES ====================
    private void openSubPage(SubPage target, String paramId, boolean animate) {
        stopHomePulse();
        subPage = target;
        detailId = paramId;
        renderSubPage(animate);
    }

    private void closeSubPage() {
        if (subPage == SubPage.NONE) return;
        final View outgoing = subLayer.getChildCount() > 0 ? subLayer.getChildAt(0) : null;
        subPage = SubPage.NONE;
        detailId = null;
        if (outgoing == null) {
            subLayer.setVisibility(View.GONE);
            refreshMainAfterSub();
            return;
        }
        UiMotion.animateSlideOut(outgoing, mainLayer, () -> {
            subLayer.removeAllViews();
            subLayer.setVisibility(View.GONE);
            refreshMainAfterSub();
        });
    }

    private void refreshMainAfterSub() {
        if (page == 0) updateHomeLive();
        else renderMainTab(false);
    }

    private void renderSubPage(boolean animate) {
        subLayer.removeAllViews();
        subLayer.setVisibility(View.VISIBLE);

        LinearLayout container = new UiWidgets.SwipeBackLayout(this, this::closeSubPage);
        container.setBackgroundColor(th.bg);
        container.setPadding(insetLeft, 0, insetRight, 0);

        String title;
        switch (subPage) {
            case DETAIL: title = t("服务详情", "Service Details", "服務詳情"); break;
            case PERMISSIONS: title = t("权限管理", "Permissions", "權限管理"); break;
            case APPEARANCE: title = t("外观设置", "Appearance", "外觀設定"); break;
            case DIAGNOSTICS: title = t("诊断报告", "Diagnostics", "診斷報告"); break;
            case ONBOARDING: title = t("首次配置向导", "Setup Wizard", "首次設定精靈"); break;
            case ABOUT: title = t("关于", "About", "關於"); break;
            default: title = ""; break;
        }

        // Sub-page Top App Bar
        LinearLayout bar = row();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(10) + insetTop, dp(16), dp(10));
        FrameLayout backBtn = UiWidgets.iconButton(
                this, th, UiIcons.BACK, th.fg, Color.TRANSPARENT,
                t("返回", "Back", "返回"), this::closeSubPage);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        bLp.rightMargin = dp(12);
        bar.addView(backBtn, bLp);
        bar.addView(UiWidgets.label(this, title, 20f, th.fg, true), new LinearLayout.LayoutParams(0, -2, 1f));
        container.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(false);
        sc.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = column();
        content.setPadding(dp(16), dp(6), dp(16), dp(24) + insetBottom);
        sc.addView(content, new FrameLayout.LayoutParams(-1, -2));
        container.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        if (subPage == SubPage.DETAIL) buildDetailSubPage(content, detailId);
        else if (subPage == SubPage.PERMISSIONS) buildPermissionsSubPage(content);
        else if (subPage == SubPage.APPEARANCE) buildAppearanceSubPage(content);
        else if (subPage == SubPage.DIAGNOSTICS) buildDiagnosticsSubPage(container, content);
        else if (subPage == SubPage.ONBOARDING) buildOnboardingSubPage(content);
        else if (subPage == SubPage.ABOUT) buildAboutSubPage(content);

        subLayer.addView(container, new FrameLayout.LayoutParams(-1, -1));
        if (animate) {
            UiMotion.animateSlideIn(container, mainLayer);
        } else {
            mainLayer.setTranslationX(0f);
            mainLayer.setAlpha(1f);
        }
    }

    // ---- SubPage 1: Service Detail ----
    private void buildDetailSubPage(LinearLayout out, String id) {
        if (id == null) return;
        Map<String, String> labels = buildLabelMap();
        String appName = labels.containsKey(id) ? labels.get(id) : shortComponent(id);
        StatusInfo st = statusInfo(id);
        boolean selected = KeeperState.selected(this, id);

        // Identity Hero Card
        LinearLayout headCard = column();
        headCard.setPadding(dp(18), dp(18), dp(18), dp(18));
        headCard.setBackground(th.roundedStroke(th.surface, th.outlineVariant, dp(1), dp(24)));
        LinearLayout.LayoutParams hcLp = new LinearLayout.LayoutParams(-1, -2);
        hcLp.bottomMargin = dp(12);

        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        Drawable d = loadAppIcon(id);
        if (d != null) icon.setImageDrawable(d);
        else {
            icon.setBackground(th.rounded(th.primarySoft, dp(14)));
            icon.setPadding(dp(10), dp(10), dp(10), dp(10));
            icon.setImageDrawable(UiIcons.get(this, UiIcons.SHIELD, th.primary, 26));
        }
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(50), dp(50));
        iLp.rightMargin = dp(14);
        top.addView(icon, iLp);

        LinearLayout nameCol = column();
        nameCol.addView(UiWidgets.label(this, appName, 19f, th.fg, true));
        LinearLayout.LayoutParams bdgLp = new LinearLayout.LayoutParams(-2, -2);
        bdgLp.topMargin = dp(6);
        nameCol.addView(UiWidgets.label(this, t("无障碍服务", "Accessibility service", "無障礙服務"), 12f, th.muted, false));
        top.addView(nameCol, new LinearLayout.LayoutParams(0, -2, 1f));
        headCard.addView(top);
        LinearLayout stateRow = row(); stateRow.setGravity(Gravity.CENTER_VERTICAL); stateRow.setPadding(0, dp(12), 0, 0);
        stateRow.addView(UiWidgets.statusBadge(this, th, st.icon, st.text, st.fg, st.bg));
        stateRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        stateRow.addView(UiWidgets.label(this, selected ? t("守护中", "Protected", "守護中") : t("未守护", "Not protected", "未守護"), 12f, th.muted, false));
        headCard.addView(stateRow);

        // Tap-to-copy full component block
        LinearLayout compRow = row();
        compRow.setGravity(Gravity.CENTER_VERTICAL);
        compRow.setPadding(dp(12), dp(10), dp(12), dp(10));
        compRow.setBackground(th.rippleRounded(th.surfaceHigh, 0, 0, dp(12)));
        compRow.setClickable(true);
        compRow.setOnClickListener(v -> copyText("Component", id));
        TextView idTv = UiWidgets.label(this, id, 12f, th.fgSecondary, false);
        idTv.setTypeface(Typeface.MONOSPACE);
        compRow.addView(idTv, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView copyIc = new ImageView(this);
        copyIc.setImageDrawable(UiIcons.get(this, UiIcons.COPY, th.muted, 16));
        LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        ciLp.leftMargin = dp(8);
        compRow.addView(copyIc, ciLp);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(-1, -2);
        crLp.topMargin = dp(14);
        // Component is shown below protection controls.
        out.addView(headCard, hcLp);
        int runtimeCode = GuardPolicy.classifyServiceState(
                KeeperState.valid(this, id), KeeperState.globallyOn(this),
                KeeperState.enabledService(this, id), currentBoundState().reliable,
                AccessibilityUtils.isBound(currentBoundState(), id));
        if (runtimeCode == GuardPolicy.SERVICE_ENABLED_NOT_CONNECTED
                || runtimeCode == GuardPolicy.SERVICE_CONNECTION_UNREADABLE) {
            LinearLayout stateCard = UiWidgets.groupedCard(this, th);
            stateCard.addView(UiWidgets.settingRow(this, th, st.icon, st.fg, st.bg,
                    st.text, st.detail, null, null, null));
            LinearLayout.LayoutParams stateLp = new LinearLayout.LayoutParams(-1, -2);
            stateLp.bottomMargin = dp(12);
            out.addView(stateCard, stateLp);
        }

        // Per-service Android accessibility permission switch.
        out.addView(UiWidgets.sectionLabel(this, th,
                t("\u7cfb\u7edf\u65e0\u969c\u788d\u6743\u9650", "Android Accessibility Permission", "\u7cfb\u7d71\u7121\u969c\u7919\u6b0a\u9650")));
        boolean serviceSettingEnabled = KeeperState.enabledService(this, id);
        boolean serviceAccessOn = serviceSettingEnabled && KeeperState.globallyOn(this);
        boolean permissionReady = KeeperState.allowed(this);
        boolean componentReady = KeeperState.valid(this, id);
        String accessSubtitle;
        if (!permissionReady) {
            accessSubtitle = t("\u9700\u5148\u6388\u4e88 WRITE_SECURE_SETTINGS\uff0c\u624d\u80fd\u5728\u5e94\u7528\u5185\u5207\u6362",
                    "Grant WRITE_SECURE_SETTINGS to toggle it here",
                    "\u9700\u5148\u6388\u4e88 WRITE_SECURE_SETTINGS\uff0c\u624d\u80fd\u5728\u61c9\u7528\u5167\u5207\u63db");
        } else if (!componentReady && serviceAccessOn) {
            accessSubtitle = t("\u7ec4\u4ef6\u5f53\u524d\u4e0d\u53ef\u7528\uff1b\u4ecd\u53ef\u5173\u95ed\u8fd9\u6761\u6b8b\u7559\u542f\u7528\u9879",
                    "Component unavailable; you can still remove its enabled entry",
                    "\u5143\u4ef6\u76ee\u524d\u7121\u6cd5\u4f7f\u7528\uff1b\u4ecd\u53ef\u95dc\u9589\u9019\u7b46\u6b98\u7559\u555f\u7528\u9805");
        } else if (!componentReady) {
            accessSubtitle = t("\u670d\u52a1\u7ec4\u4ef6\u4e0d\u53ef\u7528\uff0c\u65e0\u6cd5\u542f\u7528",
                    "Service component is unavailable",
                    "\u670d\u52d9\u5143\u4ef6\u7121\u6cd5\u4f7f\u7528\uff0c\u7121\u6cd5\u555f\u7528");
        } else if (serviceSettingEnabled && !KeeperState.globallyOn(this)) {
            accessSubtitle = t("\u670d\u52a1\u5df2\u5728\u5217\u8868\u4e2d\uff0c\u4f46\u7cfb\u7edf\u65e0\u969c\u788d\u603b\u5f00\u5173\u5df2\u5173\u95ed\uff1b\u5f00\u542f\u65f6\u4f1a\u540c\u65f6\u6253\u5f00\u603b\u5f00\u5173",
                    "Listed as enabled, but the system-wide accessibility switch is off",
                    "\u670d\u52d9\u5df2\u5728\u6e05\u55ae\u4e2d\uff0c\u4f46\u7cfb\u7d71\u7121\u969c\u7919\u7e3d\u958b\u95dc\u5df2\u95dc\u9589");
        } else if (serviceAccessOn) {
            AccessibilityUtils.BoundState accessRuntime = currentBoundState();
            accessSubtitle = !accessRuntime.reliable
                    ? t("\u5df2\u5f00\u542f\uff0c\u4f46\u7cfb\u7edf\u8fde\u63a5\u72b6\u6001\u6682\u4e0d\u53ef\u8bfb\u53d6",
                        "Enabled; runtime connection cannot be verified",
                        "\u5df2\u958b\u555f\uff0c\u4f46\u7cfb\u7d71\u9023\u7dda\u72c0\u614b\u66ab\u7121\u6cd5\u8b80\u53d6")
                    : AccessibilityUtils.isBound(accessRuntime, id)
                        ? t("\u5df2\u5f00\u542f\u5e76\u8fde\u63a5\uff1b\u70b9\u6309\u53ef\u5173\u95ed\u6b64\u670d\u52a1",
                            "Enabled and connected; tap to turn off this service",
                            "\u5df2\u958b\u555f\u4e26\u9023\u7dda\uff1b\u9ede\u6309\u53ef\u95dc\u9589\u6b64\u670d\u52d9")
                        : t("\u5df2\u5f00\u542f\uff0c\u4f46 Android \u5c1a\u672a\u8fde\u63a5\u670d\u52a1",
                            "Enabled in Settings, but Android has not connected it",
                            "\u5df2\u958b\u555f\uff0c\u4f46 Android \u5c1a\u672a\u9023\u7d50\u670d\u52d9");
        } else {
            accessSubtitle = t("\u5f53\u524d\u672a\u542f\u7528\uff1b\u53ef\u76f4\u63a5\u5728\u8fd9\u91cc\u5f00\u542f\uff0c\u4e0d\u5fc5\u8fdb\u5165\u7cfb\u7edf\u8bbe\u7f6e",
                    "Off; turn it on here without opening Android Settings",
                    "\u76ee\u524d\u672a\u555f\u7528\uff1b\u53ef\u76f4\u63a5\u5728\u9019\u88e1\u958b\u555f\uff0c\u4e0d\u5fc5\u9032\u5165\u7cfb\u7d71\u8a2d\u5b9a");
        }
        LinearLayout accessCard = UiWidgets.groupedCard(this, th);
        UiWidgets.FlSwitch accessSwitch = new UiWidgets.FlSwitch(this, th, serviceAccessOn);
        accessCard.addView(UiWidgets.settingRow(this, th, UiIcons.KEY,
                serviceAccessOn ? th.ok : th.primary,
                serviceAccessOn ? th.okContainer : th.primarySoft,
                t("\u65e0\u969c\u788d\u670d\u52a1\u5f00\u5173", "Accessibility service", "\u7121\u969c\u7919\u670d\u52d9\u958b\u95dc"),
                accessSubtitle, null, accessSwitch,
                () -> toggleAccessibilityService(id, appName, serviceAccessOn)));
        LinearLayout.LayoutParams accessLp = new LinearLayout.LayoutParams(-1, -2);
        accessLp.bottomMargin = dp(12);
        out.addView(accessCard, accessLp);
        // Actions Grouped Card
        out.addView(UiWidgets.sectionLabel(this, th, t("守护策略与操作", "Protection Controls", "守護策略與操作")));
        LinearLayout ctrl = UiWidgets.groupedCard(this, th);

        UiWidgets.FlSwitch protectSw = new UiWidgets.FlSwitch(this, th, selected);
        ctrl.addView(UiWidgets.settingRow(
                this, th, UiIcons.SHIELD, th.primary, th.primarySoft,
                selected ? t("已加入守护", "Protected", "已加入守護") : t("加入守护", "Protect Service", "加入守護"),
                selected ? t("关闭将移除该服务的守护与自动恢复配置", "Turn off to remove protection", "關閉將移除該服務的守護設定")
                        : t("\u8bf7\u5148\u4f7f\u7528\u4e0a\u65b9\u7684\u65e0\u969c\u788d\u670d\u52a1\u5f00\u5173\u542f\u7528\u8be5\u670d\u52a1", "Turn on the accessibility switch above first", "\u8acb\u5148\u4f7f\u7528\u4e0a\u65b9\u7684\u7121\u969c\u7919\u670d\u52d9\u958b\u95dc\u555f\u7528\u6b64\u670d\u52d9"),
                null, protectSw, () -> {
                    if (!selected && (!KeeperState.valid(this, id) || !KeeperState.enabledService(this, id))) {
                        toast(t("\u8bf7\u5148\u4f7f\u7528\u4e0a\u65b9\u7684\u65e0\u969c\u788d\u670d\u52a1\u5f00\u5173\u542f\u7528\u8be5\u670d\u52a1", "Turn on the accessibility switch above first", "\u8acb\u5148\u4f7f\u7528\u4e0a\u65b9\u7684\u7121\u969c\u7919\u670d\u52d9\u958b\u95dc\u555f\u7528\u6b64\u670d\u52d9"));
                        return;
                    }
                    Set<String> s = KeeperState.targets(this);
                    if (selected) {
                        s.remove(id);
                        KeeperState.p(this).edit().remove("auto:" + id).remove("identity:" + id).remove("pause:" + id).apply();
                        KeeperState.clearFailure(this, id);
                    } else {
                        String sig = KeeperState.identity(this, id);
                        if (sig.isEmpty()) {
                            toast(t("无法校验组件签名", "Unable to verify component identity", "無法校驗元件簽章"));
                            return;
                        }
                        s.add(id);
                        KeeperState.p(this).edit().putString("identity:" + id, sig).remove("auto:" + id).apply();
                    }
                    KeeperState.setTargets(this, s);
                    if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                    renderSubPage(false);
                }));

        if (selected) {
            boolean auto = KeeperState.p(this).getBoolean("auto:" + id, false);
            ctrl.addView(UiWidgets.insetDivider(this, th, 62));
            UiWidgets.FlSwitch autoSw = new UiWidgets.FlSwitch(this, th, auto);
            ctrl.addView(UiWidgets.settingRow(
                    this, th, UiIcons.FLASH, th.ok, th.okContainer,
                    t("允许自动恢复设置", "Auto-Restore Enabled Setting", "允許自動恢復設定"),
                    t("检测到被关闭时自动尝试重新启用", "Automatically re-enable when turned off", "偵測到被關閉時自動嘗試重新啟用"),
                    null, autoSw, () -> {
                        if (auto) {
                            KeeperState.p(this).edit().putBoolean("auto:" + id, false).apply();
                            if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                            renderSubPage(false);
                        } else {
                            showConfirmSheet(
                                    t("开启自动恢复确认", "Allow Auto-Restore?", "開啟自動恢復確認"),
                                    t("Android 无法可靠区分主动关闭与系统意外关闭。主动关闭前请先暂停守护；系统全局关闭或撤权时会立即停止修复。",
                                            "Android cannot distinguish intentional from accidental disable. Pause protection before disabling; global off or permission loss stops repairs.",
                                            "Android 無法可靠區分主動關閉與系統意外關閉。主動關閉前請先暫停守護；全域關閉或撤權時會立即停止修復。"),
                                    t("确认开启", "Enable", "確認開啟"), false, () -> {
                                        KeeperState.p(this).edit().putBoolean("auto:" + id, true).apply();
                                        if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                                        renderSubPage(false);
                                    });
                        }
                    }));

            ctrl.addView(UiWidgets.insetDivider(this, th, 62));
            boolean isPaused = KeeperState.paused(this, id);
            ctrl.addView(UiWidgets.settingRow(
                    this, th, UiIcons.PAUSE, th.warn, th.warnContainer,
                    t("暂停 / 恢复该服务", "Pause / Resume Service", "暫停 / 恢復該服務"),
                    isPaused ? t("当前处于暂停状态", "Currently paused", "目前處於暫停狀態")
                            : t("临时挂起守护，不关闭原服务", "Temporarily suspend monitoring", "暫時掛起守護，不關閉原服務"),
                    isPaused ? t("已暂停", "Paused", "已暫停") : null, null,
                    () -> showPauseSheet(id)));

            if (!KeeperState.identityMatches(this, id)) {
                ctrl.addView(UiWidgets.insetDivider(this, th, 62));
                ctrl.addView(UiWidgets.settingRow(
                        this, th, UiIcons.WARN, th.warn, th.warnContainer,
                        t("重新确认组件身份", "Confirm Component Identity", "重新確認元件身分"),
                        t("检测到签名或组件变化，确认后需重新授权自动恢复", "Signature changed; re-confirm identity", "偵測到簽章變化，確認後需重新授權自動恢復"),
                        null, null, () -> {
                            if (!KeeperState.valid(this, id) || !KeeperState.enabledService(this, id)
                                    || KeeperState.identity(this, id).isEmpty()) {
                                toast(t("请先启用并确保组件有效", "Enable and verify the component first", "請先啟用並確保元件有效"));
                                return;
                            }
                            showConfirmSheet(
                                    t("重新确认身份", "Confirm Identity", "重新確認身分"),
                                    t("确认当前组件身份并关闭旧的自动恢复授权？", "Confirm current identity and reset automatic restoration?", "確認目前元件身分並關閉舊自動恢復授權？"),
                                    t("确认", "Confirm", "確認"), false, () -> {
                                        KeeperState.p(this).edit()
                                                .putString("identity:" + id, KeeperState.identity(this, id))
                                                .remove("auto:" + id).apply();
                                        KeeperState.clearFailure(this, id);
                                        if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                                        renderSubPage(false);
                                    });
                        }));
            }

            if (KeeperState.failed(this, id)) {
                ctrl.addView(UiWidgets.insetDivider(this, th, 62));
                ctrl.addView(UiWidgets.settingRow(
                        this, th, UiIcons.REFRESH, th.error, th.errorContainer,
                        t("重置失败状态并立即检查", "Reset Failure & Recheck", "重設失敗狀態並立即檢查"),
                        t("清除退避锁定并重新尝试检查", "Clear backoff lock and recheck", "清除退避鎖定並重新檢查"),
                        null, null, () -> {
                            KeeperState.clearFailure(this, id);
                            if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                            renderSubPage(false);
                        }));
            }
        }
        roseRow(ctrl,UiIcons.CHECK,t("立即检查","Check now","立即檢查"),null,()->{
            if(KeeperState.enabled(this))GuardService.request(this,GuardService.CHECK);
            refreshAccessibilityDetail(id);
        });
        out.addView(ctrl);
        out.addView(UiWidgets.sectionLabel(this, th, t("服务信息", "Service information", "服務資訊")));
        LinearLayout serviceInfo = UiWidgets.groupedCard(this, th);
        serviceInfo.addView(UiWidgets.settingRow(this, th, UiIcons.LOGS, th.fgSecondary, th.surfaceHigh,
                t("组件名称", "Component", "元件名稱"), null, t("查看", "View", "查看"), null,
                () -> showConfirmSheet(t("组件名称", "Component", "元件名稱"), id, t("复制", "Copy", "複製"), false, () -> copyText("Component", id))));
        serviceInfo.addView(UiWidgets.insetDivider(this, th, 46));
        serviceInfo.addView(UiWidgets.settingRow(this, th, UiIcons.INFO, st.fg, st.bg, t("连接状态", "Connection status", "連線狀態"), null, st.text, null, null));
        out.addView(serviceInfo);

        // Embedded Per-Service Repair Log Timeline
        out.addView(UiWidgets.sectionLabel(this, th, t("该服务近期事件记录", "Recent Events for This Service", "該服務近期事件紀錄")));
        LinearLayout svcLogs = column();
        populateLogsList(svcLogs, id, 25);
        out.addView(svcLogs);
    }

    // ---- SubPage 2: Permissions & OEM Compatibility Center ----
    private void buildPermissionsSubPage(LinearLayout out) {
        boolean granted = KeeperState.allowed(this);
        String adbCmd = "adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
        LinearLayout hero = UiWidgets.groupedCard(this, th);
        hero.setPadding(dp(14),dp(14),dp(14),dp(14));
        hero.addView(UiWidgets.settingRow(this, th, UiIcons.SHIELD, th.primary, th.primaryContainer,
                granted ? t("必要权限已就绪","Required permission ready","必要權限已就緒") : t("必要权限待授权","Permission required","必要權限待授權"),
                t("系统授权状态","System permission status","系統授權狀態"), null, null, null));
        hero.addView(UiWidgets.statusBadge(this, th, granted ? UiIcons.CHECK : UiIcons.WARN, granted ? t("已授权","Granted","已授權") : t("未授权","Not granted","未授權"),
                granted ? th.ok : th.warn, granted ? th.okContainer : th.warnContainer), new LinearLayout.LayoutParams(-2,-2));
        out.addView(hero);
        out.addView(UiWidgets.sectionLabel(this,th,t("必要授权","Required","必要授權")));
        LinearLayout required = UiWidgets.groupedCard(this,th);
        roseRow(required,UiIcons.KEY,t("系统安全设置权限","Secure settings permission","系統安全設定權限"),granted ? t("已授权","Granted","已授權") : t("未授权","Missing","未授權"),
                () -> showConfirmSheet(t("系统安全设置权限","Secure settings permission","系統安全設定權限"),"WRITE_SECURE_SETTINGS\n"+adbCmd,t("复制命令","Copy command","複製命令"),false,()->copyText("ADB",adbCmd)));
        roseRow(required,UiIcons.FLASH,"Shizuku",null,()->{ShizukuGrant.request(this);ui.postDelayed(()->{if(subPage==SubPage.PERMISSIONS)renderSubPage(false);},1200);});
        TextView shizukuStatus = UiWidgets.label(this, ShizukuGrant.status(), 11.5f, th.muted, false);
        shizukuStatus.setPadding(dp(52), 0, dp(12), dp(8));
        required.addView(shizukuStatus, new LinearLayout.LayoutParams(-1, -2));
        roseRow(required,UiIcons.LOGS,t("ADB 授权命令","ADB command","ADB 授權命令"),t("复制","Copy","複製"),()->copyText("ADB",adbCmd));
        out.addView(required);
        out.addView(UiWidgets.sectionLabel(this,th,t("推荐设置","Recommended","推薦設定")));
        LinearLayout recommended=UiWidgets.groupedCard(this,th);
        Runnable appInfo=()->openIntent(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));
        android.os.PowerManager pm=(android.os.PowerManager)getSystemService(POWER_SERVICE);
        boolean exempt=pm!=null&&pm.isIgnoringBatteryOptimizations(getPackageName());
        roseRow(recommended,UiIcons.PHONE,t("后台运行","Background activity","背景執行"),exempt?t("已忽略优化","Exempt","已忽略最佳化"):t("待确认","Check","待確認"),appInfo);
        roseRow(recommended,UiIcons.CLOCK,t("开机自启动","Auto-start","開機自啟動"),t("待确认","Check","待確認"),appInfo);
        android.app.NotificationManager nm=(android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        boolean notifications=nm!=null&&nm.areNotificationsEnabled();
        roseRow(recommended,UiIcons.INFO,t("通知权限","Notifications","通知權限"),notifications?t("已允许","Allowed","已允許"):t("未允许","Not allowed","未允許"),()->{
            if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);
            else openIntent(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
        });
        String brand=KeeperState.p(this).getString("brand","auto");
        roseRow(recommended,UiIcons.SETTINGS,t("系统品牌引导","Brand guide","系統品牌引導"),"auto".equals(brand)?Build.BRAND:brand,()->showConfirmSheet(t("后台设置引导","Background guide","背景設定引導"),oemGuideText("auto".equals(brand)?Build.BRAND:brand),t("选择品牌","Select brand","選擇品牌"),false,this::showBrandSheet));
        out.addView(recommended);
        TextView hint=UiWidgets.label(this,t("授权不足时不会执行系统设置写入。","No system settings writes without permission.","授權不足時不會執行系統設定寫入。"),11.5f,th.muted,false);hint.setGravity(Gravity.CENTER);out.addView(hint);
    }

    private String oemGuideText(String rawBrand) {
        String b = rawBrand == null ? "" : rawBrand.toLowerCase(Locale.ROOT);
        if (b.contains("oppo") || b.contains("oneplus") || b.contains("realme")) {
            return t("ColorOS / OxygenOS：应用详情 → 耗电管理 → 开启「允许完全后台行为」与「允许应用自启动」，并在多任务卡片锁定。",
                    "ColorOS/OxygenOS: App Info -> Battery -> Allow background activity & Auto-launch, then lock in Recents.",
                    "ColorOS：應用詳情 → 耗電管理 → 開啟「完全允許背景行為」與「允許自啟動」，並在多工卡片鎖定。");
        }
        if (b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")) {
            return t("HyperOS / MIUI：开启自启动、省电策略选「无限制」，并在多任务界面上锁。",
                    "HyperOS/MIUI: Enable Autostart, set Battery saver to No restrictions, and lock in Recents.",
                    "HyperOS / MIUI：開啟自啟動、省電策略選「無限制」，並在多工鎖定。");
        }
        if (b.contains("vivo") || b.contains("iqoo")) {
            return t("OriginOS：耗电管理设为「允许后台高耗电」，开启自启动并在后台任务锁定。",
                    "OriginOS: Allow high background power usage, enable Autostart, and lock in Recents.",
                    "OriginOS：允許背景高耗電、開啟自啟動並在背景鎖定。");
        }
        return t("在系统应用详情中允许后台运行、自启动（若有）与通知，并忽略电池优化；实际入口取决于系统版本。",
                "Allow background activity, auto-start (if available), notifications, and unrestricted battery in App Info.",
                "在系統應用詳情中允許背景執行、自啟動與通知，並忽略電池最佳化。");
    }

    // ---- SubPage 3: Appearance & Theme (Live Preview + Monet + 6 Seeds + AMOLED) ----
    private void buildAppearanceSubPage(LinearLayout out) {
        out.addView(UiWidgets.sectionLabel(this,th,t("显示主题","Display theme","顯示主題")));
        LinearLayout themes=UiWidgets.groupedCard(this,th);themes.setPadding(dp(10),dp(12),dp(10),dp(12));
        LinearLayout previews=row();
        int mode=KeeperState.p(this).getInt("theme",0);
        boolean black=KeeperState.p(this).getBoolean("amoled",false);
        String[] names={t("浅色","Light","淺色"),t("深色","Dark","深色"),"AMOLED"};
        int chosen=th.dark?(th.amoled?2:1):0;
        for(int i=0;i<3;i++){
            final int index=i;
            LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setPadding(dp(4),0,dp(4),0);
            LinearLayout preview=column();preview.setPadding(dp(6),dp(6),dp(6),dp(6));
            int background=i==0?0xFFF3EAEA:i==1?0xFF1E1A1C:Color.BLACK;
            int card=i==0?0xFFFCF8F5:i==1?0xFF2A2527:0xFF141113;
            preview.setBackground(th.roundedStroke(background,chosen==i?th.primary:th.outlineVariant,dp(1),dp(10)));
            for(int k=0;k<3;k++){View block=new View(this);block.setBackground(th.rounded(k==1?0xFF96505A:card,dp(4)));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(k==1?15:10));lp.bottomMargin=dp(4);preview.addView(block,lp);}
            item.addView(preview,new LinearLayout.LayoutParams(-1,dp(62)));
            TextView name=UiWidgets.label(this,names[i]+(chosen==i?" ✓":""),12f,chosen==i?th.primary:th.fg,chosen==i);name.setPadding(0,dp(5),0,0);item.addView(name);
            item.setOnClickListener(v->{KeeperState.p(this).edit().putInt("theme",index==0?1:2).putBoolean("amoled",index==2).apply();rebuildThemeLive();});
            previews.addView(item,new LinearLayout.LayoutParams(0,-2,1f));
        }
        themes.addView(previews);
        roseRow(themes,UiIcons.PHONE,t("跟随系统","Follow system","跟隨系統"),mode==0?t("已选","Selected","已選"):null,()->{KeeperState.p(this).edit().putInt("theme",0).apply();rebuildThemeLive();});
        out.addView(themes);
        out.addView(UiWidgets.sectionLabel(this,th,t("底部导航样式","Bottom navigation","底部導覽樣式")));
        LinearLayout nav=UiWidgets.groupedCard(this,th);nav.setPadding(dp(10),dp(10),dp(10),dp(10));
        int navStyle=KeeperState.p(this).getInt("nav_style",1);
        nav.addView(new UiWidgets.SegmentedControl(this,th,new String[]{t("悬浮导航","Floating","懸浮導覽"),t("固定导航","Fixed","固定導覽")},navStyle==1?0:1,idx->{KeeperState.p(this).edit().putInt("nav_style",idx==0?1:0).apply();rebuildThemeLive();}),new LinearLayout.LayoutParams(-1,dp(42)));
        LinearLayout icons=row();icons.setGravity(Gravity.CENTER);icons.setBackground(th.rounded(th.primaryContainer,dp(24)));
        for(int icon:new int[]{UiIcons.HOME,UiIcons.SHIELD,UiIcons.LOGS,UiIcons.SETTINGS}){ImageView iv=new ImageView(this);iv.setImageDrawable(UiIcons.get(this,icon,th.primary,20));iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);icons.addView(iv,new LinearLayout.LayoutParams(0,dp(40),1f));}
        LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(-1,-2);ilp.topMargin=dp(10);nav.addView(icons,ilp);out.addView(nav);
        out.addView(UiWidgets.sectionLabel(this,th,t("主题色","Accent","主題色")));
        LinearLayout accent=UiWidgets.groupedCard(this,th);
        View dot=new View(this);dot.setBackground(th.rounded(th.primary,dp(99)));dot.setLayoutParams(new LinearLayout.LayoutParams(dp(26),dp(26)));
        accent.addView(UiWidgets.settingRow(this,th,0,th.primary,th.primaryContainer,seedName(th.seedIndex),t("暖灰背景 · 奶白卡片 · 低饱和强调色","Warm background · soft cards","暖灰背景 · 奶白卡片 · 低飽和強調色"),null,dot,()->{
            String[] options=new String[UiTheme.SEED_COLORS.length];for(int i=0;i<options.length;i++)options[i]=seedName(i);
            showOptionSheet(t("主题色","Accent","主題色"),null,options,th.seedIndex,idx->{KeeperState.p(this).edit().putInt("seed_color",idx).apply();rebuildThemeLive();});
        }));out.addView(accent);
        out.addView(UiWidgets.sectionLabel(this,th,t("交互","Interaction","互動")));
        LinearLayout interaction=UiWidgets.groupedCard(this,th);
        roseRow(interaction,UiIcons.REFRESH,t("动画效果","Animations","動畫效果"),UiTheme.motionEnabled(this)?t("自然","Natural","自然"):t("已关闭","Disabled","已關閉"),()->showConfirmSheet(t("动画效果","Animations","動畫效果"),t("跟随 Android 系统动画设置。","Follows Android system animation settings.","跟隨 Android 系統動畫設定。"),t("知道了","OK","知道了"),false,()->{}));
        out.addView(interaction);
    }

    // ---- SubPage 4: Diagnostics Report Preview ----
    private void buildDiagnosticsSubPage(LinearLayout subRoot, LinearLayout out) {
        String report=buildDiagnosticsText();
        LinearLayout hero=UiWidgets.groupedCard(this,th);hero.setPadding(dp(14),dp(14),dp(14),dp(14));
        hero.addView(UiWidgets.label(this,t("诊断报告预览","Diagnostics preview","診斷報告預覽"),18f,th.fg,true));
        hero.addView(UiWidgets.label(this,t("本地生成 · 脱敏预览","Local · redacted","本地產生 · 脫敏預覽"),12f,th.muted,false));out.addView(hero);
        out.addView(UiWidgets.sectionLabel(this,th,t("设备环境","Device environment","裝置環境")));
        LinearLayout device=UiWidgets.groupedCard(this,th);
        roseRow(device,0,t("设备","Device","裝置"),Build.BRAND+" "+Build.MODEL,null);
        roseRow(device,0,t("系统","System","系統"),"Android "+Build.VERSION.RELEASE,null);
        roseRow(device,0,t("授权","Permission","授權"),KeeperState.allowed(this)?t("正常","Granted","正常"):t("未授权","Missing","未授權"),null);
        out.addView(device);
        out.addView(UiWidgets.sectionLabel(this,th,t("最近事件","Recent events","最近事件")));
        LinearLayout recent=column();populateLogsList(recent,null,3);out.addView(recent);
        out.addView(UiWidgets.pillButton(this,th,0,t("导出 TXT","Export TXT","匯出 TXT"),th.primary,th.onPrimary,0,()->exportFile("keeper-diagnostics.txt","text/plain",report)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);
        out.addView(UiWidgets.pillButton(this,th,0,t("复制报告","Copy report","複製報告"),th.primaryContainer,th.onPrimaryContainer,0,()->copyText("Diagnostics",report)),lp);
        LinearLayout full=UiWidgets.groupedCard(this,th);roseRow(full,UiIcons.INFO,t("查看完整脱敏报告","View complete redacted report","查看完整脫敏報告"),null,()->{
            LinearLayout content=column();TextView raw=UiWidgets.label(this,report,12f,th.fgSecondary,false);raw.setTextIsSelectable(true);content.addView(raw);presentSheet(t("完整报告","Complete report","完整報告"),null,content);
        });out.addView(full);
    }

    // ---- SubPage 5: 4-Step Onboarding Wizard ----
    private void buildOnboardingSubPage(LinearLayout out) {
        String[][] steps = {
            {t("1. 了解守护职责与边界", "1. Scope & Boundaries", "1. 了解守護職責與邊界"),
             t("无障碍守护负责定期检测你选定的无障碍服务，并在获得单独授权后尝试恢复其启用状态。Android 系统强停或用户主动关闭全局无障碍时，本软件尊重系统限制并立即停止写入。",
                     "Monitors selected accessibility services and restores enabled state when explicitly allowed. Respects Android force-stop and global off boundaries.",
                     "無障礙守護定期偵測選定服務，並在獲得單獨授權後嘗試恢復。系統強停或全域關閉時將尊重限制並停止寫入。")},
            {t("2. 授予 WRITE_SECURE_SETTINGS", "2. Grant Permission", "2. 授予 WRITE_SECURE_SETTINGS"),
             t("免 Root 恢复无障碍设置需要 WRITE_SECURE_SETTINGS 权限。支持通过 Shizuku 一键授权，或复制 ADB 命令在电脑端授予。",
                     "Restoring accessibility settings without root requires WRITE_SECURE_SETTINGS via Shizuku or ADB.",
                     "免 Root 恢復無障礙設定需要 WRITE_SECURE_SETTINGS 權限，支援 Shizuku 一鍵授權或 ADB 命令授予。")},
            {t("3. 配置后台运行与通知", "3. Background & Notifications", "3. 設定背景執行與通知"),
             t("为减少系统清理守护进程，建议在系统应用详情中允许后台运行、自启动（若有）并开启通知权限。此步骤可随时跳过或稍后设置。",
                     "Allow background activity, auto-start (if available), and notifications so Android keeps monitoring reliable. Optional step.",
                     "建議在系統應用詳情中允許背景執行、自啟動並開啟通知。此步驟可跳過或稍後設定。")},
            {t("4. 选择要守护的服务", "4. Choose Services", "4. 選擇要守護的服務"),
             t("在「守护」页进入服务详情，手动开启无障碍权限，再加入守护并决定是否自动恢复。",
                     "Enable the service in its details page, then opt into protection.",
                     "在「守護」頁進入服務詳情，手動啟用無障礙權限，再加入守護。")}
        };
        int[] icons = {UiIcons.SHIELD, UiIcons.KEY, UiIcons.PHONE, UiIcons.CHECK_CIRCLE};

        // Progress Dots
        LinearLayout dots = row();
        dots.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-1, -2);
        dLp.bottomMargin = dp(18);
        for (int i = 0; i < 4; i++) {
            View dot = new View(this);
            boolean cur = (i == onboardingStep);
            dot.setBackground(th.rounded(cur ? th.primary : th.outline, dp(99)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(cur ? 26 : 8), dp(8));
            lp.setMargins(dp(4), 0, dp(4), 0);
            dots.addView(dot, lp);
        }
        // Progress is displayed within the wizard card.

        // Step Card
        LinearLayout card = column();
        card.setPadding(dp(22), dp(24), dp(22), dp(22));
        card.setBackground(th.roundedStroke(th.surface, th.outlineVariant, dp(1), dp(24)));
        LinearLayout stepHeader=row();stepHeader.setGravity(Gravity.CENTER_VERTICAL);
        stepHeader.addView(UiWidgets.label(this,t("首次配置","Setup","首次設定"),16f,th.fg,true),new LinearLayout.LayoutParams(0,-2,1f));
        stepHeader.addView(UiWidgets.label(this,(onboardingStep+1)+" / 4",12f,th.muted,false));card.addView(stepHeader);
        LinearLayout progress=row();progress.setBackground(th.rounded(th.surfaceHighest,dp(4)));
        View completed=new View(this);completed.setBackground(th.rounded(th.primary,dp(4)));
        progress.addView(completed,new LinearLayout.LayoutParams(0,-1,onboardingStep+1));progress.addView(new View(this),new LinearLayout.LayoutParams(0,-1,3-onboardingStep));
        LinearLayout.LayoutParams pr=new LinearLayout.LayoutParams(-1,dp(5));pr.topMargin=dp(10);pr.bottomMargin=dp(22);card.addView(progress,pr);
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout icBox = new FrameLayout(this);
        icBox.setBackground(th.rounded(th.primaryContainer, dp(18)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(UiIcons.get(this, icons[onboardingStep], th.onPrimaryContainer, 28));
        icBox.addView(iv, new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(58), dp(58));
        icLp.bottomMargin = dp(18);
        card.addView(icBox, icLp);

        card.addView(UiWidgets.label(this, steps[onboardingStep][0], 20f, th.fg, true));
        TextView desc = UiWidgets.label(this, steps[onboardingStep][1], 14.5f, th.fgSecondary, false);
        desc.setPadding(0, dp(10), 0, dp(18));
        desc.setLineSpacing(0, 1.35f);
        card.addView(desc);

        // Contextual action inside step 2 / step 3
        if (onboardingStep == 1) {
            card.addView(UiWidgets.pillButton(this, th, UiIcons.KEY,
                    t("打开权限与兼容中心", "Open Permission Center", "開啟權限與相容中心"),
                    th.primaryContainer, th.onPrimaryContainer, 0,
                    () -> openSubPage(SubPage.PERMISSIONS, null, true)));
        } else if (onboardingStep == 2) {
            card.addView(UiWidgets.pillButton(this, th, UiIcons.PHONE,
                    t("打开系统应用详情", "Open App Info", "開啟系統應用詳情"),
                    th.primaryContainer, th.onPrimaryContainer, 0,
                    () -> openIntent(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName())))));
        }
        out.addView(card);
        UiMotion.animateFadeThrough(card);

        // Bottom Controls
        LinearLayout navRow = row();
        LinearLayout.LayoutParams nrLp = new LinearLayout.LayoutParams(-1, -2);
        nrLp.topMargin = dp(18);
        if (onboardingStep > 0) {
            LinearLayout prev = UiWidgets.pillButton(this, th, 0, t("上一步", "Back", "上一步"),
                    th.surfaceHigh, th.fg, th.outlineVariant, () -> { onboardingStep--; renderSubPage(false); });
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, -2, 1f);
            pLp.rightMargin = dp(10);
            navRow.addView(prev, pLp);
        } else {
            LinearLayout skip = UiWidgets.pillButton(this, th, 0, t("跳过向导", "Skip", "略過精靈"),
                    th.surfaceHigh, th.muted, th.outlineVariant, () -> {
                        KeeperState.p(this).edit().putBoolean("welcome", true).apply();
                        closeSubPage();
                    });
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, -2, 1f);
            sLp.rightMargin = dp(10);
            navRow.addView(skip, sLp);
        }

        boolean last = (onboardingStep == 3);
        LinearLayout next = UiWidgets.pillButton(this, th, 0,
                last ? t("前往选择服务", "Go to Services", "前往選擇服務") : t("下一步", "Next", "下一步"),
                th.primary, th.onPrimary, 0, () -> {
                    if (last) {
                        KeeperState.p(this).edit().putBoolean("welcome", true).apply();
                        page = 1;
                        bottomNav.setActive(1, false);
                        closeSubPage();
                    } else {
                        onboardingStep++;
                        renderSubPage(false);
                    }
                });
        navRow.addView(next, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(navRow, nrLp);
        out.addView(UiWidgets.sectionLabel(this,th,t("配置步骤","Setup steps","設定步驟")));
        LinearLayout stepList=UiWidgets.groupedCard(this,th);
        String[] stepNames={t("了解守护","Scope","了解守護"),t("完成授权","Permission","完成授權"),t("后台设置","Background","背景設定"),t("选择服务","Services","選擇服務")};
        for(int i=0;i<4;i++){final int step=i;roseRow(stepList,icons[i],stepNames[i],i==onboardingStep?t("当前","Current","目前"):null,()->{onboardingStep=step;renderSubPage(false);});}
        out.addView(stepList);
    }

    // ---- SubPage 6: About & Attribution ----
    private void buildAboutSubPage(LinearLayout out) {
        LinearLayout hero = column();
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(20), dp(24), dp(20), dp(22));
        hero.setBackground(th.roundedStroke(th.surface, th.outlineVariant, dp(1), dp(24)));
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(th.rounded(th.primaryContainer, dp(20)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(UiIcons.get(this, UiIcons.SHIELD_FILLED, th.primary, 32));
        badge.addView(iv, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        hero.addView(badge, new LinearLayout.LayoutParams(dp(64), dp(64)));

        TextView name = UiWidgets.label(this, t("无障碍守护", "Accessibility Keeper", "無障礙守護"), 21f, th.fg, true);
        name.setPadding(0, dp(12), 0, dp(2));
        name.setGravity(Gravity.CENTER);
        hero.addView(name, new LinearLayout.LayoutParams(-1, -2));
        TextView version = UiWidgets.label(this, "Accessibility Keeper · " + APP_VER, 13f, th.muted, false);
        version.setGravity(Gravity.CENTER);
        hero.addView(version, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, -2);
        hLp.bottomMargin = dp(14);
        out.addView(hero, hLp);

        LinearLayout card = UiWidgets.groupedCard(this, th);
        card.addView(UiWidgets.settingRow(this, th, UiIcons.INFO, th.primary, th.primarySoft,
                t("独立应用包名", "Application ID", "獨立應用包名"),
                getPackageName(), null, null, () -> copyText("Package", getPackageName())));
        card.addView(UiWidgets.insetDivider(this, th, 62));
        card.addView(UiWidgets.settingRow(this, th, UiIcons.SHIELD, th.ok, th.okContainer,
                t("原作者署名", "Original Author", "原作者署名"),
                "Terence0816 · " + t("当前为本地个人测试版，未公开分发", "Local personal test build", "目前為本地個人測試版，未公開分發"),
                null, null, null));
        card.addView(UiWidgets.insetDivider(this, th, 62));
        card.addView(UiWidgets.settingRow(this, th, UiIcons.EXTERNAL, th.fgSecondary, th.surfaceHigh,
                t("手动查看版本发布页", "Open Releases Manually", "手動檢視版本發布頁"),
                "github.com/OUISEDRG/AccessibilityKeeper/releases",
                null, null, () -> openIntent(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/OUISEDRG/AccessibilityKeeper/releases")))));
        out.addView(card);
    }

    // ==================== FLCLASH BOTTOM SHEETS (Zero AlertDialogs) ====================
    private void showOptionSheet(String title, String subtitle, String[] options, int selected,
                                 java.util.function.IntConsumer onPick) {
        LinearLayout content = column();
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            boolean picked = (i == selected);
            LinearLayout item = row();
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setMinimumHeight(dp(50));
            item.setPadding(dp(14), dp(12), dp(14), dp(12));
            item.setBackground(th.rippleRounded(
                    picked ? th.primaryContainer : th.surfaceHigh,
                    picked ? UiTheme.withAlpha(th.primary, 90) : Color.TRANSPARENT,
                    picked ? dp(1) : 0, dp(14)));
            item.setClickable(true);
            UiMotion.attachPressSpring(item);
            TextView tv = UiWidgets.label(this, options[i], 15f, picked ? th.onPrimaryContainer : th.fg, picked);
            item.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
            if (picked) {
                ImageView ck = new ImageView(this);
                ck.setImageDrawable(UiIcons.get(this, UiIcons.CHECK, th.onPrimaryContainer, 18));
                item.addView(ck, new LinearLayout.LayoutParams(dp(18), dp(18)));
            }
            item.setOnClickListener(v -> {
                if (activeSheet != null) activeSheet.dismiss();
                onPick.accept(idx);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(8);
            content.addView(item, lp);
        }
        presentSheet(title, subtitle, content);
    }
    private void showConfirmSheet(String title, String message, String confirmLabel, boolean danger, Runnable onConfirm) {
        LinearLayout content = column();
        TextView msg = UiWidgets.label(this, message, 14f, th.fgSecondary, false);
        msg.setLineSpacing(0, 1.35f);
        msg.setPadding(0, 0, 0, dp(18));
        content.addView(msg);

        LinearLayout btns = row();
        LinearLayout cancel = UiWidgets.pillButton(this, th, 0, t("取消", "Cancel", "取消"),
                th.surfaceHigh, th.fg, th.outlineVariant, () -> { if (activeSheet != null) activeSheet.dismiss(); });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, -2, 1f);
        cLp.rightMargin = dp(10);
        btns.addView(cancel, cLp);

        LinearLayout ok = UiWidgets.pillButton(this, th, 0, confirmLabel,
                danger ? th.error : th.primary, danger ? Color.WHITE : th.onPrimary, 0, () -> {
                    if (activeSheet != null) activeSheet.dismiss();
                    onConfirm.run();
                });
        btns.addView(ok, new LinearLayout.LayoutParams(0, -2, 1f));
        content.addView(btns);
        if (danger) {
            if (activeSheet != null) activeSheet.dismiss();
            activeSheet = UiWidgets.FlBottomSheet.showCentered(this, rootStack, th, title, content, () -> activeSheet = null);
        } else {
            presentSheet(title, null, content);
        }
    }

    private void showPauseSheet(String targetId) {
        String[] opts = {
            t("立即恢复", "Resume now", "立即恢復"),
            t("暂停 15 分钟", "15 minutes", "暫停 15 分鐘"),
            t("暂停 1 小时", "1 hour", "暫停 1 小時"),
            t("暂停 8 小时", "8 hours", "暫停 8 小時"),
            t("直到手动恢复", "Until manually resumed", "直到手動恢復")
        };
        showOptionSheet(
                "*".equals(targetId) ? t("全局暂停时长", "Pause All Protection", "全域暫停時長")
                        : t("暂停该服务守护", "Pause Service", "暫停該服務守護"),
                t("暂停不会关闭目标无障碍服务本身", "Pausing will not disable the target service", "暫停不會關閉目標無障礙服務本身"),
                opts, -1, idx -> {
                    long[] dur = {0, 900000L, 3600000L, 28800000L, Long.MAX_VALUE};
                    KeeperState.pause(this, targetId, idx == 0 ? 0 : idx == 4 ? Long.MAX_VALUE : System.currentTimeMillis() + dur[idx]);
                    if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                    if (subPage == SubPage.DETAIL) renderSubPage(false);
                    else updateHomeLive();
                });
    }

    private void showManualAddSheet() {
        LinearLayout content = column();
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("com.example.app/com.example.Service");
        input.setTextColor(th.fg);
        input.setHintTextColor(th.muted);
        input.setTextSize(14f);
        input.setTypeface(Typeface.MONOSPACE);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setBackground(th.roundedStroke(th.surfaceHigh, th.outlineVariant, dp(1), dp(14)));
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(-1, -2);
        iLp.bottomMargin = dp(14);
        content.addView(input, iLp);

        content.addView(UiWidgets.pillButton(this, th, UiIcons.PLUS, t("校验并打开详情", "Verify & Open", "校驗並開啟詳情"),
                th.primary, th.onPrimary, 0, () -> {
                    String id = KeeperState.canonical(input.getText().toString());
                    if (id.isEmpty() || !KeeperState.valid(this, id) || !KeeperState.enabledService(this, id)) {
                        toast(t("组件无效或尚未在系统中启用", "Invalid or not enabled in system", "元件無效或尚未在系統中啟用"));
                        return;
                    }
                    if (activeSheet != null) activeSheet.dismiss();
                    openSubPage(SubPage.DETAIL, id, true);
                }));
        presentSheet(t("手动添加服务组件", "Add Component Manually", "手動新增服務元件"),
                t("请输入完整的 package/Service 组件名", "Enter full package/Service component name", "請輸入完整的 package/Service 元件名稱"),
                content);
    }

    private void showExportLogsSheet() {
        String[] opts = {t("导出为 JSON（结构化）", "Export JSON (Structured)", "匯出為 JSON"), t("导出为 TXT（纯文本）", "Export TXT (Plain text)", "匯出為 TXT")};
        showOptionSheet(t("导出本地日志", "Export Logs", "匯出本地日誌"), null, opts, -1, idx -> {
            String lvl = logFilter == 0 ? null : new String[]{"", "INFO", "WARN", "ERROR"}[logFilter];
            JSONArray a = KeeperState.logs(this, lvl, null, 50000);
            if (idx == 0) exportFile("keeper-log.json", "application/json", a.toString());
            else exportFile("keeper-log.txt", "text/plain", formatLogText(a));
        });
    }

    private void showLanguageSheet() {
        String[] codes = {"system", "zh-CN", "zh-TW", "en"};
        String[] labels = {t("跟随系统", "Follow System", "跟隨系統"), "简体中文", "繁體中文", "English"};
        int cur = Math.max(0, Arrays.asList(codes).indexOf(KeeperState.p(this).getString("language", "system")));
        showOptionSheet(t("选择界面语言", "Language", "選擇介面語言"), null, labels, cur, idx -> {
            KeeperState.p(this).edit().putString("language", codes[idx]).apply();
            rebuildThemeLive();
        });
    }

    private void showBrandSheet() {
        String[] brands = {"auto", "Xiaomi", "OPPO", "OnePlus", "realme", "vivo", "iQOO", "HONOR", "Samsung", "Android"};
        String cur = KeeperState.p(this).getString("brand", "auto");
        int sel = Math.max(0, Arrays.asList(brands).indexOf(cur));
        showOptionSheet(t("选择 ROM 品牌引导", "Choose OEM Guide", "選擇 ROM 品牌引導"), null, brands, sel, idx -> {
            KeeperState.p(this).edit().putString("brand", brands[idx]).apply();
            if (subPage == SubPage.PERMISSIONS) renderSubPage(false);
        });
    }

    private void showLogDaysSheet() {
        int[] vals = {7, 30, 90, 0};
        String[] opts = {t("7 天", "7 days", "7 天"), t("30 天", "30 days", "30 天"),
                t("90 天", "90 days", "90 天"), t("永久保留（受容量上限限制）", "Unlimited (size capped)", "永久保留（受容量上限限制）")};
        int curVal = KeeperState.p(this).getInt("days", 30);
        int sel = 1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == curVal) sel = i;
        showOptionSheet(t("日志保留期限", "Log Retention", "日誌保留期限"), null, opts, sel, idx -> {
            KeeperState.p(this).edit().putInt("days", vals[idx]).apply();
            renderMainTab(false);
        });
    }

    private void showLogCapSheet() {
        int[] vals = {5, 10, 20, 50};
        String[] opts = {"5 MB", "10 MB (" + t("推荐", "Default", "推薦") + ")", "20 MB", "50 MB"};
        int curVal = KeeperState.p(this).getInt("mb", 10);
        int sel = 1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == curVal) sel = i;
        showOptionSheet(t("日志容量上限", "Log Capacity Cap", "日誌容量上限"), null, opts, sel, idx -> {
            KeeperState.p(this).edit().putInt("mb", vals[idx]).apply();
            renderMainTab(false);
        });
    }

    private void showResetSheet() {
        String[] opts = {
            t("仅清除运行日志", "Clear logs only", "僅清除執行日誌"),
            t("仅重置统计数据", "Reset statistics only", "僅重設統計資料"),
            t("清空守护服务列表", "Clear protected targets", "清空守護服務清單"),
            t("重置全部本地配置", "Reset all settings", "重設全部本地設定")
        };
        showOptionSheet(t("分类重置数据", "Reset Data", "分類重設資料"),
                t("重置前会再次向你确认", "Confirmation required before clearing", "重設前會再次向你確認"),
                opts, -1, idx -> showConfirmSheet(
                        t("确认清除？", "Confirm Reset?", "確認清除？"),
                        t("即将执行：", "About to execute: ", "即將執行：") + opts[idx],
                        t("确认清除", "Clear", "確認清除"), true, () -> {
                            if (idx == 0) {
                                KeeperState.clearLogs(this);
                            } else if (idx == 1) {
                                KeeperState.p(this).edit().remove("checks").remove("success").remove("repairs").remove("runtime_ms").apply();
                            } else {
                                KeeperState.p(this).edit().putBoolean("enabled", false).apply();
                                stopService(new Intent(this, GuardService.class));
                                if (idx == 2) {
                                    for (String id : KeeperState.targets(this)) {
                                        KeeperState.p(this).edit().remove("auto:" + id).remove("identity:" + id).remove("pause:" + id).apply();
                                        KeeperState.clearFailure(this, id);
                                    }
                                    KeeperState.setTargets(this, new TreeSet<>());
                                } else {
                                    KeeperState.p(this).edit().clear().apply();
                                }
                            }
                            toast(t("已完成重置", "Reset completed", "已完成重設"));
                            rebuildThemeLive();
                        }));
    }

    private void presentSheet(String title, String subtitle, View content) {
        if (activeSheet != null) activeSheet.dismiss();
        activeSheet = UiWidgets.FlBottomSheet.show(
                this, rootStack, th, title, subtitle, content, insetBottom, () -> activeSheet = null);
    }

    // ==================== HELPERS ====================
    private static final class StatusInfo {
        final int icon; final String text; final int fg; final int bg; final String detail;
        StatusInfo(int icon, String text, int fg, int bg, String detail) {
            this.icon = icon; this.text = text; this.fg = fg; this.bg = bg; this.detail = detail;
        }
    }

    private void toggleAccessibilityService(String id, String appName, boolean currentlyOn) {
        if (!KeeperState.allowed(this)) {
            toast(t("\u9700\u5148\u6388\u4e88 WRITE_SECURE_SETTINGS \u6743\u9650",
                    "Grant WRITE_SECURE_SETTINGS first",
                    "\u9700\u5148\u6388\u4e88 WRITE_SECURE_SETTINGS \u6b0a\u9650"));
            openSubPage(SubPage.PERMISSIONS, null, true);
            return;
        }
        if (!currentlyOn && !KeeperState.valid(this, id)) {
            toast(t("\u670d\u52a1\u7ec4\u4ef6\u4e0d\u53ef\u7528\uff0c\u65e0\u6cd5\u542f\u7528",
                    "Service component is unavailable",
                    "\u670d\u52d9\u5143\u4ef6\u7121\u6cd5\u4f7f\u7528\uff0c\u7121\u6cd5\u5207\u63db"));
            scan();
            renderSubPage(false);
            return;
        }

        if (currentlyOn) {
            boolean wasAuto = KeeperState.selected(this, id)
                    && KeeperState.p(this).getBoolean("auto:" + id, false);
            if (wasAuto) KeeperState.p(this).edit().putBoolean("auto:" + id, false).apply();
            boolean ok = AccessibilityUtils.setServiceEnabled(this, id, false);
            if (!ok) {
                if (wasAuto) KeeperState.p(this).edit().putBoolean("auto:" + id, true).apply();
                toast(t("\u7cfb\u7edf\u62d2\u7edd\u5173\u95ed\uff0c\u8bf7\u68c0\u67e5\u6743\u9650\u72b6\u6001",
                        "Android rejected the change; check permission status",
                        "\u7cfb\u7d71\u62d2\u7d55\u95dc\u9589\uff0c\u8acb\u6aa2\u67e5\u6b0a\u9650\u72c0\u614b"));
                return;
            }
            KeeperState.clearFailure(this, id);
            KeeperState.log(this, "INFO", id,
                    "Accessibility service manually disabled from Keeper; auto-restore turned off");
            if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
            toast(t("\u5df2\u5173\u95ed\u6b64\u65e0\u969c\u788d\u670d\u52a1\uff0c\u5176\u4ed6\u670d\u52a1\u4e0d\u53d7\u5f71\u54cd",
                    "Service disabled; other accessibility services were left unchanged",
                    "\u5df2\u95dc\u9589\u6b64\u7121\u969c\u7919\u670d\u52d9\uff0c\u5176\u4ed6\u670d\u52d9\u4e0d\u53d7\u5f71\u97ff"));
            refreshAccessibilityDetail(id);
            return;
        }

        boolean globalOff = !KeeperState.globallyOn(this);
        int otherEnabled = 0;
        for (String item : AccessibilityUtils.splitEnabled(AccessibilityUtils.getEnabledRaw(this))) {
            if (!AccessibilityUtils.sameComponent(item, id)) otherEnabled++;
        }
        String extraWarning = globalOff
                ? t("\n\n\u6ce8\u610f\uff1a\u7cfb\u7edf\u65e0\u969c\u788d\u603b\u5f00\u5173\u76ee\u524d\u5173\u95ed\u3002\u786e\u8ba4\u540e\u4f1a\u540c\u65f6\u6253\u5f00\u603b\u5f00\u5173\uff1b\u7cfb\u7edf\u5217\u8868\u4e2d\u5176\u4ed6\u4fdd\u7559\u7684 " + otherEnabled + " \u4e2a\u670d\u52a1\u4e5f\u53ef\u80fd\u4e00\u5e76\u6062\u590d\u8fde\u63a5\u3002",
                    "\n\nThe system-wide accessibility switch is currently off. Enabling this service will turn it on; " + otherEnabled + " other service(s) still in Android's enabled list may reconnect too.",
                    "\n\n\u6ce8\u610f\uff1a\u7cfb\u7d71\u7121\u969c\u7919\u7e3d\u958b\u95dc\u76ee\u524d\u95dc\u9589\u3002\u78ba\u8a8d\u5f8c\u6703\u540c\u6642\u958b\u555f\u7e3d\u958b\u95dc\uff1b\u7cfb\u7d71\u6e05\u55ae\u4e2d\u5176\u4ed6\u4fdd\u7559\u7684 " + otherEnabled + " \u500b\u670d\u52d9\u4e5f\u53ef\u80fd\u4e00\u4f75\u6062\u5fa9\u9023\u7dda\u3002")
                : "";
        showConfirmSheet(
                t("\u5f00\u542f\u65e0\u969c\u788d\u670d\u52a1\uff1f", "Enable accessibility service?", "\u958b\u555f\u7121\u969c\u7919\u670d\u52d9\uff1f"),
                t("\u5373\u5c06\u4e3a\u300c" + appName + "\u300d\u5f00\u542f\u65e0\u969c\u788d\u6743\u9650\u3002\u5f00\u542f\u540e\uff0c\u8be5\u5e94\u7528\u53ef\u80fd\u8bfb\u53d6\u5c4f\u5e55\u5185\u5bb9\u3001\u8bc6\u522b\u754c\u9762\u5e76\u6267\u884c\u8f85\u52a9\u64cd\u4f5c\u3002\u8bf7\u4ec5\u4e3a\u4f60\u4fe1\u4efb\u7684\u5e94\u7528\u5f00\u542f\u3002" + extraWarning,
                        "Enable accessibility for " + appName + "? This app may read screen content, inspect the interface and perform accessibility actions. Only enable apps you trust." + extraWarning,
                        "\u5373\u5c07\u70ba\u300c" + appName + "\u300d\u958b\u555f\u7121\u969c\u7919\u6b0a\u9650\u3002\u958b\u555f\u5f8c\uff0c\u8a72\u61c9\u7528\u53ef\u80fd\u8b80\u53d6\u87a2\u5e55\u5167\u5bb9\u3001\u8fa8\u8b58\u4ecb\u9762\u4e26\u57f7\u884c\u8f14\u52a9\u64cd\u4f5c\u3002\u8acb\u50c5\u70ba\u4f60\u4fe1\u4efb\u7684\u61c9\u7528\u958b\u555f\u3002" + extraWarning),
                t("\u786e\u8ba4\u5f00\u542f", "Enable", "\u78ba\u8a8d\u958b\u555f"), false, () -> {
                    if (!KeeperState.allowed(this) || !KeeperState.valid(this, id)) {
                        toast(t("\u6743\u9650\u6216\u670d\u52a1\u72b6\u6001\u5df2\u53d8\u5316\uff0c\u8bf7\u91cd\u65b0\u68c0\u67e5",
                                "Permission or service state changed; check again",
                                "\u6b0a\u9650\u6216\u670d\u52d9\u72c0\u614b\u5df2\u8b8a\u66f4\uff0c\u8acb\u91cd\u65b0\u6aa2\u67e5"));
                        return;
                    }
                    if (!AccessibilityUtils.setServiceEnabled(this, id, true)) {
                        toast(t("\u7cfb\u7edf\u672a\u63a5\u53d7\u542f\u7528\u8bf7\u6c42\uff0c\u8bf7\u68c0\u67e5 WRITE_SECURE_SETTINGS \u6388\u6743",
                                "Android rejected the enable request; check WRITE_SECURE_SETTINGS",
                                "\u7cfb\u7d71\u672a\u63a5\u53d7\u555f\u7528\u8acb\u6c42\uff0c\u8acb\u6aa2\u67e5 WRITE_SECURE_SETTINGS \u6388\u6b0a"));
                        return;
                    }
                    KeeperState.clearFailure(this, id);
                    KeeperState.log(this, "INFO", id, "Accessibility service enabled manually from Keeper");
                    if (KeeperState.enabled(this)) GuardService.request(this, GuardService.CHECK);
                    toast(t("\u5df2\u63d0\u4ea4\u542f\u7528\uff0c\u6b63\u5728\u7b49\u5f85 Android \u5efa\u7acb\u670d\u52a1\u8fde\u63a5",
                            "Enabled in system settings; waiting for Android to bind the service",
                            "\u5df2\u63d0\u4ea4\u555f\u7528\uff0c\u6b63\u5728\u7b49\u5f85 Android \u5efa\u7acb\u670d\u52d9\u9023\u7dda"));
                    refreshAccessibilityDetail(id);
                });
    }

    private void refreshAccessibilityDetail(String id) {
        Runnable refresh = () -> {
            scan();
            if (subPage == SubPage.DETAIL && id != null && id.equals(detailId)) {
                renderSubPage(false);
            } else if (page == 0 && subPage == SubPage.NONE) {
                updateHomeLive();
            }
        };
        ui.postDelayed(refresh, 650);
        ui.postDelayed(refresh, 1700);
    }
    private StatusInfo statusInfo(String id) {
        boolean componentAvailable = KeeperState.valid(this, id);
        boolean globalEnabled = KeeperState.globallyOn(this);
        boolean enabledInSettings = KeeperState.enabledService(this, id);
        AccessibilityUtils.BoundState runtime = currentBoundState();
        boolean bound = AccessibilityUtils.isBound(runtime, id);
        int state = GuardPolicy.classifyServiceState(
                componentAvailable, globalEnabled, enabledInSettings, runtime.reliable, bound);

        switch (state) {
            case GuardPolicy.SERVICE_MISSING:
                return new StatusInfo(UiIcons.ERROR,
                        t("\u7ec4\u4ef6\u4e0d\u53ef\u7528", "Component unavailable", "\u5143\u4ef6\u7121\u6cd5\u4f7f\u7528"),
                        th.error, th.errorContainer,
                        t("\u65e0\u6cd5\u5728\u5f53\u524d\u7cfb\u7edf\u4e2d\u89e3\u6790\u8be5\u670d\u52a1\u7ec4\u4ef6\uff0c\u53ef\u80fd\u5df2\u5378\u8f7d\u6216\u7ec4\u4ef6\u540d\u79f0\u53d1\u751f\u53d8\u5316\u3002",
                          "Android cannot resolve this service component. It may have been uninstalled or renamed.",
                          "\u7121\u6cd5\u5728\u76ee\u524d\u7cfb\u7d71\u4e2d\u89e3\u6790\u6b64\u670d\u52d9\u5143\u4ef6\uff0c\u53ef\u80fd\u5df2\u89e3\u9664\u5b89\u88dd\u6216\u5143\u4ef6\u540d\u7a31\u5df2\u8b8a\u66f4\u3002"));
            case GuardPolicy.SERVICE_GLOBAL_OFF:
                return new StatusInfo(UiIcons.CLOSE,
                        t("\u7cfb\u7edf\u65e0\u969c\u788d\u5df2\u5173\u95ed", "Accessibility off", "\u7cfb\u7d71\u7121\u969c\u7919\u5df2\u95dc\u9589"),
                        th.error, th.errorContainer,
                        t("\u7cfb\u7edf\u65e0\u969c\u788d\u603b\u5f00\u5173\u5df2\u5173\u95ed\uff0c\u6240\u6709\u65e0\u969c\u788d\u670d\u52a1\u90fd\u4f1a\u505c\u6b62\u8fde\u63a5\u3002",
                          "The system-wide accessibility switch is off, so accessibility services are disconnected.",
                          "\u7cfb\u7d71\u7121\u969c\u7919\u7e3d\u958b\u95dc\u5df2\u95dc\u9589\uff0c\u6240\u6709\u7121\u969c\u7919\u670d\u52d9\u90fd\u6703\u4e2d\u65b7\u9023\u7dda\u3002"));
            case GuardPolicy.SERVICE_DISABLED:
                return new StatusInfo(UiIcons.CLOSE,
                        t("\u672a\u542f\u7528", "Disabled", "\u672a\u555f\u7528"),
                        th.muted, th.surfaceHigh,
                        t("\u8be5\u7ec4\u4ef6\u672a\u51fa\u73b0\u5728\u7cfb\u7edf\u5df2\u542f\u7528\u65e0\u969c\u788d\u670d\u52a1\u5217\u8868\u4e2d\u3002",
                          "This component is not in Android's enabled accessibility services setting.",
                          "\u6b64\u5143\u4ef6\u4e0d\u5728 Android \u5df2\u555f\u7528\u7684\u7121\u969c\u7919\u670d\u52d9\u6e05\u55ae\u4e2d\u3002"));
            case GuardPolicy.SERVICE_CONNECTED:
                return new StatusInfo(UiIcons.CHECK_CIRCLE,
                        t("\u5df2\u8fde\u63a5", "Connected", "\u5df2\u9023\u7dda"),
                        th.ok, th.okContainer,
                        t("Android \u65e0\u969c\u788d\u7ba1\u7406\u5668\u5df2\u5c06\u6b64\u670d\u52a1\u5217\u4e3a\u5df2\u7ed1\u5b9a\u670d\u52a1\u3002\u8fd9\u8bc1\u660e\u7cfb\u7edf\u8fde\u63a5\u5df2\u5efa\u7acb\uff0c\u4f46\u4e0d\u4ee3\u8868\u7b2c\u4e09\u65b9\u670d\u52a1\u5185\u90e8\u6bcf\u9879\u529f\u80fd\u90fd\u4e00\u5b9a\u6b63\u5e38\u3002",
                          "Android's AccessibilityManager reports this service as bound. This confirms the system connection, not that every internal feature is healthy.",
                          "Android \u7121\u969c\u7919\u7ba1\u7406\u5668\u5df2\u5c07\u6b64\u670d\u52d9\u5217\u70ba\u5df2\u9023\u7d50\u670d\u52d9\u3002\u9019\u4ee3\u8868\u7cfb\u7d71\u9023\u7dda\u5df2\u5efa\u7acb\uff0c\u4f46\u4e0d\u4ee3\u8868\u7b2c\u4e09\u65b9\u670d\u52d9\u5167\u90e8\u6bcf\u9805\u529f\u80fd\u90fd\u4e00\u5b9a\u6b63\u5e38\u3002"));
            case GuardPolicy.SERVICE_ENABLED_NOT_CONNECTED:
                return new StatusInfo(UiIcons.WARN,
                        t("\u5df2\u542f\u7528 \u00b7 \u672a\u8fde\u63a5", "Enabled \u00b7 Not connected", "\u5df2\u555f\u7528 \u00b7 \u672a\u9023\u7dda"),
                        th.warn, th.warnContainer,
                        t("\u7cfb\u7edf\u8bbe\u7f6e\u4e2d\u7684\u5f00\u5173\u662f\u5f00\u542f\u7684\uff0c\u4f46 Android \u65e0\u969c\u788d\u7ba1\u7406\u5668\u5f53\u524d\u672a\u5c06\u6b64\u670d\u52a1\u5217\u5165\u5df2\u7ed1\u5b9a\u670d\u52a1\u3002\u53ef\u80fd\u662f\u7cfb\u7edf\u6b63\u5728\u91cd\u8fde\u3001\u7ed1\u5b9a\u5931\u8d25\u6216\u670d\u52a1\u8fdb\u7a0b\u5f02\u5e38\u3002\u5b88\u62a4\u53ea\u6062\u590d\u542f\u7528\u8bbe\u7f6e\uff0c\u4e0d\u4f1a\u5f3a\u5236\u91cd\u542f\u7b2c\u4e09\u65b9\u670d\u52a1\u3002",
                          "The Settings switch is on, but Android does not currently report this service as bound. It may be reconnecting, blocked, or its process may have failed. Keeper restores the enabled setting; it does not force-restart third-party services.",
                          "\u7cfb\u7d71\u8a2d\u5b9a\u4e2d\u7684\u958b\u95dc\u5df2\u958b\u555f\uff0c\u4f46 Android \u7121\u969c\u7919\u7ba1\u7406\u5668\u76ee\u524d\u672a\u5c07\u6b64\u670d\u52d9\u5217\u5165\u5df2\u9023\u7d50\u670d\u52d9\u3002\u53ef\u80fd\u662f\u7cfb\u7d71\u6b63\u5728\u91cd\u9023\u3001\u9023\u7d50\u5931\u6557\u6216\u670d\u52d9\u9032\u7a0b\u7570\u5e38\u3002\u5b88\u8b77\u53ea\u6703\u6062\u5fa9\u555f\u7528\u8a2d\u5b9a\uff0c\u4e0d\u6703\u5f37\u5236\u91cd\u555f\u7b2c\u4e09\u65b9\u670d\u52d9\u3002"));
            case GuardPolicy.SERVICE_CONNECTION_UNREADABLE:
            default:
                return new StatusInfo(UiIcons.INFO,
                        t("\u8fde\u63a5\u72b6\u6001\u4e0d\u53ef\u8bfb\u53d6", "Connection unavailable", "\u9023\u7dda\u72c0\u614b\u7121\u6cd5\u8b80\u53d6"),
                        th.muted, th.surfaceHigh,
                        t("\u7cfb\u7edf\u672a\u8fd4\u56de\u53ef\u9a8c\u8bc1\u7684\u670d\u52a1\u7ed1\u5b9a\u5217\u8868\u3002\u5f53\u524d\u53ea\u80fd\u786e\u8ba4\u8bbe\u7f6e\u5f00\u5173\u72b6\u6001\uff0c\u4e0d\u4f1a\u63a8\u65ad\u670d\u52a1\u5df2\u8fde\u63a5\u6216\u5df2\u5d29\u6e83\u3002",
                          "Android did not return a verifiable bound-service list. Only the Settings switch can be confirmed; connection or crash is not inferred.",
                          "\u7cfb\u7d71\u672a\u56de\u50b3\u53ef\u9a57\u8b49\u7684\u670d\u52d9\u9023\u7d50\u6e05\u55ae\u3002\u76ee\u524d\u53ea\u80fd\u78ba\u8a8d\u8a2d\u5b9a\u958b\u95dc\u72c0\u614b\uff0c\u4e0d\u6703\u63a8\u65b7\u670d\u52d9\u5df2\u9023\u7dda\u6216\u5df2\u7570\u5e38\u7d42\u6b62\u3002"));
        }
    }
    private TreeMap<String, String> buildLabelMap() {
        TreeMap<String, String> map = new TreeMap<>();
        for (AccessibilityUtils.ServiceEntry e : entries) {
            map.put(KeeperState.canonical(e.id), e.label);
        }
        for (String id : KeeperState.targets(this)) {
            map.putIfAbsent(id, shortComponent(id));
        }
        return map;
    }

    private Drawable loadAppIcon(String componentId) {
        int slash = componentId.indexOf('/');
        String pkg = slash > 0 ? componentId.substring(0, slash) : componentId;
        if (iconCache.containsKey(pkg)) return iconCache.get(pkg);
        try {
            PackageManager pm = getPackageManager();
            Drawable d = pm.getApplicationIcon(pkg);
            iconCache.put(pkg, d);
            return d;
        } catch (Throwable ignored) {
            iconCache.put(pkg, null);
            return null;
        }
    }

    private String shortComponent(String id) {
        int slash = id.indexOf('/');
        if (slash < 0) return id;
        String pkg = id.substring(0, slash);
        String cls = id.substring(slash + 1);
        int dot = cls.lastIndexOf('.');
        return pkg + " · " + (dot >= 0 ? cls.substring(dot + 1) : cls);
    }

    private String seedName(int idx) {
        int safe = Math.max(0, Math.min(UiTheme.SEED_NAMES.length - 1, idx));
        return t(UiTheme.SEED_NAMES[safe][0], UiTheme.SEED_NAMES[safe][1], UiTheme.SEED_NAMES[safe][2]);
    }

    private String currentThemeSummary() {
        int tp = KeeperState.p(this).getInt("theme", 0);
        String base = tp == 1 ? t("浅色", "Light", "淺色") : tp == 2 ? t("深色", "Dark", "深色") : t("跟随系统", "System", "跟隨系統");
        return th.amoled ? base + " · AMOLED" : base;
    }

    private String currentLanguageLabel() {
        String pref = KeeperState.p(this).getString("language", "system");
        if ("zh-CN".equals(pref)) return "简体中文";
        if ("zh-TW".equals(pref)) return "繁體中文";
        if ("en".equals(pref)) return "English";
        return t("跟随系统", "System", "跟隨系統");
    }

    private String formatDuration(long minutes) {
        if (minutes < 60) return minutes + "m";
        long h = minutes / 60;
        long m = minutes % 60;
        return m == 0 ? h + "h" : h + "h " + m + "m";
    }

    private String formatLogText(JSONArray a) {
        StringBuilder sb = new StringBuilder();
        DateFormat df = DateFormat.getDateTimeInstance();
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j != null) {
                sb.append(df.format(new Date(j.optLong("time"))))
                        .append(" ").append(j.optString("level"))
                        .append(" ").append(j.optString("component"))
                        .append(" ").append(j.optString("message")).append("\n");
            }
        }
        return sb.toString();
    }

    private String buildDiagnosticsText() {
        StringBuilder s = new StringBuilder();
        s.append("Keeper ").append(APP_VER).append("\n");
        s.append("Android API ").append(Build.VERSION.SDK_INT).append("\n");
        s.append("Brand: ").append(Build.BRAND).append(" ").append(Build.MODEL).append("\n");
        s.append("Permission: ").append(KeeperState.allowed(this)).append("\n");
        s.append("Accessibility enabled: ").append(KeeperState.globallyOn(this)).append("\n");
        s.append("Guard running: ").append(GuardService.isRunning()).append("\n");
        Set<String> targets = KeeperState.targets(this);
        AccessibilityUtils.BoundState runtime = AccessibilityUtils.getBoundState(this);
        int enabledCount = 0, connectedCount = 0, notConnectedCount = 0;
        for (String id : targets) {
            if (KeeperState.enabledService(this, id)) {
                enabledCount++;
                if (runtime.reliable) {
                    if (AccessibilityUtils.isBound(runtime, id)) connectedCount++;
                    else notConnectedCount++;
                }
            }
        }
        s.append("Selected count: ").append(targets.size()).append("\n");
        s.append("Bound state readable: ").append(runtime.reliable).append("\n");
        s.append("Selected enabled: ").append(enabledCount).append("\n");
        s.append("Selected connected: ").append(runtime.reliable ? connectedCount : "unavailable").append("\n");
        s.append("Selected enabled but not connected: ").append(runtime.reliable ? notConnectedCount : "unavailable").append("\n\n");
        JSONArray a = KeeperState.logs(this, null, null, 30);
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            if (j != null) s.append(j.optString("level")).append(" ").append(j.optString("message")).append("\n");
        }
        return s.toString();
    }

    private LinearLayout emptyCard(String text) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(20), dp(36), dp(20), dp(36));
        box.setBackground(th.roundedStroke(th.surface, th.outlineVariant, dp(1), dp(20)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(UiIcons.get(this, UiIcons.INFO, th.muted, 28));
        box.addView(iv, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView tv = UiWidgets.label(this, text, 14f, th.muted, false);
        tv.setPadding(0, dp(10), 0, 0);
        box.addView(tv);
        return box;
    }

    private AccessibilityUtils.BoundState currentBoundState() {
        if (boundState == null) boundState = AccessibilityUtils.getBoundState(this);
        return boundState;
    }

    private void scan() {
        entries = AccessibilityUtils.getInstalledServiceEntries(this);
        boundState = AccessibilityUtils.getBoundState(this);
    }
    private int dp(float v) { return UiTheme.dp(this, v); }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private void copyText(String label, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
        toast(t("已复制到剪贴板", "Copied to clipboard", "已複製到剪貼簿"));
    }

    private void openIntent(Intent i) {
        try { startActivity(i); } catch (Exception e) { toast(t("系统入口不可用", "System entry unavailable", "系統入口不可用")); }
    }

    private void exportFile(String name, String mime, String content) {
        exportText = content;
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType(mime).addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, name), EXPORT_REQ);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (req == EXPORT_REQ) {
                try (OutputStream o = getContentResolver().openOutputStream(data.getData(), "wt")) {
                    if (o == null) throw new IOException("No output");
                    o.write(exportText.getBytes(StandardCharsets.UTF_8));
                }
                exportText = "";
                toast(t("已成功导出", "Exported", "已成功匯出"));
            } else if (req == IMPORT_REQ) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                    if (in == null) throw new IOException("No input");
                    byte[] b = new byte[4096];
                    int n;
                    while ((n = in.read(b)) != -1) {
                        if (out.size() + n > 1048576) throw new IOException("File too large");
                        out.write(b, 0, n);
                    }
                }
                JSONObject j = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
                Set<String> s = KeeperState.importable(this, j);
                showConfirmSheet(
                        t("确认导入配置", "Import Configuration", "確認匯入設定"),
                        t("导入后将停止守护。\n当前对象数：", "Protection will stop.\nCurrent targets: ", "匯入後將停止守護。\n目前對象數：")
                                + KeeperState.targets(this).size()
                                + "\n" + t("可恢复对象数：", "Eligible targets: ", "可恢復對象數：") + s.size(),
                        t("确认导入", "Import", "確認匯入"), false, () -> {
                            try {
                                KeeperState.restore(this, j, s);
                                stopService(new Intent(this, GuardService.class));
                                rebuildThemeLive();
                                toast(t("配置已导入", "Configuration imported", "設定已匯入"));
                            } catch (Exception e) { toast(e.toString()); }
                        });
            }
        } catch (Exception e) {
            toast(e.toString());
        }
    }
}
