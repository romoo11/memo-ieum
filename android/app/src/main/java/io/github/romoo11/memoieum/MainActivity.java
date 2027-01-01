package io.github.romoo11.memoieum;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.FrameLayout;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity implements Board.Host {
    static final String ADD = "add";
    static volatile boolean visible;
    private Board board; private boolean ready, add;
    private ValueCallback<Uri[]> picking; private String saving;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        board = new Board(this, this);
        board.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (picking != null) picking.onReceiveValue(null);
                picking = cb;
                try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1); }
                catch (Exception e) { picking = null; return false; }
                return true;
            }
        });
        root.addView(board);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {                       // 상태 표시줄, 카메라 구멍, 키보드에 가리지 않게
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, in) -> {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom); return WindowInsets.CONSUMED;
            });
        }
        add = getIntent().getBooleanExtra(ADD, false);
        if (Board.tooOld()) askUpdate(); else board.loadUrl(Board.HOME);
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); add = i.getBooleanExtra(ADD, false); }
    @Override protected void onResume() {
        super.onResume(); visible = true; board.onResume();
        if (ready) { js("memoResume()"); focusAdd(); }
    }
    @Override protected void onPause() { visible = false; board.onPause(); super.onPause(); }
    @Override protected void onStop() { super.onStop(); WebJob.soon(this); }   // 방금 적은 내용이 다른 기기에도 가도록 마무리 동기화
    @Override protected void onDestroy() { board.destroy(); super.onDestroy(); }
    @Override public void onBackPressed() { board.evaluateJavascript("window.memoBack?.()", r -> { if (!"true".equals(r)) moveTaskToBack(true); }); }

    /** 오래된 휴대폰은 화면을 그리는 기본 부품부터 새로 받아야 합니다. */
    private void askUpdate() {
        new AlertDialog.Builder(this).setCancelable(false).setTitle("업데이트가 필요합니다")
            .setMessage("메모판을 열려면 Play 스토어에서 'Android System WebView'와 'Chrome'을 업데이트한 뒤 다시 열어 주세요.")
            .setPositiveButton("Play 스토어 열기", (d, w) -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.webview"))); } catch (Exception ignored) {} finish(); })
            .setNegativeButton("닫기", (d, w) -> finish()).show();
    }
    private void js(String code) { board.evaluateJavascript(code, null); }
    private void focusAdd() {
        if (!add) return; add = false; board.requestFocus(); js("memoAdd()");
        board.postDelayed(() -> getSystemService(InputMethodManager.class).showSoftInput(board, 0), 300);
    }
    @Override public void idle() { ready = true; if (visible) focusAdd(); }
    @Override public void gone() { recreate(); }
    @Override public void saveFile(String name, String text) {
        saving = text;
        try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, name), 2); }
        catch (Exception e) { js("memoSaved('fail')"); }
    }
    @Override protected void onActivityResult(int req, int res, Intent d) {
        Uri u = res == RESULT_OK && d != null ? d.getData() : null;
        if (req == 1 && picking != null) { picking.onReceiveValue(u == null ? null : new Uri[]{u}); picking = null; }
        if (req == 2) {
            String r = u == null ? "cancel" : "fail";
            if (u != null && saving != null) try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(saving.getBytes(StandardCharsets.UTF_8)); r = "ok"; } catch (Exception ignored) {}
            saving = null; js("memoSaved('" + r + "')");
        }
    }
}
