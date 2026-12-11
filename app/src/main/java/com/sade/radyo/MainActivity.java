package com.sade.radyo;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageInfo;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.text.TextUtils;
import android.widget.ScrollView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.FileProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.common.util.concurrent.ListenableFuture;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements StationAdapter.Listener {

    private static final Locale TR = new Locale("tr");

    private static final int SCR_CHANNELS = 0, SCR_FAVS = 1, SCR_PLAYER = 2, SCR_SETTINGS = 3;
    private static final String[] NAV_ICONS = {"📻", "⭐", "▶️", "⚙️"};
    private static final String[] NAV_LABELS = {"Kanallar", "Favoriler", "Oynatılıyor", "Ayarlar"};
    private static final int[] NAV_COLORS = {R.color.orange, R.color.purple, R.color.green, R.color.o2};
    private static final String[] CATS = {"Tümü", "Pop", "Rock", "Türkü", "Slow"};
    private static final String[] CAT_LABELS = {"Tümü", "Pop", "Rock", "Türkü", "Slow & Caz"};

    private int c(int res) {
        return Ui.c(this, res);
    }

    private StationRepository repo;
    private Favorites favorites;
    private SharedPreferences settings;
    private StationAdapter adapter;
    private List<Station> allStations = new ArrayList<>();
    private String activeCat = "Tümü";
    private int screen = SCR_CHANNELS;

    private final View[] screens = new View[4];
    private boolean win, winLand;
    private final View[] navIcons = new View[4];
    private final TextView[] navLabels = new TextView[4];
    private final TextView[] chips = new TextView[CATS.length];
    private TextView[] sleepPills;
    private TextView themeDropdown;
    private static final String[] THEME_MODES = {"system", "light", "dark", "winamp"};
    private static final String[] THEME_LABELS = {"🌗 Sistem", "☀️ Açık", "🌙 Koyu", "🎛️ Winamp"};
    private static final int[] SLEEP_MINUTES = {0, 15, 30, 60};

    // Kanallar
    private EditText search;
    private TextView countBadge, emptyText;
    private ProgressBar progress;
    private RecyclerView list;
    // Favoriler
    private RecyclerView favRows;
    private FavAdapter favAdapter;
    private TextView countryBtn;
    private String country = "TR";
    private List<Station> searchResults = new ArrayList<>();
    private String searchQuery = "";
    private final Runnable searchTask = this::runRemoteSearch;
    private View favScroll, favEmpty;
    private TextView favCount;
    // Oynatiliyor
    private TextView liveStatus, disc, stName, stGenre, stTrack, stCodec;
    private View playBtn, favBtn, pauseBtn;
    private View discGlow;
    private android.widget.ImageView discLogo;
    private String discLogoId = "";

    private ListenableFuture<MediaController> controllerFuture;
    private MediaController controller;
    private Station current;
    private Station pendingStation;
    private List<Station> playContext = new ArrayList<>();
    private boolean autoplayChecked = false;
    private boolean twoPane;
    private final ActivityResultLauncher<String[]> importPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) importFavorites(uri);
            });
    private View miniPlayer;
    private TextView miniName, miniStatus, miniPlay, miniIcon;
    private android.widget.ImageView miniLogo;
    private String miniLogoId = "";
    private int lastGlowW = 0;
    private String favRenderedId;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
            syncCurrent();
            renderPlayingState();
        }
    };

    private final SharedPreferences.OnSharedPreferenceChangeListener settingsListener = (p, key) -> {
        if ("sleep_min".equals(key) || "sleep_end".equals(key)) renderSleep();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if ("winamp".equals(getSharedPreferences("settings", MODE_PRIVATE).getString("theme", "system")))
            setTheme(R.style.Theme_Radyo_Winamp);
        super.onCreate(savedInstanceState);
        win = Ui.win(this);
        winLand = win && getResources().getBoolean(R.bool.win_land);
        setContentView(win ? R.layout.activity_winamp : R.layout.activity_main);
        twoPane = win || getResources().getBoolean(R.bool.two_pane);
        setVolumeControlStream(AudioManager.STREAM_MUSIC); // ses tuslari sistem medya sesini ayarlar
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat wic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        wic.setAppearanceLightStatusBars(!dark);
        wic.setAppearanceLightNavigationBars(!dark);

        repo = new StationRepository(this);
        favorites = new Favorites(this);
        settings = getSharedPreferences("settings", Context.MODE_PRIVATE);
        current = loadLastStation();

        screens[SCR_CHANNELS] = findViewById(R.id.screenChannels);
        screens[SCR_FAVS] = findViewById(R.id.screenFavorites);
        screens[SCR_PLAYER] = findViewById(R.id.screenPlayer);
        screens[SCR_SETTINGS] = findViewById(R.id.screenSettings);

        buildBottomNav();
        setupChannels();
        setupFavorites();
        setupPlayer();
        setupMini();
        setupSettings();
        if (win) setupWinamp();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (screen != SCR_CHANNELS) show(SCR_CHANNELS);
                else moveTaskToBack(true); // radyo arka planda calmaya devam eder
            }
        });

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        country = settings.getString("country", "TR");
        allStations = repo.loadCached(country);
        refreshChannels();
        loadStations(allStations.isEmpty());
        if (savedInstanceState != null) {
            activeCat = savedInstanceState.getString("cat", "Tümü");
            renderChips();
            search.setText(savedInstanceState.getString("query", ""));
            int sc = savedInstanceState.getInt("screen", SCR_CHANNELS);
            show(twoPane && sc == SCR_PLAYER ? SCR_CHANNELS : sc);
        } else {
            show(SCR_CHANNELS);
        }
        settings.registerOnSharedPreferenceChangeListener(settingsListener);
        main.post(() -> { if (CrashLog.read(this) != null && !isFinishing()) showCrashReport(true); });
    }

    /** Yatay modda durum ve gezinme cubuklarini gizler (kaydirinca gecici gorunur). */
    private void applySystemBars() {
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        WindowInsetsControllerCompat wic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (land) {
            wic.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            wic.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        } else {
            wic.show(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applySystemBars();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("screen", screen);
        out.putString("cat", activeCat);
        out.putString("query", search.getText().toString());
    }

    @Override
    protected void onStart() {
        super.onStart();
        SessionToken token = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, token).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
            } catch (Exception e) {
                return;
            }
            controller.addListener(playerListener);
            if (pendingStation != null) {
                Station s = pendingStation;
                pendingStation = null;
                play(s, playContext);
            } else if (!autoplayChecked && settings.getBoolean("autoplay", false)
                    && controller.getMediaItemCount() == 0 && current != null) {
                play(current, playContext);
            }
            autoplayChecked = true;
            syncCurrent();
            renderPlayingState();
        }, ContextCompat.getMainExecutor(this));
    }

    @Override
    protected void onStop() {
        if (controller != null) controller.removeListener(playerListener);
        controller = null;
        if (controllerFuture != null) MediaController.releaseFuture(controllerFuture);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(winTick);
        settings.unregisterOnSharedPreferenceChangeListener(settingsListener);
        io.shutdownNow();
        super.onDestroy();
    }

    // ================= Alt menu =================

    private static final int[] WIN_NAV_ICONS = {R.drawable.w_ic_radio, R.drawable.w_ic_star, 0, R.drawable.w_ic_gear};

    private void buildBottomNav() {
        LinearLayout nav = findViewById(R.id.bottomNav);
        boolean vertical = nav.getOrientation() == LinearLayout.VERTICAL;
        int[] order = winLand ? new int[]{SCR_CHANNELS, SCR_SETTINGS}
                : twoPane ? new int[]{SCR_CHANNELS, SCR_FAVS, SCR_SETTINGS}
                : new int[]{SCR_CHANNELS, SCR_FAVS, SCR_PLAYER, SCR_SETTINGS};
        for (int i : order) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = vertical
                    ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1)
                    : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            if (!win && vertical) lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 76));
            if (win) {
                int m = Ui.dp(this, 1.5f);
                lp.setMargins(m, m, m, m);
                item.setBackgroundResource(R.drawable.w_btn);
            }
            item.setLayoutParams(lp);

            View icon;
            if (win) {
                android.widget.ImageView iv = new android.widget.ImageView(this);
                iv.setImageResource(WIN_NAV_ICONS[i]);
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                icon = iv;
                item.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
            } else {
                TextView t = new TextView(this);
                t.setText(NAV_ICONS[i]);
                t.setTextSize(24);
                t.setGravity(Gravity.CENTER);
                t.setIncludeFontPadding(false);
                t.setPadding(Ui.dp(this, 14), Ui.dp(this, 3), Ui.dp(this, 14), Ui.dp(this, 3));
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                ilp.gravity = Gravity.CENTER_HORIZONTAL;
                item.addView(t, ilp);
                icon = t;
            }

            TextView label = new TextView(this);
            label.setText(win ? NAV_LABELS[i].toUpperCase(TR) : NAV_LABELS[i]);
            label.setTextSize(win ? 16 : 11);
            if (win) {
                label.setTypeface(Winamp.mono(this, false));
                label.setIncludeFontPadding(false);
                label.setLetterSpacing(0.06f);
            }
            label.setGravity(Gravity.CENTER);
            label.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            llp.topMargin = Ui.dp(this, 2);
            llp.gravity = Gravity.CENTER_HORIZONTAL;
            item.addView(label, llp);

            final int index = i;
            item.setOnClickListener(v -> show(index));
            navIcons[i] = icon;
            navLabels[i] = label;
            nav.addView(item);
        }
    }

    private void show(int index) {
        if (winLand && index == SCR_FAVS) index = SCR_CHANNELS;
        if (twoPane && index == SCR_PLAYER) { // oynatici paneli zaten hep gorunur
            renderPlayer();
            return;
        }
        screen = index;
        for (int i = 0; i < 4; i++) {
            boolean visible = i == index || (twoPane && i == SCR_PLAYER) || (winLand && i == SCR_FAVS);
            screens[i].setVisibility(visible ? View.VISIBLE : View.GONE);
            if (navLabels[i] == null) continue;
            boolean active = i == index;
            int color = c(NAV_COLORS[index]);
            navLabels[i].setTextColor(active ? color : c(R.color.t88));
            navLabels[i].setTypeface(Ui.tf(this, active));
            if (win) {
                ((View) navLabels[i].getParent()).setActivated(active);
                navLabels[i].setTextColor(active ? Winamp.GREEN : Winamp.METAL_TEXT);
                if (navIcons[i] instanceof android.widget.ImageView) {
                    ((android.widget.ImageView) navIcons[i]).setImageTintList(
                            android.content.res.ColorStateList.valueOf(active ? Winamp.GREEN : Winamp.METAL_TEXT));
                }
            } else {
                navLabels[i].setTypeface(Ui.tf(this, active));
                navIcons[i].setBackground(active
                        ? Ui.box(this, (0x33 << 24) | (color & 0xFFFFFF), 18, 0, 0) : null);
            }
        }
        if (index == SCR_FAVS || winLand) renderFavorites();
        if (index == SCR_PLAYER) renderPlayer();
        if (index == SCR_SETTINGS) renderSleep();
        if (index != SCR_CHANNELS) hideKeyboard();
        renderMini();
    }

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    // ================= Kanallar =================

    private void setupChannels() {
        search = findViewById(R.id.search);
        countBadge = findViewById(R.id.countBadge);
        emptyText = findViewById(R.id.emptyText);
        progress = findViewById(R.id.progress);
        list = findViewById(R.id.list);

        adapter = new StationAdapter(favorites, this);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        list.setItemAnimator(null);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) {
                refreshChannels();
                scheduleRemoteSearch();
            }
        });

        countryBtn = findViewById(R.id.countryBtn);
        countryBtn.setOnClickListener(v -> showCountryDialog());
        renderCountry();

        LinearLayout chipRow = findViewById(R.id.chips);
        for (int i = 0; i < CATS.length; i++) {
            TextView chip = new TextView(this);
            LinearLayout.LayoutParams lp;
            if (win) {
                chip.setText(CAT_LABELS[i].replace(" & Caz", "").toUpperCase(TR));
                chip.setTextSize(17);
                chip.setGravity(Gravity.CENTER);
                chip.setIncludeFontPadding(false);
                chip.setTypeface(Winamp.mono(this, false));
                chip.setBackgroundResource(R.drawable.w_btn);
                lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
                if (i > 0) lp.leftMargin = Ui.dp(this, 3);
            } else {
                chip.setText(CAT_LABELS[i]);
                chip.setTextSize(11);
                chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
                lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.leftMargin = Ui.dp(this, 6);
            }
            final String cat = CATS[i];
            chip.setOnClickListener(v -> {
                activeCat = cat;
                renderChips();
                refreshChannels();
                list.scrollToPosition(0);
            });
            chips[i] = chip;
            chipRow.addView(chip, lp);
        }
        renderChips();
    }

    private void renderChips() {
        for (int i = 0; i < CATS.length; i++) {
            boolean active = CATS[i].equals(activeCat);
            if (win) {
                chips[i].setActivated(active);
                chips[i].setTextColor(active ? Winamp.GREEN : Winamp.METAL_TEXT);
                continue;
            }
            chips[i].setBackground(active
                    ? Ui.box(this, c(R.color.accent), 16, 1, c(R.color.accent))
                    : Ui.box(this, c(R.color.card), 16, 1, c(R.color.line2)));
            chips[i].setTextColor(active ? 0xFFFFFFFF : c(R.color.tb0));
            chips[i].setTypeface(active ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT);
        }
    }

    private String query() {
        return search.getText().toString().trim();
    }

    /** "Tum Dunya" seciliyken yazilan aramayi sunucuda tum radyolar arasinda yapar. */
    private void scheduleRemoteSearch() {
        main.removeCallbacks(searchTask);
        String q = query();
        if (!"ALL".equals(country) || q.length() < 2) {
            searchQuery = "";
            searchResults = new ArrayList<>();
            if (progress.getVisibility() == View.VISIBLE && !allStations.isEmpty()) progress.setVisibility(View.GONE);
            return;
        }
        progress.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);
        main.postDelayed(searchTask, 450);
    }

    private void runRemoteSearch() {
        final String q = query();
        final String cc = country;
        if (!"ALL".equals(cc) || q.length() < 2) return;
        io.execute(() -> {
            List<Station> found = null;
            try {
                found = repo.search(cc, q);
            } catch (Exception ignored) { }
            final List<Station> result = found;
            main.post(() -> {
                if (!q.equals(query()) || !cc.equals(country)) return; // eski arama
                progress.setVisibility(View.GONE);
                if (result == null) {
                    Toast.makeText(this, "Arama yapılamadı. İnternet bağlantınızı kontrol edin.",
                            Toast.LENGTH_SHORT).show();
                } else {
                    searchQuery = q;
                    searchResults = result;
                }
                refreshChannels();
            });
        });
    }

    private void renderCountry() {
        countryBtn.setText(win ? Countries.flag(country) + " " + ("ALL".equals(country) ? "TÜMÜ" : country) + " ▾" : Countries.flag(country) + " ▾");
    }

    private void showCountryDialog() {
        String[] names = new String[Countries.LIST.length];
        int checked = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = Countries.flag(Countries.LIST[i][0]) + "  " + Countries.LIST[i][1];
            if (Countries.LIST[i][0].equals(country)) checked = i;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Ülke seçin")
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    d.dismiss();
                    setCountry(Countries.LIST[which][0]);
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void setCountry(String cc) {
        if (cc.equals(country)) return;
        country = cc;
        main.removeCallbacks(searchTask);
        searchQuery = "";
        searchResults = new ArrayList<>();
        settings.edit().putString("country", cc).apply();
        renderCountry();
        activeCat = "Tümü";
        renderChips();
        search.setText("");
        allStations = repo.loadCached(cc);
        refreshChannels();
        list.scrollToPosition(0);
        loadStations(allStations.isEmpty());
    }

    private void loadStations(boolean showSpinner) {
        final String cc = country;
        if (showSpinner) {
            progress.setVisibility(View.VISIBLE);
            emptyText.setVisibility(View.GONE);
        }
        io.execute(() -> {
            List<Station> fresh = null;
            try {
                fresh = repo.fetch(cc);
            } catch (Exception ignored) { }
            final List<Station> result = fresh;
            main.post(() -> {
                progress.setVisibility(View.GONE);
                if (!cc.equals(country)) return; // bu arada ulke degisti
                if (result != null) {
                    allStations = result;
                    favorites.refresh(result);
                }
                else if (allStations.isEmpty())
                    Toast.makeText(this, "Kanal listesi alınamadı. İnternet bağlantınızı kontrol edin.",
                            Toast.LENGTH_LONG).show();
                refreshChannels();
            });
        });
    }

    private void refreshChannels() {
        String q = search.getText().toString().trim().toLowerCase(TR);
        List<Station> shown = new ArrayList<>();
        boolean useRemote = "ALL".equals(country) && !searchQuery.isEmpty() && searchQuery.toLowerCase(TR).equals(q);
        adapter.setShowCountry("ALL".equals(country));
        for (Station s : useRemote ? searchResults : allStations) {
            boolean matchSearch = q.isEmpty() || s.name.toLowerCase(TR).contains(q)
                    || s.tags.toLowerCase(TR).contains(q);
            boolean matchCat = "Tümü".equals(activeCat) || activeCat.equals(s.category());
            if (matchSearch && matchCat) shown.add(s);
        }
        adapter.setItems(shown);
        countBadge.setText(win ? shown.size() + " KANAL" : shown.size() + " Kanal");

        if (!shown.isEmpty() || progress.getVisibility() == View.VISIBLE) {
            emptyText.setVisibility(View.GONE);
        } else {
            emptyText.setVisibility(View.VISIBLE);
            emptyText.setText(allStations.isEmpty() && q.isEmpty()
                    ? "Kanal listesi yüklenemedi.\nİnternet bağlantınızı kontrol edin."
                    : "Aramanıza uygun kanal bulunamadı.");
        }
    }

    @Override
    public void onStationClick(Station s) {
        play(s, adapter.getItems());
        show(SCR_PLAYER);
    }

    @Override
    public void onFavoriteClick(Station s) {
        favorites.toggle(s);
        adapter.notifyDataSetChanged();
    }

    // ================= Favoriler =================

    private void setupFavorites() {
        favRows = findViewById(R.id.favRows);
        favScroll = findViewById(R.id.favScroll);
        favEmpty = findViewById(R.id.favEmpty);
        favCount = findViewById(R.id.favCount);

        favAdapter = new FavAdapter(new FavAdapter.Listener() {
            @Override
            public void onPlay(Station s, List<Station> all) {
                play(s, all);
                show(SCR_PLAYER);
            }

            @Override
            public void onRemove(Station s) {
                favorites.toggle(s);
                renderFavorites();
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onMoved(int from, int to) {
                favorites.move(from, to);
            }
        });
        favRows.setLayoutManager(new LinearLayoutManager(this));
        favRows.setAdapter(favAdapter);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            private int dragFrom = -1, dragTo = -1;

            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = vh.getBindingAdapterPosition(), to = target.getBindingAdapterPosition();
                if (dragFrom < 0) dragFrom = from;
                dragTo = to;
                favAdapter.move(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) { }

            @Override
            public void onSelectedChanged(RecyclerView.ViewHolder vh, int state) {
                super.onSelectedChanged(vh, state);
                if (state == ItemTouchHelper.ACTION_STATE_DRAG && vh != null) {
                    vh.itemView.animate().scaleX(1.03f).scaleY(1.03f).alpha(0.9f).setDuration(120).start();
                    vh.itemView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                vh.itemView.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start();
                if (dragFrom >= 0 && dragTo >= 0 && dragFrom != dragTo) favAdapter.commit(dragFrom, dragTo);
                dragFrom = dragTo = -1;
            }
        }).attachToRecyclerView(favRows);
    }

    private void renderFavorites() {
        List<Station> favs = favorites.all();
        favCount.setText(win ? favs.size() + " KAYIT" : favs.size() + " Kayıtlı");
        favScroll.setVisibility(favs.isEmpty() ? View.GONE : View.VISIBLE);
        favEmpty.setVisibility(favs.isEmpty() ? View.VISIBLE : View.GONE);
        String currentId = currentPlayingId();
        favRenderedId = currentId;
        favAdapter.setItems(favs, currentId);
    }

    // ================= Oynatiliyor =================

    private void setupPlayer() {
        liveStatus = findViewById(R.id.liveStatus);
        disc = findViewById(R.id.disc);
        discLogo = findViewById(R.id.discLogo);
        discGlow = findViewById(R.id.discGlow);
        stName = findViewById(R.id.stName);
        stGenre = findViewById(R.id.stGenre);
        stTrack = findViewById(R.id.stTrack);
        stCodec = findViewById(R.id.stCodec);
        playBtn = findViewById(R.id.playBtn);
        favBtn = findViewById(R.id.favBtn);
        pauseBtn = findViewById(R.id.pauseBtn);
        if (win) {
            winTime = findViewById(R.id.winTime);
            winDate = findViewById(R.id.winDate);
            winCc = findViewById(R.id.winCc);
            winState = findViewById(R.id.winState);
            winSpectrum = findViewById(R.id.winSpectrum);
        }

        discGlow.setBackground(glowDrawable(Ui.dp(this, 97)));
        discGlow.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or2, ob) -> {
            int w = r - l;
            if (w > 0 && w != lastGlowW) {
                lastGlowW = w;
                v.setBackground(glowDrawable(w / 2f));
            }
        });
        if (Build.VERSION.SDK_INT >= 28) {
            playBtn.setOutlineSpotShadowColor(0xFFFF5722);
            playBtn.setOutlineAmbientShadowColor(0xFFFF5722);
        }

        if (win) {
            playBtn.setOnClickListener(v -> { if (!wantsPlayNow()) togglePlay(); });
            pauseBtn.setOnClickListener(v -> { if (wantsPlayNow()) togglePlay(); });
        } else {
            playBtn.setOnClickListener(v -> togglePlay());
        }
        findViewById(R.id.prevBtn).setOnClickListener(v -> skip(-1));
        findViewById(R.id.nextBtn).setOnClickListener(v -> skip(1));
        favBtn.setOnClickListener(v -> {
            if (current == null) return;
            favorites.toggle(current);
            renderFavButton();
            adapter.notifyDataSetChanged();
        });

        renderPlayer();
    }

    private GradientDrawable glowDrawable(float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientRadius(radius);
        if (Build.VERSION.SDK_INT >= 29) {
            g.setColors(new int[]{0x4DFF5722, 0x4DFF5722, 0x00FF5722}, new float[]{0f, 0.71f, 1f});
        } else {
            g.setColors(new int[]{0x4DFF5722, 0x00FF5722});
        }
        return g;
    }

    private GradientDrawable discDrawable(boolean active) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        d.setGradientRadius(disc.getWidth() > 0 ? disc.getWidth() / 2f * 1.414f : Ui.dp(this, 97.6f));
        d.setColors(new int[]{c(R.color.disc1), c(R.color.disc2)});
        d.setStroke(Ui.dp(this, 3), active ? 0xFFFF5722 : c(R.color.stroke3));
        return d;
    }

    private boolean wantsPlayNow() {
        return controller != null && controller.getMediaItemCount() > 0 && controller.getPlayWhenReady();
    }

    private void renderPlayer() {
        Station s = current;
        if (win) {
            stCodec.setText(s == null ? "" : s.codecText());
            winCc.setText(s == null ? "" : s.cc.toUpperCase(TR));
            favBtn.setVisibility(s == null ? View.INVISIBLE : View.VISIBLE);
            if (s != null) renderFavButton();
            renderPlayingState();
            return;
        }
        if (s == null) {
            disc.setText("📻");
            discLogoId = "";
            Ui.loadLogo(discLogo, null, ok -> { });
            discLogo.setBackground(null);
            stName.setText("Kanal seçilmedi");
            stGenre.setText("Kanallar listesinden bir radyo seçin");
            stTrack.setVisibility(View.GONE);
            stCodec.setText("");
            favBtn.setVisibility(View.INVISIBLE);
        } else {
            if (!s.id.equals(discLogoId)) {
                discLogoId = s.id;
                disc.setText(s.icon());
                discLogo.setBackground(null);
                Ui.loadLogo(discLogo, s, ok -> {
                    if (current == null || !current.id.equals(s.id)) return;
                    disc.setText(ok ? "" : s.icon());
                    discLogo.setBackground(ok ? Ui.box(this, c(R.color.box), 22, 0, 0) : null);
                });
            }
            stName.setText(s.name);
            stGenre.setText(s.tagText());
            stTrack.setVisibility(View.VISIBLE);
            stCodec.setText(s.codecText());
            favBtn.setVisibility(View.VISIBLE);
            renderFavButton();
        }
        renderPlayingState();
    }

    private void renderFavButton() {
        boolean fav = current != null && favorites.contains(current);
        if (win) {
            ((android.widget.ImageView) favBtn).setImageTintList(
                    android.content.res.ColorStateList.valueOf(fav ? Winamp.YELLOW : 0xFF7B8397));
            return;
        }
        TextView fb = (TextView) favBtn;
        fb.setText(fav ? "⭐ Favorilerde Ekli" : "☆ Favorilere Ekle");
        fb.setTextColor(fav ? c(R.color.purple_text) : c(R.color.taa));
        fb.setBackground(fav
                ? Ui.box(this, 0x24BB86FC, 20, 1, c(R.color.purple))
                : Ui.box(this, c(R.color.btn_off), 20, 1, c(R.color.stroke3)));
    }

    private void renderPlayingState() {
        boolean hasItem = controller != null && controller.getMediaItemCount() > 0;
        boolean wantsPlay = hasItem && controller.getPlayWhenReady();
        boolean buffering = wantsPlay && controller.getPlaybackState() == Player.STATE_BUFFERING;
        boolean error = hasItem && controller.getPlayerError() != null;

        if (!win) ((TextView) playBtn).setText(wantsPlay ? "⏸️" : "▶️");
        disc.setBackground(discDrawable(wantsPlay));
        disc.setAlpha(wantsPlay ? 1f : 0.7f);
        discGlow.setVisibility(wantsPlay ? View.VISIBLE : View.INVISIBLE);

        if (error && !controller.isPlaying()) {
            liveStatus.setText("⚠ BAĞLANTI YOK");
            liveStatus.setTextColor(c(R.color.o3));
        } else if (buffering) {
            liveStatus.setText("◌ BAĞLANIYOR");
            liveStatus.setTextColor(c(R.color.amber));
        } else if (wantsPlay) {
            liveStatus.setText("● CANLI YAYIN");
            liveStatus.setTextColor(c(R.color.green));
        } else {
            liveStatus.setText("⏸ DURAKLATILDI");
            liveStatus.setTextColor(c(R.color.amber));
        }

        String song = hasItem && controller.isPlaying() ? songTitle() : null;
        stTrack.setText("🎶 " + (song != null ? song : (buffering ? "Yayına bağlanılıyor…" : "Canlı yayın")));
        if (win) renderWinLcd(hasItem, wantsPlay, buffering, error, song);
        miniLine = song != null ? "🎶 " + song
                : buffering ? "Bağlanıyor…" : wantsPlay ? "Canlı yayın" : "Durduruldu";
        miniWants = wantsPlay;

        String id = currentPlayingId();
        adapter.setCurrentId(id);
        boolean changed = id == null ? favRenderedId != null : !id.equals(favRenderedId);
        if ((screen == SCR_FAVS || winLand) && changed) renderFavorites();
        renderMini();
    }

    /** Kanalin yayina gomdugu (ICY) sarki bilgisi; bos, URL ya da kanal adiysa null. */
    private String songTitle() {
        if (controller == null || controller.getMediaItemCount() == 0) return null;
        CharSequence t = controller.getMediaMetadata().title;
        if (t == null) return null;
        String s = t.toString().replaceAll("\\s+", " ").trim();
        if (s.isEmpty() || s.equals("-") || s.equals("–")) return null;
        if (current != null && s.equalsIgnoreCase(current.name)) return null;
        String low = s.toLowerCase(TR);
        if (low.startsWith("http") || low.contains("www.") || low.contains(".com")) return null;
        return s;
    }

    // ---- Mini oynatici (telefon dikey) ----

    private String miniLine = "";
    private boolean miniWants = false;

    private void setupMini() {
        miniPlayer = findViewById(R.id.miniPlayer);
        if (miniPlayer == null) return; // iki panelli duzende yok
        miniName = findViewById(R.id.miniName);
        miniStatus = findViewById(R.id.miniStatus);
        miniPlay = findViewById(R.id.miniPlay);
        miniIcon = findViewById(R.id.miniIcon);
        miniLogo = findViewById(R.id.miniLogo);
        findViewById(R.id.miniIconBox).setBackground(Ui.box(this, c(R.color.box), 10, 0, 0));
        miniPlayer.setOnClickListener(v -> show(SCR_PLAYER));
        miniPlay.setOnClickListener(v -> togglePlay());
        findViewById(R.id.miniPrev).setOnClickListener(v -> skip(-1));
        findViewById(R.id.miniNext).setOnClickListener(v -> skip(1));
        renderMini();
    }

    private void renderMini() {
        if (miniPlayer == null) return;
        boolean visible = current != null && screen != SCR_PLAYER;
        miniPlayer.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) return;
        miniName.setText(current.name);
        miniStatus.setText(miniLine);
        miniPlay.setText(miniWants ? "⏸️" : "▶️");
        if (!current.id.equals(miniLogoId)) {
            final Station s = current;
            miniLogoId = s.id;
            miniIcon.setText(s.icon());
            miniIcon.setVisibility(View.VISIBLE);
            Ui.loadLogo(miniLogo, s, ok -> miniIcon.setVisibility(ok ? View.GONE : View.VISIBLE));
        }
    }

    /** Oynaticidaki kanali ekrandaki kanalla eslestir. */
    private void syncCurrent() {
        if (controller == null) return;
        MediaItem item = controller.getCurrentMediaItem();
        if (item == null) return;
        if (current != null && current.id.equals(item.mediaId)) return;
        Station found = findStation(item.mediaId);
        if (found != null) {
            current = found;
            renderPlayer();
        }
    }

    private String currentPlayingId() {
        if (controller == null || controller.getMediaItemCount() == 0) return null;
        MediaItem item = controller.getCurrentMediaItem();
        return item != null && controller.getPlayWhenReady() ? item.mediaId : null;
    }

    private Station findStation(String id) {
        for (Station s : allStations) if (s.id.equals(id)) return s;
        for (Station s : favorites.all()) if (s.id.equals(id)) return s;
        Station last = loadLastStation();
        return last != null && last.id.equals(id) ? last : null;
    }

    private void play(Station s, List<Station> context) {
        current = s;
        if (context != null && !context.isEmpty()) playContext = new ArrayList<>(context);
        saveLastStation(s);
        renderPlayer();
        if (controller == null) {
            pendingStation = s;
            return;
        }
        MediaItem item = new MediaItem.Builder()
                .setMediaId(s.id)
                .setUri(s.url)
                .setRequestMetadata(new MediaItem.RequestMetadata.Builder()
                        .setMediaUri(Uri.parse(s.url)).build())
                .setMediaMetadata(new MediaMetadata.Builder()
                        .setTitle(s.name)
                        .setStation(s.name)
                        .setArtist(s.tagText())
                        .setArtworkUri(s.logo.startsWith("http") ? Uri.parse(s.logo) : null)
                        .build())
                .build();
        controller.setMediaItem(item);
        controller.prepare();
        controller.play();
        askBatteryOnce();
    }

    private void togglePlay() {
        if (controller == null) return;
        if (controller.getMediaItemCount() > 0 && controller.getPlayWhenReady()) {
            controller.stop(); // canli yayinda duraklatma yerine durdur
        } else if (controller.getMediaItemCount() > 0) {
            controller.prepare();
            controller.play();
        } else if (current != null) {
            play(current, playContext);
        } else {
            Toast.makeText(this, "Önce listeden bir kanal seçin", Toast.LENGTH_SHORT).show();
        }
    }

    private void skip(int dir) {
        // Onceki/sonraki daima favoriler listesinde gezer (sonsuz dongu)
        List<Station> ctx = favorites.all();
        if (ctx.isEmpty()) {
            Toast.makeText(this, "Önceki/sonraki için önce favori ekleyin", Toast.LENGTH_SHORT).show();
            return;
        }
        int idx = -1;
        if (current != null) {
            for (int i = 0; i < ctx.size(); i++) {
                if (ctx.get(i).id.equals(current.id)) { idx = i; break; }
            }
        }
        // Calan kanal favorilerde degilse: sonraki -> ilk favori, onceki -> son favori
        int next = idx < 0 ? (dir > 0 ? 0 : ctx.size() - 1) : (idx + dir + ctx.size()) % ctx.size();
        play(ctx.get(next), ctx);
    }

    private void saveLastStation(Station s) {
        try {
            settings.edit().putString("last_station", s.toJson().toString()).apply();
        } catch (Exception ignored) { }
    }

    private Station loadLastStation() {
        try {
            String json = getSharedPreferences("settings", Context.MODE_PRIVATE).getString("last_station", null);
            return json == null ? null : Station.fromJson(new JSONObject(json));
        } catch (Exception e) {
            return null;
        }
    }

    private boolean batteryUnrestricted() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    /** Pil tasarrufu ayar ekranini acar. */
    private void openBatterySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) { }
        }
    }

    /** Ilk kanal calarken, ayar ekranina gitmeden once kisa aciklama gosterir. */
    private void askBatteryOnce() {
        if (settings.getBoolean("battery_asked", false) || batteryUnrestricted() || isFinishing()) return;
        settings.edit().putBoolean("battery_asked", true).apply();
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("🔋 Pil tasarrufu")
                .setMessage("Arka planda kesintisiz oynatma için pil tasarrufunun uygulama özelinde kapatılması gerekmektedir.")
                .setCancelable(false)
                .setPositiveButton("Ayarları Aç", (d, w) -> openBatterySettings())
                .setNegativeButton("Şimdilik Atla", (d, w) ->
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setMessage("İlgili menüye Ayarlar sekmesinden ulaşabilirsiniz.")
                                .setPositiveButton("Tamam", null)
                                .show())
                .show();
    }

    // ================= Winamp arayuzu =================

    private TextView winTime, winDate, winCc;
    private android.widget.ImageView winState;
    private Spectrum winSpectrum;
    private final java.text.SimpleDateFormat winTimeFmt = new java.text.SimpleDateFormat("HH:mm", Locale.US);
    private final java.text.SimpleDateFormat winDateFmt = new java.text.SimpleDateFormat("EEE dd.MM.yyyy", TR);
    private final Runnable winTick = new Runnable() {
        @Override
        public void run() {
            Date now = new Date();
            if (winTime != null) winTime.setText(winTimeFmt.format(now));
            if (winDate != null) winDate.setText(winDateFmt.format(now).toUpperCase(TR));
            if (winSpectrum != null) winSpectrum.setActive(controller != null && controller.isPlaying());
            main.postDelayed(this, 1000);
        }
    };

    private void setupWinamp() {
        stName.setSelected(true); // kayan yazi
        TextView ver = findViewById(R.id.winVer);
        if (ver != null) {
            try {
                ver.setText("V" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
            } catch (Exception ignored) { }
        }
        main.removeCallbacks(winTick);
        main.post(winTick);
    }

    private void renderWinLcd(boolean hasItem, boolean wantsPlay, boolean buffering, boolean error, String song) {
        if (current == null) {
            stName.setText("*** Kanal seçilmedi *** Kanallar listesinden bir radyo seçin ***");
        } else {
            String status = song != null ? song
                    : error ? "Bağlantı yok" : buffering ? "Bağlanıyor…" : wantsPlay ? "Canlı yayın" : "Durduruldu";
            stName.setText("*** " + current.name + " *** " + status + " ***");
        }
        stName.setSelected(true);
        playBtn.setActivated(wantsPlay);
        pauseBtn.setActivated(hasItem && !wantsPlay);
        ((android.widget.ImageView) playBtn).setImageTintList(
                android.content.res.ColorStateList.valueOf(wantsPlay ? Winamp.GREEN : Winamp.METAL_TEXT));
        ((android.widget.ImageView) pauseBtn).setImageTintList(
                android.content.res.ColorStateList.valueOf(Winamp.METAL_TEXT));
        winState.setImageResource(wantsPlay ? R.drawable.w_ic_play : R.drawable.w_ic_pause);
        if (winSpectrum != null) winSpectrum.setActive(wantsPlay && !buffering);
    }

    // ================= Favori disa/ice aktar =================

    private void refreshFavoriteViews() {
        adapter.notifyDataSetChanged();
        renderFavButton();
        renderFavorites();
    }

    private void exportFavorites() {
        final List<Station> favs = favorites.all();
        if (favs.isEmpty()) {
            Toast.makeText(this, "Dışa aktarılacak favori yok", Toast.LENGTH_SHORT).show();
            return;
        }
        io.execute(() -> {
            try {
                File base = getExternalFilesDir(null);
                File dir = new File(base != null ? base : getFilesDir(), "exports");
                if (!dir.exists() && !dir.mkdirs()) throw new Exception("Klasör oluşturulamadı");
                String name = "SadeRadyo-favoriler-"
                        + new SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(new Date()) + ".csv";
                File f = new File(dir, name);
                try (OutputStream out = new java.io.FileOutputStream(f)) {
                    out.write(Csv.toCsv(favs).getBytes(StandardCharsets.UTF_8));
                }
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
                main.post(() -> shareCsv(uri, name, favs.size()));
            } catch (Exception e) {
                main.post(() -> Toast.makeText(this, "Dışa aktarılamadı: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
            }
        });
    }

    private void shareCsv(Uri uri, String name, int count) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT, "Sade Radyo favorileri");
        send.setClipData(ClipData.newRawUri(name, uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Toast.makeText(this, count + " favori kaydedildi, paylaşım menüsü açılıyor", Toast.LENGTH_SHORT).show();
        startActivity(Intent.createChooser(send, "Favorileri paylaş"));
    }

    private void importFavorites(Uri uri) {
        io.execute(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new Exception("Dosya açılamadı");
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n, total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 5_000_000) throw new Exception("Dosya çok büyük");
                    bo.write(buf, 0, n);
                }
                final List<Station> list = Csv.parse(new String(bo.toByteArray(), StandardCharsets.UTF_8));
                main.post(() -> confirmImport(list));
            } catch (Exception e) {
                main.post(() -> Toast.makeText(this, "İçe aktarılamadı: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
            }
        });
    }

    private void confirmImport(List<Station> list) {
        if (list.isEmpty()) {
            Toast.makeText(this, "Dosyada geçerli kanal bulunamadı (Ad ve URL sütunları gerekir)",
                    Toast.LENGTH_LONG).show();
            return;
        }
        int existing = favorites.all().size();
        androidx.appcompat.app.AlertDialog.Builder b = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("📥 Favorileri içe aktar")
                .setMessage(list.size() + " kanal bulundu." + (existing > 0
                        ? "\nŞu an " + existing + " favoriniz var." : ""))
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton(existing > 0 ? "Listeye ekle" : "İçe aktar", (d, w) -> {
                    int added = favorites.addAll(list);
                    refreshFavoriteViews();
                    Toast.makeText(this, added + " yeni favori eklendi"
                            + (added < list.size() ? " (" + (list.size() - added) + " tanesi zaten vardı)" : ""),
                            Toast.LENGTH_LONG).show();
                });
        if (existing > 0) {
            b.setNeutralButton("Listeyi değiştir", (d, w) -> {
                int n = favorites.replaceAll(list);
                refreshFavoriteViews();
                Toast.makeText(this, "Favori listesi değiştirildi (" + n + " kanal)", Toast.LENGTH_LONG).show();
            });
        }
        b.show();
    }

    // ================= Hata kaydi =================

    private void showCrashReport(boolean automatic) {
        final String log = CrashLog.read(this);
        if (log == null) {
            Toast.makeText(this, "Kayıtlı hata yok", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean wasWinamp = settings.getBoolean("winamp_crashed", false);
        if (wasWinamp) settings.edit().remove("winamp_crashed").apply();
        TextView t = new TextView(this);
        t.setText(log);
        t.setTextSize(11);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        t.setTextColor(c(R.color.text));
        int pad = Ui.dp(this, 16);
        t.setPadding(pad, pad, pad, pad);
        ScrollView sv = new ScrollView(this);
        sv.addView(t);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(automatic ? "Uygulama önceki seferde çöktü" : "Hata kaydı")
                .setMessage(wasWinamp ? "Winamp teması açılırken hata oldu; tema Sistem'e döndürüldü." : null)
                .setView(sv)
                .setPositiveButton("Kopyala", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Sade Radyo hata", log));
                    Toast.makeText(this, "Hata kaydı kopyalandı", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Paylaş", (d, w) -> {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_SUBJECT, "Sade Radyo hata kaydı");
                    send.putExtra(Intent.EXTRA_TEXT, log);
                    startActivity(Intent.createChooser(send, "Hata kaydını paylaş"));
                })
                .setNegativeButton("Sil ve kapat", (d, w) -> CrashLog.clear(this))
                .show();
    }

    // ================= Hakkinda =================

    private static final String CONTACT_EMAIL = "abdullahcosgun@live.com";

    private Map<String, String> diagnostics() {
        LinkedHashMap<String, String> m = new LinkedHashMap<>();
        String ver = "?";
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            ver = pi.versionName + " (" + code + ")";
        } catch (Exception ignored) { }
        Configuration cfg = getResources().getConfiguration();
        boolean land = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE;
        boolean dark = (cfg.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        m.put("Sürüm", ver);
        m.put("Paket", getPackageName());
        m.put("Cihaz", Build.MANUFACTURER + " " + Build.MODEL);
        m.put("Android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        if (Build.VERSION.SDK_INT >= 23) m.put("Güvenlik yaması", Build.VERSION.SECURITY_PATCH);
        m.put("Ekran", cfg.screenWidthDp + " × " + cfg.screenHeightDp + " dp, " + cfg.densityDpi + " dpi");
        m.put("Düzen", (twoPane ? "İki panelli" : "Tek panel") + ", " + (land ? "yatay" : "dikey"));
        m.put("Tema", settings.getString("theme", "system") + (dark ? " (şu an koyu)" : " (şu an açık)"));
        m.put("Oynatıcı", "AndroidX Media3 1.4.1 (ExoPlayer)");
        m.put("Kanal kaynağı", "radio-browser.info");
        m.put("Ülke", Countries.name(country) + " (" + country + ")");
        m.put("Listedeki kanal", String.valueOf(allStations.size()));
        m.put("Favori sayısı", String.valueOf(favorites.all().size()));
        m.put("Ağ", networkType());
        m.put("Pil kısıtlaması", batteryUnrestricted() ? "Kapalı (arka planda sorunsuz)" : "Açık (arka planda kesilebilir)");
        m.put("Bildirimler", NotificationManagerCompat.from(this).areNotificationsEnabled() ? "Açık" : "Kapalı");
        m.put("Çalan kanal", current != null ? current.name : "-");
        if (current != null) {
            m.put("Yayın biçimi", current.codecText());
            m.put("Yayın adresi", current.url);
        }
        String state = "Bağlı değil";
        if (controller != null) {
            switch (controller.getPlaybackState()) {
                case Player.STATE_IDLE: state = "Boşta"; break;
                case Player.STATE_BUFFERING: state = "Yükleniyor"; break;
                case Player.STATE_READY: state = controller.isPlaying() ? "Çalıyor" : "Hazır"; break;
                default: state = "Bitti"; break;
            }
            if (controller.getPlayerError() != null) state += " — hata: " + controller.getPlayerError().getErrorCodeName();
        }
        m.put("Oynatıcı durumu", state);
        return m;
    }

    private String networkType() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
            if (nc == null) return "Bağlantı yok";
            if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
            if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Mobil veri";
            if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
            return "Bağlı";
        } catch (Exception e) {
            return "Bilinmiyor";
        }
    }

    private String diagnosticsText() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : diagnostics().entrySet()) {
            sb.append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        }
        return sb.toString();
    }

    private TextView aboutText(String text, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void showAbout() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 4));
        sv.addView(box);

        Map<String, String> info = diagnostics();
        box.addView(aboutText("📻 Sade Radyo", 22, c(R.color.text), true));
        TextView ver = aboutText("Sürüm " + info.get("Sürüm"), 13, c(R.color.t9e), false);
        ver.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 14));
        box.addView(ver);

        TextView h1 = aboutText("TEKNİK BİLGİLER", 11, c(R.color.o2), true);
        h1.setLetterSpacing(0.055f);
        box.addView(h1);
        for (Map.Entry<String, String> e : info.entrySet()) {
            if (e.getKey().equals("Sürüm")) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            TextView k = aboutText(e.getKey(), 12, c(R.color.t9e), false);
            TextView v = aboutText(e.getValue(), 12.5f > 0 ? 13 : 13, c(R.color.text), false);
            v.setTextIsSelectable(true);
            row.addView(k, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.42f));
            row.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.58f));
            box.addView(row);
        }

        if (CrashLog.read(this) != null) {
            TextView crash = aboutText("🐞 Hata kaydını göster", 14, c(R.color.o2), true);
            crash.setPadding(0, Ui.dp(this, 12), 0, 0);
            crash.setOnClickListener(v -> showCrashReport(false));
            box.addView(crash);
        }

        TextView h2 = aboutText("İLETİŞİM", 11, c(R.color.o2), true);
        h2.setLetterSpacing(0.055f);
        h2.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4));
        box.addView(h2);
        TextView mail = aboutText("✉️ " + CONTACT_EMAIL, 16, c(R.color.o2), true);
        mail.setPaintFlags(mail.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        mail.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        mail.setOnClickListener(v -> sendMail());
        box.addView(mail);
        TextView hint = aboutText("Dokununca e-posta açılır; cihaz bilgileri iletiye eklenir.", 11, c(R.color.t88), false);
        hint.setPadding(0, 0, 0, Ui.dp(this, 8));
        box.addView(hint);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setView(sv)
                .setNeutralButton("Bilgileri kopyala", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Sade Radyo bilgileri", diagnosticsText()));
                        Toast.makeText(this, "Bilgiler panoya kopyalandı", Toast.LENGTH_SHORT).show();
                    }
                })
                .setPositiveButton("Kapat", null)
                .show();
    }

    private void sendMail() {
        String ver = diagnostics().get("Sürüm");
        String body = "\n\n\n— — —\nCihaz ve uygulama bilgileri (sorunu bulmamıza yardımcı olur, lütfen silmeyin):\n"
                + diagnosticsText()
                + (CrashLog.read(this) != null ? "\nSon hata kaydı:\n" + CrashLog.read(this) : "");
        Intent mail = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"));
        mail.putExtra(Intent.EXTRA_EMAIL, new String[]{CONTACT_EMAIL});
        mail.putExtra(Intent.EXTRA_SUBJECT, "Sade Radyo geri bildirimi (v" + ver + ")");
        mail.putExtra(Intent.EXTRA_TEXT, body);
        try {
            startActivity(mail);
        } catch (ActivityNotFoundException e) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("E-posta", CONTACT_EMAIL));
            Toast.makeText(this, "E-posta uygulaması bulunamadı. Adres panoya kopyalandı.",
                    Toast.LENGTH_LONG).show();
        }
    }

    // ================= Ayarlar =================

    private void setupSettings() {
        bindSwitch(R.id.swNoisy, "noisy", true);
        bindSwitch(R.id.swReconnect, "reconnect", true);
        bindSwitch(R.id.swAutoplay, "autoplay", false);

        themeDropdown = findViewById(R.id.themeDropdown);
        themeDropdown.setOnClickListener(v -> {
            android.widget.PopupMenu pm = new android.widget.PopupMenu(this, themeDropdown);
            for (int i = 0; i < THEME_LABELS.length; i++) pm.getMenu().add(0, i, i, THEME_LABELS[i]);
            pm.setOnMenuItemClickListener(it -> {
                String mode = THEME_MODES[it.getItemId()];
                String old = settings.getString("theme", "system");
                if (mode.equals(old)) return true;
                settings.edit().putString("theme", mode).apply();
                renderTheme();
                App.applyTheme(mode);
                if ("winamp".equals(mode) || "winamp".equals(old)) recreate();
                return true;
            });
            pm.show();
        });
        renderTheme();

        sleepPills = new TextView[]{
                findViewById(R.id.sleep0), findViewById(R.id.sleep15),
                findViewById(R.id.sleep30), findViewById(R.id.sleep60)};
        for (int i = 0; i < sleepPills.length; i++) {
            final int minutes = SLEEP_MINUTES[i];
            sleepPills[i].setOnClickListener(v -> {
                long end = minutes == 0 ? 0 : System.currentTimeMillis() + minutes * 60_000L;
                settings.edit().putInt("sleep_min", minutes).putLong("sleep_end", end).apply();
                if (minutes > 0) {
                    Toast.makeText(this, minutes + " dakika sonra radyo kapanacak", Toast.LENGTH_SHORT).show();
                }
            });
        }
        renderSleep();

        findViewById(R.id.batteryRow).setOnClickListener(v -> {
            if (batteryUnrestricted()) {
                Toast.makeText(this, "Pil tasarrufu bu uygulama için zaten kapalı ✓", Toast.LENGTH_SHORT).show();
            } else {
                openBatterySettings();
            }
        });

        findViewById(R.id.exportRow).setOnClickListener(v -> exportFavorites());
        findViewById(R.id.importRow).setOnClickListener(v -> importPicker.launch(new String[]{"*/*"}));
        findViewById(R.id.aboutRow).setOnClickListener(v -> showAbout());

        findViewById(R.id.resetFavs).setOnClickListener(v -> {
            favorites.clear();
            adapter.notifyDataSetChanged();
            renderFavButton();
            Toast.makeText(this, "Favori listesi temizlendi.", Toast.LENGTH_SHORT).show();
        });
    }

    private void bindSwitch(int id, String key, boolean def) {
        android.widget.CompoundButton sw = findViewById(id);
        if (sw instanceof SwitchCompat) {
            ((SwitchCompat) sw).setThumbTintList(null);
            ((SwitchCompat) sw).setTrackTintList(null);
        }
        sw.setChecked(settings.getBoolean(key, def));
        sw.setOnCheckedChangeListener((b, checked) -> settings.edit().putBoolean(key, checked).apply());
    }

    private void renderTheme() {
        if (themeDropdown == null) return;
        String cur = settings.getString("theme", "system");
        int idx = 0;
        for (int i = 0; i < THEME_MODES.length; i++) if (THEME_MODES[i].equals(cur)) idx = i;
        if (win) {
            themeDropdown.setText(THEME_LABELS[idx].substring(THEME_LABELS[idx].indexOf(' ') + 1).toUpperCase(TR) + " ▾");
            return;
        }
        themeDropdown.setText(THEME_LABELS[idx] + "   ▾");
        themeDropdown.setTextColor(c(R.color.text));
        themeDropdown.setTypeface(Ui.tf(this, true));
        themeDropdown.setBackground(Ui.box(this, c(R.color.box), 10, 1, c(R.color.stroke2)));
    }

    private void renderSleep() {
        if (sleepPills == null) return;
        int selected = settings.getLong("sleep_end", 0) > System.currentTimeMillis()
                ? settings.getInt("sleep_min", 0) : 0;
        for (int i = 0; i < sleepPills.length; i++) {
            boolean on = SLEEP_MINUTES[i] == selected;
            if (win) {
                sleepPills[i].setActivated(on);
                sleepPills[i].setTextColor(on ? Winamp.GREEN : Winamp.METAL_TEXT);
                continue;
            }
            sleepPills[i].setBackground(on
                    ? Ui.box(this, 0x33BB86FC, 10, 1, c(R.color.purple))
                    : Ui.box(this, c(R.color.box), 10, 1, c(R.color.stroke2)));
            sleepPills[i].setTextColor(on ? c(R.color.purple_text) : c(R.color.tbb));
            sleepPills[i].setTypeface(Ui.tf(this, on));
        }
    }
}
