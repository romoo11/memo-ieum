package io.github.romoo11.memoieum;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.webkit.*;
import org.json.JSONArray;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/** index.html을 여는 투명한 웹 화면. 앱 화면과 뒤에서 도는 작업(WebJob)이 함께 씁니다. */
@SuppressLint({"SetJavaScriptEnabled", "ViewConstructor"})
final class Board extends WebView {
    interface Host { default void idle() {} default void saveFile(String name, String text) {} default void gone() {} }
    static final String HOME = "https://appassets.androidplatform.net/index.html"; // 실제 서버가 아니라 앱 안의 파일로 연결되는 예약 주소

    static boolean tooOld() {
        try { return Integer.parseInt(WebView.getCurrentWebViewPackage().versionName.split("\\.")[0]) < 93; } catch (Exception e) { return false; }
    }

    Board(Context c, Host host) {
        super(c);
        setBackgroundColor(Color.TRANSPARENT);
        WebSettings s = getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setTextZoom(100);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setMediaPlaybackRequiresUserGesture(false);
        addJavascriptInterface(new Bridge(c.getApplicationContext(), host), "memoAndroid");
        setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (!"appassets.androidplatform.net".equals(r.getUrl().getHost())) return null;
                try { if ("/index.html".equals(r.getUrl().getPath())) return new WebResourceResponse("text/html", "utf-8", c.getAssets().open("index.html")); } catch (IOException ignored) {}
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; } // 메모판 밖으로 나가지 않음
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { host.gone(); return true; }
        });
    }

    private static final class Bridge {
        final Context c; final Host host; final Handler ui = new Handler(Looper.getMainLooper());
        Bridge(Context c, Host host) { this.c = c; this.host = host; }
        @JavascriptInterface public void mirror(String json) { if (Shared.setState(c, json)) Widget.refresh(c); }
        @JavascriptInterface public String pending() { return new JSONArray(Shared.pending(c)).toString(); }
        @JavascriptInterface public void settled(String ids) { Shared.settled(c, ids); }
        @JavascriptInterface public void idle() { ui.post(host::idle); }
        @JavascriptInterface public boolean addWidget() { return Widget.pin(c); }
        @JavascriptInterface public void copy(String text) { ui.post(() -> c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("memo", text))); }
        @JavascriptInterface public void saveFile(String name, String text) { ui.post(() -> host.saveFile(name, text)); }
    }
}
