package com.bloodlauncher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.bloodlauncher.core.Downloader;
import com.bloodlauncher.core.VersionCatalog;
import com.bloodlauncher.core.VersionPlan;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Home screen: pick a Minecraft version and download its verified game files. */
public class MainActivity extends Activity {
    private static final int BG = Color.parseColor("#09090B");
    private static final int PANEL = Color.parseColor("#18181B");
    private static final int CRIMSON = Color.parseColor("#DC143C");
    private static final int MUTED = Color.parseColor("#A1A1AA");

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<VersionCatalog.Version> all = new ArrayList<>();
    private final List<VersionCatalog.Version> shown = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private TextView status, selectedLabel;
    private Button download, releases, snapshots, retry;
    private VersionCatalog.Version selected;
    private String filter = "release";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = column();
        root.setBackgroundColor(BG);
        root.setPadding(dp(24), dp(16), dp(24), dp(12));

        LinearLayout body = new LinearLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout hero = column();
        hero.setPadding(0, 0, dp(20), 0);
        hero.addView(label("BLOOD LAUNCHER", 28, Color.WHITE));
        hero.addView(label("Java Edition. Reimagined for Mobile.", 14, MUTED));
        selectedLabel = label("No version selected", 22, CRIMSON);
        selectedLabel.setPadding(0, dp(24), 0, dp(12));
        hero.addView(selectedLabel);
        download = button("Download game files", v -> download());
        download.setEnabled(false);
        hero.addView(download);
        status = label("", 13, MUTED);
        status.setPadding(0, dp(12), 0, 0);
        hero.addView(status);
        body.addView(hero, new LinearLayout.LayoutParams(0, -1, 3));

        ListView list = new ListView(this);
        list.setBackground(panel(PANEL));
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            selected = shown.get(position);
            selectedLabel.setText("Minecraft " + selected.id);
            download.setEnabled(true);
        });
        body.addView(list, new LinearLayout.LayoutParams(0, -1, 2));

        LinearLayout dock = new LinearLayout(this);
        dock.setBackground(panel(PANEL));
        dock.setPadding(dp(8), dp(4), dp(8), dp(4));
        releases = button("Releases", v -> show("release"));
        snapshots = button("Snapshots", v -> show("snapshot"));
        retry = button("Refresh", v -> loadVersions());
        dock.addView(releases);
        dock.addView(snapshots);
        dock.addView(retry);
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(-2, -2);
        dockParams.gravity = Gravity.CENTER_HORIZONTAL;
        dockParams.topMargin = dp(8);
        root.addView(dock, dockParams);

        setContentView(root);
        loadVersions();
    }

    private void loadVersions() {
        retry.setEnabled(false);
        status.setText("Loading versions from Mojang...");
        worker.execute(() -> {
            try {
                List<VersionCatalog.Version> versions =
                        VersionCatalog.parse(Downloader.fetchText(VersionCatalog.MANIFEST_URL));
                runOnUiThread(() -> {
                    all.clear();
                    all.addAll(versions);
                    show(filter);
                    status.setText("Choose a version.");
                    retry.setEnabled(true);
                });
            } catch (Exception e) {
                fail("Could not load versions", e, () -> retry.setEnabled(true));
            }
        });
    }

    private void show(String type) {
        filter = type;
        shown.clear();
        adapter.clear();
        for (VersionCatalog.Version v : all) {
            if (v.type.equals(type)) {
                shown.add(v);
                adapter.add(v.id);
            }
        }
        releases.setTextColor(type.equals("release") ? CRIMSON : Color.WHITE);
        snapshots.setTextColor(type.equals("snapshot") ? CRIMSON : Color.WHITE);
    }

    private void download() {
        VersionCatalog.Version version = selected;
        download.setEnabled(false);
        File root = new File(getFilesDir(), "minecraft");
        worker.execute(() -> {
            try {
                VersionPlan.Artifact meta = new VersionPlan.Artifact(
                        "versions/" + version.id + "/" + version.id + ".json",
                        version.url, version.sha1, 0);
                Downloader.fetch(meta, root);
                String json = new String(java.nio.file.Files.readAllBytes(
                        new File(root, meta.path).toPath()), "UTF-8");
                List<VersionPlan.Artifact> plan = VersionPlan.parse(version.id, json);
                for (int i = 0; i < plan.size(); i++) {
                    String progress = "Downloading " + (i + 1) + " of " + plan.size();
                    runOnUiThread(() -> status.setText(progress));
                    Downloader.fetch(plan.get(i), root);
                }
                runOnUiThread(() -> {
                    status.setText(version.id + ": client and libraries verified. "
                            + "Assets and game launch are not built yet.");
                    download.setEnabled(true);
                });
            } catch (Exception e) {
                fail("Download failed", e, () -> download.setEnabled(true));
            }
        });
    }

    private void fail(String what, Exception e, Runnable restore) {
        Log.e("BloodLauncher", what, e);
        runOnUiThread(() -> {
            status.setText(what + ": " + e.getMessage());
            restore.run();
        });
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView label(String text, int sp, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sp);
        view.setTextColor(color);
        if (sp >= 20) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private Button button(String text, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(action);
        return b;
    }

    private GradientDrawable panel(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(16));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
