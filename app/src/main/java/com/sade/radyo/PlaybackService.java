package com.sade.radyo;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import androidx.media3.common.MediaMetadata;
import org.json.JSONArray;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;

/**
 * Arka planda (ekran kapaliyken de) calmaya devam eden servis.
 * Bildirim ve kilit ekrani kontrolleri Media3 tarafindan otomatik olusturulur.
 */
public class PlaybackService extends MediaSessionService {

    private static final int MAX_RETRY = 10;
    private static final int RETRIES_BEFORE_SKIP = 3;

    private MediaSession session;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int retryCount = 0;
    private int skipsInRow = 0;
    private boolean autoSkipping = false;
    private SharedPreferences settings;
    private final Runnable sleepTask = this::onSleepTimer;
    private final SharedPreferences.OnSharedPreferenceChangeListener settingsListener = (p, key) -> {
        if (session == null) return;
        if ("noisy".equals(key)) {
            ((ExoPlayer) session.getPlayer()).setHandleAudioBecomingNoisy(p.getBoolean("noisy", true));
        } else if ("sleep_end".equals(key)) {
            scheduleSleep();
        }
    };

    @OptIn(markerClass = UnstableApi.class)
    @Override
    public void onCreate() {
        super.onCreate();
        settings = getSharedPreferences("settings", Context.MODE_PRIVATE);

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent("SadeRadyo/1.0")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(15000);
        DefaultDataSource.Factory dataSource = new DefaultDataSource.Factory(this, http);

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build();

        ExoPlayer player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(dataSource))
                .setAudioAttributes(attrs, true)          // telefon gelince sesi keser
                .setHandleAudioBecomingNoisy(settings.getBoolean("noisy", true))
                .setWakeMode(C.WAKE_MODE_NETWORK)         // ekran kapaliyken CPU + WiFi uyanik
                .build();

        // Baglanti koparsa otomatik yeniden dene
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                if (!settings.getBoolean("reconnect", true) || player.getMediaItemCount() == 0) return;
                retryCount++;
                if (retryCount > RETRIES_BEFORE_SKIP && skipToNextFavorite(player)) return;
                if (retryCount <= MAX_RETRY) {
                    handler.postDelayed(() -> {
                        if (session != null) {
                            player.prepare();
                            player.play();
                        }
                    }, 3000);
                }
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                if (isPlaying) {
                    retryCount = 0;
                    skipsInRow = 0;
                }
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                retryCount = 0;
                if (!autoSkipping) skipsInRow = 0;
                autoSkipping = false;
            }
        });

        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        session = new MediaSession.Builder(this, player)
                .setSessionActivity(pi)
                .setCallback(new MediaSession.Callback() {
                    // Uygulamadan gelen kanal adresini oynaticiya aktar
                    @NonNull
                    @Override
                    public ListenableFuture<List<MediaItem>> onAddMediaItems(
                            @NonNull MediaSession mediaSession,
                            @NonNull MediaSession.ControllerInfo controller,
                            @NonNull List<MediaItem> mediaItems) {
                        List<MediaItem> out = new ArrayList<>();
                        for (MediaItem item : mediaItems) {
                            Uri uri = item.requestMetadata.mediaUri;
                            out.add(uri == null ? item : item.buildUpon().setUri(uri).build());
                        }
                        return Futures.immediateFuture(out);
                    }
                })
                .build();

        player.setVolume(settings.getFloat("volume", 1f));
        settings.registerOnSharedPreferenceChangeListener(settingsListener);
        scheduleSleep();
    }

    /**
     * Kanal acilamazsa favorilerde siradaki kanala gecer. Tum favoriler denenip
     * hicbiri calmazsa vazgecer. Calan kanal favoride degilse atlamaz.
     */
    private boolean skipToNextFavorite(ExoPlayer player) {
        try {
            JSONArray arr = new JSONArray(getSharedPreferences("favorites", Context.MODE_PRIVATE)
                    .getString("list", "[]"));
            MediaItem cur = player.getCurrentMediaItem();
            if (cur == null || arr.length() < 2) return false;
            int idx = -1;
            for (int i = 0; i < arr.length(); i++) {
                if (arr.getJSONObject(i).optString("id").equals(cur.mediaId)) { idx = i; break; }
            }
            if (idx < 0) return false;
            if (++skipsInRow >= arr.length()) return false; // hepsi denendi
            Station next = Station.fromJson(arr.getJSONObject((idx + 1) % arr.length()));
            MediaItem item = new MediaItem.Builder()
                    .setMediaId(next.id)
                    .setUri(next.url)
                    .setRequestMetadata(new MediaItem.RequestMetadata.Builder()
                            .setMediaUri(Uri.parse(next.url)).build())
                    .setMediaMetadata(new MediaMetadata.Builder()
                            .setTitle(next.name)
                            .setStation(next.name)
                            .setArtist(next.tagText())
                            .setArtworkUri(next.logo.startsWith("http") ? Uri.parse(next.logo) : null)
                            .build())
                    .build();
            autoSkipping = true;
            player.setMediaItem(item);
            player.prepare();
            player.play();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Uyku zamanlayicisi: ekran kapaliyken de serviste calisir. */
    private void scheduleSleep() {
        handler.removeCallbacks(sleepTask);
        long end = settings.getLong("sleep_end", 0);
        if (end <= 0) return;
        long delay = end - System.currentTimeMillis();
        if (delay <= 0) onSleepTimer();
        else handler.postDelayed(sleepTask, delay);
    }

    private void onSleepTimer() {
        if (session != null) session.getPlayer().stop();
        settings.edit().putLong("sleep_end", 0).putInt("sleep_min", 0).apply();
    }

    @Override
    public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return session;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Uygulama son kullanilanlardan kaydirilsa bile calarken devam et
        Player p = session != null ? session.getPlayer() : null;
        if (p == null || !p.getPlayWhenReady() || p.getMediaItemCount() == 0) {
            stopSelf();
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (settings != null) settings.unregisterOnSharedPreferenceChangeListener(settingsListener);
        if (session != null) {
            session.getPlayer().release();
            session.release();
            session = null;
        }
        super.onDestroy();
    }
}
