package com.sade.radyo;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.LibraryResult;
import androidx.media3.session.MediaLibraryService;
import androidx.media3.session.MediaSession;

import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;

/**
 * Arka planda (ekran kapaliyken de) calan servis. Ayni zamanda Android Auto icin
 * gezilebilir bir medya kutuphanesi (Favoriler / Kanallar) sunar.
 */
public class PlaybackService extends MediaLibraryService {

    private static final int MAX_RETRY = 10;
    private static final int RETRIES_BEFORE_SKIP = 3;

    private static final String ROOT_ID = "root";
    private static final String FAVS_ID = "favs";
    private static final String ALL_ID = "all";

    private MediaLibrarySession session;
    private ExoPlayer exo;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int retryCount = 0;
    private int skipsInRow = 0;
    private boolean autoSkipping = false;
    private SharedPreferences settings;
    private final Runnable sleepTask = this::onSleepTimer;
    private final SharedPreferences.OnSharedPreferenceChangeListener settingsListener = (p, key) -> {
        if (exo == null) return;
        if ("noisy".equals(key)) {
            exo.setHandleAudioBecomingNoisy(p.getBoolean("noisy", true));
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

        exo = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(dataSource))
                .setAudioAttributes(attrs, true)          // telefon gelince sesi keser
                .setHandleAudioBecomingNoisy(settings.getBoolean("noisy", true))
                .setWakeMode(C.WAKE_MODE_NETWORK)         // ekran kapaliyken CPU + WiFi uyanik
                .build();

        // Baglanti koparsa yeniden dene; olmazsa favorilerde siradaki kanala gec
        exo.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                if (!settings.getBoolean("reconnect", true) || exo.getMediaItemCount() == 0) return;
                retryCount++;
                if (retryCount > RETRIES_BEFORE_SKIP && jump(1, true)) return;
                if (retryCount <= MAX_RETRY) {
                    handler.postDelayed(() -> {
                        if (session != null) {
                            exo.prepare();
                            exo.play();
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

        // Bildirim, kilit ekrani, kulaklik ve Android Auto'daki onceki/sonraki tuslari favorilerde gezer
        Player wrapped = new ForwardingPlayer(exo) {
            @Override
            public Commands getAvailableCommands() {
                return super.getAvailableCommands().buildUpon()
                        .addAll(COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_PREVIOUS,
                                COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .build();
            }

            @Override
            public boolean isCommandAvailable(int command) {
                if (command == COMMAND_SEEK_TO_NEXT || command == COMMAND_SEEK_TO_PREVIOUS
                        || command == COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
                        || command == COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) return true;
                return super.isCommandAvailable(command);
            }

            @Override
            public boolean hasNextMediaItem() {
                return true;
            }

            @Override
            public boolean hasPreviousMediaItem() {
                return true;
            }

            @Override
            public void seekToNext() {
                jump(1, false);
            }

            @Override
            public void seekToNextMediaItem() {
                jump(1, false);
            }

            @Override
            public void seekToPrevious() {
                jump(-1, false);
            }

            @Override
            public void seekToPreviousMediaItem() {
                jump(-1, false);
            }
        };

        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        session = new MediaLibrarySession.Builder(this, wrapped, new LibraryCallback())
                .setSessionActivity(pi)
                .build();

        settings.registerOnSharedPreferenceChangeListener(settingsListener);
        scheduleSleep();
    }

    // ---------- Kanal gecisi ----------

    private MediaItem toItem(Station s) {
        return new MediaItem.Builder()
                .setMediaId(s.id)
                .setUri(s.url)
                .setRequestMetadata(new MediaItem.RequestMetadata.Builder()
                        .setMediaUri(Uri.parse(s.url)).build())
                .setMediaMetadata(new MediaMetadata.Builder()
                        .setTitle(s.name)
                        .setStation(s.name)
                        .setArtist(s.tagText())
                        .setArtworkUri(s.logo.startsWith("http") ? Uri.parse(s.logo) : null)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                        .build())
                .build();
    }

    /**
     * Favorilerde dir (+1 sonraki, -1 onceki) kadar ilerler, sonsuz dongu.
     * auto=true: baglanti hatasi sonrasi otomatik gecis; calan kanal favoride degilse
     * ya da tum favoriler denenmisse false doner.
     */
    private boolean jump(int dir, boolean auto) {
        List<Station> favs = new Favorites(this).all();
        if (favs.isEmpty() || exo == null) return false;
        MediaItem cur = exo.getCurrentMediaItem();
        int idx = -1;
        if (cur != null) {
            for (int i = 0; i < favs.size(); i++) {
                if (favs.get(i).id.equals(cur.mediaId)) { idx = i; break; }
            }
        }
        if (auto) {
            if (idx < 0 || favs.size() < 2) return false;
            if (++skipsInRow >= favs.size()) return false; // hepsi denendi
        } else {
            skipsInRow = 0;
        }
        int next = idx < 0 ? (dir > 0 ? 0 : favs.size() - 1) : (idx + dir + favs.size()) % favs.size();
        autoSkipping = auto;
        exo.setMediaItem(toItem(favs.get(next)));
        exo.prepare();
        exo.play();
        return true;
    }

    // ---------- Android Auto / medya kutuphanesi ----------

    private MediaItem folder(String id, String title) {
        return new MediaItem.Builder()
                .setMediaId(id)
                .setMediaMetadata(new MediaMetadata.Builder()
                        .setTitle(title)
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                        .build())
                .build();
    }

    @Nullable
    private Station findStation(String id) {
        for (Station s : new Favorites(this).all()) if (s.id.equals(id)) return s;
        String cc = settings.getString("country", "TR");
        for (Station s : new StationRepository(this).loadCached(cc)) if (s.id.equals(id)) return s;
        try {
            String json = settings.getString("last_station", null);
            if (json != null) {
                Station last = Station.fromJson(new org.json.JSONObject(json));
                if (last.id.equals(id)) return last;
            }
        } catch (Exception ignored) { }
        return null;
    }

    private class LibraryCallback implements MediaLibrarySession.Callback {

        @NonNull
        @Override
        public ListenableFuture<LibraryResult<MediaItem>> onGetLibraryRoot(
                @NonNull MediaLibrarySession s, @NonNull MediaSession.ControllerInfo browser,
                @Nullable LibraryParams params) {
            return Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT_ID, "Sade Radyo"), params));
        }

        @NonNull
        @Override
        public ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> onGetChildren(
                @NonNull MediaLibrarySession s, @NonNull MediaSession.ControllerInfo browser,
                @NonNull String parentId, int page, int pageSize, @Nullable LibraryParams params) {
            ImmutableList.Builder<MediaItem> b = ImmutableList.builder();
            if (ROOT_ID.equals(parentId)) {
                b.add(folder(FAVS_ID, "⭐ Favoriler"));
                b.add(folder(ALL_ID, "📻 Kanallar"));
            } else if (FAVS_ID.equals(parentId)) {
                for (Station st : new Favorites(PlaybackService.this).all()) b.add(toItem(st));
            } else if (ALL_ID.equals(parentId)) {
                String cc = settings.getString("country", "TR");
                int n = 0;
                for (Station st : new StationRepository(PlaybackService.this).loadCached(cc)) {
                    b.add(toItem(st));
                    if (++n >= 100) break; // arac ekraninda kisa liste
                }
            } else {
                return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE));
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(b.build(), params));
        }

        @NonNull
        @Override
        public ListenableFuture<LibraryResult<MediaItem>> onGetItem(
                @NonNull MediaLibrarySession s, @NonNull MediaSession.ControllerInfo browser,
                @NonNull String mediaId) {
            if (ROOT_ID.equals(mediaId)) return Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT_ID, "Sade Radyo"), null));
            if (FAVS_ID.equals(mediaId)) return Futures.immediateFuture(LibraryResult.ofItem(folder(FAVS_ID, "⭐ Favoriler"), null));
            if (ALL_ID.equals(mediaId)) return Futures.immediateFuture(LibraryResult.ofItem(folder(ALL_ID, "📻 Kanallar"), null));
            Station st = findStation(mediaId);
            if (st == null) return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE));
            return Futures.immediateFuture(LibraryResult.ofItem(toItem(st), null));
        }

        // Uygulamadan ya da arac ekranindan gelen kanali oynaticiya aktar
        @NonNull
        @Override
        public ListenableFuture<List<MediaItem>> onAddMediaItems(
                @NonNull MediaSession mediaSession, @NonNull MediaSession.ControllerInfo controller,
                @NonNull List<MediaItem> mediaItems) {
            List<MediaItem> out = new ArrayList<>();
            for (MediaItem item : mediaItems) {
                if (item.localConfiguration != null) {
                    out.add(item);
                } else if (item.requestMetadata.mediaUri != null) {
                    out.add(item.buildUpon().setUri(item.requestMetadata.mediaUri).build());
                } else {
                    Station st = findStation(item.mediaId);
                    if (st != null) out.add(toItem(st));
                }
            }
            return Futures.immediateFuture(out);
        }
    }

    // ---------- Uyku zamanlayicisi ----------

    private void scheduleSleep() {
        handler.removeCallbacks(sleepTask);
        long end = settings.getLong("sleep_end", 0);
        if (end <= 0) return;
        long delay = end - System.currentTimeMillis();
        if (delay <= 0) onSleepTimer();
        else handler.postDelayed(sleepTask, delay);
    }

    private void onSleepTimer() {
        if (exo != null) exo.stop();
        settings.edit().putLong("sleep_end", 0).putInt("sleep_min", 0).apply();
    }

    @Override
    public MediaLibrarySession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return session;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Uygulama son kullanilanlardan kaydirilsa bile calarken devam et
        if (exo == null || !exo.getPlayWhenReady() || exo.getMediaItemCount() == 0) {
            stopSelf();
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (settings != null) settings.unregisterOnSharedPreferenceChangeListener(settingsListener);
        if (session != null) {
            session.release();
            session = null;
        }
        if (exo != null) {
            exo.release();
            exo = null;
        }
        super.onDestroy();
    }
}
