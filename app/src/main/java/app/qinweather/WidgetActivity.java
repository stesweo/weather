package app.qinweather;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** The aqi.in widget exactly as aqi.in serves it, for comparing its reading. */
public class WidgetActivity extends Activity {
    static final String WIDGET = "https://www.aqi.in/widget/6c61d470ca6e386dcb0a";
    /** Another aqi.in page to show in place of the widget. */
    static final String URL = "url";
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.setWebViewClient(new WebViewClient());
        setContentView(web);
        web.requestFocus();
        String page = getIntent().getStringExtra(URL);
        if (page != null) web.getSettings().setDomStorageEnabled(true);
        web.loadUrl(page != null ? page : WIDGET);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        web.destroy();
    }
}
