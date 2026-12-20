// Per-app looks: a custom name, image, border style, glow color and slash style for single apps, saved in the "home" prefs with the images as files, and their checked backup form.
package com.local.katana;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Rect;
import android.net.Uri;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.json.JSONException;
import org.json.JSONObject;
final class Custom {
    static final String APPS = "custom"; // pref in "home": JSON of app key to an object with any of the fields below and the style fields in Slash
    static final String NAME = "name", IMAGE = "image", BORDER = "border", GLOW = "glow"; // text, file name, index in IconRenderer.STYLES, color
    static final int SIZE = 128; // side of a saved image; icons are drawn at 119 px

    static JSONObject apps(Context c) {
        try { return new JSONObject(c.getSharedPreferences("home", 0).getString(APPS, "{}")); }
        catch (JSONException e) { return new JSONObject(); } // only set and Backup write it, both valid
    }
    /** Sets one field of an app; null resets it, and a null field resets them all. */
    static void set(Context c, String key, String field, Object value) {
        JSONObject all = apps(c), a = field == null ? null : all.optJSONObject(key);
        if (a == null) a = new JSONObject();
        try {
            if (field != null) a.put(field, value); // put with null removes
            all.put(key, a.length() == 0 ? null : a);
        } catch (JSONException e) { throw new IllegalStateException(e); }
        if (c.getSharedPreferences("home", 0).edit().putString(APPS, all.toString()).commit()) sweep(c); // the old image goes only once nothing on disk names it
    }

    // ---- images ----

    static File file(Context c, String image) { return new File(dir(c), image); }
    private static File dir(Context c) { return new File(c.getFilesDir(), "custom"); }

    /** The middle square of a picked image; slow, and the file may come from the network. */
    static Bitmap read(Context c, Uri u) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (d, info, s) -> {
            int[] wh = cover(info.getSize().getWidth(), info.getSize().getHeight());
            int x = (wh[0] - SIZE) / 2, y = (wh[1] - SIZE) / 2;
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            d.setTargetSize(wh[0], wh[1]); d.setCrop(new Rect(x, y, x + SIZE, y + SIZE));
        });
    }
    /** Size of a w x h image scaled so its shorter side is SIZE. */
    static int[] cover(int w, int h) {
        int m = Math.min(w, h);
        return new int[] { (int) ((long) w * SIZE / m), (int) ((long) h * SIZE / m) };
    }
    static void setImage(Context c, String key, Bitmap b) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        set(c, key, IMAGE, save(c, o.toByteArray()));
    }
    /** Every image gets a new name, which also tells cached icons apart. */
    private static String save(Context c, byte[] png) throws IOException {
        String name = UUID.randomUUID().toString();
        dir(c).mkdirs();
        Files.write(file(c, name).toPath(), png);
        return name;
    }
    /** Deletes images no app uses any more. */
    static void sweep(Context c) {
        File[] fs = dir(c).listFiles();
        if (fs == null) return;
        JSONObject all = apps(c);
        Set<String> used = new HashSet<>();
        for (Iterator<String> i = all.keys(); i.hasNext(); ) used.add(all.optJSONObject(i.next()).optString(IMAGE));
        for (File f : fs) if (!used.contains(f.getName())) f.delete();
    }

    // ---- backup ----

    /** All settings, with the images themselves in place of their file names. */
    static JSONObject export(Context c) throws JSONException {
        JSONObject all = apps(c);
        for (Iterator<String> i = all.keys(); i.hasNext(); ) {
            JSONObject a = all.getJSONObject(i.next());
            if (!a.has(IMAGE)) continue;
            try { a.put(IMAGE, Base64.encodeToString(Files.readAllBytes(file(c, a.getString(IMAGE)).toPath()), Base64.NO_WRAP)); }
            catch (IOException e) { a.remove(IMAGE); } // the app shows its own icon then
        }
        return all;
    }
    /** Checks exported settings, then saves their images and returns the text for the pref. sweep clears the images if the pref is not saved after all. */
    static String checked(Context c, JSONObject all) throws JSONException, IOException {
        Map<JSONObject, byte[]> images = new HashMap<>();
        for (Iterator<String> i = all.keys(); i.hasNext(); ) {
            JSONObject a = all.getJSONObject(i.next());
            if (a.has(NAME)) {
                String n = a.getString(NAME).trim();
                if (n.isEmpty()) throw new JSONException("bad name");
                a.put(NAME, n.substring(0, Math.min(HomeStore.MAX_NAME, n.length())));
            }
            index(a, BORDER, IconRenderer.STYLES.length); index(a, Slash.ANGLE, Slash.ANGLES.length); index(a, Slash.SPARKS, Slash.AMOUNTS.length);
            for (String k : new String[] { GLOW, Slash.COLOR }) if (a.has(k)) a.put(k, a.getInt(k) | 0xFF000000);
            for (String k : new String[] { Slash.HAPTICS, Slash.SOUND }) if (a.has(k)) a.put(k, a.getBoolean(k));
            if (a.has(IMAGE)) {
                byte[] b = Base64.decode(a.getString(IMAGE), Base64.DEFAULT);
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(b, 0, b.length, o);
                if (o.outWidth != SIZE || o.outHeight != SIZE) throw new JSONException("bad image");
                images.put(a, b);
            }
        }
        for (Map.Entry<JSONObject, byte[]> e : images.entrySet()) e.getKey().put(IMAGE, save(c, e.getValue()));
        return all.toString();
    }
    private static void index(JSONObject a, String k, int n) throws JSONException {
        if (!a.has(k)) return;
        int v = a.getInt(k);
        if (v < 0 || v >= n) throw new JSONException("bad " + k);
        a.put(k, v);
    }
}
