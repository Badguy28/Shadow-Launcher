package com.shadow.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.*;
import android.hardware.camera2.*;
import android.os.SystemClock;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.URL;
import java.util.*;

public class MainActivity extends Activity {
    static final int[] COLORS = {0xFFE5152F, 0xFF8B3DFF, 0xFF00B8D9, 0xFF9E9E9E};
    int accent;
    boolean drawer;
    List<ResolveInfo> apps;

    @Override public void onCreate(Bundle b) { super.onCreate(b); }
    int level = 100;
    boolean charging, torch;
    final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            level = i.getIntExtra("level", 0) * 100 / Math.max(1, i.getIntExtra("scale", 100));
            charging = i.getIntExtra("plugged", 0) != 0;
        }
    };
    @Override public void onResume() {
        super.onResume();
        Intent now = registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (now != null) battery.onReceive(this, now);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        load(); showHome();
    }
    @Override public void onPause() { super.onPause(); unregisterReceiver(battery); }

    float downX, downY;
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
        if (e.getAction() == MotionEvent.ACTION_UP && !drawer && downY - e.getY() > dp(90)
                && Math.abs(e.getX() - downX) < dp(100)) {
            showDrawer(); return true;
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public void onNewIntent(Intent i) { super.onNewIntent(i); showHome(); }
    @Override public void onBackPressed() { if (drawer) showHome(); }

    void load() {
        accent = COLORS[getPreferences(0).getInt("theme", 0)];
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        apps = getPackageManager().queryIntentActivities(i, 0);
        Collections.sort(apps, new ResolveInfo.DisplayNameComparator(getPackageManager()));
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    Drawable glass(int radius) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x99481820, 0xCC12050A});
        base.setCornerRadius(dp(radius));
        base.setStroke(dp(1), (accent & 0x00FFFFFF) | 0xAA000000);
        GradientDrawable shine = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x40FFFFFF, 0x08FFFFFF, 0});
        shine.setCornerRadius(dp(radius));
        return new LayerDrawable(new Drawable[]{base, shine});
    }

    TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        return t;
    }

    void open(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { Toast.makeText(this, "Not available on this phone", Toast.LENGTH_SHORT).show(); }
    }

    LinearLayout tile(Drawable icon, String label, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(0, dp(8), 0, dp(8));
        ImageView img = new ImageView(this);
        img.setImageDrawable(icon);
        if (!(icon instanceof BitmapDrawable)) {
            img.setPadding(dp(14), dp(14), dp(14), dp(14));
            img.setBackground(glass(16));
        }
        box.addView(img, dp(62), dp(62));
        if (label != null) {
            TextView t = text(label, 12, Color.WHITE);
            t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(t);
        }
        box.setOnClickListener(click);
        box.setOnTouchListener((v, e) -> {
            float size = e.getAction() == MotionEvent.ACTION_DOWN ? .85f : 1f;
            if (e.getAction() != MotionEvent.ACTION_MOVE) v.animate().scaleX(size).scaleY(size).setDuration(100);
            return false;
        });
        return box;
    }

    Drawable sys(int kind) { return new Glyph(kind); }

    // icons on a 24 x 24 grid
    class Glyph extends Drawable {
        final int kind;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(int k) { kind = k; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            c.save();
            c.translate(b.left, b.top);
            c.scale(b.width() / 24f, b.height() / 24f);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f);
            p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            p.setShader(new LinearGradient(0, 3, 0, 21, Color.WHITE, accent, Shader.TileMode.CLAMP));
            Path q = new Path();
            if (kind == 0) { // phone
                q.moveTo(6, 3); q.lineTo(9, 3); q.lineTo(11, 8); q.lineTo(8.5f, 10);
                q.quadTo(10.5f, 14, 14, 15.5f); q.lineTo(16, 13); q.lineTo(21, 15); q.lineTo(21, 18);
                q.quadTo(20, 21, 17, 21); q.quadTo(5, 19, 3, 7); q.quadTo(3, 4, 6, 3);
            } else if (kind == 1) { // chat
                q.addRoundRect(3, 4, 21, 17, 4, 4, Path.Direction.CW);
                q.moveTo(8, 17); q.lineTo(6, 21); q.lineTo(12, 17);
                q.moveTo(8, 9); q.lineTo(16, 9); q.moveTo(8, 12.5f); q.lineTo(13, 12.5f);
            } else if (kind == 2) { // globe
                q.addCircle(12, 12, 9, Path.Direction.CW);
                q.addOval(8, 3, 16, 21, Path.Direction.CW);
                q.moveTo(3, 12); q.lineTo(21, 12);
            } else if (kind == 3) { // camera
                q.addRoundRect(3, 7, 21, 20, 3, 3, Path.Direction.CW);
                q.moveTo(8, 7); q.lineTo(9.5f, 4); q.lineTo(14.5f, 4); q.lineTo(16, 7);
                q.addCircle(12, 13.5f, 3.5f, Path.Direction.CW);
            } else if (kind == 4) { // gallery
                q.addRoundRect(3, 4, 21, 20, 3, 3, Path.Direction.CW);
                q.addCircle(8.5f, 9, 1.5f, Path.Direction.CW);
                q.moveTo(4, 18); q.lineTo(10, 12); q.lineTo(14, 16); q.lineTo(17, 13); q.lineTo(21, 17);
            } else if (kind == 5) { // music
                q.addCircle(7, 18, 2.8f, Path.Direction.CW);
                q.addCircle(17, 16, 2.8f, Path.Direction.CW);
                q.moveTo(9.8f, 18); q.lineTo(9.8f, 6); q.lineTo(19.8f, 4); q.lineTo(19.8f, 16);
            } else if (kind == 6) { // themes
                q.addCircle(12, 12, 9, Path.Direction.CW);
                q.addCircle(8, 9, 1, Path.Direction.CW); q.addCircle(13, 7, 1, Path.Direction.CW);
                q.addCircle(17, 11, 1, Path.Direction.CW); q.addCircle(9, 16, 2, Path.Direction.CW);
            } else if (kind == 7) { // torch
                q.moveTo(7, 3); q.lineTo(17, 3); q.lineTo(17, 7); q.lineTo(14.5f, 10); q.lineTo(14.5f, 21);
                q.lineTo(9.5f, 21); q.lineTo(9.5f, 10); q.lineTo(7, 7); q.close();
                q.moveTo(7, 7); q.lineTo(17, 7); q.moveTo(12, 12); q.lineTo(12, 14);
            } else if (kind == 8) { // gear
                q.addCircle(12, 12, 3, Path.Direction.CW);
                q.addCircle(12, 12, 7, Path.Direction.CW);
                for (int i = 0; i < 8; i++) {
                    float x = (float) Math.cos(i * Math.PI / 4), y = (float) Math.sin(i * Math.PI / 4);
                    q.moveTo(12 + 7 * x, 12 + 7 * y); q.lineTo(12 + 10 * x, 12 + 10 * y);
                }
            } else { // app grid
                for (int x = 4; x < 16; x += 9)
                    for (int y = 4; y < 16; y += 9) q.addRoundRect(x, y, x + 7, y + 7, 2, 2, Path.Direction.CW);
            }
            c.drawPath(q, p);
            c.restore();
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    LinearLayout row(View... views) {
        LinearLayout r = new LinearLayout(this);
        for (View v : views) r.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    void showHome() {
        drawer = false;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(18), dp(20), dp(18), dp(12));
        

        TextClock time = new TextClock(this);
        time.setFormat12Hour("h:mm"); time.setFormat24Hour("HH:mm");
        time.setTextSize(76); time.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        time.setShadowLayer(24, 0, 6, 0xCC000000); time.setTextColor(Color.WHITE); time.setGravity(Gravity.CENTER);
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEE, MMM d, yyyy"); date.setFormat24Hour("EEE, MMM d, yyyy");
        date.setTextColor(Color.WHITE); date.setGravity(Gravity.CENTER);
        root.addView(date); root.addView(time);
        TextView title = text("S H A D O W", 20, accent);
        root.addView(title);
        LinearLayout first = new LinearLayout(this);
        first.setOrientation(LinearLayout.VERTICAL);
        first.setGravity(Gravity.BOTTOM);

        TextView power = text((charging ? "\u26A1 Charging\n" : "Battery\n") + level + "%", 16, Color.WHITE);
        TextView game = text("Gaming Mode\nDo Not Disturb", 14, Color.WHITE);
        game.setOnClickListener(v -> open(new Intent("android.settings.ZEN_MODE_SETTINGS")));
        LinearLayout cards = new LinearLayout(this);
        for (TextView card : new TextView[]{power, game}) {
            card.setBackground(glass(22));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(72), 1);
            lp.setMargins(dp(4), 0, dp(4), dp(8));
            cards.addView(card, lp);
        }
        first.addView(cards);

        first.addView(row(
            tile(sys(4), "Gallery", v -> open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY))),
            tile(sys(5), "Music", v -> open(new Intent(this, Music.class))),
            tile(sys(6), "Themes", v -> {
                int n = (getPreferences(0).getInt("theme", 0) + 1) % COLORS.length;
                getPreferences(0).edit().putInt("theme", n).apply();
                accent = COLORS[n]; showHome();
            }),
            tile(sys(7), "Torch", v -> flashlight()),
            tile(sys(8), "Settings", v -> open(new Intent(Settings.ACTION_SETTINGS)))));

        int width = getResources().getDisplayMetrics().widthPixels - dp(36);
        int lines = Math.max(2, (getResources().getDisplayMetrics().heightPixels - dp(430)) / dp(96));
        LinearLayout strip = new LinearLayout(this);
        TextView dots = text("", 12, Color.WHITE);
        Pager pager = new Pager(this, width, dots);
        pager.addView(strip);
        strip.addView(first, width, -1);
        Set<String> hidden = getPreferences(0).getStringSet("hidden", new HashSet<>());
        List<ResolveInfo> shown = new ArrayList<>();
        for (ResolveInfo a : apps) if (!hidden.contains(key(a))) shown.add(a);
        for (int start = 0; start < shown.size(); start += lines * 4) {
            GridLayout page = new GridLayout(this);
            page.setColumnCount(4);
            for (int i = start; i < Math.min(start + lines * 4, shown.size()); i++) {
                ResolveInfo a = shown.get(i);
                View t = tile(squircle(a), a.loadLabel(getPackageManager()).toString(), v -> open(launch(a)));
                page.addView(t, new ViewGroup.LayoutParams(width / 4, dp(96)));
            }
            strip.addView(page, width, -1);
        }
        pager.count = strip.getChildCount();
        pager.dots();
        // the clock stays on top, pages swipe under it
        root.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(dots);

        LinearLayout dock = row(
            slot(0, 0, new Intent(Intent.ACTION_DIAL)),
            slot(1, 1, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)),
            tile(sys(9), null, v -> showDrawer()),
            slot(2, 2, new Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com"))),
            slot(3, 3, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)));
        dock.getChildAt(2).setOnLongClickListener(v -> {
            getPreferences(0).edit().remove("hidden").apply();
            toast("Hidden apps restored"); return true;
        });
        dock.setBackground(glass(32));
        root.addView(dock);

        TextView wall = text("Wallpaper", 14, accent);
        wall.setPadding(0, dp(12), 0, dp(4));
        wall.setOnClickListener(v -> wallpaperMenu());
        root.addView(wall);

        TextView def = text("Set as default launcher", 12, 0xAAFFFFFF);
        def.setPadding(0, dp(10), 0, 0);
        def.setOnClickListener(v -> open(new Intent(Settings.ACTION_HOME_SETTINGS)));
        root.addView(def);
        FrameLayout screen = new FrameLayout(this);
        screen.addView(new Sky(this));
        screen.addView(root);
        setContentView(screen);
    }

    final Map<String, Drawable> icons = new HashMap<>();

    Drawable squircle(ResolveInfo a) {
        Drawable cached = icons.get(key(a));
        if (cached != null) return cached;
        int n = dp(62);
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Path clip = new Path();
        clip.addRoundRect(0, 0, n, n, n * .24f, n * .24f, Path.Direction.CW);
        c.clipPath(clip);
        Drawable d = a.loadIcon(getPackageManager());
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable icon = (AdaptiveIconDrawable) d;
            for (Drawable layer : new Drawable[]{icon.getBackground(), icon.getForeground()}) {
                if (layer == null) continue;
                layer.setBounds(-n / 4, -n / 4, n + n / 4, n + n / 4);
                layer.draw(c);
            }
        } else {
            c.drawColor(0xFFF2F2F4);
            d.setBounds(n / 10, n / 10, n - n / 10, n - n / 10);
            d.draw(c);
        }
        Drawable out = new BitmapDrawable(getResources(), b);
        icons.put(key(a), out);
        return out;
    }

    class Pager extends HorizontalScrollView {
        final int width;
        final TextView label;
        int page, count = 1;
        Pager(Context c, int w, TextView dots) {
            super(c); width = w; label = dots; setHorizontalScrollBarEnabled(false); setFillViewport(false);
        }
        void dots() {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < count; i++) b.append(i == page ? "\u25CF " : "\u25CB ");
            label.setText(b);
        }
        @Override public void fling(int velocity) {}
        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean used = super.onTouchEvent(e);
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                int moved = getScrollX() - page * width;
                if (moved > width / 7 && page < count - 1) page++;
                else if (moved < -width / 7 && page > 0) page--;
                post(() -> smoothScrollTo(page * width, 0));
                dots();
            }
            return used;
        }
    }

    Intent launch(ResolveInfo a) {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(a.activityInfo.packageName, a.activityInfo.name);
    }

    String key(ResolveInfo a) { return a.activityInfo.packageName + "/" + a.activityInfo.name; }

    View slot(int n, int fallback, Intent normal) {
        String saved = getPreferences(0).getString("dock" + n, "");
        ResolveInfo found = null;
        for (ResolveInfo a : apps) if (key(a).equals(saved)) found = a;
        final Intent target = found == null ? normal : launch(found);
        View t = tile(found == null ? sys(fallback) : squircle(found), null, v -> open(new Intent(target)));
        t.setOnLongClickListener(v -> { pick(n); return true; });
        return t;
    }

    void pick(int n) {
        String[] names = new String[apps.size()];
        for (int i = 0; i < names.length; i++) names[i] = apps.get(i).loadLabel(getPackageManager()).toString();
        new AlertDialog.Builder(this).setTitle("Choose dock app").setItems(names, (d, i) -> {
            getPreferences(0).edit().putString("dock" + n, key(apps.get(i))).apply();
            showHome();
        }).show();
    }

    void flashlight() {
        try {
            CameraManager m = (CameraManager) getSystemService(CAMERA_SERVICE);
            for (String id : m.getCameraIdList())
                if (Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    torch = !torch; m.setTorchMode(id, torch); return;
                }
        } catch (Exception e) { toast("Torch not available"); }
    }

    class Sky extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Bitmap wall = BitmapFactory.decodeFile(wallFile().getPath());
        Sky(Context c) { super(c); }

        void scene(Canvas c, float w, float h, float t) {
            p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK);
            if (wall != null) { c.drawBitmap(wall, null, new RectF(0, 0, w, h), p); return; }
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF0A0206, 0xFF3A0711, 0xFF040103}, new float[]{0, .4f, .8f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            float cx = w / 2, cy = h * .26f, r = w * .41f;
            p.setShader(new RadialGradient(cx, cy, r * 1.6f, new int[]{(accent & 0x00FFFFFF) | 0xAA000000, 0}, new float[]{.55f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r * 1.6f, p);
            p.setShader(null); p.setColor(Color.BLACK); p.setFilterBitmap(true);
            c.drawBitmap(moon(), null, new RectF(cx - r, cy - r, cx + r, cy + r), p);
            // drifting clouds
            for (int i = 0; i < 9; i++) {
                float x = ((i * .29f + t * .008f * (1 + i % 3)) % 1.6f - .3f) * w;
                float y = h * (.30f + (i % 4) * .045f), size = w * (.18f + (i % 3) * .06f);
                c.save(); c.translate(x, y); c.scale(1, .28f);
                p.setShader(new RadialGradient(0, 0, size, 0xCC12030A, 0x0012030A, Shader.TileMode.CLAMP));
                c.drawCircle(0, 0, size, p); c.restore();
            }
            // crows
            p.setShader(null); p.setColor(0xFF050103); p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 4; i++) {
                float x = ((i * .23f + t * .04f) % 1.3f - .15f) * w;
                float y = h * (.13f + i * .05f), k = dp(9 + i * 2);
                float flap = (float) Math.sin(t * 7 + i * 2) * k * .6f;
                Path b = new Path();
                b.moveTo(x - k * 1.6f, y - flap); b.quadTo(x - k * .6f, y - k * .5f, x, y);
                b.quadTo(x + k * .6f, y - k * .5f, x + k * 1.6f, y - flap);
                b.quadTo(x + k * .5f, y, x, y + k * .45f); b.quadTo(x - k * .5f, y, x - k * 1.6f, y - flap);
                c.drawPath(b, p);
            }
            // temple rooftops
            float[][] towers = {{.12f, .56f, .17f}, {.86f, .53f, .2f}, {.66f, .62f, .12f}};
            for (float[] tw : towers) {
                float x = tw[0] * w, y = tw[1] * h, half = tw[2] * w;
                for (int i = 0; i < 4; i++) {
                    float top = y + i * h * .045f, wide = half * (.55f + i * .17f);
                    Path roof = new Path();
                    roof.moveTo(x, top - h * .03f);
                    roof.quadTo(x + wide * .3f, top, x + wide, top);
                    roof.lineTo(x + wide * .55f, top + h * .012f);
                    roof.lineTo(x - wide * .55f, top + h * .012f);
                    roof.lineTo(x - wide, top);
                    roof.quadTo(x - wide * .3f, top, x, top - h * .03f);
                    c.drawPath(roof, p);
                    c.drawRect(x - wide * .4f, top, x + wide * .4f, top + h * .046f, p);
                }
            }
            c.drawRect(0, h * .7f, w, h, p);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), t = (SystemClock.uptimeMillis() % 3600000) / 1000f;
            scene(c, w, h, t);
            p.setShader(null); p.setStyle(Paint.Style.FILL);
            int count = charging ? 60 : 25;
            for (int i = 0; i < count; i++) {
                float speed = (charging ? .12f : .03f) + (i % 7) * .006f;
                float y = h * (1 - (t * speed + i * .137f) % 1f);
                float x = w * ((i * .618f) % 1f) + dp(12) * (float) Math.sin(t + i);
                p.setColor((accent & 0x00FFFFFF) | 0xAA000000);
                c.drawCircle(x, y, dp(1 + i % 3), p);
            }
            // battery ring
            p.setStyle(Paint.Style.STROKE); p.setColor(accent);
            float rr = w * .45f;
            RectF ring = new RectF(w / 2 - rr, h * .26f - rr, w / 2 + rr, h * .26f + rr);
            if (charging) {
                p.setStrokeWidth(dp(3)); c.drawArc(ring, -90, 3.6f * level, false, p);
                p.setColor(Color.WHITE); p.setStrokeWidth(dp(5));
                c.drawArc(ring, (t * 180) % 360, 35, false, p);
            }
            postInvalidateDelayed(33);
        }
    }

    Bitmap moonCache;
    int moonColor;

    float noise(float x, float y) {
        int xi = (int) x, yi = (int) y;
        float fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        float a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    float hash(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 1023) / 1023f;
    }

    // textured moon: fractal noise, craters and darker edges
    Bitmap moon() {
        if (moonCache != null && moonColor == accent) return moonCache;
        int size = 480;
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float dx = (x - size / 2f) / (size / 2f), dy = (y - size / 2f) / (size / 2f);
            float d = dx * dx + dy * dy;
            if (d >= 1) continue;
            float n = 0, amp = .5f, f = 4;
            for (int o = 0; o < 5; o++) { n += amp * noise(x * f / size + 7, y * f / size + 3); amp *= .5f; f *= 2.1f; }
            float light = (.25f + 1.2f * n * n + .15f) * (.35f + .65f * (float) Math.sqrt(1 - d));
            int alpha = (int) (255 * Math.min(1, (1 - d) * 60));
            px[y * size + x] = Color.argb(alpha,
                (int) Math.min(255, Color.red(accent) * light * 1.15f),
                (int) Math.min(255, Color.green(accent) * light * 1.15f),
                (int) Math.min(255, Color.blue(accent) * light * 1.15f));
        }
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, size, 0, 0, size, size);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        Random random = new Random(7);
        for (int i = 0; i < 90; i++) {
            float x = random.nextFloat() * size, y = random.nextFloat() * size;
            float r = 3 + (float) Math.pow(random.nextFloat(), 4) * 34;
            p.setShader(new RadialGradient(x + r * .15f, y + r * .15f, r,
                new int[]{0x40000000, 0x50000000, 0x38FFFFFF, 0}, new float[]{0, .65f, .85f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 1.15f, p);
        }
        moonColor = accent;
        return moonCache = b;
    }

    File wallFile() { return new File(getFilesDir(), "wall.png"); }

    Bitmap current() {
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        Bitmap b = BitmapFactory.decodeFile(wallFile().getPath());
        if (b != null) return b;
        b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Sky(this).scene(new Canvas(b), w, h, 0);
        return b;
    }

    void toast(String s) { runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_LONG).show()); }

    void wallpaperMenu() {
        String[] items = {"Set as phone wallpaper", "Save to gallery", "Download from link", "Choose from gallery", "Reset to Shadow"};
        new AlertDialog.Builder(this).setItems(items, (d, i) -> {
            if (i == 0) new Thread(() -> {
                try { WallpaperManager.getInstance(this).setBitmap(current()); toast("Wallpaper set"); }
                catch (Exception e) { toast("Could not set wallpaper"); }
            }).start();
            if (i == 1) save();
            if (i == 2) askLink();
            if (i == 3) startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1);
            if (i == 4) { wallFile().delete(); showHome(); }
        }).show();
    }

    void save() {
        if (Build.VERSION.SDK_INT < 29) { toast("Saving needs Android 10 or newer"); return; }
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "shadow_" + System.currentTimeMillis() + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        try {
            Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            try (OutputStream out = getContentResolver().openOutputStream(u)) {
                current().compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            toast("Saved to gallery");
        } catch (Exception e) { toast("Could not save"); }
    }

    void askLink() {
        EditText link = new EditText(this);
        link.setHint("https://... direct image link");
        new AlertDialog.Builder(this).setTitle("Download wallpaper").setView(link)
            .setPositiveButton("Download", (d, i) -> fetch(() -> new URL(link.getText().toString().trim()).openStream()))
            .setNegativeButton("Cancel", null).show();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == 1 && res == RESULT_OK && data != null)
            fetch(() -> getContentResolver().openInputStream(data.getData()));
    }

    interface Source { InputStream open() throws Exception; }

    void fetch(Source source) {
        toast("Loading...");
        new Thread(() -> {
            try (InputStream in = source.open()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) {
                    bytes.write(buf, 0, n);
                    if (bytes.size() > 20000000) throw new IOException("Too large");
                }
                byte[] data = bytes.toByteArray();
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, o);
                o.inSampleSize = 1;
                while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2600) o.inSampleSize *= 2;
                o.inJustDecodeBounds = false;
                Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                // center crop to the screen shape
                float ratio = (float) getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().heightPixels;
                int w = Math.min(b.getWidth(), Math.round(b.getHeight() * ratio));
                int h = Math.min(b.getHeight(), Math.round(w / ratio));
                b = Bitmap.createBitmap(b, (b.getWidth() - w) / 2, (b.getHeight() - h) / 2, w, h);
                try (OutputStream out = new FileOutputStream(wallFile())) {
                    b.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                runOnUiThread(() -> { if (!drawer) showHome(); });
                toast("Applied. Open Wallpaper to set it on your phone");
            } catch (Exception e) { toast("Could not load that image"); }
        }).start();
    }

    void showDrawer() {
        drawer = true;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(0xFF0B0407);
        root.setPadding(dp(14), dp(14), dp(14), 0);
        EditText search = new EditText(this);
        search.setHint("Search apps..."); search.setSingleLine();
        search.setBackground(glass(22)); search.setPadding(dp(18), dp(12), dp(18), dp(12));
        root.addView(search);
        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        Set<String> hidden = getPreferences(0).getStringSet("hidden", new HashSet<>());
        final List<ResolveInfo> visible = new ArrayList<>();
        for (ResolveInfo a : apps) if (!hidden.contains(key(a))) visible.add(a);
        final List<ResolveInfo> shown = new ArrayList<>(visible);
        BaseAdapter adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                ResolveInfo a = shown.get(i);
                View t = tile(squircle(a), a.loadLabel(getPackageManager()).toString(), v -> open(launch(a)));
                t.setOnLongClickListener(v -> { hide(a); return true; });
                return t;
            }
        };
        grid.setAdapter(adapter);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                shown.clear();
                for (ResolveInfo r : visible)
                    if (r.loadLabel(getPackageManager()).toString().toLowerCase().contains(s.toString().toLowerCase())) shown.add(r);
                adapter.notifyDataSetChanged();
            }
        });
        setContentView(root);
        root.setTranslationY(dp(300));
        root.animate().translationY(0).setDuration(220);
    }

    void hide(ResolveInfo a) {
        new AlertDialog.Builder(this).setTitle("Hide this app?")
            .setPositiveButton("Hide", (d, i) -> {
                Set<String> set = new HashSet<>(getPreferences(0).getStringSet("hidden", new HashSet<>()));
                set.add(key(a));
                getPreferences(0).edit().putStringSet("hidden", set).apply();
                showDrawer();
            }).setNegativeButton("Cancel", null).show();
    }
}
