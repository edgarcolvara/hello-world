package com.Cmoar.CmoarVirtualCinemaPro;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.Display;
import android.view.Surface;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class MainActivity extends Activity implements SensorEventListener {
    private static final int PICK_VIDEO = 701;
    private static final int PICK_OBB = 702;
    private static final String VIDEO_ENTRY = "assets/3dSBS.mp4";
    private WebView webView;
    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private ValueCallback<Uri[]> videoChooserCallback;
    private boolean vrMode = false;
    private long lastSensorPush = 0;
    private File importedVideo;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        importedVideo = new File(getFilesDir(), "cmoar-3dSBS.mp4");

        FrameLayout root = new FrameLayout(this);
        webView = new WebView(this);
        root.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(false);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setBackgroundColor(0xFF090B13);
        webView.addJavascriptInterface(new NativeBridge(), "CmoarNative");
        webView.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                if (importedVideo.exists() && importedVideo.length() > 0) sendVideoToPage();
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (videoChooserCallback != null) videoChooserCallback.onReceiveValue(null);
                videoChooserCallback = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("video/*");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try { startActivityForResult(i, PICK_VIDEO); return true; }
                catch (Exception e) { videoChooserCallback = null; return false; }
            }
        });

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        if (rotationSensor == null) rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);

        // Automatically use the expansion file if the user copied it to Android/obb/<package>/.
        tryLoadInstalledObb();
        webView.loadUrl("file:///android_asset/index.html");
    }

    private void tryLoadInstalledObb() {
        File dir = getObbDir();
        if (dir == null || !dir.isDirectory()) return;
        File expected = new File(dir, "main.38.com.Cmoar.CmoarVirtualCinemaPro.obb");
        File old = new File(dir, "main.37.com.Cmoar.CmoarVirtualCinemaPro.obb");
        try {
            if (expected.isFile()) extractVideo(expected, 0);
            else if (old.isFile()) extractVideo(old, 0);
            else {
                File[] files = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".obb"));
                if (files != null) for (File f : files) if (extractVideo(f, 0)) break;
            }
        } catch (Exception ignored) { }
    }

    private boolean extractVideo(File archive, int depth) throws Exception {
        if (depth > 2 || archive == null || !archive.isFile()) return false;
        try (ZipFile zip = new ZipFile(archive)) {
            ZipEntry media = zip.getEntry(VIDEO_ENTRY);
            if (media == null) {
                var entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    if (e.getName().endsWith("/3dSBS.mp4") || e.getName().equals("3dSBS.mp4")) {
                        media = e; break;
                    }
                }
            }
            if (media != null) {
                File temp = new File(getFilesDir(), "cmoar-3dSBS.tmp");
                try (InputStream in = zip.getInputStream(media); FileOutputStream out = new FileOutputStream(temp)) {
                    copy(in, out);
                }
                if (temp.length() < 1024 * 1024) { temp.delete(); return false; }
                if (importedVideo.exists()) importedVideo.delete();
                if (!temp.renameTo(importedVideo)) {
                    copyFile(temp, importedVideo); temp.delete();
                }
                return true;
            }
            ZipEntry nested = null;
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (!e.isDirectory() && e.getName().toLowerCase().endsWith(".obb")) { nested = e; break; }
            }
            if (nested != null) {
                File nestedFile = new File(getCacheDir(), "nested-cmoar.obb");
                try (InputStream in = zip.getInputStream(nested); FileOutputStream out = new FileOutputStream(nestedFile)) {
                    copy(in, out);
                }
                boolean ok = extractVideo(nestedFile, depth + 1);
                nestedFile.delete();
                return ok;
            }
        }
        return false;
    }

    private void copyFile(File src, File dst) throws Exception {
        try (InputStream in = new java.io.FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            copy(in, out);
        }
    }

    private void copy(InputStream in, FileOutputStream out) throws Exception {
        byte[] buffer = new byte[64 * 1024];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        out.flush();
    }

    private void sendVideoToPage() {
        if (webView == null || importedVideo == null || !importedVideo.exists()) return;
        String uri = Uri.fromFile(importedVideo).toString();
        String js = "window.loadObbVideo && window.loadObbVideo(" + JSONObject.quote(uri) + ")";
        webView.evaluateJavascript(js, null);
    }

    private void startObbPicker() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, PICK_OBB);
    }

    private void importObb(Uri uri) {
        new Thread(() -> {
            File picked = new File(getCacheDir(), "cmoar-import.bin");
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(picked)) {
                if (in == null) throw new IllegalStateException("Não foi possível abrir o ficheiro.");
                copy(in, out);
            } catch (Exception e) {
                picked.delete();
                showImportError("Falha ao copiar o ficheiro selecionado.");
                return;
            }
            try {
                boolean ok = extractVideo(picked, 0);
                picked.delete();
                if (!ok) throw new IllegalStateException("Não encontrei assets/3dSBS.mp4 no OBB/ZIP.");
                runOnUiThread(this::sendVideoToPage);
            } catch (Exception e) {
                picked.delete();
                showImportError(e.getMessage() == null ? "OBB inválido." : e.getMessage());
            }
        }).start();
    }

    private void showImportError(String message) {
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(
                "window.showNativeMessage && window.showNativeMessage(" + JSONObject.quote(message) + ")", null);
        });
    }

    private void setImmersiveUi(boolean enabled) {
        if (enabled) getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void setVrMode(boolean enabled) {
        vrMode = enabled;
        if (enabled) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            setImmersiveUi(true);
            if (rotationSensor != null) sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME);
        } else {
            if (sensorManager != null) sensorManager.unregisterListener(this);
            setImmersiveUi(false);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (vrMode && rotationSensor != null) sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME);
        if (webView != null) webView.onResume();
    }

    @Override protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (webView != null) { webView.removeJavascriptInterface("CmoarNative"); webView.destroy(); webView = null; }
        super.onDestroy();
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (!vrMode || webView == null || rotationSensor == null || event.sensor.getType() != rotationSensor.getType()) return;
        long now = System.currentTimeMillis();
        if (now - lastSensorPush < 25) return;
        lastSensorPush = now;
        float[] matrix = new float[9], remapped = new float[9], angles = new float[3];
        SensorManager.getRotationMatrixFromVector(matrix, event.values);
        Display display = getWindowManager().getDefaultDisplay();
        int rotation = display.getRotation();
        boolean ok;
        switch (rotation) {
            case Surface.ROTATION_90:
                ok = SensorManager.remapCoordinateSystem(matrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remapped); break;
            case Surface.ROTATION_180:
                ok = SensorManager.remapCoordinateSystem(matrix, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, remapped); break;
            case Surface.ROTATION_270:
                ok = SensorManager.remapCoordinateSystem(matrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remapped); break;
            default:
                ok = SensorManager.remapCoordinateSystem(matrix, SensorManager.AXIS_X, SensorManager.AXIS_Y, remapped); break;
        }
        SensorManager.getOrientation(ok ? remapped : matrix, angles);
        final double yaw = Math.toDegrees(angles[0]), pitch = Math.toDegrees(angles[1]), roll = Math.toDegrees(angles[2]);
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(
                "window.setNativeOrientation && window.setNativeOrientation(" + yaw + "," + pitch + "," + roll + ")", null);
        });
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_VIDEO && videoChooserCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) result = new Uri[]{data.getData()};
            videoChooserCallback.onReceiveValue(result);
            videoChooserCallback = null;
        } else if (requestCode == PICK_OBB && resultCode == RESULT_OK && data != null && data.getData() != null) {
            importObb(data.getData());
        }
    }

    @Override public void onBackPressed() {
        if (vrMode) {
            if (webView != null) webView.evaluateJavascript("window.exitVr && window.exitVr()", null);
            setVrMode(false);
        } else super.onBackPressed();
    }

    private class NativeBridge {
        @JavascriptInterface public void setVrMode(boolean enabled) {
            runOnUiThread(() -> MainActivity.this.setVrMode(enabled));
        }
        @JavascriptInterface public void importObb() {
            runOnUiThread(() -> startObbPicker());
        }
        @JavascriptInterface public void vibrate() {
            runOnUiThread(() -> {
                try {
                    android.os.Vibrator v = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
                    if (v != null && v.hasVibrator()) v.vibrate(25);
                } catch (Exception ignored) { }
            });
        }
    }
}
