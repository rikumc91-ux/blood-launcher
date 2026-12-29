package com.bloodlauncher.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Downloads with SHA-1 verification. A file only gets its final name after it verifies. */
public final class Downloader {
    private static final int TIMEOUT_MS = 20_000;

    public static String fetchText(String url) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = open(url)) {
            copy(in, out, null);
        }
        return out.toString("UTF-8");
    }

    /** Returns true if downloaded, false if a verified copy already existed. */
    public static boolean fetch(VersionPlan.Artifact artifact, File root) throws IOException {
        File target = new File(root, artifact.path);
        String base = root.getCanonicalPath() + File.separator;
        if (!target.getCanonicalPath().startsWith(base)) {
            throw new IOException("Unsafe path in metadata: " + artifact.path);
        }
        if (target.isFile() && artifact.sha1.equalsIgnoreCase(sha1(target))) return false;

        File parent = target.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Cannot create folder " + parent);
        }
        File part = new File(parent, target.getName() + ".part");
        try {
            MessageDigest digest = newDigest();
            try (InputStream in = open(artifact.url);
                 OutputStream out = new FileOutputStream(part)) {
                copy(in, out, digest);
            }
            String actual = hex(digest.digest());
            if (!artifact.sha1.equalsIgnoreCase(actual)) {
                throw new IOException("Checksum mismatch for " + artifact.path
                        + ": expected " + artifact.sha1 + ", got " + actual);
            }
            if (target.exists() && !target.delete()) {
                throw new IOException("Cannot replace " + target);
            }
            if (!part.renameTo(target)) throw new IOException("Cannot save " + target);
            return true;
        } finally {
            if (part.exists()) part.delete();
        }
    }

    private static InputStream open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        int status = connection.getResponseCode();
        if (status != HttpURLConnection.HTTP_OK) {
            connection.disconnect();
            throw new IOException("HTTP " + status + " from " + url);
        }
        return connection.getInputStream();
    }

    private static void copy(InputStream in, OutputStream out, MessageDigest digest)
            throws IOException {
        byte[] buffer = new byte[16 * 1024];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IOException("Download cancelled");
            }
            out.write(buffer, 0, read);
            if (digest != null) digest.update(buffer, 0, read);
        }
    }

    static String sha1(File file) throws IOException {
        MessageDigest digest = newDigest();
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        return hex(digest.digest());
    }

    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(String.format("%02x", b & 0xff));
        return out.toString();
    }
}
