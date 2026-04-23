package id.icapps.savera.activities;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.ImageButton;

import androidx.fragment.app.Fragment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import id.icapps.savera.R;

public class MyAbout extends Fragment {
    private static final Logger LOG = LoggerFactory.getLogger(MyAbout.class);
    private WebView webView;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.my_about, container, false);

        ImageButton btnBack = view.findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(4);
            }
        });

        String html = "<html><head></head><body style='font-size:14px; color:black; padding: 0 20px 150px 20px;'>" +
                "<p>Savera is a health monitoring application developed by PT Indexim Coalindo to ensure the well-being of employees by tracking their sleep patterns.</p>" +
                "<p>It focuses on monitoring workers sleep hours to assess their fitness for work, addressing the critical issue of fatigue in the workplace.</p>" +
                "<p>Adequate rest is essential in determining whether an employee is fit for duty, particularly in industries where fatigue can lead to safety hazards and reduced performance.</p>" +
                "<p>With Savera, companies can:</p>" +
                "<ul type=\"circle\">" +
                "<li>Monitor employee sleep patterns in real-time.</li>" +
                "<li>Use sleep data as a key indicator of worker readiness.</li>" +
                "<li>Prevent fatigue-related incidents by ensuring only well-rested employees are permitted to work.</li>" +
                "</ul>" +
                "<p>By integrating health data into daily assessments, Savera helps create a safer, more productive work environment.</p>" +
                "<p>This tool is part of PT Indexim Coalindo's commitment to promoting employee safety and performance.</p>" +
                "</body></html>";
        webView = view.findViewById(R.id.webView);
        webView.setBackgroundColor(Color.parseColor("#F2F2F2"));
        webView.loadData(html, "text/html", "utf-8");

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
}