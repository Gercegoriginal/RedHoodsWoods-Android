package com.hatkid.mkxpz.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.hatkid.mkxpz.MainActivity;
import com.hatkid.mkxpz.Storage;
import com.hatkid.mkxpz.ui.BsDialogs;
import com.hatkid.mkxpz.ui.BsPrefs;

import java.util.List;

/**
 * Material Design 3 launcher hub for Black Souls (RU / EN) with 120Hz support and Telegram link.
 */
public class BsHubActivity extends Activity
{
    private static final int BG_SURFACE     = 0xFF121110;
    private static final int BG_CARD        = 0xFF1D1C1A;
    private static final int BG_TONAL       = 0xFF2A2825;
    private static final int STROKE_SUBTLE  = 0xFF33302C;
    private static final int MILK_PRIMARY   = 0xFFDDD8CE;
    private static final int ON_MILK        = 0xFF141414;
    private static final int TEXT_PRIMARY   = 0xFFEAE5DC;
    private static final int TEXT_SECONDARY = 0xFF9E988E;
    private static final int TOTAL_ACH      = 65;
    private static final String TG_URL      = "https://t.me/gpvkr";

    private GameInfo mGame;
    private boolean mBuiltEn;
    private TextView mStatusView;
    private TextView mPlayBtn;
    private TextView mAspectBadge;
    private TextView mControlBadge;
    private TextView mFpsBadge;
    private TextView mLangBadge;
    private TextView mAchCountBadge;
    private View mAchProgressFill;
    private View mAchProgressTrack;

