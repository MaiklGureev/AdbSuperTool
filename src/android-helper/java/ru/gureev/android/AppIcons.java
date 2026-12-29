package ru.gureev.android;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.util.Base64;

import java.io.ByteArrayOutputStream;

public final class AppIcons {
    private static final int ICON_SIZE = 96;

    public static void main(String[] args) throws ReflectiveOperationException {
        // app_process starts without an application Context.
        if (Looper.getMainLooper() == null) Looper.prepareMainLooper();
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        Object thread = activityThread.getMethod("systemMain").invoke(null);
        Context context = (Context) activityThread.getMethod("getSystemContext").invoke(thread);
        PackageManager packages = context.getPackageManager();

        for (ApplicationInfo app : packages.getInstalledApplications(0)) {
            Bitmap bitmap = null;
            try {
                ApplicationInfo details = packages.getApplicationInfo(app.packageName, 0);
                // Prime package resources before loading adaptive icons through app_process.
                try {
                    packages.getDrawable(details.packageName, details.icon, details);
                } catch (Exception ignored) {
                    // Some packages expose an adaptive icon but no plain drawable resource.
                }
                Drawable icon = packages.getApplicationIcon(details);
                bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                icon.setBounds(0, 0, ICON_SIZE, ICON_SIZE);
                icon.draw(canvas);
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)) continue;
                String encoded = Base64.encodeToString(png.toByteArray(), Base64.NO_WRAP);
                System.out.println(app.packageName + "\t" + encoded);
            } catch (Exception ignored) {
                // A broken package icon must not prevent other applications from loading.
            } finally {
                if (bitmap != null) bitmap.recycle();
            }
        }
    }
}
