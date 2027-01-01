package com.mediamis.messenger;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.util.Log;
import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQUEST_MEDIA = 701;
    private static final int REQUEST_FILE = 702;
    private static final int REQUEST_NOTIFICATIONS = 703;
    private WebView webView;
    private PermissionRequest pendingWebPermission;
    private ValueCallback<Uri[]> fileCallback;
    private String pendingCallId = "";
    private String pendingToken = "";

    private Uri appUri() { return Uri.parse(BuildConfig.APP_URL); }
    private String appHost() { return appUri().getHost(); }

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(16, 26, 60));
        getWindow().setNavigationBarColor(Color.rgb(16, 26, 60));
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        String incoming = getIntent().getStringExtra("call_id");
        pendingCallId = incoming == null ? "" : incoming;
        setupWebView();
        requestNotificationPermission();
        checkFullScreenPermission();
        fetchFcmToken();
    }

    private void setupWebView() {
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(8, 15, 39));
        setContentView(webView);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        android.webkit.CookieManager.getInstance().setAcceptCookie(true);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false);
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("https".equalsIgnoreCase(uri.getScheme()) && appHost().equalsIgnoreCase(uri.getHost())) return false;
                if ("https".equalsIgnoreCase(uri.getScheme())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                    catch (Exception error) { Log.w("MediaMIS", "Unable to open external URL", error); }
                }
                return true;
            }
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pushTokenToPage();
                if (!pendingCallId.isEmpty()) openCallInWeb(pendingCallId);
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(() -> handleWebPermission(request));
            }
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/jpeg", "image/png", "image/webp", "image/gif"});
                try { startActivityForResult(intent, REQUEST_FILE); return true; }
                catch (Exception error) {
                    fileCallback = null;
                    Toast.makeText(MainActivity.this, "Не удалось открыть галерею", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true);
        webView.loadUrl(BuildConfig.APP_URL);
    }

    private void handleWebPermission(PermissionRequest request) {
        if (request == null) return;
        Uri origin = request.getOrigin();
        if (origin == null || !"https".equalsIgnoreCase(origin.getScheme()) || !appHost().equalsIgnoreCase(origin.getHost())) {
            request.deny();
            return;
        }
        List<String> needed = new ArrayList<>();
        for (String resource : request.getResources()) {
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) needed.add(Manifest.permission.RECORD_AUDIO);
            else if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) needed.add(Manifest.permission.CAMERA);
            else { request.deny(); return; }
        }
        List<String> missing = new ArrayList<>();
        for (String permission : needed) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) missing.add(permission);
        }
        if (missing.isEmpty()) { request.grant(request.getResources()); return; }
        pendingWebPermission = request;
        ActivityCompat.requestPermissions(this, missing.toArray(new String[0]), REQUEST_MEDIA);
    }

    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_MEDIA && pendingWebPermission != null) {
            boolean all = true;
            for (int result : grantResults) if (result != PackageManager.PERMISSION_GRANTED) all = false;
            if (all) pendingWebPermission.grant(pendingWebPermission.getResources());
            else pendingWebPermission.deny();
            pendingWebPermission = null;
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_FILE && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) result = new Uri[]{data.getData()};
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    private void checkFullScreenPermission() {
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            boolean asked = getSharedPreferences("mm_push", MODE_PRIVATE).getBoolean("asked_full_screen", false);
            if (manager != null && !manager.canUseFullScreenIntent() && !asked) {
                getSharedPreferences("mm_push", MODE_PRIVATE).edit().putBoolean("asked_full_screen", true).apply();
                try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName()))); }
                catch (Exception error) { Log.w("MediaMIS", "Unable to open full-screen notification settings", error); }
            }
        }
    }

    private void fetchFcmToken() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            Log.i("MediaMIS", "Firebase is not configured; native push stays disabled until google-services.json is added.");
            return;
        }
        try {
            FirebaseMessaging.getInstance().getToken()
                .addOnSuccessListener(token -> {
                    pendingToken = token;
                    getSharedPreferences("mm_push", MODE_PRIVATE).edit().putString("token", token).apply();
                    pushTokenToPage();
                })
                .addOnFailureListener(error -> Log.w("MediaMIS", "Unable to obtain FCM token", error));
        } catch (RuntimeException error) {
            Log.w("MediaMIS", "Firebase Messaging is not available", error);
        }
    }

    private void pushTokenToPage() {
        if (webView == null) return;
        String token = pendingToken;
        if (token.isEmpty()) token = getSharedPreferences("mm_push", MODE_PRIVATE).getString("token", "");
        if (token.isEmpty()) return;
        String escaped = org.json.JSONObject.quote(token);
        webView.post(() -> webView.evaluateJavascript("window.MMMobile?.registerNativePush(" + escaped + ")", null));
    }

    private void openCallInWeb(String callId) {
        if (webView == null || !callId.matches("[a-f0-9]{32}")) return;
        pendingCallId = "";
        webView.post(() -> webView.evaluateJavascript(
            "(()=>{const u=new URL('calls.php',location.href);u.searchParams.set('call'," +
                org.json.JSONObject.quote(callId) + ");location.href=u.href;})()", null));
    }

    public static void onNewFcmToken(Context context, String token) {
        context.getSharedPreferences("mm_push", MODE_PRIVATE).edit().putString("token", token).apply();
        if (MainActivityHolder.instance != null) {
            MainActivityHolder.instance.runOnUiThread(() -> {
                if (MainActivityHolder.instance != null) {
                    MainActivityHolder.instance.pendingToken = token;
                    MainActivityHolder.instance.pushTokenToPage();
                }
            });
        }
    }
    private static final class MainActivityHolder { static MainActivity instance; }

    @Override protected void onStart() { super.onStart(); MainActivityHolder.instance = this; }
    @Override protected void onStop() {
        if (MainActivityHolder.instance == this) MainActivityHolder.instance = null;
        super.onStop();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String call = intent.getStringExtra("call_id");
        if (call != null && call.matches("[a-f0-9]{32}")) {
            pendingCallId = call;
            if (webView != null) openCallInWeb(call);
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}
