package ru.gureev.android;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Looper;
import android.util.Base64;

import java.nio.charset.StandardCharsets;

public final class AppLabels {
    public static void main(String[] args) throws ReflectiveOperationException {
        // app_process starts without an application Context.
        if (Looper.getMainLooper() == null) Looper.prepareMainLooper();
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        Object thread = activityThread.getMethod("systemMain").invoke(null);
        Context context = (Context) activityThread.getMethod("getSystemContext").invoke(thread);
        PackageManager packages = context.getPackageManager();

        for (ApplicationInfo app : packages.getInstalledApplications(0)) {
            if (app.labelRes == 0 && app.nonLocalizedLabel == null) continue;
            String label = packages.getApplicationLabel(app).toString().trim();
            if (label.isEmpty() || label.equals(app.packageName)) continue;
            String encoded = Base64.encodeToString(label.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
            System.out.println(app.packageName + "\t" + encoded);
        }
    }
}
