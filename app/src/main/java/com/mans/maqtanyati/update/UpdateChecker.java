package com.mans.maqtanyati.update;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.Executor;

/** Checks GitHub releases for a newer version and downloads its APK. */
public final class UpdateChecker {

    public static final String OWNER = "MohMans199";
    public static final String REPO = "Maqtanyati";
    public static final String RELEASES_API = "https://api.github.com/repos/" + OWNER + "/" + REPO + "/releases/latest";
    public static final String RELEASES_PAGE = "https://github.com/" + OWNER + "/" + REPO + "/releases";

    public interface Callback {
        void onResult(Release release);

        void onError(Exception error);
    }

    public interface Progress {
        void onProgress(int percent);
    }

    public static class Release {
        public String versionName = "";
        public String notes = "";
        public String apkUrl = "";
        /** "sha256:...." لو GitHub باعتها مع الملف. */
        public String digest = "";
        public long size = 0L;
    }

    private UpdateChecker() {
    }

    /** "v1.2.0" or "1.2" into comparable numbers. */
    public static int[] parseVersion(String version) {
        if (version == null) return new int[]{0};
        String cleaned = version.trim().toLowerCase(Locale.US);
        if (cleaned.startsWith("v")) cleaned = cleaned.substring(1);
        int dash = cleaned.indexOf('-');
        if (dash > 0) cleaned = cleaned.substring(0, dash);
        String[] parts = cleaned.split("\\.");
        int[] numbers = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                numbers[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException e) {
                numbers[i] = 0;
            }
        }
        return numbers;
    }

    /** True when {@code remote} is a later version than {@code local}. */
    public static boolean isNewer(String remote, String local) {
        int[] a = parseVersion(remote);
        int[] b = parseVersion(local);
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            int left = i < a.length ? a[i] : 0;
            int right = i < b.length ? b[i] : 0;
            if (left > right) return true;
            if (left < right) return false;
        }
        return false;
    }

    public static void check(Executor executor, final Callback callback) {
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(RELEASES_API).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("User-Agent", "Maqtanyati-Android");
                int code = connection.getResponseCode();
                if (code != 200) {
                    callback.onError(new IllegalStateException("GitHub returned " + code));
                    return;
                }
                String body = readAll(connection.getInputStream());
                JSONObject json = new JSONObject(body);
                Release release = new Release();
                release.versionName = json.optString("tag_name", "").trim();
                release.notes = json.optString("body", "");
                JSONArray assets = json.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset == null) continue;
                        String name = asset.optString("name", "");
                        String url = asset.optString("browser_download_url", "");
                        if (name.toLowerCase(Locale.US).endsWith(".apk") && !url.isEmpty()) {
                            release.apkUrl = url;
                            release.digest = asset.optString("digest", "");
                            release.size = asset.optLong("size", 0L);
                            break;
                        }
                    }
                }
                callback.onResult(release);
            } catch (Exception e) {
                callback.onError(e);
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    /** Downloads the APK into {@code target}, reporting progress 0..100. */
    public static void download(String url, File target, Progress progress) throws Exception {
        HttpURLConnection connection = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setRequestProperty("User-Agent", "Maqtanyati-Android");
            connection.setInstanceFollowRedirects(true);
            int code = connection.getResponseCode();
            if (code != 200) throw new IllegalStateException("download failed: " + code);
            long total = connection.getContentLengthLong();
            in = new BufferedInputStream(connection.getInputStream());
            out = new FileOutputStream(target);
            byte[] buffer = new byte[16384];
            long written = 0;
            int lastPercent = -1;
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
                written += read;
                if (total > 0) {
                    int percent = (int) (written * 100 / total);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        progress.onProgress(percent);
                    }
                }
            }
            out.flush();
            progress.onProgress(100);
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) { }
            if (in != null) try { in.close(); } catch (Exception ignored) { }
            if (connection != null) connection.disconnect();
        }
    }

    /** بصمة SHA-256 للملف اللي اتنزّل، عشان نتأكد إنه هو نفسه اللي على GitHub. */
    public static String sha256(File file) throws Exception {
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) > 0) digest.update(buffer, 0, read);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : digest.digest()) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    /** الملف لازم يكون ZIP سليم (الـAPK بيبدأ بـ PK) وحجمه معقول. */
    public static boolean looksLikeApk(File file) {
        if (file == null || !file.exists() || file.length() < 200 * 1024L) return false;
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            byte[] head = new byte[4];
            int read = in.read(head);
            return read == 4 && head[0] == 'P' && head[1] == 'K';
        } catch (Exception e) {
            return false;
        }
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        try {
            while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
        } finally {
            in.close();
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
}
