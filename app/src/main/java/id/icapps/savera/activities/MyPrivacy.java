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

public class MyPrivacy extends Fragment {
    private static final Logger LOG = LoggerFactory.getLogger(MyPrivacy.class);
    private WebView webView;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.my_privacy, container, false);

        ImageButton btnBack = view.findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(4);
            }
        });

        String html = "<html><head></head><body style='font-size:14px; color:black; padding: 0 20px 150px 20px;'>" +
                "<p>At Savera, developed by PT Indexim Coalindo, we prioritize the privacy of our users. This Privacy Policy outlines how we collect, use, and protect your personal information when you use our application.</p>" +
                "<p><strong>1. Information We Collect</strong></p>" +
                "<p>Savera collects personal health information to monitor employee sleep patterns and assess their fitness for work. The types of data collected include, but are not limited to:</p>" +
                "<ul type=\"circle\">" +
                "<li>Sleep hours</li>" +
                "<li>Health indicators related to fatigue and fitness for duty</li>" +
                "<li>Other necessary health-related data to ensure safety and well-being</li>" +
                "</ul>" +
                "<p><strong>2. How We Use Your Information</strong></p>" +
                "<p>The data collected by Savera is used for the following purposes:</p>" +
                "<ul type=\"circle\">" +
                "<li>To monitor workers' fitness for work based on sleep and health data.</li>" +
                "<li>To improve workplace safety by preventing fatigue-related incidents.</li>" +
                "<li>To comply with internal health and safety regulations of PT Indexim Coalindo.</li>" +
                "</ul>" +
                "<p>The data will only be used by authorized personnel to make decisions about fitness for work and will not be shared outside of this context unless required by law.</p>" +
                "<p><strong>3. Data Security</strong></p>" +
                "<p>We implement a variety of security measures to maintain the safety of your personal information:</p>" +
                "<ul type=\"circle\">" +
                "<li>All health data is encrypted and stored securely.</li>" +
                "<li>Access to data is restricted to authorized personnel only.</li>" +
                "<li>We regularly review and update our security practices to ensure data remains protected.</li>" +
                "</ul>" +
                "<p>Despite these efforts, no security system is impenetrable. We strive to protect your data but cannot guarantee absolute security.</p>" +
                "<p><strong>4. Sharing of Information</strong></p>" +
                "<p>We do not share your personal health data with third parties except under the following circumstances:</p>" +
                "<ul type=\"circle\">" +
                "<li>If required by law or regulatory authorities.</li>" +
                "<li>To comply with legal obligations or court orders.</li>" +
                "<li>With your explicit consent for specific purposes.</li>" +
                "</ul>" +
                "<p>We will never sell or lease your data to third parties.</p>" +
                "<p><strong>5. Data Retention</strong></p>" +
                "<p>Your data will be retained for as long as necessary to fulfill the purposes outlined in this Privacy Policy. After that period, data will be deleted or anonymized, unless retention is required by law.</p>" +
                "<p><strong>6. Your Rights</strong></p>" +
                "<p>As a user of Savera, you have the following rights concerning your personal data:</p>" +
                "<ul type=\"circle\">" +
                "<li>Access: You have the right to request access to your data at any time.</li>" +
                "<li>Correction: If you believe your data is incorrect, you can request it to be updated or corrected.</li>" +
                "<li>Deletion: You may request the deletion of your personal data, subject to legal and regulatory obligations.</li>" +
                "</ul>" +
                "<p><strong>7. Changes to This Privacy Policy</strong></p>" +
                "<p>PT Indexim Coalindo reserves the right to update or modify this Privacy Policy at any time. We will notify users of significant changes through the application or via other communication methods. Continued use of the app constitutes acceptance of these changes.</p>" +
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