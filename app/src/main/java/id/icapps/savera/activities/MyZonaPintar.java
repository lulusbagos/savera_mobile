package id.icapps.savera.activities;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.net.http.SslError;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.SslErrorHandler;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageButton;
import android.widget.ProgressBar;

import androidx.fragment.app.Fragment;

import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import id.icapps.savera.LocalStorage;
import id.icapps.savera.R;

public class MyZonaPintar extends Fragment {
    private static final Logger LOG = LoggerFactory.getLogger(MyZonaPintar.class);
    private WebView webView;
    private ProgressBar progress;
    private LocalStorage localStorage;
    private int companyId;
    private int employeeId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.my_zonapintar, container, false);

        webView = view.findViewById(R.id.webView);
        progress = view.findViewById(R.id.progress);

        localStorage = new LocalStorage(view.getContext());
        if (!localStorage.getEmployee().isEmpty() && !localStorage.getEmployee().isBlank()) {
            try {
                JSONObject jsonEmployee = new JSONObject(localStorage.getEmployee());
                if (jsonEmployee.has("id") && !jsonEmployee.getString("id").equals("null")) {
                    companyId = jsonEmployee.getInt("company_id");
                    employeeId = jsonEmployee.getInt("id");
                }
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        }

        ImageButton btnBack = view.findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(0);
            }
        });

        String url = getString(R.string.base_url).replace("/api", "/app/article/") + companyId + "/" + employeeId;

        ImageButton btnReload = view.findViewById(R.id.btnReload);
        btnReload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                webView.loadUrl(url);
            }
        });

        startWebView(url);

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (webView != null) return;
    }

    @Override
    public void onDestroy() {
        webView.destroy();
        webView = null;
        super.onDestroy();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void startWebView(String url) {
        progress.setVisibility(View.VISIBLE);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                view.loadUrl(url);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (progress.isShown()) {
                    progress.setVisibility(View.GONE);
                }
            }

            @SuppressLint("WebViewClientOnReceivedSslError")
            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.proceed();
            }
        });
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        webView.setBackgroundColor(Color.parseColor("#F2F2F2"));
        webView.loadUrl(url);
    }
}