    private boolean mLaunchPromptShown = false;
    private boolean mExtracting = false;
    private static final int REQ_IMPORT_SAVE = 9104;
    private TextView mGameLangBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        if (!needsBundledExtract() && BsPrefs.isDirectLaunch(this) && !getIntent().getBooleanExtra("open_hub", false)) {
            if (tryDirectLaunch()) return;
        }
        styleWindow();
        buildUi();
        if (needsBundledExtract()) {
            startBundledExtract();
        }
    }

    private boolean hasBundledGameAsset()
    {
        try (java.io.InputStream in = getAssets().open("bs_game.zip")) {
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean needsBundledExtract()
    {
        java.io.File dir = new java.io.File(com.hatkid.mkxpz.AppPaths.games(this), "BlackSouls");
        if (new java.io.File(dir, ".bs_ready_v102").isFile() && new java.io.File(dir, "Game.ini").isFile())
            return false;
        return hasBundledGameAsset();
    }

    private void startBundledExtract()
    {
        if (mExtracting) return;
        mExtracting = true;
        boolean en = BsPrefs.isEn(this);

        android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(false);
        dlg.setCanceledOnTouchOutside(false);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(20), dp(22), dp(20));
        box.setBackground(surfaceDrawable(BG_CARD, STROKE_SUBTLE, 24, false));

        TextView title = label(en ? "Installing Black Souls" : "Распаковка Black Souls", 18, MILK_PRIMARY, true);
        TextView sub = label(en ? "Preparing game files, please wait..." : "Подготовка файлов игры, подождите...", 13, TEXT_SECONDARY, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(6);
        slp.bottomMargin = dp(14);

        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        if (Build.VERSION.SDK_INT >= 21)
            bar.setProgressTintList(ColorStateList.valueOf(MILK_PRIMARY));

        TextView pct = label("0%", 12, TEXT_SECONDARY, true);
        pct.setGravity(Gravity.END);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(8);

        box.addView(title);
        box.addView(sub, slp);
        box.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        box.addView(pct, plp);

        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dlg.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.86f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();

        new Thread(() -> {
            String err = null;
            try {
                long total = -1L;
                try (android.content.res.AssetFileDescriptor afd = getAssets().openFd("bs_game.zip")) {
                    total = afd.getLength();
                } catch (Exception ignored) {}

                java.io.File dest = new java.io.File(com.hatkid.mkxpz.AppPaths.games(this), "BlackSouls");
                dest.mkdirs();
                String canonDest = dest.getCanonicalPath() + java.io.File.separator;
                final long fTotal = total;
                final long[] readBytes = {0L};
                final int[] lastPct = {-1};

                java.io.InputStream raw = getAssets().open("bs_game.zip");
                java.io.InputStream counted = new java.io.FilterInputStream(raw) {
                    @Override public int read(byte[] b, int off, int len) throws java.io.IOException {
                        int n = super.read(b, off, len);
                        if (n > 0 && fTotal > 0) {
                            readBytes[0] += n;
                            int pVal = (int) Math.min(99, (readBytes[0] * 100L) / fTotal);
                            if (pVal != lastPct[0]) {
                                lastPct[0] = pVal;
                                runOnUiThread(() -> {
                                    bar.setProgress(pVal);
                                    pct.setText(pVal + "%");
                                });
                            }
                        }
                        return n;
                    }
                };

                byte[] buf = new byte[65536];
                try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(new java.io.BufferedInputStream(counted, 65536))) {
                    java.util.zip.ZipEntry ze;
                    while ((ze = zis.getNextEntry()) != null) {
                        java.io.File out = new java.io.File(dest, ze.getName());
                        if (!out.getCanonicalPath().startsWith(canonDest)) continue;
                        if (ze.isDirectory()) {
                            out.mkdirs();
                        } else {
                            if (out.getParentFile() != null) out.getParentFile().mkdirs();
                            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                                int r;
                                while ((r = zis.read(buf)) > 0) fos.write(buf, 0, r);
                            }
                        }
                        zis.closeEntry();
                    }
                }
                new java.io.FileOutputStream(new java.io.File(dest, ".bs_ready_v102")).close();
            } catch (Exception e) {
                err = e.getMessage();
            }
            final String fErr = err;
            runOnUiThread(() -> {
                mExtracting = false;
                try { dlg.dismiss(); } catch (Exception ignored) {}
                if (fErr == null && isGameEn()) {
                    applyGameLanguage(true);
                }
                if (fErr != null) {
                    Toast.makeText(this, "Extract error: " + fErr, Toast.LENGTH_LONG).show();
                }
                refreshState();
                if (BsPrefs.isDirectLaunch(this) && !getIntent().getBooleanExtra("open_hub", false)) {
                    if (tryDirectLaunch()) return;
                }
                maybeAskLaunchMode();
            });
        }, "bs-extract").start();
    }

    private boolean tryDirectLaunch()
    {
        List<GameInfo> games = GameLibrary.scan(this, true);
        mGame = null;
        for (GameInfo g : games) {
            if (g.title != null && g.title.toLowerCase().contains("black") && g.title.toLowerCase().contains("soul")) {
                mGame = g;
                break;
            }
        }
        if (mGame == null && !games.isEmpty()) mGame = games.get(0);
        if (mGame == null) return false;
        if (mGame.source == GameInfo.Source.TRADITIONAL && !Storage.hasAccess(this)) return false;
        launchGame();
        finish();
        return true;
    }

    private void maybeAskLaunchMode()
    {
        if (mExtracting || mLaunchPromptShown || BsPrefs.hasLaunchModeChoice(this)) return;
        mLaunchPromptShown = true;
        boolean en = BsPrefs.isEn(this);
        // По умолчанию фиксируем выбор "С лаунчером", а если нажмут "Сразу в игру" — переключим и запустим
        BsPrefs.setDirectLaunch(this, false);
        BsDialogs.showConfirm(
            this,
            en ? "Launch Mode" : "Режим запуска",
            en
                ? "How do you want to start Black Souls?\n\n• With Launcher — opens this hub with settings and achievements first.\n• Direct to Game — skips the launcher; all settings are available in the top in-game menu.\n\nYou can change this anytime in the menu."
                : "Как запускать Black Souls?\n\n• С лаунчером — сначала открывается этот хаб с настройками и достижениями.\n• Сразу в игру — запуск без лаунчера, все настройки перенесены в верхнее меню внутри игры.\n\nРежим можно сменить в любой момент.",
            en ? "With Launcher" : "С лаунчером",
            en ? "Direct to Game" : "Сразу в игру",
            () -> {
                BsPrefs.setDirectLaunch(this, true);
                if (mGame != null) {
                    launchGame();
                    finish();
                } else {
                    refreshState();
                }
            }
        );
    }

    @Override
    protected void onResume()
    {
        super.onResume();
        if (mBuiltEn != BsPrefs.isEn(this))
            buildUi();
        refreshState();
        maybeAskLaunchMode();
    }

    private void styleWindow()
    {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 21) {
            w.setStatusBarColor(BG_SURFACE);
            w.setNavigationBarColor(BG_SURFACE);
        }
    }

    private int dp(int v)
    {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void attachPressAnim(View v)
    {
        v.setOnTouchListener((view, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN)
                view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start();
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            return false;
        });
    }

    private Drawable surfaceDrawable(int fillColor, int strokeColor, int radiusDp, boolean ripple)
    {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        bg.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0)
            bg.setStroke(Math.max(1, dp(1)), strokeColor);
        if (ripple && Build.VERSION.SDK_INT >= 21) {
            int rColor = (fillColor == MILK_PRIMARY) ? 0x33141414 : 0x2ADDD8CE;
            return new RippleDrawable(ColorStateList.valueOf(rColor), bg, null);
        }
        return bg;
    }

    private TextView label(String text, float sp, int color, boolean bold)
    {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private LinearLayout card(int radiusDp)
    {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(surfaceDrawable(BG_CARD, STROKE_SUBTLE, radiusDp, false));
        int p = dp(20);
        box.setPadding(p, p, p, p);
        if (Build.VERSION.SDK_INT >= 21) box.setElevation(dp(2));
        return box;
    }

    private void buildUi()
    {
        boolean en = BsPrefs.isEn(this);
        mBuiltEn = en;
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG_SURFACE);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int side = dp(18);
        root.setPadding(side, dp(22), side, dp(28));
        if (Build.VERSION.SDK_INT >= 21) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                v.setPadding(
                    side + insets.getSystemWindowInsetLeft(),
                    dp(18) + insets.getSystemWindowInsetTop(),
                    side + insets.getSystemWindowInsetRight(),
                    dp(24) + insets.getSystemWindowInsetBottom()
                );
                return insets;
            });
        }
        scroll.addView(root, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Hero Card
        LinearLayout hero = card(28);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroLp.bottomMargin = dp(14);

        TextView tag = label("ANDROID PORT  •  GERCEG", 11, ON_MILK, true);
        tag.setBackground(surfaceDrawable(MILK_PRIMARY, 0, 100, false));
        tag.setPadding(dp(12), dp(4), dp(12), dp(4));
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.bottomMargin = dp(14);
        hero.addView(tag, tagLp);

        TextView title = label("BLACK SOULS", 30, MILK_PRIMARY, true);
        if (Build.VERSION.SDK_INT >= 21) title.setLetterSpacing(0.06f);
        hero.addView(title);

        TextView sub = label(
            en ? "Developed by Gerceg (admin of «Геймпад в кармане»)"
               : "Разработал Gerceg (админ телеграм-канала «Геймпад в кармане»)",
            12, TEXT_SECONDARY, false);
        sub.setPadding(0, dp(4), 0, dp(12));
        hero.addView(sub);

        mStatusView = label(en ? "Scanning game files..." : "Поиск файлов игры...", 12, TEXT_SECONDARY, false);
        mStatusView.setPadding(0, 0, 0, dp(16));
        hero.addView(mStatusView);

        mPlayBtn = label(en ? "▶   PLAY" : "▶   ИГРАТЬ", 16, ON_MILK, true);
        mPlayBtn.setGravity(Gravity.CENTER);
        mPlayBtn.setBackground(surfaceDrawable(MILK_PRIMARY, 0, 28, true));
        mPlayBtn.setClickable(true);
        attachPressAnim(mPlayBtn);
        mPlayBtn.setOnClickListener(v -> launchGame());
        if (Build.VERSION.SDK_INT >= 21) {
            mPlayBtn.setLetterSpacing(0.05f);
            mPlayBtn.setElevation(dp(4));
        }
        hero.addView(mPlayBtn, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));

        root.addView(hero, heroLp);

        // 2. Quick Settings Card
        LinearLayout settings = card(24);
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        setLp.bottomMargin = dp(14);

        TextView setTitle = label(en ? "QUICK SETTINGS" : "БЫСТРЫЕ НАСТРОЙКИ", 11, TEXT_SECONDARY, true);
        if (Build.VERSION.SDK_INT >= 21) setTitle.setLetterSpacing(0.08f);
        setTitle.setPadding(0, 0, 0, dp(10));
        settings.addView(setTitle);

        mAspectBadge = addSettingRow(settings,
            en ? "Screen Ratio" : "Формат экрана",
            en ? "Balanced 16:10 or Original 4:3" : "Умеренный 16:10 или Оригинал 4:3",
            () -> {
                BsPrefs.setModerateAspect(this, !BsPrefs.isModerateAspect(this));
                refreshState();
            });
        addDivider(settings);

        mControlBadge = addSettingRow(settings,
            en ? "Touch Controls" : "Сенсорное управление",
            en ? "D-Pad, Stick or Author touch mode" : "Крестовина, стик или авторский тач",
            () -> {
                BsPrefs.setControlMode(this, (BsPrefs.getControlMode(this) + 1) % 3);
                refreshState();
            });
        addDivider(settings);

        mFpsBadge = addSettingRow(settings,
            en ? "FPS Counter" : "Счётчик FPS",
            en ? "Show frame rate in the corner" : "Показывать частоту кадров в углу экрана",
            () -> {
                BsPrefs.setShowFps(this, !BsPrefs.isShowFps(this));
                refreshState();
            });
        addDivider(settings);

        mGameLangBadge = addSettingRow(settings,
            en ? "Game Language" : "Язык игры",
            en ? "Switches Data folder (RU / EN) while keeping saves" : "Переключает папку Data (RU / EN), сейвы сохраняются",
            () -> {
                boolean nextEn = !isGameEn();
                setGameEn(nextEn);
                applyGameLanguage(nextEn);
                refreshState();
            });
        addDivider(settings);

        addSettingRow(settings,
            en ? "Saves" : "Сохранения",
            en ? "Import (.rvdata2) or export saves (.zip)" : "Импорт (.rvdata2) и экспорт сохранений (.zip)",
            this::showSavesMenuDialog).setVisibility(View.GONE);
        addDivider(settings);

        addSettingRow(settings,
            en ? "Export Logs" : "Экспорт логов",
            en ? "Save or share diagnostic log for bug reports" : "Сохранить или отправить лог для разбора ошибок",
            this::showExportLogsDialog).setVisibility(View.GONE);
        addDivider(settings);

        mLangBadge = addSettingRow(settings,
            en ? "Language" : "Язык интерфейса",
            en ? "Hub, in-game menu, buttons and achievements" : "Хаб, верхнее меню, кнопки и достижения",
            () -> {
                BsPrefs.setEn(this, !BsPrefs.isEn(this));
                root.postDelayed(() -> {
                    buildUi();
                    refreshState();
                }, 120);
            });

        root.addView(settings, setLp);

        // 3. Achievements Card
        LinearLayout ach = card(24);
        ach.setBackground(surfaceDrawable(BG_CARD, STROKE_SUBTLE, 24, true));
        ach.setClickable(true);
        attachPressAnim(ach);
        ach.setOnClickListener(v -> showAchievementsInfo());
        LinearLayout.LayoutParams achLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        achLp.bottomMargin = dp(14);

        LinearLayout achHeader = new LinearLayout(this);
        achHeader.setOrientation(LinearLayout.HORIZONTAL);
        achHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView achTitle = label(en ? "ACHIEVEMENTS" : "ДОСТИЖЕНИЯ", 11, TEXT_SECONDARY, true);
        if (Build.VERSION.SDK_INT >= 21) achTitle.setLetterSpacing(0.08f);
        achHeader.addView(achTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mAchCountBadge = label("0 / 65", 12, MILK_PRIMARY, true);
        mAchCountBadge.setBackground(surfaceDrawable(BG_TONAL, STROKE_SUBTLE, 100, false));
        mAchCountBadge.setPadding(dp(12), dp(4), dp(12), dp(4));
        achHeader.addView(mAchCountBadge);
        ach.addView(achHeader);

        FrameLayout track = new FrameLayout(this);
        track.setBackground(surfaceDrawable(BG_TONAL, 0, 100, false));
        mAchProgressTrack = track;
        mAchProgressFill = new View(this);
        mAchProgressFill.setBackground(surfaceDrawable(MILK_PRIMARY, 0, 100, false));
        track.addView(mAchProgressFill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        trackLp.topMargin = dp(14);
        trackLp.bottomMargin = dp(8);
        ach.addView(track, trackLp);

        ach.addView(label(
            en ? "Offline progress • Tap to view list" : "Офлайн-прогресс • Нажми, чтобы открыть список",
            12, TEXT_SECONDARY, false));
        root.addView(ach, achLp);

        // 4. Bottom Tonal Actions Row
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(10);

        TextView btnAch = makeTonalButton(en ? "Achievements" : "Достижения", v -> showAchievementsInfo());
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        b1.rightMargin = dp(6);
        row.addView(btnAch, b1);

        TextView btnAbout = makeTonalButton(en ? "About Port" : "О порте", v -> showAboutDialog());
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        b2.leftMargin = dp(6);
        row.addView(btnAbout, b2);
        root.addView(row, rowLp);

        // 5. Telegram Channel Button
        TextView btnTg = makeTonalButton(
            en ? "Telegram  •  Геймпад в кармане (@gpvkr)" : "Telegram-канал  •  Геймпад в кармане",
            v -> openTelegram());
        root.addView(btnTg, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        setContentView(scroll);
    }

    private void openTelegram()
    {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(TG_URL)));
        } catch (Exception e) {
            Toast.makeText(this, TG_URL, Toast.LENGTH_SHORT).show();
        }
    }

    private TextView makeTonalButton(String text, View.OnClickListener l)
    {
        TextView btn = label(text, 14, MILK_PRIMARY, true);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(surfaceDrawable(BG_TONAL, STROKE_SUBTLE, 24, true));
        btn.setClickable(true);
        attachPressAnim(btn);
        btn.setOnClickListener(l);
        return btn;
    }

    private TextView addSettingRow(LinearLayout parent, String title, String desc, Runnable onClick)
    {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(10), dp(8), dp(10));
        row.setBackground(surfaceDrawable(0x00000000, 0, 14, true));
        row.setClickable(true);
        attachPressAnim(row);
        row.setOnClickListener(v -> onClick.run());

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(label(title, 15, TEXT_PRIMARY, true));
        TextView d = label(desc, 12, TEXT_SECONDARY, false);
        d.setPadding(0, dp(2), dp(8), 0);
        col.addView(d);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = label("", 12, ON_MILK, true);
        badge.setBackground(surfaceDrawable(MILK_PRIMARY, 0, 100, false));
        badge.setPadding(dp(12), dp(6), dp(12), dp(6));
        row.addView(badge);

        parent.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return badge;
    }

    private void addDivider(LinearLayout parent)
    {
        View div = new View(this);
        div.setBackgroundColor(0x22DDD8CE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.topMargin = dp(2);
        lp.bottomMargin = dp(2);
        parent.addView(div, lp);
    }

    private void refreshState()
    {
        boolean en = BsPrefs.isEn(this);
        List<GameInfo> games = GameLibrary.scan(this, true);
        mGame = null;
        for (GameInfo g : games) {
            if (g.title != null && g.title.toLowerCase().contains("black") && g.title.toLowerCase().contains("soul")) {
                mGame = g;
                break;
            }
        }
        if (mGame == null && !games.isEmpty()) mGame = games.get(0);

        if (mGame != null) {
            mStatusView.setText((en ? "Ready to play  •  " : "Готово к запуску  •  ") + mGame.title);
            mPlayBtn.setText(en ? "▶   PLAY" : "▶   ИГРАТЬ");
        } else {
            mStatusView.setText(en ? "Game files not found" : "Файлы игры не найдены");
            mPlayBtn.setText(en ? "SELECT GAME" : "ВЫБРАТЬ ИГРУ");
        }

        boolean mod = BsPrefs.isModerateAspect(this);
        int cm = BsPrefs.getControlMode(this);
        boolean fps = BsPrefs.isShowFps(this);

        mAspectBadge.setText(mod ? "16:10" : "4:3");
        mControlBadge.setText(en ? (cm == 2 ? "Author" : cm == 1 ? "Stick" : "D-Pad") : (cm == 2 ? "Автор" : cm == 1 ? "Стик" : "Крест"));
        mFpsBadge.setText(en ? (fps ? "On" : "Off") : (fps ? "Вкл" : "Выкл"));
        mFpsBadge.setBackground(surfaceDrawable(fps ? MILK_PRIMARY : BG_TONAL, STROKE_SUBTLE, 100, false));
        mFpsBadge.setTextColor(fps ? ON_MILK : TEXT_SECONDARY);
        mLangBadge.setText(en ? "EN" : "RU");
        if (mGameLangBadge != null) {
            mGameLangBadge.setText(isGameEn() ? "EN" : "RU");
        }

        int unlocked = BsDialogs.countUnlocked(this);
        mAchCountBadge.setText(unlocked + " / " + TOTAL_ACH);
        final int u = unlocked;
        mAchProgressTrack.post(() -> {
            int w = mAchProgressTrack.getWidth();
            if (w > 0) {
                ViewGroup.LayoutParams lp = mAchProgressFill.getLayoutParams();
                lp.width = (int) (w * Math.min(1f, u / (float) TOTAL_ACH));
                mAchProgressFill.setLayoutParams(lp);
            }
        });
    }

    private void launchGame()
    {
        if (mGame == null) {
            startActivity(new Intent(this, LauncherActivity.class));
            return;
        }
        if (mGame.source == GameInfo.Source.TRADITIONAL && !Storage.hasAccess(this)) {
            Storage.request(this);
            return;
        }
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra(MainActivity.EXTRA_GAME_PATH, mGame.dir.getAbsolutePath());
        i.putExtra(MainActivity.EXTRA_GAME_TITLE, mGame.title);
        i.putExtra(MainActivity.EXTRA_GAME_ID, mGame.id());
        i.putExtra(MainActivity.EXTRA_RGSS, mGame.rgssVersion);
        i.putExtra(MainActivity.EXTRA_ONESHOT, mGame.isOneShot);
        if (mGame.scriptsOverride != null)
            i.putExtra(MainActivity.EXTRA_SCRIPTS, mGame.scriptsOverride);
        startActivity(i);
    }

    private void showAchievementsInfo()
    {
        boolean en = BsPrefs.isEn(this);
        BsDialogs.showAchievements(this, () -> {
            refreshState();
            Toast.makeText(this, en ? "Achievements reset" : "Прогресс достижений сброшен", Toast.LENGTH_SHORT).show();
        });
    }

    private void showAboutDialog()
    {
        boolean en = BsPrefs.isEn(this);
        BsDialogs.showConfirm(
            this,
            "Black Souls — Android Port",
            en
                ? "Developed by Gerceg (admin of Telegram channel «Геймпад в кармане»)\n\nEngine base: mkxp-z\n\n• Top dark Material 3 menu\n• Movable joystick & 4-way D-pad\n• Balanced 16:10 / Original 4:3 screen\n• 65 official Steam achievements"
                : "Разработал Gerceg (админ телеграм-канала «Геймпад в кармане»)\n\nОснова: движок mkxp-z\n\n• Верхнее тёмное Material 3 меню\n• Подвижный стик и раздельная крестовина\n• Экран 16:10 (Умеренный) и 4:3 (Оригинал)\n• 65 оригинальных достижений из Steam",
            en ? "Close" : "Закрыть",
            "Telegram",
            this::openTelegram
        );
    }

    private boolean isGameEn()
    {
        return getSharedPreferences("bs_port_prefs", MODE_PRIVATE).getBoolean("game_lang_en", false);
    }

    private void setGameEn(boolean en)
    {
        getSharedPreferences("bs_port_prefs", MODE_PRIVATE).edit().putBoolean("game_lang_en", en).apply();
    }

    private void applyGameLanguage(boolean wantEn)
    {
        boolean enUi = BsPrefs.isEn(this);
        java.io.File gameDir = new java.io.File(com.hatkid.mkxpz.AppPaths.games(this), "BlackSouls");
        java.io.File activeData = new java.io.File(gameDir, "Data");
        java.io.File ruDir = new java.io.File(gameDir, "Data_ru");
        java.io.File enDir = new java.io.File(gameDir, "Data_en");

        try {
            if (!ruDir.isDirectory() && activeData.isDirectory()) {
                moveOrCopyDir(activeData, ruDir);
            }
            if (wantEn && !enDir.isDirectory()) {
                extractSubdirFromZip("Data_en/", enDir);
            }
            java.io.File src = wantEn ? enDir : ruDir;
            if (!src.isDirectory()) {
                Toast.makeText(this, enUi ? "EN data not found in package" : "Английские данные не найдены в пакете", Toast.LENGTH_SHORT).show();
                return;
            }
            if (activeData.exists()) deleteRecursive(activeData);
            copyDirRecursive(src, activeData);
            Toast.makeText(this, (enUi ? "Game language: " : "Язык игры: ") + (wantEn ? "EN" : "RU"), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Lang switch error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void extractSubdirFromZip(String prefix, java.io.File outDir) throws Exception
    {
        outDir.mkdirs();
        String canon = outDir.getCanonicalPath() + java.io.File.separator;
        byte[] buf = new byte[65536];
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(new java.io.BufferedInputStream(getAssets().open("bs_game.zip"), 65536))) {
            java.util.zip.ZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
                String n = ze.getName();
                if (!n.startsWith(prefix) || n.length() <= prefix.length()) { zis.closeEntry(); continue; }
                String rel = n.substring(prefix.length());
                java.io.File f = new java.io.File(outDir, rel);
                if (!f.getCanonicalPath().startsWith(canon)) { zis.closeEntry(); continue; }
                if (ze.isDirectory()) { f.mkdirs(); }
                else {
                    if (f.getParentFile() != null) f.getParentFile().mkdirs();
                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(f)) {
                        int r;
                        while ((r = zis.read(buf)) > 0) fos.write(buf, 0, r);
                    }
                }
                zis.closeEntry();
            }
        }
    }

    private static void copyDirRecursive(java.io.File src, java.io.File dst) throws Exception
    {
        if (src.isDirectory()) {
            dst.mkdirs();
            java.io.File[] ch = src.listFiles();
            if (ch != null) for (java.io.File c : ch) copyDirRecursive(c, new java.io.File(dst, c.getName()));
        } else if (src.isFile()) {
            if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
            try (java.io.InputStream in = new java.io.FileInputStream(src);
                 java.io.OutputStream out = new java.io.FileOutputStream(dst)) {
                byte[] b = new byte[65536];
                int r;
                while ((r = in.read(b)) > 0) out.write(b, 0, r);
            }
        }
    }

    private static void moveOrCopyDir(java.io.File src, java.io.File dst) throws Exception
    {
        if (src.renameTo(dst)) return;
        copyDirRecursive(src, dst);
        deleteRecursive(src);
    }

    private static void deleteRecursive(java.io.File f)
    {
        if (f.isDirectory()) {
            java.io.File[] ch = f.listFiles();
            if (ch != null) for (java.io.File c : ch) deleteRecursive(c);
        }
        f.delete();
    }

    private static final int REQ_EXPORT_SAVES = 7002;
    private static final int REQ_EXPORT_LOGS = 7003;

    private void openSavePicker()
    {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, REQ_IMPORT_SAVE);
    }

    private java.util.List<java.io.File> listSaveFiles()
    {
        java.util.List<java.io.File> res = new java.util.ArrayList<>();
        java.io.File gameDir = new java.io.File(com.hatkid.mkxpz.AppPaths.games(this), "BlackSouls");
        java.io.File[] list = gameDir.listFiles();
        if (list != null) {
            for (java.io.File f : list) {
                if (f.isFile() && f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".rvdata2")) {
                    res.add(f);
                }
            }
        }
        return res;
    }

    private void showStyledMenuDialog(String title, String subtitle, String[] labels, Runnable[] actions)
    {
        boolean en = BsPrefs.isEn(this);
        float d = getResources().getDisplayMetrics().density;
        android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * d);
        card.setPadding(pad, pad, pad, (int) (14 * d));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF141414);
        bg.setCornerRadius(24 * d);
        bg.setStroke((int) Math.max(1, d), 0xFF2A2A2A);
        card.setBackground(bg);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(0xFFF2F2F2);
        tvTitle.setTextSize(18f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextColor(0xFF8E8E93);
            tvSub.setTextSize(13f);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = (int) (4 * d);
            slp.bottomMargin = (int) (16 * d);
            card.addView(tvSub, slp);
        }

        for (int i = 0; i < labels.length; i++) {
            final Runnable act = actions[i];
            TextView btn = makeTonalButton(labels[i], v -> {
                dlg.dismiss();
                act.run();
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.bottomMargin = (int) (10 * d);
            card.addView(btn, blp);
        }

        TextView btnCancel = new TextView(this);
        btnCancel.setText(en ? "Cancel" : "Отмена");
        btnCancel.setTextColor(0xFF8E8E93);
        btnCancel.setTextSize(14f);
        btnCancel.setGravity(Gravity.CENTER);
        btnCancel.setPadding(0, (int) (10 * d), 0, (int) (6 * d));
        btnCancel.setOnClickListener(v -> dlg.dismiss());
        card.addView(btnCancel, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dlg.setContentView(card);
        dlg.setCanceledOnTouchOutside(true);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            int w = (int) (getResources().getDisplayMetrics().widthPixels * 0.90f);
            dlg.getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlg.getWindow().setDimAmount(0.72f);
        }
        dlg.show();
    }

    private void showSavesMenuDialog()
    {
        boolean en = BsPrefs.isEn(this);
        showStyledMenuDialog(
            en ? "Saves" : "Сохранения",
            en ? "Manage your Black Souls save files" : "Управление файлами сохранений Black Souls",
            new String[]{
                en ? "Import saves (.rvdata2)" : "Импорт сохранений (.rvdata2)",
                en ? "Export to folder (.zip)" : "Экспорт в папку (.zip)",
                en ? "Share (Telegram, etc.)" : "Отправить (Telegram и др.)"
            },
            new Runnable[]{
                this::openSavePicker,
                () -> {
                    if (listSaveFiles().isEmpty()) {
                        Toast.makeText(this, en ? "No save files found" : "Сохранения не найдены", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/zip");
                    i.putExtra(Intent.EXTRA_TITLE, "BlackSouls_saves.zip");
                    startActivityForResult(i, REQ_EXPORT_SAVES);
                },
                () -> {
                    if (listSaveFiles().isEmpty()) {
                        Toast.makeText(this, en ? "No save files found" : "Сохранения не найдены", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    shareSavesArchive();
                }
            }
        );
    }

    private void showExportLogsDialog()
    {
        boolean en = BsPrefs.isEn(this);
        showStyledMenuDialog(
            en ? "Export Logs" : "Экспорт логов",
            en ? "Diagnostic log for bug reports" : "Диагностический лог для разбора ошибок",
            new String[]{
                en ? "Save to folder (.txt)" : "Сохранить в папку (.txt)",
                en ? "Share (Telegram, etc.)" : "Отправить (Telegram и др.)"
            },
            new Runnable[]{
                () -> {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TITLE, "BlackSouls_logs.txt");
                    startActivityForResult(i, REQ_EXPORT_LOGS);
                },
                this::shareLogsFile
            }
        );
    }

    private int writeSavesZip(java.io.OutputStream rawOut) throws Exception
    {
        java.util.List<java.io.File> saves = listSaveFiles();
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(rawOut)) {
            byte[] buf = new byte[32768];
            for (java.io.File f : saves) {
                zos.putNextEntry(new java.util.zip.ZipEntry(f.getName()));
                try (java.io.InputStream in = new java.io.FileInputStream(f)) {
                    int r;
                    while ((r = in.read(buf)) > 0) zos.write(buf, 0, r);
                }
                zos.closeEntry();
            }
        }
        return saves.size();
    }

    private void shareSavesArchive()
    {
        boolean en = BsPrefs.isEn(this);
        try {
            java.io.File dir = new java.io.File(getCacheDir(), "bs_export");
            dir.mkdirs();
            java.io.File outF = new java.io.File(dir, "BlackSouls_saves.zip");
            try (java.io.OutputStream os = new java.io.FileOutputStream(outF)) {
                writeSavesZip(os);
            }
            launchShareIntent("BlackSouls_saves.zip", "application/zip");
        } catch (Exception e) {
            Toast.makeText(this, (en ? "Export error: " : "Ошибка экспорта: ") + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String collectLogsText()
    {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Black Souls Android Diagnostic Log ===\n");
        sb.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        sb.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            sb.append("App: ").append(pi.versionName).append(" (").append(pi.versionCode).append(")\n");
        } catch (Exception ignored) {}
        sb.append("Game language: ").append(isGameEn() ? "EN" : "RU").append("\n");

        java.io.File gameDir = new java.io.File(com.hatkid.mkxpz.AppPaths.games(this), "BlackSouls");
        sb.append("Game dir: ").append(gameDir.getAbsolutePath()).append(" (exists=").append(gameDir.isDirectory()).append(")\n");
        sb.append("Data/Actors.rvdata2: ").append(new java.io.File(gameDir, "Data/Actors.rvdata2").isFile()).append("\n");
        sb.append("Saves count: ").append(listSaveFiles().size()).append("\n\n");

        java.io.File unk = new java.io.File(getFilesDir(), "bs_unknown_chars.txt");
        if (!unk.isFile()) unk = new java.io.File(gameDir, "bs_unknown_chars.txt");
        if (unk.isFile()) {
            sb.append("=== bs_unknown_chars.txt ===\n");
            try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(unk))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
            } catch (Exception ignored) {}
            sb.append('\n');
        }

        sb.append("=== logcat (last 600 lines) ===\n");
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-v", "time", "-t", "600"});
            try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
            }
        } catch (Exception e) {
            sb.append("logcat error: ").append(e.getMessage()).append('\n');
        } finally {
            if (p != null) p.destroy();
        }
        return sb.toString();
    }

    private void shareLogsFile()
    {
        boolean en = BsPrefs.isEn(this);
        try {
            java.io.File dir = new java.io.File(getCacheDir(), "bs_export");
            dir.mkdirs();
            java.io.File outF = new java.io.File(dir, "BlackSouls_logs.txt");
            try (java.io.OutputStream os = new java.io.FileOutputStream(outF)) {
                os.write(collectLogsText().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            launchShareIntent("BlackSouls_logs.txt", "text/plain");
        } catch (Exception e) {
            Toast.makeText(this, (en ? "Export error: " : "Ошибка экспорта: ") + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void launchShareIntent(String fileName, String mime)
    {
        Uri uri = Uri.parse("content://" + getPackageName() + ".bsexport/" + fileName);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(mime);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(android.content.ClipData.newRawUri(fileName, uri));
        startActivity(Intent.createChooser(send, fileName));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data)
    {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        boolean enRes = BsPrefs.isEn(this);
        if (requestCode == REQ_EXPORT_SAVES && data.getData() != null) {
            try (java.io.OutputStream os = getContentResolver().openOutputStream(data.getData())) {
                int cnt = writeSavesZip(os);
                Toast.makeText(this, enRes ? ("Exported saves: " + cnt) : ("Экспортировано сохранений: " + cnt), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, (enRes ? "Export error: " : "Ошибка экспорта: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode == REQ_EXPORT_LOGS && data.getData() != null) {
            try (java.io.OutputStream os = getContentResolver().openOutputStream(data.getData())) {
                os.write(collectLogsText().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                Toast.makeText(this, enRes ? "Logs saved" : "Логи сохранены", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, (enRes ? "Export error: " : "Ошибка экспорта: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode != REQ_IMPORT_SAVE) return;
        java.util.List<android.net.Uri> uris = new java.util.ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                uris.add(data.getClipData().getItemAt(i).getUri());
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        java.io.File gameDir = new java.io.File(com.hatkid.mkxpz.AppPaths.games(this), "BlackSouls");
        gameDir.mkdirs();
        int copied = 0;
        for (android.net.Uri u : uris) {
            String name = queryDisplayName(u);
            if (name == null || name.trim().isEmpty()) name = "Save_imported_" + (copied + 1) + ".rvdata2";
            name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
            java.io.File outF = new java.io.File(gameDir, name);
            try (java.io.InputStream in = getContentResolver().openInputStream(u);
                 java.io.OutputStream out = new java.io.FileOutputStream(outF)) {
                if (in != null) {
                    byte[] b = new byte[65536];
                    int r;
                    while ((r = in.read(b)) > 0) out.write(b, 0, r);
                    copied++;
                }
            } catch (Exception ignored) {}
        }
        boolean en = BsPrefs.isEn(this);
        Toast.makeText(this, en ? ("Imported saves: " + copied) : ("Импортировано файлов: " + copied), Toast.LENGTH_SHORT).show();
    }

    private String queryDisplayName(android.net.Uri uri)
    {
        try (android.database.Cursor c = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {}
        return uri.getLastPathSegment();
    }
}
