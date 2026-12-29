package com.shadow.launcher;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Music extends Activity {
    static class Song { long id; String title, artist, album, folder; }
    static final ArrayList<Song> queue = new ArrayList<>();
    static MediaPlayer mp;
    static int index, repeat; // repeat: 0 off, 1 all, 2 one
    static boolean shuffle;

    final ArrayList<Song> all = new ArrayList<>();
    final ArrayList<Object> rows = new ArrayList<>();
    final Handler handler = new Handler(Looper.getMainLooper());
    String tab = "Songs", group, query = "";
    BaseAdapter adapter;
    TextView now, play;
    SeekBar seek;
    final Runnable tick = new Runnable() {
        public void run() {
            if (mp != null && index < queue.size()) {
                now.setText(queue.get(index).title + " - " + queue.get(index).artist);
                seek.setMax(mp.getDuration()); seek.setProgress(mp.getCurrentPosition());
                play.setText(mp.isPlaying() ? "Pause" : "Play");
            }
            handler.postDelayed(this, 500);
        }
    };

    Button button(LinearLayout row, String label, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label); b.setAllCaps(false); b.setOnClickListener(l);
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF12040A);
        root.setFitsSystemWindows(true);
        LinearLayout tabs = new LinearLayout(this);
        for (String name : new String[]{"Songs", "Albums", "Artists", "Folders", "Queue"})
            button(tabs, name, v -> { tab = name; group = null; refresh(); }).setTextSize(12);
        root.addView(tabs);
        EditText search = new EditText(this);
        search.setHint("Search music"); search.setSingleLine();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { query = s.toString().toLowerCase(); refresh(); }
        });
        root.addView(search);
        ListView list = new ListView(this);
        adapter = new ArrayAdapter<Object>(this, android.R.layout.simple_list_item_1, rows) {
            @Override public View getView(int i, View old, ViewGroup parent) {
                TextView t = (TextView) super.getView(i, old, parent);
                Object o = rows.get(i);
                t.setText(o instanceof Song ? ((Song) o).title + "\n" + ((Song) o).artist : (String) o);
                t.setTextSize(15);
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((a, v, i, id) -> {
            Object o = rows.get(i);
            if (!(o instanceof Song)) { group = (String) o; refresh(); return; }
            if (!tab.equals("Queue")) {
                queue.clear();
                for (Object r : rows) queue.add((Song) r);
            }
            index = i; command("play");
        });
        list.setOnItemLongClickListener((a, v, i, id) -> {
            if (!(rows.get(i) instanceof Song)) return false;
            Song s = (Song) rows.get(i);
            new AlertDialog.Builder(this).setItems(new String[]{"Play next", "Add to queue"}, (d, w) ->
                queue.add(w == 0 ? Math.min(index + 1, queue.size()) : queue.size(), s)).show();
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        now = new TextView(this);
        now.setSingleLine(); now.setPadding(32, 16, 32, 0);
        root.addView(now);
        seek = new SeekBar(this);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { if (user && mp != null) mp.seekTo(p); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        root.addView(seek);
        LinearLayout controls = new LinearLayout(this);
        button(controls, "Prev", v -> command("prev"));
        play = button(controls, "Play", v -> command("toggle"));
        button(controls, "Next", v -> command("next"));
        root.addView(controls);
        LinearLayout extra = new LinearLayout(this);
        button(extra, "Shuffle off", v -> { shuffle = !shuffle; ((Button) v).setText(shuffle ? "Shuffle on" : "Shuffle off"); });
        button(extra, "Repeat", v -> {
            repeat = (repeat + 1) % 3;
            ((Button) v).setText(new String[]{"Repeat off", "Repeat all", "Repeat one"}[repeat]);
        });
        button(extra, "Sleep", v -> new AlertDialog.Builder(this).setTitle("Stop after")
            .setItems(new String[]{"15 minutes", "30 minutes", "60 minutes"}, (d, w) -> {
                if (!queue.isEmpty()) command("sleep" + new int[]{15, 30, 60}[w]);
            }).show());
        root.addView(extra);
        setContentView(root);

        String need = Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_AUDIO" : "android.permission.READ_EXTERNAL_STORAGE";
        if (checkSelfPermission(need) == 0) scan();
        else requestPermissions(Build.VERSION.SDK_INT >= 33
            ? new String[]{need, "android.permission.POST_NOTIFICATIONS"} : new String[]{need}, 1);
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { scan(); }
    @Override public void onResume() { super.onResume(); handler.post(tick); }
    @Override public void onPause() { super.onPause(); handler.removeCallbacks(tick); }
    @Override public void onBackPressed() { if (group != null) { group = null; refresh(); } else finish(); }

    void scan() {
        all.clear();
        String[] cols = {"_id", "title", "artist", "album", "_data"};
        try (Cursor c = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cols, "is_music != 0", null, "title COLLATE NOCASE")) {
            while (c != null && c.moveToNext()) {
                Song s = new Song();
                s.id = c.getLong(0);
                s.title = String.valueOf(c.getString(1)); s.artist = String.valueOf(c.getString(2)); s.album = String.valueOf(c.getString(3));
                String[] parts = String.valueOf(c.getString(4)).split("/");
                s.folder = parts.length > 1 ? parts[parts.length - 2] : "Music";
                all.add(s);
            }
        } catch (SecurityException e) {
            Toast.makeText(this, "Allow audio access to see your music", Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    void refresh() {
        rows.clear();
        TreeSet<String> names = new TreeSet<>();
        for (Song s : tab.equals("Queue") ? queue : all) {
            String key = tab.equals("Albums") ? s.album : tab.equals("Artists") ? s.artist : tab.equals("Folders") ? s.folder : null;
            if (key != null && group == null) { if (key.toLowerCase().contains(query)) names.add(key); }
            else if ((key == null || key.equals(group)) && (s.title + s.artist).toLowerCase().contains(query)) rows.add(s);
        }
        rows.addAll(names);
        adapter.notifyDataSetChanged();
    }

    void command(String action) {
        if (queue.isEmpty()) return;
        startForegroundService(new Intent(this, Player.class).setAction(action));
    }

    public static class Player extends Service {
        MediaSession session;
        AudioManager audio;
        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable sleep = () -> pause();
        final AudioManager.OnAudioFocusChangeListener focus = change -> { if (change < 0) pause(); };
        final BroadcastReceiver unplugged = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { pause(); }
        };

        @Override public void onCreate() {
            super.onCreate();
            audio = (AudioManager) getSystemService(AUDIO_SERVICE);
            session = new MediaSession(this, "shadow");
            session.setCallback(new MediaSession.Callback() {
                @Override public void onPlay() { toggle(); }
                @Override public void onPause() { pause(); }
                @Override public void onSkipToNext() { step(1); }
                @Override public void onSkipToPrevious() { step(-1); }
            });
            session.setActive(true);
            registerReceiver(unplugged, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                .createNotificationChannel(new NotificationChannel("music", "Music", NotificationManager.IMPORTANCE_LOW));
        }

        @Override public int onStartCommand(Intent i, int flags, int id) {
            String a = i == null ? null : i.getAction();
            show();
            if (a == null || queue.isEmpty()) { stopSelf(); return START_NOT_STICKY; }
            if (a.equals("play")) start();
            else if (a.equals("toggle")) toggle();
            else if (a.equals("next")) step(1);
            else if (a.equals("prev")) step(-1);
            else if (a.startsWith("sleep")) {
                handler.removeCallbacks(sleep);
                handler.postDelayed(sleep, Integer.parseInt(a.substring(5)) * 60000L);
            }
            return START_NOT_STICKY;
        }

        void start() {
            if (index >= queue.size()) index = 0;
            if (mp != null) mp.release();
            mp = MediaPlayer.create(this, ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, queue.get(index).id));
            if (mp == null) { Toast.makeText(this, "Cannot play this file", Toast.LENGTH_SHORT).show(); return; }
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            mp.setOnCompletionListener(m -> {
                if (repeat == 2) start();
                else if (repeat == 1 || shuffle || index < queue.size() - 1) step(1);
                else show();
            });
            audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            mp.start();
            show();
        }

        void step(int by) {
            if (queue.isEmpty()) return;
            index = shuffle ? new Random().nextInt(queue.size()) : (index + by + queue.size()) % queue.size();
            start();
        }

        void pause() { if (mp != null && mp.isPlaying()) { mp.pause(); show(); } }

        void toggle() {
            if (mp == null) start();
            else if (mp.isPlaying()) pause();
            else { audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN); mp.start(); show(); }
        }

        Notification.Action action(int icon, String name) {
            PendingIntent pi = PendingIntent.getForegroundService(this, 0, new Intent(this, Player.class).setAction(name), PendingIntent.FLAG_IMMUTABLE);
            return new Notification.Action.Builder(icon, name, pi).build();
        }

        void show() {
            boolean playing = mp != null && mp.isPlaying();
            Song s = index < queue.size() ? queue.get(index) : null;
            session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, mp == null ? 0 : mp.getCurrentPosition(), 1).build());
            startForeground(1, new Notification.Builder(this, "music")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(s == null ? "Shadow Music" : s.title).setContentText(s == null ? "" : s.artist)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Music.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(action(android.R.drawable.ic_media_previous, "prev"))
                .addAction(action(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, "toggle"))
                .addAction(action(android.R.drawable.ic_media_next, "next"))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2))
                .build());
        }

        @Override public void onDestroy() {
            unregisterReceiver(unplugged); session.release();
            if (mp != null) { mp.release(); mp = null; }
        }
        @Override public IBinder onBind(Intent i) { return null; }
    }
}
