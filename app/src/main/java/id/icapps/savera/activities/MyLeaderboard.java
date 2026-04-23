package id.icapps.savera.activities;

import static id.icapps.savera.util.GB.toast;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import id.icapps.savera.GBApplication;
import id.icapps.savera.Http;
import id.icapps.savera.LocalStorage;
import id.icapps.savera.R;
import id.icapps.savera.adapter.LeaderboardAdapter;
import id.icapps.savera.model.LeaderboardItem;
import id.icapps.savera.util.DateTimeUtils;
import id.icapps.savera.util.FileUtils;
import id.icapps.savera.util.GB;

public class MyLeaderboard extends Fragment {
    private static final Logger LOG = LoggerFactory.getLogger(MyLeaderboard.class);
    private TextView textPeriod, textTotal, textAverage, textRank;
    private ListView listView;
    private List<LeaderboardItem> leaderboardItems;
    private ProgressBar listProgress;
    private LocalStorage localStorage;
    private int companyId;
    private int employeeId;
    private String employeeCode;
    private String employeeName;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.my_leaderboard, container, false);

        textPeriod = view.findViewById(R.id.textPeriod);
        textTotal = view.findViewById(R.id.textTotal);
        textAverage = view.findViewById(R.id.textAverage);
        textRank = view.findViewById(R.id.textRank);
        listView = view.findViewById(R.id.listView);
        listProgress = view.findViewById(R.id.listProgress);

        localStorage = new LocalStorage(view.getContext());
        if (!localStorage.getEmployee().isEmpty() && !localStorage.getEmployee().isBlank()) {
            try {
                JSONObject jsonEmployee = new JSONObject(localStorage.getEmployee());
                if (jsonEmployee.has("id") && !jsonEmployee.getString("id").equals("null")) {
                    companyId = jsonEmployee.getInt("company_id");
                    employeeId = jsonEmployee.getInt("id");
                }
                if (jsonEmployee.has("code") && !jsonEmployee.getString("code").equals("null")) {
                    employeeCode = jsonEmployee.getString("code");
                }
                if (jsonEmployee.has("fullname") && !jsonEmployee.getString("fullname").equals("null")) {
                    employeeName = jsonEmployee.getString("fullname");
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

        ImageButton btnOpen = view.findViewById(R.id.btnOpen);
        btnOpen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                take_share_screenshot(getActivity(), true);
            }
        });

        ImageButton btnShare = view.findViewById(R.id.btnShare);
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                take_share_screenshot(getActivity(), true);
            }
        });

        ImageButton btnDownload = view.findViewById(R.id.btnDownload);
        btnDownload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                take_share_screenshot(getActivity(), false);
            }
        });

        getLeaderboard();

        return view;
    }

    private void getLeaderboard() {
        listProgress.setVisibility(View.VISIBLE);
        leaderboardItems = new ArrayList<>();

        String url = getString(R.string.base_url) + "/ranking/" + employeeId;

        new Thread(() -> {
            Http http = new Http(requireActivity(), url);
            http.setMethod("get");
            http.setToken(true);
            http.setCacheTtlSeconds(300);
            http.send();

            Activity activity = getActivity();
            if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                activity.runOnUiThread(() -> {
                    Integer code = http.getStatusCode();
                    if (code == 200) {
                        try {
                            JSONObject response = new JSONObject(http.getResponse());

                            textPeriod.setText(String.format("Leaderboard %s", response.getString("date")));
                            textTotal.setText(String.format("%d", response.getInt("total")));
                            textAverage.setText(String.format("%s", response.getString("average")));
                            textRank.setText(String.format("Rangking Anda: #%d", response.getInt("rank")));

                            for (int i = 0; i < response.getJSONArray("data").length(); i++) {
                                JSONObject item = response.getJSONArray("data").getJSONObject(i);
                                leaderboardItems.add(
                                        new LeaderboardItem(
                                                (i + 1),
                                                item.optString("fullname", "Unknown"),
                                                item.optString("code", "Unknown"),
                                                item.optString("average_sleep_hour", "0") + " Jam rata-rata",
                                                item.optString("count_data", "0") + " Hari konsisten",
                                                R.drawable.ic_about
                                        )
                                );
                            }

                            LeaderboardAdapter adapter = new LeaderboardAdapter(getActivity(), leaderboardItems);
                            listView.setAdapter(adapter);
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
                        toast(requireActivity(), "Error get user ranking", Toast.LENGTH_SHORT, GB.ERROR);
                    }

                    listProgress.setVisibility(View.GONE);
                });
            }
        }).start();
    }

    private void take_share_screenshot(Context context, boolean share) {
        final LinearLayout layout = getView().findViewById(R.id.my_leaderboard);
        final LinearLayout layoutInner = getView().findViewById(R.id.my_leaderboard_inner);
        int width = layoutInner.getWidth();
        int height = layout.getHeight();
        Bitmap screenShot = getScreenShot(layoutInner, width, height, context);
        String fileName = FileUtils.makeValidFileName("Screenshot-" + "Leaderboard-" + DateTimeUtils.formatIso8601(new Date(Calendar.getInstance().getTimeInMillis())) + ".png");

        try {
            File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
            FileOutputStream fOut = new FileOutputStream(targetFile);
            screenShot.compress(Bitmap.CompressFormat.PNG, 85, fOut);
            fOut.flush();
            fOut.close();
            if (share) {
                shareScreenshot(targetFile, context);
            }
            GB.toast(getActivity(), "Screenshot saved", Toast.LENGTH_LONG, GB.INFO);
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
        String shareBody = textPeriod.getText().toString() + " - " + employeeCode + " - " + employeeName;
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
}
