package com.sade.radyo;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements StationAdapter.Listener {

    private static final Locale TR = new Locale("tr");

    private StationRepository repo;
    private Favorites favorites;
    private StationAdapter adapter;
    private List<Station> allStations = new ArrayList<>();
    private boolean showingFavorites = false;

    private MaterialButton tabAll, tabFav, playButton;
    private EditText search;
    private TextView emptyText, nowName, nowStatus;
    private ProgressBar progress;
    private RecyclerView list;

    private ListenableFuture<MediaController> controllerFuture;
    private MediaController controller;
    private Station pendingStation;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
            updatePlayerUi();
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            nowStatus.setText("Yayına bağlanılamadı, tekrar deneniyor…");
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        repo = new StationRepository(this);
        favorites = new Favorites(this);

        tabAll = findViewById(R.id.tabAll);
        tabFav = findViewById(R.id.tabFav);
        playButton = findViewById(R.id.playButton);
        search = findViewById(R.id.search);
        emptyText = findViewById(R.id.emptyText);
        nowName = findViewById(R.id.nowName);
        nowStatus = findViewById(R.id.nowStatus);
        progress = findViewById(R.id.progress);
        list = findViewById(R.id.list);

        adapter = new StationAdapter(favorites, this);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        tabAll.setOnClickListener(v -> showTab(false));
        tabFav.setOnClickListener(v -> showTab(true));
        findViewById(R.id.settingsButton).setOnClickListener(v -> showSettings());
        playButton.setOnClickListener(v -> togglePlay());

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { refreshList(); }
        });

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        allStations = repo.loadCached();
        // Favori varsa uygulama favorilerle acilsin
        showTab(!favorites.all().isEmpty());
        loadStations(allStations.isEmpty());
    }

    @Override
    protected void onStart() {
        super.onStart();
        SessionToken token = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, token).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
                controller.addListener(playerListener);
                if (pendingStation != null) {
                    play(pendingStation);
                    pendingStation = null;
                }
                updatePlayerUi();
            } catch (Exception e) {
                nowStatus.setText("Oynatıcı başlatılamadı");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @Override
    protected void onStop() {
        // Sadece arayuz baglantisi kopar; muzik serviste calmaya devam eder
        if (controller != null) controller.removeListener(playerListener);
        controller = null;
        if (controllerFuture != null) MediaController.releaseFuture(controllerFuture);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    // ---------- Kanal listesi ----------

    private void loadStations(boolean showSpinner) {
        if (showSpinner) progress.setVisibility(View.VISIBLE);
        io.execute(() -> {
            try {
                List<Station> fresh = repo.fetch();
                main.post(() -> {
                    allStations = fresh;
                    progress.setVisibility(View.GONE);
                    refreshList();
                });
            } catch (Exception e) {
                main.post(() -> {
                    progress.setVisibility(View.GONE);
                    if (allStations.isEmpty()) {
                        Toast.makeText(this, "Kanal listesi alınamadı. İnternet bağlantınızı kontrol edin.",
                                Toast.LENGTH_LONG).show();
                    }
                    refreshList();
                });
            }
        });
    }

    private void showTab(boolean favoritesTab) {
        showingFavorites = favoritesTab;
        int on = ContextCompat.getColor(this, R.color.accent);
        int off = ContextCompat.getColor(this, R.color.panel);
        tabAll.setBackgroundTintList(ColorStateList.valueOf(favoritesTab ? off : on));
        tabFav.setBackgroundTintList(ColorStateList.valueOf(favoritesTab ? on : off));
        refreshList();
        list.scrollToPosition(0);
    }

    private void refreshList() {
        List<Station> source = showingFavorites ? favorites.all() : allStations;
        String q = search.getText().toString().trim().toLowerCase(TR);
        List<Station> shown = new ArrayList<>();
        for (Station s : source) {
            if (q.isEmpty() || s.name.toLowerCase(TR).contains(q) || s.info.toLowerCase(TR).contains(q)) {
                shown.add(s);
            }
        }
        adapter.setItems(shown);

        if (!shown.isEmpty() || progress.getVisibility() == View.VISIBLE) {
            emptyText.setVisibility(View.GONE);
        } else {
            emptyText.setVisibility(View.VISIBLE);
            if (!q.isEmpty()) emptyText.setText("“" + q + "” bulunamadı");
            else if (showingFavorites) emptyText.setText("Henüz favori yok.\n\nKanallar listesinde ☆ yıldıza dokunarak ekleyebilirsiniz.");
            else emptyText.setText("Kanal listesi boş.\n\n⚙ menüsünden “Listeyi yenile”ye dokunun.");
        }
    }

    @Override
    public void onStationClick(Station s) {
        play(s);
    }

    @Override
    public void onFavoriteClick(Station s) {
        boolean added = favorites.toggle(s);
        Toast.makeText(this, added ? "Favorilere eklendi" : "Favorilerden çıkarıldı", Toast.LENGTH_SHORT).show();
        refreshList();
    }

    // ---------- Oynatma ----------

    private void play(Station s) {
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
                        .setArtist("Canlı yayın")
                        .build())
                .build();
        controller.setMediaItem(item);
        controller.prepare();
        controller.play();
        nowName.setText(s.name);
        nowStatus.setText("Bağlanıyor…");
    }

    private void togglePlay() {
        if (controller == null) return;
        if (controller.getPlayWhenReady() && controller.getMediaItemCount() > 0) {
            controller.stop(); // canli yayinda duraklatma yerine durdur
        } else if (controller.getMediaItemCount() > 0) {
            controller.prepare();
            controller.play();
        } else {
            Toast.makeText(this, "Önce listeden bir kanal seçin", Toast.LENGTH_SHORT).show();
        }
    }

    private void updatePlayerUi() {
        if (controller == null) return;
        MediaItem item = controller.getCurrentMediaItem();
        if (item == null) {
            nowName.setText("Kanal seçilmedi");
            nowStatus.setText("Listeden bir kanala dokunun");
            playButton.setText("▶");
            adapter.setCurrentId(null);
            return;
        }
        CharSequence station = item.mediaMetadata.station != null
                ? item.mediaMetadata.station : item.mediaMetadata.title;
        nowName.setText(station);
        adapter.setCurrentId(item.mediaId);

        boolean wantsPlay = controller.getPlayWhenReady();
        int state = controller.getPlaybackState();
        playButton.setText(wantsPlay ? "■" : "▶");

        if (controller.isPlaying()) {
            CharSequence song = controller.getMediaMetadata().title;
            if (song != null && station != null && !song.toString().equals(station.toString())) {
                nowStatus.setText("♪ " + song);
            } else {
                nowStatus.setText("Çalıyor");
            }
        } else if (wantsPlay && state == Player.STATE_BUFFERING) {
            nowStatus.setText("Bağlanıyor…");
        } else if (controller.getPlayerError() != null) {
            nowStatus.setText("Yayın açılamadı – başka kanal deneyin");
        } else {
            nowStatus.setText("Durduruldu");
        }
    }

    // ---------- Ayarlar ----------

    private void showSettings() {
        String[] options = {
                "🔄  Kanal listesini yenile",
                "🔋  Arka planda kesilmesin (pil ayarı)",
                "ℹ️  Hakkında"
        };
        new AlertDialog.Builder(this)
                .setTitle("Ayarlar")
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        Toast.makeText(this, "Liste yenileniyor…", Toast.LENGTH_SHORT).show();
                        loadStations(true);
                    } else if (which == 1) {
                        askIgnoreBatteryOptimization();
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("Sade Radyo")
                                .setMessage("Türkiye radyo kanalları.\n\nKanal listesi radio-browser.info "
                                        + "açık veritabanından alınır.\n\nToplam kanal: " + allStations.size()
                                        + "\nFavori: " + favorites.all().size())
                                .setPositiveButton("Tamam", null)
                                .show();
                    }
                })
                .show();
    }

    private void askIgnoreBatteryOptimization() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
            Toast.makeText(this, "Zaten açık: uygulama arka planda kısıtlanmıyor", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }
}
