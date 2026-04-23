package id.icapps.savera.activities;

import static id.icapps.savera.model.DailyTotals.getTotalsSleepForActivityAmounts;
import static id.icapps.savera.util.GB.toast;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.denzcoskun.imageslider.ImageSlider;
import com.denzcoskun.imageslider.constants.ScaleTypes;
import com.denzcoskun.imageslider.models.SlideModel;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import id.icapps.savera.GBApplication;
import id.icapps.savera.Http;
import id.icapps.savera.LocalStorage;
import id.icapps.savera.R;
import id.icapps.savera.util.ApiUrl;
import id.icapps.savera.activities.charts.ActivityAnalysis;
import id.icapps.savera.activities.charts.SleepAnalysis;
import id.icapps.savera.activities.charts.StepAnalysis;
import id.icapps.savera.activities.dashboard.AbstractDashboardWidget;
import id.icapps.savera.database.DBHandler;
import id.icapps.savera.devices.DeviceCoordinator;
import id.icapps.savera.devices.SampleProvider;
import id.icapps.savera.devices.TimeSampleProvider;
import id.icapps.savera.entities.AbstractActivitySample;
import id.icapps.savera.entities.BaseActivitySummary;
import id.icapps.savera.entities.BaseActivitySummaryDao;
import id.icapps.savera.impl.GBDevice;
import id.icapps.savera.model.ActivityAmounts;
import id.icapps.savera.model.ActivityKind;
import id.icapps.savera.model.ActivitySample;
import id.icapps.savera.model.ActivitySession;
import id.icapps.savera.model.ActivityUser;
import id.icapps.savera.model.DailyTotals;
import id.icapps.savera.model.HeartRateSample;
import id.icapps.savera.model.Spo2Sample;
import id.icapps.savera.model.StressSample;
import id.icapps.savera.util.DateTimeUtils;
import id.icapps.savera.util.FileUtils;
import id.icapps.savera.util.ImageUtils;
import id.icapps.savera.util.PendingUploadQueue;
import id.icapps.savera.util.FormatUtils;
import id.icapps.savera.util.GB;
import id.icapps.savera.util.Prefs;

public class MyDashboard extends Fragment {
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final int MAX_NETWORK_ATTEMPTS = 3;
    private static final long RETRY_BACKOFF_BASE_MS = 750L;
    private static final int MAX_PENDING_UPLOADS_PER_FLUSH_LOCAL = 4;
    private static final int MAX_PENDING_UPLOADS_PER_FLUSH_PUBLIC = 2;
    private static final long PENDING_UPLOAD_FLUSH_JITTER_MS = 300L;
    private static final long PENDING_UPLOAD_GAP_MS_LOCAL = 350L;
    private static final long PENDING_UPLOAD_GAP_MS_PUBLIC = 1200L;
    private static final Logger LOG = LoggerFactory.getLogger(MyDashboard.class);
    private static Calendar now = GregorianCalendar.getInstance();
    private TextView textNama, textNik, textDepartemen, textMess, textInfo, textSteps, textDistance, textActive, textSleep, textSleepType, textHeartRate, textCalories, textMoving, textStanding, textBloodOxygen, textBloodPressure, textStress, textPAI, textWeight, textVOMax;
    private TextView textDate, textOperator, textDevice, textTime, textToday, textYesterday, textRest, arrowLeft, arrowRight;
    private TextView textNotificationBadge;
    private Button btnFit1Ya, btnFit2Ya, btnFit3Ya, btnFit1Tdk, btnFit2Tdk, btnFit3Tdk;
    private ImageView imageProfile, imageProfile_;
    private ImageButton btnSync, btnReload, btnIzin, btnP5m, btnZona, btnNotification;
    private String employeePhoto;
    private int employeeId, companyId, departmentId, shiftId, deviceId;
    private int isFit1, isFit2, isFit3;
    private final Map<String, AbstractDashboardWidget> widgetMap = new HashMap<>();
    private MyData myData1 = new MyData();
    private MyData myData2 = new MyData();
    private boolean isConfigChanged = false;
    private boolean mode_24h;
    private NestedScrollView scrollView;
    private ProgressBar loading;
    private CircularProgressIndicator loadingSleep;
    private final AtomicBoolean pendingUploadFlushRunning = new AtomicBoolean(false);
    private LocalStorage localStorage;

    private JSONArray jsonActivity = new JSONArray();
    private JSONArray jsonSleep = new JSONArray();
    private JSONArray jsonStress = new JSONArray();
    private JSONArray jsonSpo2 = new JSONArray();
    private JSONArray jsonHeartRateMax = new JSONArray();
    private JSONArray jsonHeartRateResting = new JSONArray();
    private JSONArray jsonHeartRateManual = new JSONArray();

