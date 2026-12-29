package com.bloodlauncher;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.bloodlauncher.core.Downloader;
import com.bloodlauncher.core.VersionCatalog;
import com.bloodlauncher.core.VersionPlan;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Home screen: browse Minecraft versions and download their verified game files. */
public class MainActivity extends Activity {
    private static final int BG = Color.rgb(9, 9, 11);
    private static final int GLASS = Color.argb(200, 24, 24, 27);
    private static final int LINE = Color.argb(30, 255, 255, 255);
    private static final int CRIMSON = Color.rgb(220, 20, 60);
    private static final int MUTED = Color.rgb(161, 161, 170);

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<VersionCatalog.Version> all = new ArrayList<>();
    private final List<VersionCatalog.Version> shown = new ArrayList<>();
    private final VersionAdapter adapter = new VersionAdapter();

    private TextView title, detail, status, primary, releases, snapshots, refresh;
    private ProgressBar progress;
    private EditText search;
    private SharedPreferences prefs;
    private VersionCatalog.Version selected;
    private Future<?> running;
    private String filter = "release";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("blood", MODE_PRIVATE);

        FrameLayout stage = new FrameLayout(this);
        stage.addView(new EmberView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = column();
        root.setPadding(dp(28), dp(14), dp(28), dp(12));
        stage.addView(root, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_blood);
        logo.setClipToOutline(true);
        logo.setBackground(shape(BG, 10, LINE));
        header.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView brand = label("BLOOD LAUNCHER", 15, Color.WHITE, true);
        brand.setLetterSpacing(0.24f);
        brand.setPadding(dp(12), 0, 0, 0);
        header.addView(brand);
        root.addView(header);

        LinearLayout body = row();
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, 0, 1);
        bodyParams.topMargin = dp(10);
        root.addView(body, bodyParams);

        LinearLayout hero = column();
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(0, 0, dp(24), 0);
        TextView slogan = label("Java Edition. Reimagined for Mobile.", 12, MUTED, false);
        slogan.setLetterSpacing(0.08f);
        hero.addView(slogan);
        title = label("Choose a version", 34, Color.WHITE, true);
        title.setSingleLine();
        hero.addView(title);
        detail = label("Pick one from the list to begin.", 13, MUTED, false);
        hero.addView(detail);
        primary = pill("DOWNLOAD", v -> onPrimary());
        primary.setTextSize(16);
        LinearLayout.LayoutParams primaryParams = new LinearLayout.LayoutParams(dp(220), dp(50));
        primaryParams.topMargin = dp(16);
        hero.addView(primary, primaryParams);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgressTintList(ColorStateList.valueOf(CRIMSON));
        progress.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(-1, dp(6));
        barParams.topMargin = dp(14);
        hero.addView(progress, barParams);
        status = label("", 12, MUTED, false);
        status.setPadding(0, dp(6), 0, 0);
        status.setMaxLines(3);
        hero.addView(status);
        body.addView(hero, new LinearLayout.LayoutParams(0, -1, 5));

