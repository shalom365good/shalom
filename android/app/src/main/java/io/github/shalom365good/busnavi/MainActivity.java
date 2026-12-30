package io.github.shalom365good.busnavi;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

/**
 * 버스 초보 노선 내비 — 초경량 WebView 래퍼.
 * https://shalom365good.github.io/shalom/ 를 그대로 로드해 카카오맵 JS SDK 도메인 검증을 통과시킨다.
 */
public class MainActivity extends Activity {

    private static final String HOME_URL = "https://shalom365good.github.io/shalom/";
    private static final String HOME_HOST = "shalom365good.github.io";
    private static final int REQ_LOCATION = 1001;
    private static final int REQ_FILE = 1002;
    private static final long BACK_EXIT_WINDOW_MS = 2000L;

    private WebView webView;
    private View errorView;
    private long lastBackPress = 0L;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;
    private ValueCallback<Uri[]> filePathCallback;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private volatile boolean ttsKoreanOk = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        // 운전 중 화면이 꺼지지 않게 한다.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.setStatusBarColor(Color.parseColor("#0099B8"));
        window.setNavigationBarColor(Color.WHITE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            int flags = window.getDecorView().getSystemUiVisibility();
            window.getDecorView().setSystemUiVisibility(flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        errorView = findViewById(R.id.error_view);
        Button retryButton = findViewById(R.id.retry_button);

        retryButton.setOnClickListener(v -> {
            errorView.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            webView.loadUrl(HOME_URL);
        });

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setGeolocationEnabled(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(false);
        // 파일 선택(input type=file)으로 고른 사진은 content:// URI라서 WebView가 읽을 수 있어야 한다.
        settings.setAllowContentAccess(true);
        // 보이스팩 MP3·TTS 안내를 손가락 터치 없이도 바로 재생할 수 있게 한다.
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        // userAgentString 은 기본값을 그대로 둔다 (불필요한 접미사로 카카오맵 SDK가 막히지 않도록).

        webView.setBackgroundColor(Color.parseColor("#E8EEF3"));

        // 음성 안내: 웹앱이 window.AndroidTTS 로 휴대폰 기본 TTS(한국어)를 쓴다.
        initTts();
        webView.addJavascriptInterface(new TtsBridge(), "AndroidTTS");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
                String host = uri.getHost() == null ? "" : uri.getHost();
                if (("https".equals(scheme) || "http".equals(scheme)) && HOME_HOST.equalsIgnoreCase(host)) {
                    return false; // 같은 사이트는 WebView 안에서 그대로 연다.
                }
                // 카카오맵 등 외부 앱/브라우저 링크는 시스템으로 넘긴다.
                openExternally(uri);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (url != null && url.startsWith("https://" + HOME_HOST)) {
                    errorView.setVisibility(View.GONE);
                    webView.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    showError(getString(R.string.error_message));
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                if (hasLocationPermission()) {
                    callback.invoke(origin, true, false);
                    return;
                }
                pendingGeoOrigin = origin;
                pendingGeoCallback = callback;
                requestPermissions(new String[]{
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                }, REQ_LOCATION);
            }

            @Override
            public void onGeolocationPermissionsHidePrompt() {
                pendingGeoCallback = null;
                pendingGeoOrigin = null;
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                // 카메라·마이크 등은 이 앱에서 쓰지 않는다.
                request.deny();
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                // 버스 아이콘 '내 사진 올리기' 같은 <input type="file" accept="image/*"> 를 앱 안에서 바로 연다.
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    startActivityForResult(intent, REQ_FILE);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
            }
        });

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(HOME_URL);
        }
    }

    private void initTts() {
        try {
            tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    if (status == TextToSpeech.SUCCESS && tts != null) {
                        int r = tts.setLanguage(Locale.KOREAN);
                        ttsKoreanOk = (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED);
                        tts.setSpeechRate(1.05f);
                        ttsReady = true;
                    } else {
                        ttsReady = false;
                    }
                }
            });
        } catch (Exception e) {
            tts = null;
            ttsReady = false;
        }
    }

    /** 웹앱(index.html)이 쓰는 window.AndroidTTS 어댑터 — 휴대폰 기본 한국어 TTS. */
    private class TtsBridge {
        @JavascriptInterface
        public boolean isAvailable() {
            return ttsReady && ttsKoreanOk;
        }

        @JavascriptInterface
        public void speak(final String text) {
            speakWith(text, 1.0, 1.05);
        }

        /** 높낮이(pitch 0.5~2.0)·말 속도(rate 0.5~2.0)까지 받아 휴대폰 한국어 TTS로 읽는다. */
        @JavascriptInterface
        public void speakWith(final String text, final double pitch, final double rate) {
            if (text == null || text.trim().isEmpty()) {
                return;
            }
            final float p = clampVoice(pitch, 1.0f);
            final float r = clampVoice(rate, 1.05f);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (tts != null && ttsReady) {
                        try {
                            tts.setPitch(p);
                            tts.setSpeechRate(r);
                            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "busnavi-" + SystemClock.uptimeMillis());
                        } catch (Exception e) { }
                    }
                }
            });
        }

        @JavascriptInterface
        public void stop() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (tts != null && ttsReady) {
                        try { tts.stop(); } catch (Exception e) { }
                    }
                }
            });
        }
    }

    private static float clampVoice(double v, float fallback) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return fallback;
        float f = (float) v;
        if (f < 0.5f) f = 0.5f;
        if (f > 2.0f) f = 2.0f;
        return f;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE) {
            if (filePathCallback != null) {
                Uri[] result = null;
                if (resultCode == RESULT_OK && data != null) {
                    if (data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                        int n = data.getClipData().getItemCount();
                        result = new Uri[n];
                        for (int i = 0; i < n; i++) {
                            result[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    } else if (data.getData() != null) {
                        result = new Uri[]{ data.getData() };
                    }
                }
                filePathCallback.onReceiveValue(result);
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_LOCATION) {
            return;
        }
        boolean granted = false;
        for (int result : grantResults) {
            if (result == PackageManager.PERMISSION_GRANTED) {
                granted = true;
                break;
            }
        }
        if (pendingGeoCallback != null) {
            pendingGeoCallback.invoke(pendingGeoOrigin, granted, false);
            pendingGeoCallback = null;
            pendingGeoOrigin = null;
        }
        if (!granted) {
            Toast.makeText(this, R.string.location_denied, Toast.LENGTH_LONG).show();
        }
    }

    private void openExternally(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show();
        }
    }

    private void showError(String message) {
        TextView msg = findViewById(R.id.error_message);
        msg.setText(message);
        errorView.setVisibility(View.VISIBLE);
        webView.setVisibility(View.INVISIBLE);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) {
            webView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            try { tts.stop(); } catch (Exception e) { }
            try { tts.shutdown(); } catch (Exception e) { }
            tts = null;
            ttsReady = false;
        }
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (now - lastBackPress <= BACK_EXIT_WINDOW_MS) {
            super.onBackPressed();
            return;
        }
        lastBackPress = now;
        Toast.makeText(this, R.string.back_exit_hint, Toast.LENGTH_SHORT).show();
    }
}
