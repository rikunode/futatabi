package dev.rikunode.futatabi.imageng;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Read only the exact selected thumbnail from the existing Flutter cache.
 * No downloading, storing URLs, writing the cache, or guessing a thumbnail variant.
 * A missing/ambiguous ledger entry fails open (returns null).
 */
public final class ImageNgCacheLookup {
    private static final String MANAGER = "MyJsonCacheManager";
    private static final int MAX_LEDGER = 8 * 1024 * 1024;
    private static final int MAX_IMAGE = 12_000_000;
    private static final int MAX_ROWS = 50_000;

    private ImageNgCacheLookup() {}

    public static ImageNgFeatures extract(Context context, ImageNgCatalogIndex.Key key) {
        if (context == null) return null;
        try {
            // Canonicalize only the OS-provided roots; reject redirected children.
            return extract(new File(context.getFilesDir().getCanonicalFile(), MANAGER + ".json"),
                    new File(context.getCacheDir().getCanonicalFile(), MANAGER), key);
        } catch (IOException | SecurityException ignored) {
            return null;
        }
    }

    static ImageNgFeatures extract(File ledger, File cache, ImageNgCatalogIndex.Key key) {
        if (key == null) return null;
        try {
            byte[] snapshot = readStable(ledger, MAX_LEDGER);
            JSONArray rows = new JSONArray(new String(snapshot, StandardCharsets.UTF_8));
            if (rows.length() > MAX_ROWS) return null;
            String chosen = null;
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                Object value = row.opt("url");
                if (!(value instanceof String) || !matches((String)value, key)) continue;
                // Do not confuse a resized cache key with the exact network bytes.
                Object cacheKey = row.opt("key");
                if (cacheKey != null && cacheKey != JSONObject.NULL && !value.equals(cacheKey))
                    continue;
                Object path = row.opt("relativePath");
                if (!(path instanceof String) || !((String)path).matches(
                        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-1[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}\\.[a-zA-Z0-9]{1,16}"))
                    return null;
                if (chosen != null) return null;
                chosen = (String)path;
            }
            if (chosen == null || !cache.isDirectory()
                    || !cache.getCanonicalFile().equals(cache.getAbsoluteFile())) return null;
            File file = new File(cache, chosen);
            byte[] image = readStable(file, MAX_IMAGE);
            // The ledger is rewritten asynchronously by Flutter; if it changed,
            // refuse to associate bytes with a stale or ambiguous identity.
            if (!java.util.Arrays.equals(snapshot, readStable(ledger, MAX_LEDGER))) return null;
            return ImageNgDecoder.extract(image, ImageNgFeatures.Kind.THUMBNAIL);
        } catch (Exception | OutOfMemoryError ignored) {
            return null;
        }
    }

    static boolean matches(String url, ImageNgCatalogIndex.Key key) {
        if (url == null || key == null) return false;
        String suffix = (key.variant == ImageNgCatalogIndex.Variant.CAT ? "cat/" : "thumb/")
                + key.number + "s.jpg";
        switch (key.board) {
            case "img": case "may":
                return url.equals("https://" + key.board + ".2chan.net/b/" + suffix)
                        || url.equals("http://" + key.board + ".2chan.net/b/" + suffix);
            case "jun":
                return url.equals("https://jun.2chan.net/jun/" + suffix)
                        || url.equals("http://jun.2chan.net/jun/" + suffix);
            case "aimoge": case "animanch": case "mebuki":
                return url.equals("http://127.0.0.1:18765/" + key.board + "/" + suffix);
            default: return false;
        }
    }

    private static byte[] readStable(File path, int max) throws IOException {
        if (!path.getCanonicalFile().equals(path.getAbsoluteFile()) || !path.isFile())
            throw new IOException("Unrecognized cache entry");
        long size = path.length(), time = path.lastModified();
        if (size <= 0 || size > max || time <= 0) throw new IOException("Invalid cache size");
        byte[] data = new byte[(int)size];
        try (FileInputStream in = new FileInputStream(path)) {
            int at = 0;
            while (at < data.length) {
                int n = in.read(data, at, data.length - at);
                if (n <= 0) throw new IOException("Short read");
                at += n;
            }
            if (in.read() != -1) throw new IOException("Changed cache size");
        }
        if (path.length() != size || path.lastModified() != time
                || !path.getCanonicalFile().equals(path.getAbsoluteFile()))
            throw new IOException("Changed cache entry");
        return data;
    }
}