        LinearLayout side = column();
        side.setBackground(shape(GLASS, 20, LINE));
        side.setPadding(dp(10), dp(8), dp(10), dp(8));
        search = new EditText(this);
        search.setHint("Search versions");
        search.setTextSize(14);
        search.setSingleLine();
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(MUTED);
        search.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        search.setBackgroundTintList(ColorStateList.valueOf(CRIMSON));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { apply(); }
            public void afterTextChanged(Editable s) { }
        });
        side.addView(search);
        ListView list = new ListView(this);
        list.setDivider(new ColorDrawable(Color.TRANSPARENT));
        list.setDividerHeight(dp(4));
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (running == null) select(shown.get(position));
        });
        side.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        body.addView(side, new LinearLayout.LayoutParams(0, -1, 4));

        LinearLayout dock = row();
        dock.setBackground(shape(GLASS, 28, LINE));
        dock.setElevation(dp(8));
        dock.setPadding(dp(6), dp(5), dp(6), dp(5));
        releases = pill("Releases", v -> setFilter("release"));
        snapshots = pill("Snapshots", v -> setFilter("snapshot"));
        refresh = pill("Refresh", v -> loadVersions());
        for (TextView item : new TextView[] {releases, snapshots, refresh}) {
            dock.addView(item, new LinearLayout.LayoutParams(dp(112), dp(38)));
        }
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(-2, -2);
        dockParams.gravity = Gravity.CENTER_HORIZONTAL;
        dockParams.topMargin = dp(10);
        root.addView(dock, dockParams);

        setContentView(stage);

        root.setAlpha(0);
        root.setTranslationY(dp(18));
        root.animate().alpha(1).translationY(0).setDuration(550)
                .setInterpolator(new DecelerateInterpolator());

        setFilter("release");
        setPrimary("DOWNLOAD", false);
        loadVersions();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
    }

    private File gameRoot() {
        return new File(getFilesDir(), "minecraft");
    }

    private File marker(String id) {
        return new File(gameRoot(), "versions/" + id + "/.verified");
    }

    private void loadVersions() {
        if (running != null) return;
        refresh.setEnabled(false);
        status.setText("Loading versions from Mojang...");
        worker.execute(() -> {
            try {
                List<VersionCatalog.Version> versions =
                        VersionCatalog.parse(Downloader.fetchText(VersionCatalog.MANIFEST_URL));
                runOnUiThread(() -> {
                    all.clear();
                    all.addAll(versions);
                    apply();
                    refresh.setEnabled(true);
                    status.setText(versions.size() + " versions available.");
                    String last = prefs.getString("selected", null);
                    for (VersionCatalog.Version v : versions) {
                        if (selected == null && v.id.equals(last)) select(v);
                    }
                });
            } catch (Exception e) {
                Log.e("BloodLauncher", "Version list failed", e);
                runOnUiThread(() -> {
                    status.setText("Could not load versions: " + e.getMessage());
                    refresh.setEnabled(true);
                });
            }
        });
    }

    private void setFilter(String type) {
        filter = type;
        paint(releases, type.equals("release"));
        paint(snapshots, type.equals("snapshot"));
        paint(refresh, false);
        apply();
    }

    private void apply() {
        String query = search == null ? "" : search.getText().toString().trim()
                .toLowerCase(Locale.ROOT);
        shown.clear();
        for (VersionCatalog.Version v : all) {
            if (v.type.equals(filter) && v.id.toLowerCase(Locale.ROOT).contains(query)) {
                shown.add(v);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void select(VersionCatalog.Version version) {
        selected = version;
        prefs.edit().putString("selected", version.id).apply();
        title.setText("Minecraft " + version.id);
        boolean done = marker(version.id).isFile();
        detail.setText(done
                ? "Client and libraries downloaded. Playing is not available yet."
                : "Downloads the client and Java libraries. Playing is not available yet.");
        setPrimary(done ? "VERIFY FILES" : "DOWNLOAD", true);
        progress.setVisibility(View.INVISIBLE);
        adapter.notifyDataSetChanged();
        title.setAlpha(0);
        title.animate().alpha(1).setDuration(250);
    }

    private void onPrimary() {
        if (running != null) {
            running.cancel(true);
            setPrimary("CANCELLING...", false);
            return;
        }
        if (selected == null) return;
        VersionCatalog.Version version = selected;
        setPrimary("CANCEL", true);
        refresh.setEnabled(false);
        progress.setProgress(0);
        progress.setVisibility(View.VISIBLE);
        status.setText("Preparing...");
        running = worker.submit(() -> download(version));
    }

    private void download(VersionCatalog.Version version) {
        String result;
        try {
            File root = gameRoot();
            VersionPlan.Artifact meta = new VersionPlan.Artifact(
                    "versions/" + version.id + "/" + version.id + ".json",
                    version.url, version.sha1, 0);
            Downloader.fetch(meta, root);
            String json = new String(Files.readAllBytes(new File(root, meta.path).toPath()),
                    StandardCharsets.UTF_8);
            List<VersionPlan.Artifact> plan = VersionPlan.parse(version.id, json);

            long total = 0, done = 0;
            for (VersionPlan.Artifact a : plan) total += a.size;
            for (int i = 0; i < plan.size(); i++) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("Download cancelled");
                }
                String text = "File " + (i + 1) + " of " + plan.size() + "  ·  "
                        + (done >> 20) + " / " + (total >> 20) + " MB";
                runOnUiThread(() -> status.setText(text));
                Downloader.fetch(plan.get(i), root);
                done += plan.get(i).size;
                int permille = (int) (done * 1000 / Math.max(total, 1));
                runOnUiThread(() -> progress.setProgress(permille, true));
            }
            File marker = marker(version.id);
            if (!marker.isFile() && !marker.createNewFile()) {
                throw new IOException("Cannot save download state");
            }
            result = "All files verified. Game assets and launching are not built yet.";
        } catch (Exception e) {
            Log.e("BloodLauncher", "Download stopped", e);
            result = "Download stopped: " + e.getMessage();
        }
        String message = result;
        runOnUiThread(() -> {
            running = null;
            refresh.setEnabled(true);
            select(version);
            status.setText(message);
        });
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private final class VersionAdapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Object getItem(int position) { return shown.get(position); }
        public long getItemId(int position) { return position; }

        public View getView(int position, View reused, ViewGroup parent) {
            TextView item = reused instanceof TextView ? (TextView) reused
                    : label("", 15, Color.WHITE, false);
            item.setPadding(dp(14), dp(10), dp(14), dp(10));
            VersionCatalog.Version v = shown.get(position);
            boolean active = selected != null && selected.id.equals(v.id);
            item.setText(marker(v.id).isFile() ? v.id + "   ✓" : v.id);
            item.setBackground(shape(active ? Color.argb(70, 220, 20, 60)
                    : Color.argb(14, 255, 255, 255), 12, active ? CRIMSON : Color.TRANSPARENT));
            return item;
        }
    }

    private void setPrimary(String text, boolean enabled) {
        primary.setText(text);
        primary.setEnabled(enabled);
        primary.setAlpha(enabled ? 1f : 0.4f);
        paint(primary, true);
    }

    private void paint(TextView view, boolean active) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(LINE),
                shape(active ? CRIMSON : Color.TRANSPARENT, 26, Color.TRANSPARENT),
                shape(Color.WHITE, 26, Color.WHITE)));
        view.setTextColor(active ? Color.WHITE : MUTED);
    }

    private TextView pill(String text, View.OnClickListener action) {
        TextView view = label(text, 13, Color.WHITE, true);
        view.setGravity(Gravity.CENTER);
        view.setOnClickListener(action);
        paint(view, false);
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private TextView label(String text, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sp);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return view;
    }

    private GradientDrawable shape(int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
