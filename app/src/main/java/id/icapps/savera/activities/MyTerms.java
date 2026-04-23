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

public class MyTerms extends Fragment {
    private static final Logger LOG = LoggerFactory.getLogger(MyTerms.class);
    private WebView webView;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.my_terms, container, false);

        ImageButton btnBack = view.findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(4);
            }
        });

        String html = "<html><head></head><body style='font-size:14px; color:black; padding: 0 20px 150px 20px;'>" +
                "<p>Welcome to Savera, a health monitoring application developed by PT Indexim Coalindo.</p>" +
                "<p>By using this application, you agree to comply with and be bound by the following terms and conditions. Please review these carefully.</p>" +
                "<p><strong>1. Acceptance of Terms</strong></p>" +
                "<p>By downloading, installing, and using Savera, you agree to be bound by these Terms and Conditions. If you do not agree, please discontinue the use of the application.</p>" +
                "<p><strong>2. Health Data Monitoring</strong></p>" +
                "<p>Savera is designed to monitor employee sleep patterns as a part of health and safety regulations for workers. The data collected will be used solely for assessing fitness for work and ensuring workplace safety.</p>" +
                "<p><strong>3. Data Collection and Privacy</strong></p>" +
                "<p>Savera collects and processes personal health data, including sleep patterns and other relevant health indicators. This data will be handled in accordance with applicable privacy laws and PT Indexim Coalindo's internal policies on data protection.</p>" +
                "<p>Your data will not be shared with third parties without your consent, except as required by law or for regulatory purposes.</p>" +
                "<p>The app uses encryption and secure data storage methods to protect personal information.</p>" +
                "<p><strong>4. Use of Data</strong></p>" +
                "<p>The information provided by Savera is intended to assist in determining whether an employee is fit to work based on sleep patterns and fatigue management. It should not replace professional medical advice, diagnosis, or treatment. Decisions regarding fitness for work are made by authorized personnel based on the data provided.</p>" +
                "<p><strong>5. Limitations of Liability</strong></p>" +
                "<p>While PT Indexim Coalindo strives to provide accurate and up-to-date information, Savera is provided \"as is\" without any warranties of any kind. PT Indexim Coalindo does not guarantee the accuracy, completeness, or reliability of the data collected by the app.</p>" +
                "<p>PT Indexim Coalindo will not be liable for any indirect, incidental, or consequential damages arising from the use of Savera.</p>" +
                "<p>Users are responsible for the appropriate use of the app and data collected.</p>" +
                "<p><strong>6. Modifications to the Application and Terms</strong></p>" +
                "<p>PT Indexim Coalindo reserves the right to modify or discontinue Savera, either temporarily or permanently, at any time without notice. Additionally, these Terms and Conditions may be updated periodically. Continued use of the app constitutes acceptance of any revised terms.</p>" +
                "<p><strong>7. Termination</strong></p>" +
                "<p>Failure to comply with these Terms and Conditions may result in the suspension or termination of access to the application.</p>" +
                "<p><strong>8. Governing Law</strong></p>" +
                "<p>These Terms and Conditions are governed by the laws of the Republic of Indonesia. Any disputes arising from the use of Savera will be resolved under the jurisdiction of Indonesian courts.</p>" +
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