    public static final String ACTION_CONFIG_CHANGE = "id.icapps.savera.activities.dashboardfragment.action.config_change";

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;
            switch (action) {
                case GBApplication.ACTION_NEW_DATA:
                    final GBDevice dev = intent.getParcelableExtra(GBDevice.EXTRA_DEVICE);
                    if (dev != null) {
                        if (myData1.showAllDevices || myData1.showDeviceList.contains(dev.getAddress())) {
                            refresh();
                        }
                    }
                    break;
                case ACTION_CONFIG_CHANGE:
                    isConfigChanged = true;
                    break;
            }
        }
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        super.onCreateView(inflater, container, savedInstanceState);
        View view = inflater.inflate(R.layout.my_dashboard, container, false);

        Prefs prefs = GBApplication.getPrefs();
        mode_24h = prefs.getBoolean("dashboard_widget_today_24h", true);

        textNama = view.findViewById(R.id.textNama);
        textNik = view.findViewById(R.id.textNik);
        textDepartemen = view.findViewById(R.id.textDepartemen);
        textMess = view.findViewById(R.id.textMess);
        textInfo = view.findViewById(R.id.textInfo);
        textSteps = view.findViewById(R.id.textSteps);
        textDistance = view.findViewById(R.id.textDistance);
        textActive = view.findViewById(R.id.textActive);
        textSleep = view.findViewById(R.id.textSleep);
        textSleepType = view.findViewById(R.id.textSleepType);
        textHeartRate = view.findViewById(R.id.textHeartRate);
        textCalories = view.findViewById(R.id.textCalories);
        textMoving = view.findViewById(R.id.textMoving);
        textStanding = view.findViewById(R.id.textStanding);
        textBloodOxygen = view.findViewById(R.id.textBloodOxygen);
        textBloodPressure = view.findViewById(R.id.textBloodPressure);
        textStress = view.findViewById(R.id.textStress);
        textPAI = view.findViewById(R.id.textPAI);
        textWeight = view.findViewById(R.id.textWeight);
        textVOMax = view.findViewById(R.id.textVOMax);

        textDate = view.findViewById(R.id.dashboard_date);
        textOperator = view.findViewById(R.id.textOperator);
        textDevice = view.findViewById(R.id.textDevice);
        textTime = view.findViewById(R.id.textTime);
        textToday = view.findViewById(R.id.textToday);
        textYesterday = view.findViewById(R.id.textYesterday);
        textRest = view.findViewById(R.id.textRest);
        textNotificationBadge = view.findViewById(R.id.textNotificationBadge);

        scrollView = view.findViewById(R.id.my_scroll);

        localStorage = new LocalStorage(view.getContext());
        if (!localStorage.getEmployee().isEmpty() && !localStorage.getEmployee().isBlank()) {
            try {
                JSONObject jsonEmployee = new JSONObject(localStorage.getEmployee());
                if (jsonEmployee.has("fullname") && !jsonEmployee.getString("fullname").equals("null")) {
                    textNama.setText(jsonEmployee.getString("fullname"));
                }
                if (jsonEmployee.has("code") && !jsonEmployee.getString("code").equals("null")) {
                    textNik.setText(jsonEmployee.getString("code"));
                }
                if (jsonEmployee.has("department_name") && !jsonEmployee.getString("department_name").equals("null")) {
                    textDepartemen.setText(jsonEmployee.getString("department_name"));
                }
                if (jsonEmployee.has("mess_name") && !jsonEmployee.getString("mess_name").equals("null")) {
                    textMess.setText(jsonEmployee.getString("mess_name"));
                }
                if (jsonEmployee.has("photo") && !jsonEmployee.getString("photo").equals("null")) {
                    employeePhoto = jsonEmployee.getString("photo");
                }
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        }
        if (!localStorage.getShift().isEmpty() && !localStorage.getShift().isBlank()) {
            try {
                JSONObject jsonShift = new JSONObject(localStorage.getShift());
                if (jsonShift.has("id") && !jsonShift.getString("id").equals("null")) {
                    shiftId = jsonShift.getInt("id");
                }
            } catch (JSONException e) {
                LOG.warn("Could not restore shift from local storage", e);
            }
        }

        imageProfile_ = view.findViewById(R.id.imageProfile_);
        imageProfile = view.findViewById(R.id.imageProfile);
        imageProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(4);
            }
        });

        showImage();

        assert getActivity() != null;
        now = ((HomeActivity) getActivity()).getDateNow();

        arrowLeft = view.findViewById(R.id.arrow_left);
        arrowLeft.setOnClickListener(v -> {
            now.add(Calendar.DAY_OF_MONTH, -1);
            refresh();
        });
        arrowRight = view.findViewById(R.id.arrow_right);
        arrowRight.setOnClickListener(v -> {
            Calendar today = GregorianCalendar.getInstance();
            if (!DateTimeUtils.isSameDay(today, now)) {
                now.add(Calendar.DAY_OF_MONTH, 1);
                refresh();
            }
        });

        loading = view.findViewById(R.id.progressbar);
        loading.setProgress(0);
        loading.setIndeterminate(true);
        loading.setVisibility(View.GONE);

        loadingSleep = view.findViewById(R.id.loadingSleep);
        loadingSleep.setProgress(0);

        btnFit1Ya = view.findViewById(R.id.btnFit1Ya);
        btnFit2Ya = view.findViewById(R.id.btnFit2Ya);
        btnFit3Ya = view.findViewById(R.id.btnFit3Ya);
        btnFit1Tdk = view.findViewById(R.id.btnFit1Tdk);
        btnFit2Tdk = view.findViewById(R.id.btnFit2Tdk);
        btnFit3Tdk = view.findViewById(R.id.btnFit3Tdk);

        btnFit1Ya.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        btnFit2Ya.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        btnFit3Ya.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        btnFit1Tdk.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        btnFit2Tdk.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        btnFit3Tdk.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));

        isFit1 = -1;
        isFit2 = -1;
        isFit3 = -1;

        btnFit1Ya.setOnClickListener(v -> {
            isFit1 = 1;
            btnFit1Ya.setBackgroundColor(getResources().getColor(R.color.chart_deep_sleep_light));
            btnFit1Tdk.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        });

        btnFit2Ya.setOnClickListener(v -> {
            isFit2 = 1;
            btnFit2Ya.setBackgroundColor(getResources().getColor(R.color.chart_deep_sleep_light));
            btnFit2Tdk.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        });

        btnFit3Ya.setOnClickListener(v -> {
            isFit3 = 1;
            btnFit3Ya.setBackgroundColor(getResources().getColor(R.color.chart_deep_sleep_light));
            btnFit3Tdk.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
        });

        btnFit1Tdk.setOnClickListener(v -> {
            isFit1 = 0;
            btnFit1Ya.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
            btnFit1Tdk.setBackgroundColor(getResources().getColor(R.color.chart_deep_sleep_light));
        });

        btnFit2Tdk.setOnClickListener(v -> {
            isFit2 = 0;
            btnFit2Ya.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
            btnFit2Tdk.setBackgroundColor(getResources().getColor(R.color.chart_deep_sleep_light));
        });

        btnFit3Tdk.setOnClickListener(v -> {
            isFit3 = 0;
            btnFit3Ya.setBackgroundColor(getResources().getColor(R.color.chart_stress_relaxed));
            btnFit3Tdk.setBackgroundColor(getResources().getColor(R.color.chart_deep_sleep_light));
        });

        btnIzin = view.findViewById(R.id.btnIzin);
        btnIzin.setOnClickListener(v -> {
            startActivity(new Intent(getActivity(), IzinActivity.class));
        });

        btnNotification = view.findViewById(R.id.btnNotification);
        btnNotification.setOnClickListener(v -> startActivity(new Intent(getActivity(), NotificationActivity.class)));

        btnP5m = view.findViewById(R.id.btnP5m);
        btnP5m.setOnClickListener(v -> {
            assert getActivity() != null;
            ((HomeActivity) getActivity()).changeViewPagerPostition(8);
        });

        btnZona = view.findViewById(R.id.btnZona);
        btnZona.setOnClickListener(v -> {
            assert getActivity() != null;
            ((HomeActivity) getActivity()).changeViewPagerPostition(9);
        });

        btnSync = view.findViewById(R.id.btnSync);
        btnSync.setOnClickListener(this::sendSummary);

        btnReload = view.findViewById(R.id.btnReload);
        btnReload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                take_share_screenshot(getActivity(), true);
            }
        });

        if (savedInstanceState != null && savedInstanceState.containsKey("dashboard_data") && myData1.isEmpty()) {
            myData1 = (MyData) savedInstanceState.getSerializable("dashboard_data");
        } else if (myData1.isEmpty()) {
            reloadPreferences();
        }

        IntentFilter filterLocal = new IntentFilter();
        filterLocal.addAction(GBDevice.ACTION_DEVICE_CHANGED);
        filterLocal.addAction(GBApplication.ACTION_NEW_DATA);
        filterLocal.addAction(ACTION_CONFIG_CHANGE);
        LocalBroadcastManager.getInstance(requireContext()).registerReceiver(mReceiver, filterLocal);

        getBanner(view);

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        flushPendingUploads();
        refreshNotificationBadge();
        if (isConfigChanged) {
            isConfigChanged = false;
            fullRefresh();
        } else if (myData1.isEmpty() || !widgetMap.containsKey("today")) {
            refresh();
        }
    }

    private void refreshNotificationBadge() {
        if (!isAdded()) {
            return;
        }

        String url = getString(R.string.base_url) + "/notifications";
        Context context = getContext();
        if (context == null) {
            return;
        }
        new Thread(() -> {
            Http http = new Http(context, url);
            http.setMethod("get");
            http.setToken(true);
            http.setBypassCache(true);
            http.send();

            Activity activity = getActivity();
            if (activity == null) {
                return;
            }

            activity.runOnUiThread(() -> {
                int code = http.getStatusCode() == null ? 0 : http.getStatusCode();
                if (code != 200) {
                    showNotificationBadge(0);
                    return;
                }

                try {
                    JSONObject response = new JSONObject(http.getResponse());
                    JSONObject meta = response.optJSONObject("meta");
                    int unreadCount = meta != null ? meta.optInt("unread_count", 0) : 0;
                    showNotificationBadge(unreadCount);
                } catch (JSONException e) {
                    showNotificationBadge(0);
                }
            });
        }).start();
    }

    private void showNotificationBadge(int unreadCount) {
        if (textNotificationBadge == null) {
            return;
        }

        if (unreadCount <= 0) {
            textNotificationBadge.setVisibility(View.GONE);
            return;
        }

        textNotificationBadge.setVisibility(View.VISIBLE);
        textNotificationBadge.setText(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
    }

    @Override
    public void onDestroy() {
        LocalBroadcastManager.getInstance(requireContext()).unregisterReceiver(mReceiver);
        super.onDestroy();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable("dashboard_data", myData1);
    }

    private void fullRefresh() {
        widgetMap.clear();
        refresh();
    }

    private void refresh() {
        now.set(Calendar.HOUR_OF_DAY, 23);
        now.set(Calendar.MINUTE, 59);
        now.set(Calendar.SECOND, 59);
        myData1.clear();
        myData2.clear();
        reloadPreferences();
        getDevice();
        assert getActivity() != null;
        ((HomeActivity) getActivity()).setDateNow(now);

        if (((HomeActivity) getActivity()).getScrollDown()) {
            ((HomeActivity) getActivity()).setScrollDown(false);
            scrollView.postDelayed(new Runnable() {
                @Override
                public void run() {
                    scrollView.fullScroll(View.FOCUS_DOWN);
                }
            }, 1000);
        }
    }

    private void reloadPreferences() {
        Prefs prefs = GBApplication.getPrefs();

        myData1.showAllDevices = prefs.getBoolean("dashboard_devices_all", true);
        myData1.showDeviceList = prefs.getStringSet("dashboard_devices_multiselect", new HashSet<>());
        myData1.hrIntervalSecs = prefs.getInt("dashboard_widget_today_hr_interval", 1) * 60;
        myData1.timeTo = (int) (now.getTimeInMillis() / 1000);
        myData1.timeFrom = DateTimeUtils.shiftDays(myData1.timeTo, -1);

        myData2.showAllDevices = myData1.showAllDevices;
        myData2.timeTo = myData1.timeTo - (24 * 3600);
        myData2.timeFrom = myData1.timeFrom - (24 * 3600);
    }

    @SuppressLint("SetTextI18n")
    private void draw() {
        Calendar today = GregorianCalendar.getInstance();
        int hour = today.get(Calendar.HOUR_OF_DAY);

        textDate.setText(new SimpleDateFormat("E, dd MMM yyyy", Locale.getDefault()).format(now.getTime()));
        if (DateTimeUtils.isSameDay(today, now)) {
            arrowRight.setAlpha(0.5f);
            // btnSync.setEnabled(true);
        } else {
            arrowRight.setAlpha(1);
            // btnSync.setEnabled(false);
        }

        final long totalActiveMinutes = myData1.getActiveMinutesTotal();
        final String valueActive = String.format(
                Locale.ROOT,
                "%d:%02d",
                (int) Math.floor(totalActiveMinutes / 60f),
                (int) (totalActiveMinutes % 60f)
        );
        textActive.setText(valueActive);

        final long totalSleepMinutes = myData1.getSleepMinutesTotal();
        final String valueSleep = String.format(
                Locale.ROOT,
                "%d:%02d",
                (int) Math.floor(totalSleepMinutes / 60f),
                (int) (totalSleepMinutes % 60f)
        );
        textSleep.setText(valueSleep);
        textSleepType.setText("Total Sleep\n(" + myData1.sleepType + ")");
        loadingSleep.setProgress((int) Math.floor(totalSleepMinutes / 60f));

        textSteps.setText(String.valueOf(myData1.getStepsTotal()));
        textDistance.setText(FormatUtils.getFormattedDistanceLabel(myData1.getDistanceTotal()));

        textHeartRate.setText(String.format("%s bpm", myData1.getHeartRate()));
        textCalories.setText(String.format("%s kcal", myData1.getCalories()));
        textMoving.setText("-");
        textStanding.setText("-");
        textBloodOxygen.setText(String.format("%s%%", myData1.getBloodOxygen()));
        textBloodPressure.setText("-");
        textStress.setText(String.valueOf(myData1.getStress()));
        textPAI.setText("-");
        textWeight.setText("-");
        textVOMax.setText("-");

        if ((int) Math.floor(totalSleepMinutes / 60f) >= 6) {
            textInfo.setText("Anda Boleh Bekerja");
            textInfo.setTextColor(getResources().getColor(R.color.hrv_status_balanced));
        } else if ((int) Math.floor(totalSleepMinutes / 60f) >= 5) {
            textInfo.setText("Anda boleh bekerja\nnamun dalam pengawasan");
            textInfo.setTextColor(getResources().getColor(R.color.chart_deep_sleep_light));
        } else {
            textInfo.setText("Anda Tidak Boleh Bekerja");
            textInfo.setTextColor(getResources().getColor(R.color.hrv_status_char_line_color));
        }

        final String tsFrom = new SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(new Date(myData1.sleepFrom * 1000L));
        final String tsTo = new SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(new Date(myData1.sleepTo * 1000L));
        textTime.setText(tsFrom + " - " + tsTo);

        final String sleepToday = String.format(
                Locale.ROOT,
                "%d jam, %02d menit",
                (int) Math.floor(myData1.sleepToday / 60f),
                (int) (myData1.sleepToday % 60f)
        );
        textToday.setText(sleepToday);

        final String sleepYesterday = String.format(
                Locale.ROOT,
                "%d jam, %02d menit",
                (int) Math.floor(myData1.sleepYesterday / 60f),
                (int) (myData1.sleepYesterday % 60f)
        );
        textYesterday.setText(sleepYesterday);

        final String sleepRest = String.format(
                Locale.ROOT,
                "%d jam, %02d menit",
                (int) Math.floor(myData1.sleepRest / 60f),
                (int) (myData1.sleepRest % 60f)
        );
        textRest.setText(sleepRest);
    }

    @SuppressLint("SetTextI18n")
    private void getDevice() {
        List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
        if (devices.toArray().length > 0) {
            textDevice.setText(": " + devices.get(0).getName());
            textOperator.setText(": -");

            employeeId = 0;
            companyId = 0;
            departmentId = 0;
            shiftId = 0;
            deviceId = 0;

            String url = getString(R.string.base_url) + "/device/" + devices.get(0).getAddress();

            new Thread(new Runnable() {
                @Override
                public void run() {
                    Http http = new Http(requireActivity(), url);
                    http.setMethod("get");
                    http.setToken(true);
                    http.setCacheTtlSeconds(900);
                    http.send();

                    Activity activity = getActivity();
                    if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                        activity.runOnUiThread(new Runnable() {
                            @SuppressLint("SetTextI18n")
                            @Override
                            public void run() {
                                Integer code = http.getStatusCode();
                                if (code == 200) {
                                    try {
                                        JSONObject response = new JSONObject(http.getResponse());
                                        deviceId = response.getInt("id");
                                        if (response.has("employee") && !response.get("employee").toString().equals("null")) {
                                            JSONObject jsonEmployee = new JSONObject(response.get("employee").toString());
                                            textOperator.setText(": " + jsonEmployee.getString("fullname"));
                                            textNama.setText(jsonEmployee.getString("fullname"));
                                            textNik.setText(jsonEmployee.getString("code"));
                                            textDepartemen.setText(jsonEmployee.getString("department_name"));
                                            textMess.setText(jsonEmployee.getString("mess_name"));
                                            employeeId = jsonEmployee.getInt("id");
                                            companyId = jsonEmployee.getInt("company_id");
                                            departmentId = jsonEmployee.getInt("department_id");
                                            employeePhoto = jsonEmployee.getString("photo");
                                            devices.get(0).setAlias(jsonEmployee.getString("fullname"));
                                            localStorage.setEmployee(response.get("employee").toString());

                                            showImage();
                                        }
                                        if (response.has("shift") && !response.get("shift").toString().equals("null")) {
                                            JSONObject jsonShift = response.optJSONObject("shift");
                                            if (jsonShift == null) {
                                                jsonShift = new JSONObject(response.get("shift").toString());
                                            }
                                            shiftId = jsonShift.getInt("id");
                                        }
                                        localStorage.markUserContextSynced();
                                        draw();
                                    } catch (JSONException e) {
                                        e.printStackTrace();
                                    }
                                } else if (code == 422 || code == 401 || code == 404) {
                                    try {
                                        JSONObject response = new JSONObject(http.getResponse());
                                        String msg = response.getString("message");
                                        toast(requireActivity(), msg, Toast.LENGTH_SHORT, GB.ERROR);
                                    } catch (JSONException e) {
                                        e.printStackTrace();
                                    }
                                } else {
                                    toast(requireActivity(), "Error get device registration auth key", Toast.LENGTH_SHORT, GB.ERROR);
                                    assert getActivity() != null;
                                    ((HomeActivity) getActivity()).changeViewPagerPostition(2);
                                }
                            }
                        });
                    }
                }
            }).start();
        } else {
            toast(requireActivity(), "Device not found", Toast.LENGTH_SHORT, GB.ERROR);
        }
    }

    private void getBanner(View view) {
        final ArrayList<SlideModel> imageList = new ArrayList<>();
        final ImageSlider bannerSlider = view.findViewById(R.id.bannerSlider);
        final RelativeLayout bannerLayout = view.findViewById(R.id.bannerLayout);

        String url = getString(R.string.base_url) + "/banner";

        new Thread(new Runnable() {
            @Override
            public void run() {
                Http http = new Http(requireActivity(), url);
                http.setMethod("get");
                http.setToken(true);
                http.setCacheTtlSeconds(3600);
                http.send();

                Activity activity = getActivity();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                    activity.runOnUiThread(new Runnable() {
                        @SuppressLint("SetTextI18n")
                        @Override
                        public void run() {
                            Integer code = http.getStatusCode();
                            if (code == 200) {
                                try {
                                    JSONArray response = new JSONArray(http.getResponse());
                                    if (response.length() > 0) {
                                        for (int i = 0; i < response.length(); i++) {
                                            imageList.add(new SlideModel(response.get(i).toString(), ScaleTypes.FIT));
                                        }
                                        bannerLayout.setVisibility(View.VISIBLE);
                                        bannerSlider.setImageList(imageList);
                                    }
                                } catch (JSONException e) {
                                    e.printStackTrace();
                                }
                            } else if (code == 422 || code == 401 || code == 404) {
                                try {
                                    JSONObject response = new JSONObject(http.getResponse());
                                    String msg = response.getString("message");
                                    toast(requireActivity(), msg, Toast.LENGTH_SHORT, GB.ERROR);
                                } catch (JSONException e) {
                                    e.printStackTrace();
                                }
                            } else {
                                toast(requireActivity(), "Error get banner", Toast.LENGTH_SHORT, GB.ERROR);
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void dataActivity(GBDevice device, int tsFrom, int tsTo) {
        jsonActivity = new JSONArray();
        jsonSleep = new JSONArray();
        jsonStress = new JSONArray();
        jsonSpo2 = new JSONArray();
        jsonHeartRateMax = new JSONArray();
        jsonHeartRateResting = new JSONArray();
        jsonHeartRateManual = new JSONArray();

        try (DBHandler db = GBApplication.acquireDB()) {
            final DeviceCoordinator coordinator = device.getDeviceCoordinator();

            // Returns the sample provider for the device being supported.
            final SampleProvider<? extends ActivitySample> getProvider = coordinator.getSampleProvider(device, db.getDaoSession());
            // final List<? extends ActivitySample> getActivity = getProvider.getActivitySamples(tsFrom, tsTo);
            final List<? extends ActivitySample> getActivity = getProvider.getAllActivitySamples(tsFrom, tsTo);

            for (ActivitySample row : getActivity) {
                ActivityKind kind = row.getProvider() != null ? row.getKind() : ActivityKind.NOT_MEASURED;
                int rawKind = row.getProvider() != null ? row.getRawKind() : ActivityKind.NOT_MEASURED.getCode();
                float intensity = row.getProvider() != null ? row.getIntensity() : ActivitySample.NOT_MEASURED;
                int rawIntensity = row.getProvider() != null ? row.getRawIntensity() : ActivitySample.NOT_MEASURED;

                String[] provider1 = row.getProvider().toString().split("\\.");
                String[] provider2 = provider1[provider1.length - 1].toString().split("@");

                JSONObject obj = new JSONObject();
                obj.put("timestamp", row.getTimestamp());
                obj.put("kind", kind);
                obj.put("rawKind", rawKind);
                obj.put("intensity", intensity);
                obj.put("rawIntensity", rawIntensity);
                obj.put("steps", row.getSteps());
                obj.put("distanceCm", row.getDistanceCm());
                obj.put("activeCalories", row.getActiveCalories());
                obj.put("heartRate", row.getHeartRate());
                obj.put("provider", provider2[0]);
                jsonActivity.put(obj);
            }

            if (coordinator.supportsSleepMeasurement()) {
                final SleepAnalysis sleepAnalysis = new SleepAnalysis();
                final List<SleepAnalysis.SleepSession> getSleepSession = sleepAnalysis.calculateSleepSessions(getActivity);

                for (SleepAnalysis.SleepSession row : getSleepSession) {
                    JSONObject obj = new JSONObject();
                    obj.put("sleepStart", row.getSleepStart().getTime() / 1000);
                    obj.put("sleepEnd", row.getSleepEnd().getTime() / 1000);
                    obj.put("lightSleepDuration", row.getLightSleepDuration());
                    obj.put("deepSleepDuration", row.getDeepSleepDuration());
                    obj.put("remSleepDuration", row.getRemSleepDuration());
                    obj.put("totalSleepDuration", (row.getLightSleepDuration() + row.getDeepSleepDuration() + row.getRemSleepDuration()));
                    obj.put("awakeSleepDuration", row.getAwakeSleepDuration());
                    jsonSleep.put(obj);
                }
            }
            if (coordinator.supportsStressMeasurement()) {
                // Returns the sample provider for stress data, for the device being supported.
                final TimeSampleProvider<? extends StressSample> getStressProvider = coordinator.getStressSampleProvider(device, db.getDaoSession());
                final List<? extends StressSample> getStress = getStressProvider.getAllSamples(tsFrom * 1000L, tsTo * 1000L);

                for (StressSample row : getStress) {
                    JSONObject obj = new JSONObject();
                    obj.put("timestamp", row.getTimestamp());
                    obj.put("type", row.getType());
                    obj.put("stress", row.getStress());
                    jsonStress.put(obj);
                }
            }
            if (coordinator.supportsSpo2(device)) {
                // Returns the sample provider for SpO2 data, for the device being supported.
                final TimeSampleProvider<? extends Spo2Sample> getSpo2Provider = coordinator.getSpo2SampleProvider(device, db.getDaoSession());
                final List<? extends Spo2Sample> getSpo2 = getSpo2Provider.getAllSamples(tsFrom * 1000L, tsTo * 1000L);

                for (Spo2Sample row : getSpo2) {
                    JSONObject obj = new JSONObject();
                    obj.put("timestamp", row.getTimestamp());
                    obj.put("type", row.getType());
                    obj.put("spo2", row.getSpo2());
                    jsonSpo2.put(obj);
                }
            }
            if (coordinator.supportsStepCounter()) {
                //
            }
            if (coordinator.supportsSpeedzones()) {
                //
            }
            if (coordinator.supportsRealtimeData()) {
                //
            }
            if (coordinator.supportsHeartRateStats()) {
                // Returns the sample provider for max HR data, for the device being supported.
                final TimeSampleProvider<? extends HeartRateSample> getHeartRateMaxProvider = coordinator.getHeartRateMaxSampleProvider(device, db.getDaoSession());
                final List<? extends HeartRateSample> getHeartRateMax = getHeartRateMaxProvider.getAllSamples(tsFrom * 1000L, tsTo * 1000L);

                for (HeartRateSample row : getHeartRateMax) {
                    JSONObject obj = new JSONObject();
                    obj.put("timestamp", row.getTimestamp());
                    obj.put("hr", row.getHeartRate());
                    jsonHeartRateMax.put(obj);
                }

                // Returns the sample provider for resting HR data, for the device being supported.
                final TimeSampleProvider<? extends HeartRateSample> getHeartRateRestingProvider = coordinator.getHeartRateRestingSampleProvider(device, db.getDaoSession());
                final List<? extends HeartRateSample> getHeartRateResting = getHeartRateRestingProvider.getAllSamples(tsFrom * 1000L, tsTo * 1000L);

                for (HeartRateSample row : getHeartRateResting) {
                    JSONObject obj = new JSONObject();
                    obj.put("timestamp", row.getTimestamp());
                    obj.put("hr", row.getHeartRate());
                    jsonHeartRateResting.put(obj);
                }

                // Returns the sample provider for manual HR data, for the device being supported.
                final TimeSampleProvider<? extends HeartRateSample> getHeartRateManualProvider = coordinator.getHeartRateManualSampleProvider(device, db.getDaoSession());
                final List<? extends HeartRateSample> getHeartRateManual = getHeartRateManualProvider.getAllSamples(tsFrom * 1000L, tsTo * 1000L);

                for (HeartRateSample row : getHeartRateManual) {
                    JSONObject obj = new JSONObject();
                    obj.put("timestamp", row.getTimestamp());
                    obj.put("hr", row.getHeartRate());
                    jsonHeartRateManual.put(obj);
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not calculate total distance: ", e);
        }
    }

    private void sendDetail(GBDevice device) {
        sendDetail(device, buildDetailPayload(device), false, true);
    }

    private void sendDetail(GBDevice device, String data, boolean fromQueue, boolean openTicketOnSuccess) {
        btnSync.setEnabled(false);
        loading.setVisibility(View.VISIBLE);

        String url = getString(R.string.base_url) + "/detail";
        Context context = getContext();
        if (context == null) {
            btnSync.setEnabled(true);
            loading.setVisibility(View.GONE);
            return;
        }
        new Thread(() -> {
            Http http = new Http(context, url);
            http.setMethod("post");
            http.setToken(true);
            http.setData(data);
            http.send();

            Activity activity = getActivity();
            if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                activity.runOnUiThread(() -> {
                    Integer code = http.getStatusCode();
                    if (code == 200) {
                        try {
                            new JSONObject(http.getResponse());
                            toast(requireActivity(), "Success send activity details", Toast.LENGTH_SHORT, GB.INFO);
                            refreshUploadNotificationState();
                            if (openTicketOnSuccess) {
                                startActivity(new Intent(getActivity(), TicketActivity.class));
                            }
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                    } else if (code == 422 || code == 401 || code == 404) {
                        try {
                            JSONObject response = new JSONObject(http.getResponse());
                            String msg = response.getString("message");
                            toast(requireActivity(), msg, Toast.LENGTH_SHORT, GB.ERROR);
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                    } else {
                        if (!fromQueue && shouldQueueUpload(code)) {
                            boolean queued = queuePendingUpload("detail", url, data, detailQueueKey(device));
                            showUploadPendingNotification();
                            toast(requireActivity(),
                                    queued ? "Jaringan lambat, detail akan dikirim ulang otomatis" : "Detail sudah ada di antrean sinkronisasi",
                                    Toast.LENGTH_SHORT,
                                    GB.INFO);
                        } else {
                            showUploadPendingNotification();
                            toast(requireActivity(), "Error send activity details", Toast.LENGTH_SHORT, GB.ERROR);
                        }
                    }

                    btnSync.setEnabled(true);
                    loading.setVisibility(View.GONE);
                });
            }
        }).start();
    }

    private void sendSummary(View view) {
        Animation anim = new AlphaAnimation(1, 0.5f);
        anim.setDuration(50);
        anim.setRepeatMode(Animation.REVERSE);
        btnSync.startAnimation(anim);

        long currentTime = Calendar.getInstance().getTimeInMillis() / 1000;
        boolean dayIsToday = !(myData1.timeTo < currentTime);

        List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
        if (devices.toArray().length > 0) {
            if (!devices.get(0).isConnected()) {
                toast(requireActivity(), "Device not connected!", Toast.LENGTH_SHORT, GB.ERROR);
                new Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        assert getActivity() != null;
                        ((HomeActivity) getActivity()).changeViewPagerPostition(2);
                    }
                }, 1000);
                return;
            }
            if (!dayIsToday) {
                toast(requireActivity(), "Tanggal kirim harus hari ini!", Toast.LENGTH_SHORT, GB.ERROR);
                return;
            }
            if (myData1.sleepTotalMinutes == 0) {
                toast(requireActivity(), "Jam tidur belum tersedia!", Toast.LENGTH_SHORT, GB.ERROR);
                return;
            }
            if (isFit1 < 0 || isFit2 < 0 || isFit3 < 0) {
                toast(requireActivity(), "Fit to work harus diisi!", Toast.LENGTH_SHORT, GB.ERROR);
                return;
            }
            if (!Objects.equals(localStorage.getP5M(), textNik.getText() + "_" + textDate.getText())) {
                toast(requireActivity(), "Anda belum mengisi P5M!", Toast.LENGTH_SHORT, GB.ERROR);
                new Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        assert getActivity() != null;
                        ((HomeActivity) getActivity()).changeViewPagerPostition(8);
                    }
                }, 1000);
                return;
            }

            btnSync.setEnabled(false);
            loading.setVisibility(View.VISIBLE);

            String summaryData = buildSummaryPayload(devices.get(0));
            String detailData = buildDetailPayload(devices.get(0));
            sendSummary(devices.get(0), summaryData, detailData);
        } else {
            toast(requireActivity(), "Device not found", Toast.LENGTH_SHORT, GB.ERROR);
        }
    }

    private void sendSummary(GBDevice device, String summaryData, String detailData) {
        String url = getString(R.string.base_url) + "/summary";
        Context context = getContext();
        if (context == null) {
            btnSync.setEnabled(true);
            loading.setVisibility(View.GONE);
            return;
        }

        new Thread(() -> {
            Http http = new Http(context, url);
            http.setMethod("post");
            http.setToken(true);
            http.setData(summaryData);
            http.send();

            Activity activity = getActivity();
            if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                activity.runOnUiThread(() -> {
                    Integer code = http.getStatusCode();
                    if (code == 200) {
                        try {
                            new JSONObject(http.getResponse());
                            toast(requireActivity(), "Success send activity summary", Toast.LENGTH_SHORT, GB.INFO);
                            sendDetail(device, detailData, false, true);
                            refreshUploadNotificationState();
                        } catch (JSONException e) {
                            e.printStackTrace();
                            btnSync.setEnabled(true);
                            loading.setVisibility(View.GONE);
                        }
                    } else if (code == 422 || code == 401 || code == 404) {
                        try {
                            JSONObject response = new JSONObject(http.getResponse());
                            String msg = response.getString("message");
                            toast(requireActivity(), msg, Toast.LENGTH_SHORT, GB.ERROR);
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                        btnSync.setEnabled(true);
                        loading.setVisibility(View.GONE);
                    } else if (shouldQueueUpload(code)) {
                        boolean summaryQueued = queuePendingUpload("summary", url, summaryData, summaryQueueKey(device));
                        boolean detailQueued = queuePendingUpload("detail", getString(R.string.base_url) + "/detail", detailData, detailQueueKey(device));
                        showUploadPendingNotification();
                        boolean anyQueued = summaryQueued || detailQueued;
                        toast(requireActivity(),
                                anyQueued ? "Jaringan lambat, data akan dikirim ulang otomatis" : "Data sudah ada di antrean sinkronisasi",
                                Toast.LENGTH_SHORT,
                                GB.INFO);
                        btnSync.setEnabled(true);
                        loading.setVisibility(View.GONE);
                    } else {
                        showUploadPendingNotification();
                        toast(requireActivity(), "Error send activity summary", Toast.LENGTH_SHORT, GB.ERROR);
                        btnSync.setEnabled(true);
                        loading.setVisibility(View.GONE);
                    }
                });
            }
        }).start();
    }

    private String buildSummaryPayload(GBDevice device) {
        dataActivity(device, myData1.timeFrom, myData1.timeTo);

        JSONObject params = new JSONObject();
        try {
            params.put("active", myData1.activeMinutesTotal);
            params.put("steps", myData1.stepsTotal);
            params.put("heart_rate", myData1.heartRate);
            params.put("distance", myData1.distanceTotalMeters);
            params.put("calories", myData1.calories);
            params.put("spo2", myData1.bloodOxygen);
            params.put("stress", myData1.stress);
            params.put("sleep", myData1.sleepTotalMinutes);
            params.put("sleep_start", myData1.sleepFrom);
            params.put("sleep_end", myData1.sleepTo);
            params.put("sleep_type", myData1.sleepType);
            params.put("light_sleep", myData1.lightSleepTotalMinutes);
            params.put("deep_sleep", myData1.deepSleepTotalMinutes);
            params.put("rem_sleep", myData1.remSleepTotalMinutes);
            params.put("awake", myData1.awakeSleepTotalMinutes);
            params.put("wakeup", "0");
            params.put("status", "0");
            params.put("device_time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
            params.put("mac_address", device.getAddress());
            params.put("app_version", localStorage.getVersion());
            params.put("user_activity", jsonActivity.toString());
            params.put("user_sleep", jsonSleep.toString());
            params.put("user_stress", jsonStress.toString());
            params.put("user_spo2", jsonSpo2.toString());
            params.put("user_heart_rate_max", jsonHeartRateMax.toString());
            params.put("user_heart_rate_resting", jsonHeartRateResting.toString());
            params.put("user_heart_rate_manual", jsonHeartRateManual.toString());
            params.put("device_id", deviceId);
            params.put("employee_id", employeeId);
            params.put("company_id", companyId);
            params.put("department_id", departmentId);
            params.put("shift_id", shiftId);
            params.put("is_fit1", isFit1);
            params.put("is_fit2", isFit2);
            params.put("is_fit3", isFit3);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        return params.toString();
    }

    private String buildDetailPayload(GBDevice device) {
        dataActivity(device, myData2.timeFrom, myData2.timeTo);

        JSONObject params = new JSONObject();
        try {
            params.put("device_time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date(myData2.timeTo * 1000L)));
            params.put("mac_address", device.getAddress());
            params.put("app_version", localStorage.getVersion());
            params.put("user_activity", jsonActivity.toString());
            params.put("user_sleep", jsonSleep.toString());
            params.put("user_stress", jsonStress.toString());
            params.put("user_spo2", jsonSpo2.toString());
            params.put("user_heart_rate_max", jsonHeartRateMax.toString());
            params.put("user_heart_rate_resting", jsonHeartRateResting.toString());
            params.put("user_heart_rate_manual", jsonHeartRateManual.toString());
            params.put("employee_id", employeeId);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        return params.toString();
    }

    private void flushPendingUploads() {
        Context context = getContext();
        if (context != null && !PendingUploadQueue.isEmpty(context) && pendingUploadFlushRunning.compareAndSet(false, true)) {
            new Thread(() -> {
                try {
                    sleepQuietly(PENDING_UPLOAD_FLUSH_JITTER_MS + (long) (Math.random() * PENDING_UPLOAD_FLUSH_JITTER_MS));
                    JSONArray queue = PendingUploadQueue.snapshot(context);
                    int flushLimit = maxPendingUploadsPerFlush();
                    long gapMs = pendingUploadGapMs();
                    int processed = 0;
                    for (int i = 0; i < queue.length(); i++) {
                        JSONObject item = queue.optJSONObject(i);
                        if (item == null) {
                            continue;
                        }
                        if (!sendQueuedUpload(item)) {
                            break;
                        }
                        processed++;
                        if (processed >= flushLimit) {
                            break;
                        }
                        sleepQuietly(gapMs);
                    }
                    if (PendingUploadQueue.isEmpty(context)) {
                        GB.removeUploadFailedNotification(context);
                    } else {
                        showUploadPendingNotification();
                    }
                } finally {
                    pendingUploadFlushRunning.set(false);
                }
            }).start();
        }
    }

    private int maxPendingUploadsPerFlush() {
        return isLocalRouteActive() ? MAX_PENDING_UPLOADS_PER_FLUSH_LOCAL : MAX_PENDING_UPLOADS_PER_FLUSH_PUBLIC;
    }

    private long pendingUploadGapMs() {
        return isLocalRouteActive() ? PENDING_UPLOAD_GAP_MS_LOCAL : PENDING_UPLOAD_GAP_MS_PUBLIC;
    }

    private boolean isLocalRouteActive() {
        if (localStorage == null) {
            return false;
        }

        String localBaseUrl = localStorage.getApiLocalUrl();
        String activeBaseUrl = localStorage.getApiActiveBaseUrl();

        return !localBaseUrl.isEmpty() && localBaseUrl.equalsIgnoreCase(activeBaseUrl);
    }

    private void sleepQuietly(long delayMs) {
        try {
            Thread.sleep(Math.max(delayMs, 0L));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean sendQueuedUpload(JSONObject item) {
        Context context = getContext();
        if (context == null) {
            return false;
        }

        String url = item.optString("url", "");
        String payload = item.optString("payload", "");
        String fingerprint = item.optString("fingerprint", "");
        if (url.isEmpty() || payload.isEmpty()) {
            return true;
        }

        PendingUploadQueue.markSending(context, fingerprint);
        Http http = new Http(context, url);
        http.setMethod("post");
        http.setToken(true);
        http.setData(payload);
        http.send();

        Integer code = http.getStatusCode();
        if (code != null && code == 200) {
            PendingUploadQueue.markSentAndRemove(context, fingerprint);
            refreshUploadNotificationState();
            return true;
        }

        PendingUploadQueue.markFailed(context, fingerprint, code == null ? 0 : code, "Upload retry belum berhasil");
        showUploadPendingNotification();
        return false;
    }

    private boolean queuePendingUpload(String kind, String url, String payload, String dedupeKey) {
        try {
            Context context = getContext();
            if (context == null) {
                return false;
            }
            return PendingUploadQueue.enqueue(context, PendingUploadQueue.createItem(kind, url, payload, dedupeKey));
        } catch (JSONException e) {
            LOG.error("Failed to queue pending upload", e);
            return false;
        }
    }

    private String summaryQueueKey(GBDevice device) {
        return "summary|" + employeeId + "|" + device.getAddress() + "|" + myData1.timeFrom + "|" + myData1.timeTo;
    }

    private String detailQueueKey(GBDevice device) {
        return "detail|" + employeeId + "|" + device.getAddress() + "|" + myData2.timeFrom + "|" + myData2.timeTo;
    }

    private boolean shouldQueueUpload(Integer code) {
        if (code == null || code == 0) {
            return true;
        }

        return code == 408 || code == 429 || code == 500 || code == 502 || code == 503 || code == 504;
    }

    private void showUploadPendingNotification() {
        Context context = getContext();
        if (context != null) {
            GB.updateUploadFailedNotification(buildUploadPendingNotificationText(context), context);
        }
    }

    private void refreshUploadNotificationState() {
        Context context = getContext();
        if (context != null) {
            if (PendingUploadQueue.isEmpty(context)) {
                GB.removeUploadFailedNotification(context);
            } else {
                showUploadPendingNotification();
            }
        }
    }

    private String buildUploadPendingNotificationText(Context context) {
        JSONObject summary = PendingUploadQueue.summary(context);
        int pending = summary.optInt("pending", 0);
        int sending = summary.optInt("sending", 0);
        int failed = summary.optInt("failed", 0);
        return "Sinkronisasi tertunda. Pending " + pending + ", sending " + sending + ", gagal " + failed + ".";
    }

    private void reloadData(View view) {
        Animation anim = new AlphaAnimation(1, 0.5f);
        anim.setDuration(50);
        anim.setRepeatMode(Animation.REVERSE);
        btnReload.startAnimation(anim);

        List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
        if (devices.toArray().length > 0) {
            if (!devices.get(0).isConnected()) {
                GBApplication.deviceService(devices.get(0)).connect();
            }
            Calendar today = GregorianCalendar.getInstance();
            now = (Calendar) today.clone();
            refresh();
        } else {
            toast(requireActivity(), "Device not found", Toast.LENGTH_SHORT, GB.ERROR);
        }
    }

    private void showImage() {
        if (employeePhoto == null || employeePhoto.equals("null")) return;
        try {
            String fileName = FileUtils.makeValidFileName(employeePhoto.replace("avatar/", ""));
            File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
            if (targetFile.exists()) {
                Bitmap photo = ImageUtils.decodeSampledBitmapFromFile(targetFile.getPath(), 320, 320);
                imageProfile.setImageBitmap(photo);
                imageProfile_.setImageBitmap(photo);
            } else {
                downloadImage();
            }
        } catch (IOException e) {
            LOG.error("show image error: ", e);
        }
    }

    private void downloadImage() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    for (URL imageUrl : ApiUrl.candidateUrls(getString(R.string.base_url).replace("/api", "/image/") + employeePhoto)) {
                        HttpURLConnection conn = null;
                        for (int attempt = 1; attempt <= MAX_NETWORK_ATTEMPTS; attempt++) {
                            try {
                                conn = (HttpURLConnection) imageUrl.openConnection();
                                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                                conn.setReadTimeout(READ_TIMEOUT_MS);
                                conn.setUseCaches(false);

                                int statusCode = conn.getResponseCode();
                                if (statusCode < 200 || statusCode > 299) {
                                    if (!shouldRetryNetwork(statusCode) || attempt == MAX_NETWORK_ATTEMPTS) {
                                        LOG.error("download image error: unexpected status {}", statusCode);
                                        break;
                                    }
                                    sleepBeforeRetry(attempt);
                                    continue;
                                }

                                Bitmap photo = ImageUtils.decodeSampledBitmapFromStream(conn.getInputStream(), 320, 320);
                                if (photo == null) {
                                    break;
                                }

                                String fileName = FileUtils.makeValidFileName(employeePhoto.replace("avatar/", ""));
                                File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
                                FileOutputStream fOut = new FileOutputStream(targetFile);
                                photo.compress(Bitmap.CompressFormat.JPEG, 85, fOut);
                                fOut.flush();
                                fOut.close();
                                break;
                            } catch (Exception e) {
                                e.printStackTrace();
                                if (attempt == MAX_NETWORK_ATTEMPTS) {
                                    break;
                                }
                                sleepBeforeRetry(attempt);
                            } finally {
                                if (conn != null) {
                                    conn.disconnect();
                                    conn = null;
                                }
                            }
                        }
                    }
                } catch (MalformedURLException e) {
                    LOG.error("download image URL error: ", e);
                }

                Activity activity = getActivity();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                    activity.runOnUiThread(new Runnable() {
                        @SuppressLint("SetTextI18n")
                        @Override
                        public void run() {
                            try {
                                String fileName = FileUtils.makeValidFileName(employeePhoto.replace("avatar/", ""));
                                File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
                                Bitmap photo = ImageUtils.decodeSampledBitmapFromFile(targetFile.getPath(), 320, 320);
                                imageProfile.setImageBitmap(photo);
                                imageProfile_.setImageBitmap(photo);
                            } catch (IOException e) {
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private boolean shouldRetryNetwork(int statusCode) {
        return statusCode == 408 || statusCode == 500 || statusCode == 502 || statusCode == 503 || statusCode == 504;
    }

    private void sleepBeforeRetry(int attempt) {
        long delay = RETRY_BACKOFF_BASE_MS * attempt;
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void take_share_screenshot(Context context, boolean share) {
        final TextView textNama_ = getView().findViewById(R.id.textNama_);
        final TextView textNik_ = getView().findViewById(R.id.textNik_);
        final TextView textDepartemen_ = getView().findViewById(R.id.textDepartemen_);
        final TextView textMess_ = getView().findViewById(R.id.textMess_);

        textNama_.setText(textNama.getText());
        textNik_.setText(textNik.getText());
        textDepartemen_.setText(textDepartemen.getText());
        textMess_.setText(textMess.getText());

        final LinearLayout layout = getView().findViewById(R.id.my_dashboard);
        int width = layout.getWidth();
        int height = layout.getHeight() - 370;
        Bitmap screenShot = getScreenShot(layout, width, height, context);
        String fileName = FileUtils.makeValidFileName("Screenshot-" + "Dashboard-" + DateTimeUtils.formatIso8601(new Date(Calendar.getInstance().getTimeInMillis())) + ".png");

        try {
            File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
            FileOutputStream fOut = new FileOutputStream(targetFile);
            screenShot.compress(Bitmap.CompressFormat.PNG, 85, fOut);
            fOut.flush();
            fOut.close();
            if (share) {
                shareScreenshot(targetFile, context);
            }
            // GB.toast(getActivity(), "Screenshot saved", Toast.LENGTH_LONG, GB.INFO);
        } catch (IOException e) {
            LOG.error("Error getting screenshot", e);
        }
    }

    private void shareScreenshot(File targetFile, Context context) {
        Uri contentUri = FileProvider.getUriForFile(context,
                context.getApplicationContext().getPackageName() + ".screenshot_provider", targetFile);
        getActivity().grantUriPermission(
                context.getApplicationContext().getPackageName(),
                contentUri,
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION
        );
        Intent sharingIntent = new Intent(android.content.Intent.ACTION_SEND);
        sharingIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        sharingIntent.setType("image/*");
        String shareBody = "Jam Tidur - " + textDate.getText() + " - " + textNik.getText() + " - " + textNama.getText();
        sharingIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, getString(R.string.step_streaks_achievements_sharing_title));
        sharingIntent.putExtra(android.content.Intent.EXTRA_TEXT, shareBody);
        sharingIntent.putExtra(Intent.EXTRA_STREAM, contentUri);

        try {
            startActivity(Intent.createChooser(sharingIntent, "Share via"));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.activity_error_no_app_for_png, Toast.LENGTH_LONG).show();
        }
    }

    private static Bitmap getScreenShot(View view, int width, int height, Context context) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(GBApplication.getWindowBackgroundColor(context));
        view.draw(canvas);
        return bitmap;
    }

    /**
     * This class serves as a data collection object for all data points used by the various
     * dashboard widgets. Since retrieving this data can be costly, this class makes sure it will
     * only be done once. It will be passed to every widget, making sure they have the necessary
     * data available.
     */
    private static class MyData implements Serializable {
        private boolean showAllDevices;
        private Set<String> showDeviceList;
        private int hrIntervalSecs;
        private int timeFrom;
        private int timeTo;
        private int sleepFrom;
        private int sleepTo;
        private String sleepType;
        private final List<GeneralizedActivity> generalizedActivities = Collections.synchronizedList(new ArrayList<>());
        private int stepsTotal;
        private float stepsGoalFactor;
        private long sleepTotalMinutes;
        private float sleepGoalFactor;
        private float distanceTotalMeters;
        private float distanceGoalFactor;
        private long activeMinutesTotal;
        private float activeMinutesGoalFactor;
        private long lightSleepTotalMinutes;
        private long deepSleepTotalMinutes;
        private long remSleepTotalMinutes;
        private long awakeSleepTotalMinutes;
        private long sleepToday;
        private long sleepYesterday;
        private long sleepRest;
        private int heartRate;
        private int calories;
        private int stress;
        private int bloodOxygen;
        private int bloodPressure;
        private final Map<String, Serializable> genericData = new ConcurrentHashMap<>();

        private void clear() {
            stepsTotal = 0;
            stepsGoalFactor = 0;
            sleepTotalMinutes = 0;
            sleepGoalFactor = 0;
            sleepType = "night";
            distanceTotalMeters = 0;
            distanceGoalFactor = 0;
            activeMinutesTotal = 0;
            activeMinutesGoalFactor = 0;
            lightSleepTotalMinutes = 0;
            deepSleepTotalMinutes = 0;
            remSleepTotalMinutes = 0;
            awakeSleepTotalMinutes = 0;
            sleepToday = 0;
            sleepYesterday = 0;
            sleepRest = 0;
            heartRate = 0;
            calories = 0;
            stress = 0;
            bloodOxygen = 0;
            bloodPressure = 0;
            generalizedActivities.clear();
            genericData.clear();
        }

        private boolean isEmpty() {
            return (stepsTotal == 0 &&
                    stepsGoalFactor == 0 &&
                    sleepTotalMinutes == 0 &&
                    sleepGoalFactor == 0 &&
                    distanceTotalMeters == 0 &&
                    distanceGoalFactor == 0 &&
                    activeMinutesTotal == 0 &&
                    activeMinutesGoalFactor == 0 &&
                    genericData.isEmpty() &&
                    generalizedActivities.isEmpty());
        }

        private DailyTotals getDailyTotals(GBDevice device, DBHandler db) {
            Calendar today = GregorianCalendar.getInstance();
            today.setTimeInMillis(timeTo * 1000L);
            return DailyTotals.getDailyTotalsForDevice(device, today, db);
        }

        private int getStepsTotal() {
            List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
            int totalSteps = 0;
            try (DBHandler dbHandler = GBApplication.acquireDB()) {
                int idx = 0;
                for (GBDevice dev : devices) {
                    if (idx > 0) continue;
                    idx++;
                    if ((showAllDevices || showDeviceList.contains(dev.getAddress())) && dev.getDeviceCoordinator().supportsActivityTracking()) {
                        totalSteps += (int) getDailyTotals(dev, dbHandler).getSteps();
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not calculate total amount of steps: ", e);
            }
            return totalSteps;
        }

        private float getStepsGoalFactor() {
            ActivityUser activityUser = new ActivityUser();
            float stepsGoal = activityUser.getStepsGoal();
            float goalFactor = getStepsTotal() / stepsGoal;
            if (goalFactor > 1) goalFactor = 1;

            return goalFactor;
        }

        private long[] getSleep(GBDevice device, DBHandler db) {
            SampleProvider<? extends ActivitySample> provider = getProvider(db, device);
            ActivityAnalysis analysis = new ActivityAnalysis();

            Calendar today = GregorianCalendar.getInstance();
            int hour = today.get(Calendar.HOUR_OF_DAY);
            today.setTimeInMillis(timeTo * 1000L);
            today.set(Calendar.HOUR_OF_DAY, 0);
            today.set(Calendar.MINUTE, 0);
            today.set(Calendar.SECOND, 0);

            long[] totalT = new long[]{0, 0, 0, 0};
            long[] totalY = new long[]{0, 0, 0, 0};
            long[] totalR = new long[]{0, 0, 0, 0};

            if (hour < 12) {
                today.add(Calendar.HOUR, -6);

                int sleep1 = (int) (today.getTimeInMillis() / 1000);
                int sleep2 = sleep1 + (6 * 3600);
                int sleep3 = sleep1 + (12 * 3600);
                int sleep4 = sleep1 - (12 * 3600);

                ActivityAmounts amountToday = analysis.calculateActivityAmounts(provider.getAllActivitySamples(sleep2, sleep3));
                totalT = getTotalsSleepForActivityAmounts(amountToday);
                ActivityAmounts amountYesterday = analysis.calculateActivityAmounts(provider.getAllActivitySamples(sleep1, sleep2));
                totalY = getTotalsSleepForActivityAmounts(amountYesterday);
                ActivityAmounts amountRest = analysis.calculateActivityAmounts(provider.getAllActivitySamples(sleep4, sleep1));
                totalR = getTotalsSleepForActivityAmounts(amountRest);

                if ((totalR[0] + totalR[1] + totalR[2]) > 60) {
                    totalR[0] = 60;
                    totalR[1] = 0;
                    totalR[2] = 0;
                }

                sleepType = "night";
            } else {
                today.add(Calendar.HOUR, 6);

                int sleep1 = (int) (today.getTimeInMillis() / 1000);
                int sleep4 = sleep1 - (12 * 3600);

                ActivityAmounts amountRest = analysis.calculateActivityAmounts(provider.getAllActivitySamples(sleep4, sleep1));
                totalR = getTotalsSleepForActivityAmounts(amountRest);

                if ((totalR[0] + totalR[1] + totalR[2]) > 60) {
                    totalR[0] = 60;
                    totalR[1] = 0;
                    totalR[2] = 0;
                }

                sleepType = "day";
            }

            sleepFrom = (int) (today.getTimeInMillis() / 1000);
            sleepTo = sleepFrom + (12 * 3600);

            ActivityAmounts amountSleep = analysis.calculateActivityAmounts(provider.getAllActivitySamples(sleepFrom, sleepTo));
            long[] totalS = getTotalsSleepForActivityAmounts(amountSleep);

            if (Objects.equals(sleepType, "day")) {
                totalT[0] = totalS[0];
                totalT[1] = totalS[1];
                totalT[2] = totalS[2];
            }

            return new long[]{totalS[0], totalS[1], totalS[2], totalS[3], (totalT[0] + totalT[1] + totalT[2]), (totalY[0] + totalY[1] + totalY[2]), (totalR[0] + totalR[1] + totalR[2])};
        }

        private long getSleepMinutesTotal() {
            List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
            sleepTotalMinutes = 0;
            lightSleepTotalMinutes = 0;
            deepSleepTotalMinutes = 0;
            remSleepTotalMinutes = 0;
            awakeSleepTotalMinutes = 0;
            sleepToday = 0;
            sleepYesterday = 0;
            sleepRest = 0;
            try (DBHandler dbHandler = GBApplication.acquireDB()) {
                int idx = 0;
                for (GBDevice dev : devices) {
                    if (idx > 0) continue;
                    idx++;
                    if ((showAllDevices || showDeviceList.contains(dev.getAddress())) && dev.getDeviceCoordinator().supportsActivityTracking()) {
                        long[] sleep = getSleep(dev, dbHandler);
                        sleepTotalMinutes += (sleep[0] + sleep[1] + sleep[2] + sleep[6]);
                        lightSleepTotalMinutes += sleep[0];
                        deepSleepTotalMinutes += sleep[1];
                        remSleepTotalMinutes += sleep[2];
                        awakeSleepTotalMinutes += sleep[3];
                        sleepToday += sleep[4];
                        sleepYesterday += sleep[5];
                        sleepRest += sleep[6];
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not calculate total amount of sleep: ", e);
            }
            return sleepTotalMinutes;
        }

        private float getSleepMinutesGoalFactor() {
            ActivityUser activityUser = new ActivityUser();
            int sleepMinutesGoal = activityUser.getSleepDurationGoal() * 60;
            float goalFactor = (float) getSleepMinutesTotal() / sleepMinutesGoal;
            if (goalFactor > 1) goalFactor = 1;

            return goalFactor;
        }

        private float getDistanceTotal() {
            ActivityUser activityUser = new ActivityUser();
            int stepLength = activityUser.getStepLengthCm();

            List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
            long totalDistanceCm = 0;
            try (DBHandler dbHandler = GBApplication.acquireDB()) {
                int idx = 0;
                for (GBDevice dev : devices) {
                    if (idx > 0) continue;
                    idx++;
                    if ((showAllDevices || showDeviceList.contains(dev.getAddress())) && dev.getDeviceCoordinator().supportsActivityTracking()) {
                        final DailyTotals dailyTotals = getDailyTotals(dev, dbHandler);
                        if (dailyTotals.getSteps() > 0 && dailyTotals.getDistance() > 0) {
                            totalDistanceCm += dailyTotals.getDistance();
                        } else {
                            totalDistanceCm += dailyTotals.getSteps() * stepLength;
                        }
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not calculate total distance: ", e);
            }
            return totalDistanceCm * 0.01f;
        }

        private float getDistanceGoalFactor() {
            ActivityUser activityUser = new ActivityUser();
            int distanceGoal = activityUser.getDistanceGoalMeters();
            float goalFactor = getDistanceTotal() / distanceGoal;
            if (goalFactor > 1) goalFactor = 1;

            return goalFactor;
        }

        private long getActiveMinutesTotal() {
            List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
            long totalActiveMinutes = 0;
            try (DBHandler dbHandler = GBApplication.acquireDB()) {
                int idx = 0;
                for (GBDevice dev : devices) {
                    if (idx > 0) continue;
                    idx++;
                    if ((showAllDevices || showDeviceList.contains(dev.getAddress())) && dev.getDeviceCoordinator().supportsActivityTracking()) {
                        totalActiveMinutes += getActiveMinutes(dev, dbHandler);
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not calculate total amount of activity: ", e);
            }
            return totalActiveMinutes;
        }

        private float getActiveMinutesGoalFactor() {
            ActivityUser activityUser = new ActivityUser();
            int activeTimeGoal = activityUser.getActiveTimeGoalMinutes();
            float goalFactor = (float) getActiveMinutesTotal() / activeTimeGoal;
            if (goalFactor > 1) goalFactor = 1;

            return goalFactor;
        }

        private long getActiveMinutes(GBDevice gbDevice, DBHandler db) {
            ActivitySession stepSessionsSummary = new ActivitySession();
            List<ActivitySession> stepSessions;
            List<? extends ActivitySample> activitySamples = getAllSamples(db, gbDevice);
            StepAnalysis stepAnalysis = new StepAnalysis();

            boolean isEmptySummary = false;
            if (activitySamples != null) {
                stepSessions = stepAnalysis.calculateStepSessions(activitySamples);
                if (stepSessions.toArray().length == 0) {
                    isEmptySummary = true;
                }
                stepSessionsSummary = stepAnalysis.calculateSummary(stepSessions, isEmptySummary);
            }
            long duration = stepSessionsSummary.getEndTime().getTime() - stepSessionsSummary.getStartTime().getTime();
            return duration / 1000 / 60;
        }

        private int getHeartRate() {
            List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
            heartRate = 0;
            try (DBHandler dbHandler = GBApplication.acquireDB()) {
                int idx = 0;
                for (GBDevice dev : devices) {
                    if (idx > 0) continue;
                    idx++;
                    if ((showAllDevices || showDeviceList.contains(dev.getAddress())) && dev.getDeviceCoordinator().supportsActivityTracking()) {
                        List<? extends ActivitySample> activitySamples = getAllSamples(dbHandler, dev);
                        int hr = 0;
                        for (ActivitySample row : activitySamples) {
                            if (row.getHeartRate() > 0 && row.getHeartRate() < 255)
                                hr = row.getHeartRate();
                        }
                        heartRate += hr;
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not calculate total heart rate: ", e);
            }
            return heartRate;
        }

        private int getCalories() {

            return calories;
        }

        private String getStress() {
            List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
            stress = 0;
            try (DBHandler dbHandler = GBApplication.acquireDB()) {
                int idx = 0;
                for (GBDevice dev : devices) {
                    if (idx > 0) continue;
                    idx++;
                    if ((showAllDevices || showDeviceList.contains(dev.getAddress())) && dev.getDeviceCoordinator().supportsActivityTracking()) {
                        DeviceCoordinator coordinator = dev.getDeviceCoordinator();
                        if (coordinator.supportsStressMeasurement()) {
                            TimeSampleProvider<? extends StressSample> stressProvider = coordinator.getStressSampleProvider(dev, dbHandler.getDaoSession());
                            List<? extends StressSample> stressSample = stressProvider.getAllSamples(timeFrom * 1000L, timeTo * 1000L);
                            int strs = 0;
                            for (StressSample row : stressSample) {
                                if (row.getStress() > 0) strs = row.getStress();
                            }
                            stress += strs;
                        }
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not calculate total stress: ", e);
            }
            if (stress == 0) return "-";
            return stress + " " + getStressType(stress, new int[]{1, 30, 60, 80});
        }

        private String getStressType(final int stress, final int[] stressRanges) {
            if (stress < stressRanges[0]) {
                return "";
            } else if (stress < stressRanges[1]) {
                return "(relaxed)";
            } else if (stress < stressRanges[2]) {
                return "(normal)";
            } else if (stress < stressRanges[3]) {
                return "(medium)";
            } else {
                return "(high)";
            }
        }

        private int getBloodOxygen() {
            List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
            bloodOxygen = 0;
            try (DBHandler dbHandler = GBApplication.acquireDB()) {
                int idx = 0;
                for (GBDevice dev : devices) {
                    if (idx > 0) continue;
                    idx++;
                    if ((showAllDevices || showDeviceList.contains(dev.getAddress())) && dev.getDeviceCoordinator().supportsActivityTracking()) {
                        DeviceCoordinator coordinator = dev.getDeviceCoordinator();
                        if (coordinator.supportsSpo2(dev)) {
                            TimeSampleProvider<? extends Spo2Sample> spo2Provider = coordinator.getSpo2SampleProvider(dev, dbHandler.getDaoSession());
                            List<? extends Spo2Sample> spo2Sample = spo2Provider.getAllSamples(timeFrom * 1000L, timeTo * 1000L);
                            int spo2 = 0;
                            for (Spo2Sample row : spo2Sample) {
                                if (row.getSpo2() > 0) spo2 = row.getSpo2();
                            }
                            bloodOxygen += spo2;
                        }
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not calculate total blood oxygen: ", e);
            }
            return bloodOxygen;
        }

        private int getBloodPressure() {

            return bloodPressure;
        }

        private List<? extends ActivitySample> getAllSamples(DBHandler db, GBDevice device) {
            SampleProvider<? extends ActivitySample> provider = getProvider(db, device);
            return provider.getAllActivitySamples(timeFrom, timeTo);
        }

        protected SampleProvider<? extends AbstractActivitySample> getProvider(DBHandler db, GBDevice device) {
            DeviceCoordinator coordinator = device.getDeviceCoordinator();
            return coordinator.getSampleProvider(device, db.getDaoSession());
        }

        private List<BaseActivitySummary> getWorkoutSamples(DBHandler db) {
            return db.getDaoSession().getBaseActivitySummaryDao().queryBuilder().where(
                    BaseActivitySummaryDao.Properties.StartTime.gt(new Date(timeFrom * 1000L)),
                    BaseActivitySummaryDao.Properties.EndTime.lt(new Date(timeTo * 1000L))
            ).build().list();
        }

        private void put(final String key, final Serializable value) {
            genericData.put(key, value);
        }

        private Serializable get(final String key) {
            return genericData.get(key);
        }

        /**
         * @noinspection UnusedReturnValue
         */
        private Serializable computeIfAbsent(final String key, final Supplier<Serializable> supplier) {
            return genericData.computeIfAbsent(key, absent -> supplier.get());
        }

        private static class GeneralizedActivity implements Serializable {
            public ActivityKind activityKind;
            public long timeFrom;
            public long timeTo;

            public GeneralizedActivity(ActivityKind activityKind, long timeFrom, long timeTo) {
                this.activityKind = activityKind;
                this.timeFrom = timeFrom;
                this.timeTo = timeTo;
            }

            @NonNull
            @Override
            public String toString() {
                return "Generalized activity: timeFrom=" + timeFrom + ", timeTo=" + timeTo + ", activityKind=" + activityKind + ", calculated duration: " + (timeTo - timeFrom) + " seconds";
            }
        }
    }
}
