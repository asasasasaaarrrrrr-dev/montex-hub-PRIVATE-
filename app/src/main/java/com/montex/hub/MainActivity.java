package com.montex.hub;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.media.MediaPlayer;
import android.content.res.AssetFileDescriptor;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {
    private final int BG = Color.rgb(12, 13, 20);
    private final int PANEL = Color.rgb(25, 27, 39);
    private final int PURPLE = Color.rgb(151, 105, 255);
    private final int WHITE = Color.WHITE;
    private LinearLayout root, content, nav;
    private TextView status;
    private WebView map;
    private LocationManager locationManager;
    private Location lastLocation;
    private MediaPlayer mediaPlayer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String currentPage = "speed";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        locationManager = (LocationManager)getSystemService(LOCATION_SERVICE);
        buildShell();
        showSpeed();
        requestLocationPermission();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density); }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        return t;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label); b.setTextColor(WHITE);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PURPLE));
        return b;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(14), dp(18), dp(14));
        return l;
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(16), dp(20), dp(12));
        TextView logo = text("MONTEX HUB", 21, WHITE);
        logo.setTypeface(null, 1);
        header.addView(logo, new LinearLayout.LayoutParams(0, -2, 1));
        status = text("ALL SYSTEMS READY", 10, PURPLE);
        header.addView(status);
        root.addView(header);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        nav = new LinearLayout(this);
        nav.setPadding(dp(8), dp(8), dp(8), dp(12));
        nav.setBackgroundColor(PANEL);
        root.addView(nav);
        addNav("SPEED", "speed");
        addNav("MAP", "map");
        addNav("CAT", "cat");
    }

    private void addNav(String label, String page) {
        Button b = new Button(this);
        b.setText(label); b.setTextColor(WHITE); b.setTextSize(12); b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PANEL));
        b.setOnClickListener(v -> {
            if (page.equals("speed")) showSpeed();
            else if (page.equals("map")) showMap();
            else showCat();
        });
        nav.addView(b, new LinearLayout.LayoutParams(0, dp(52), 1));
    }

    private void pageStart(String title, String subtitle) {
        currentPage = title.toLowerCase(Locale.US);
        content.removeAllViews();
        LinearLayout page = vertical();
        TextView h = text(title, 27, WHITE); h.setTypeface(null, 1);
        page.addView(h);
        TextView sub = text(subtitle, 13, Color.LTGRAY);
        sub.setPadding(0, dp(5), 0, dp(16));
        page.addView(sub);
        content.addView(page, new LinearLayout.LayoutParams(-1, -1));
    }

    private void showSpeed() {
        pageStart("Speed Test", "Проверь скорость своего интернет-соединения");
        LinearLayout page = (LinearLayout)content.getChildAt(0);
        LinearLayout card = card();
        TextView result = text("—", 48, WHITE);
        result.setGravity(Gravity.CENTER);
        TextView unit = text("Mbps", 15, PURPLE); unit.setGravity(Gravity.CENTER);
        TextView details = text("PING: —     DOWNLOAD: —     UPLOAD: —", 12, Color.LTGRAY);
        details.setGravity(Gravity.CENTER);
        Button run = button("НАЧАТЬ ТЕСТ");
        run.setOnClickListener(v -> {
            run.setEnabled(false); run.setText("ТЕСТИРУЕМ...");
            result.setText("...");
            status.setText("SPEED TEST RUNNING");
            new Thread(() -> {
                long ping = -1; double down = -1, up = -1;
                try {
                    long p0 = System.nanoTime();
                    HttpURLConnection p = (HttpURLConnection)new URL("https://speed.cloudflare.com/cdn-cgi/trace").openConnection();
                    p.setConnectTimeout(10000); p.setReadTimeout(10000); p.setRequestMethod("GET");
                    p.getInputStream().close(); p.disconnect();
                    ping = (System.nanoTime() - p0) / 1_000_000;
                } catch (Exception ignored) {}
                try {
                    int bytes = 8 * 1024 * 1024;
                    URL url = new URL("https://speed.cloudflare.com/__down?bytes=" + bytes);
                    HttpURLConnection c = (HttpURLConnection)url.openConnection();
                    c.setConnectTimeout(15000); c.setReadTimeout(30000);
                    long start = System.nanoTime();
                    InputStream in = c.getInputStream();
                    byte[] buf = new byte[16384]; long total = 0; int n;
                    while ((n = in.read(buf)) != -1) total += n;
                    in.close(); c.disconnect();
                    double sec = (System.nanoTime() - start) / 1e9;
                    if (sec > 0) down = total * 8.0 / sec / 1_000_000.0;
                } catch (Exception ignored) {}
                try {
                    byte[] payload = new byte[2 * 1024 * 1024];
                    new Random().nextBytes(payload);
                    HttpURLConnection c = (HttpURLConnection)new URL("https://speed.cloudflare.com/__up").openConnection();
                    c.setRequestMethod("POST"); c.setDoOutput(true);
                    c.setConnectTimeout(15000); c.setReadTimeout(30000);
                    c.setRequestProperty("Content-Type", "application/octet-stream");
                    c.setFixedLengthStreamingMode(payload.length);
                    long start = System.nanoTime();
                    OutputStream out = c.getOutputStream(); out.write(payload); out.flush(); out.close();
                    int code = c.getResponseCode();
                    InputStream response = code < 400 ? c.getInputStream() : c.getErrorStream();
                    if (response != null) { while (response.read() != -1) {} response.close(); }
                    double sec = (System.nanoTime() - start) / 1e9;
                    if (sec > 0 && code < 400) up = payload.length * 8.0 / sec / 1_000_000.0;
                    c.disconnect();
                } catch (Exception ignored) {}
                final long fp = ping; final double fd = down, fu = up;
                runOnUiThread(() -> {
                    result.setText(fd >= 0 ? String.format(Locale.US, "%.1f", fd) : "N/A");
                    details.setText("PING: " + (fp >= 0 ? fp + " ms" : "N/A") +
                        "     DOWNLOAD: " + (fd >= 0 ? String.format(Locale.US, "%.1f", fd) : "N/A") +
                        "     UPLOAD: " + (fu >= 0 ? String.format(Locale.US, "%.1f", fu) : "N/A"));
                    run.setEnabled(true); run.setText("ПОВТОРИТЬ ТЕСТ");
                    status.setText("TEST FINISHED");
                });
            }).start();
        });
        card.addView(text("DOWNLOAD SPEED", 12, Color.LTGRAY));
        card.addView(result); card.addView(unit);
        card.addView(details);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(54));
        bp.topMargin = dp(20); card.addView(run, bp);
        page.addView(card);
        TextView note = text("Тест использует сервер Cloudflare. Результат зависит от сети, устройства и загруженности сервера.", 12, Color.GRAY);
        note.setPadding(dp(4), dp(16), dp(4), 0); page.addView(note);
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(18), dp(20), dp(18), dp(20));
        c.setBackgroundColor(PANEL);
        return c;
    }

    private void showMap() {
        pageStart("Live Location", "Настоящая карта OpenStreetMap и GPS-позиция");
        LinearLayout page = (LinearLayout)content.getChildAt(0);
        LinearLayout info = card();
        TextView coords = text("Ожидание GPS…", 13, WHITE);
        coords.setGravity(Gravity.CENTER);
        Button locate = button("ОПРЕДЕЛИТЬ МЕСТОПОЛОЖЕНИЕ");
        locate.setOnClickListener(v -> updateLocation(coords));
        info.addView(coords);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54));
        lp.topMargin = dp(12); info.addView(locate, lp);
        page.addView(info);

        map = new WebView(this);
        map.setBackgroundColor(BG);
        map.getSettings().setJavaScriptEnabled(true);
        map.getSettings().setDomStorageEnabled(true);
        map.setWebChromeClient(new WebChromeClient());
        map.setWebViewClient(new WebViewClient());
        map.addJavascriptInterface(new Object() {
            @JavascriptInterface public void ready() {
                runOnUiThread(() -> { if (lastLocation != null) moveMap(lastLocation); });
            }
        }, "AndroidBridge");
        LinearLayout.LayoutParams mapLp = new LinearLayout.LayoutParams(-1, 0, 1);
        mapLp.topMargin = dp(12);
        page.addView(map, mapLp);
        map.loadUrl("file:///android_asset/map.html");
        updateLocation(coords);
    }

    private void moveMap(Location loc) {
        if (map != null) map.evaluateJavascript("setUserLocation(" + loc.getLatitude() + "," + loc.getLongitude() + ");", null);
    }

    private void updateLocation(TextView coords) {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestLocationPermission(); coords.setText("Разреши доступ к геолокации"); return;
        }
        try {
            Location best = null;
            for (String provider : locationManager.getProviders(true)) {
                Location l = locationManager.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best != null) {
                lastLocation = best;
                coords.setText(String.format(Locale.US, "ШИР: %.6f\nДОЛГ: %.6f\nТОЧНОСТЬ: %.0f м",
                    best.getLatitude(), best.getLongitude(), best.getAccuracy()));
                moveMap(best);
            } else coords.setText("Ищем GPS-сигнал…");
            LocationListener listener = new LocationListener() {
                @Override public void onLocationChanged(Location l) {
                    lastLocation = l;
                    coords.setText(String.format(Locale.US, "ШИР: %.6f\nДОЛГ: %.6f\nТОЧНОСТЬ: %.0f м",
                        l.getLatitude(), l.getLongitude(), l.getAccuracy()));
                    moveMap(l);
                    try { locationManager.removeUpdates(this); } catch (Exception ignored) {}
                }
                @Override public void onProviderEnabled(String p) {}
                @Override public void onProviderDisabled(String p) {}
                @Override public void onStatusChanged(String p, int s, Bundle b) {}
            };
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
                locationManager.requestSingleUpdate(LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper());
            else locationManager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, listener, Looper.getMainLooper());
        } catch (Exception e) { coords.setText("Не удалось получить геолокацию. Проверь GPS."); }
    }

    private void requestLocationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, 44);
        }
    }

    private void showCat() {
        pageStart("Cat Translator", "Переводчик с человеческого на кошачий (ради развлечения)");
        LinearLayout page = (LinearLayout)content.getChildAt(0);
        LinearLayout c = card();
        TextView label = text("ВВЕДИ СООБЩЕНИЕ ДЛЯ КОТА", 12, PURPLE);
        label.setGravity(Gravity.CENTER);
        EditText input = new EditText(this);
        input.setTextColor(WHITE); input.setHintTextColor(Color.GRAY);
        input.setHint("Например: иди кушать!");
        input.setMinLines(3); input.setGravity(Gravity.TOP);
        input.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PURPLE));
        Button translate = button("ПЕРЕВЕСТИ В МЯУ");
        TextView output = text("Здесь появится кошачий перевод 🐾", 19, WHITE);
        output.setGravity(Gravity.CENTER);
        c.addView(label); c.addView(input);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(54));
        p.topMargin = dp(12); c.addView(translate, p);
        output.setPadding(0, dp(22), 0, dp(10)); c.addView(output);
        translate.setOnClickListener(v -> {
            String s = input.getText().toString().trim();
            if (s.isEmpty()) { Toast.makeText(this, "Сначала введи текст", Toast.LENGTH_SHORT).show(); return; }
            Random r = new Random(s.hashCode());
            int count = 3 + r.nextInt(7);
            String[] meows = {"мяу", "мрр", "мяаа", "мяу-мяу", "мррр"};
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < count; i++) {
                if (i > 0) result.append(i % 3 == 0 ? "… " : " ");
                result.append(meows[r.nextInt(meows.length)]);
            }
            output.setText(result.toString() + " 🐱");
            playRandomCatSound();
        });
        page.addView(c);
        TextView disclaimer = text("Это шуточный генератор мяуканья, он не переводит настоящий язык кошек.", 12, Color.GRAY);
        disclaimer.setPadding(dp(4), dp(14), dp(4), 0); page.addView(disclaimer);
    }

    private void playRandomCatSound() {
        try {
            String[] names = getAssets().list("music");
            if (names == null) return;
            List<String> audio = new ArrayList<>();
            for (String n : names) {
                String lower = n.toLowerCase(Locale.US);
                if (lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".ogg")) audio.add(n);
            }
            if (audio.isEmpty()) return;
            String selected = audio.get(new Random().nextInt(audio.size()));
            if (mediaPlayer != null) { mediaPlayer.release(); mediaPlayer = null; }
            AssetFileDescriptor afd = getAssets().openFd("music/" + selected);
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            mediaPlayer.setOnCompletionListener(mp -> { mp.release(); if (mediaPlayer == mp) mediaPlayer = null; });
            mediaPlayer.prepare(); mediaPlayer.start();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось воспроизвести звук из music/", Toast.LENGTH_SHORT).show();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 44 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED && currentPage.equals("live location")) {
            showMap();
        }
    }

    @Override protected void onDestroy() {
        if (mediaPlayer != null) { mediaPlayer.release(); mediaPlayer = null; }
        if (map != null) { map.destroy(); map = null; }
        super.onDestroy();
    }
}
