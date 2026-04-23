package id.icapps.savera.activities;

import static id.icapps.savera.util.GB.toast;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowCompat;
import androidx.core.widget.NestedScrollView;

import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Calendar;
import java.util.Date;
import java.util.Objects;

import id.icapps.savera.GBApplication;
import id.icapps.savera.Http;
import id.icapps.savera.LocalStorage;
import id.icapps.savera.R;
import id.icapps.savera.util.DateTimeUtils;
import id.icapps.savera.util.FileUtils;
import id.icapps.savera.util.GB;
import pl.droidsonroids.gif.GifImageView;

public class TicketActivity extends AppCompatActivity {
    private static final Logger LOG = LoggerFactory.getLogger(TicketActivity.class);
    private TextView textNama, textNik, textDepartemen, textShift, textHauler, textLoader, textTransport, textDate, textTime, textMessage;
    private GifImageView iconStatus;
    private LinearLayout loading;
    private LocalStorage localStorage;
    private int companyId;
    private int employeeId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ticket);
        Objects.requireNonNull(getSupportActionBar()).hide();
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);

        textNama = findViewById(R.id.textNama);
        textNik = findViewById(R.id.textNik);
        textDepartemen = findViewById(R.id.textDepartemen);
        textShift = findViewById(R.id.textShift);
        textHauler = findViewById(R.id.textHauler);
        textLoader = findViewById(R.id.textLoader);
        textTransport = findViewById(R.id.textTransport);
        textDate = findViewById(R.id.textDate);
        textTime = findViewById(R.id.textTime);
        textMessage = findViewById(R.id.textMessage);

        iconStatus = findViewById(R.id.iconStatus);

        localStorage = new LocalStorage(TicketActivity.this);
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
                if (jsonEmployee.has("id") && !jsonEmployee.getString("id").equals("null")) {
                    companyId = jsonEmployee.getInt("company_id");
                    employeeId = jsonEmployee.getInt("id");
                }
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        }

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                onBackPressed();
            }
        });

        ImageButton btnOpen = findViewById(R.id.btnOpen);
        btnOpen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                take_share_screenshot(TicketActivity.this, true);
            }
        });

        ImageButton btnShare = findViewById(R.id.btnShare);
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                take_share_screenshot(TicketActivity.this, true);
            }
        });

        ImageButton btnDownload = findViewById(R.id.btnDownload);
        btnDownload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                take_share_screenshot(TicketActivity.this, false);
            }
        });

        getTicket();

        loading = findViewById(R.id.loading);
        loading.setVisibility(View.VISIBLE);
        loading.setAlpha(1.0f);

        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                loading.animate()
                        .translationY(0)
                        .alpha(0.0f)
                        .setDuration(500)
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                super.onAnimationEnd(animation);
                                loading.setVisibility(View.GONE);
                            }
                        });
            }
        }, 8000);
    }

    @Override
    protected void onResume() {
        super.onResume();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        finish();
    }

    private void getTicket() {
        String url = getString(R.string.base_url) + "/ticket/" + employeeId;

        new Thread(() -> {
            Http http = new Http(TicketActivity.this, url);
            http.setMethod("get");
            http.setToken(true);
            http.setCacheTtlSeconds(900);
            http.send();

            runOnUiThread(() -> {
                Integer code = http.getStatusCode();
                if (code == 200) {
                    try {
                        JSONObject response = new JSONObject(http.getResponse());
                        if (response.has("shift") && !response.getString("shift").equals("null")) {
                            textShift.setText(response.getString("shift"));
                        }
                        if (response.has("hauler") && !response.getString("hauler").equals("null")) {
                            textHauler.setText(response.getString("hauler"));
                        }
                        if (response.has("loader") && !response.getString("loader").equals("null")) {
                            textLoader.setText(response.getString("loader"));
                        }
                        if (response.has("transport") && !response.getString("transport").equals("null")) {
                            textTransport.setText(response.getString("transport"));
                        }
                        if (response.has("date") && !response.getString("date").equals("null")) {
                            textDate.setText(response.getString("date"));
                        }
                        if (response.has("time") && !response.getString("time").equals("null")) {
                            textTime.setText(response.getString("time"));
                        }
                        if (response.has("message") && !response.getString("message").equals("null")) {
                            textMessage.setText(response.getString("message"));
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                } else if (code == 422 || code == 401 || code == 404) {
                    try {
                        JSONObject response = new JSONObject(http.getResponse());
                        String msg = response.getString("message");
                        toast(TicketActivity.this, msg, Toast.LENGTH_SHORT, GB.ERROR);
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                } else {
                    toast(TicketActivity.this, "Error get user ticket", Toast.LENGTH_SHORT, GB.ERROR);
                }
            });
        }).start();
    }

    private void take_share_screenshot(Context context, boolean share) {
        final NestedScrollView layout = findViewById(R.id.my_ticket);
        final LinearLayout layoutInner = findViewById(R.id.my_ticket_inner);
        int width = layoutInner.getWidth();
        int height = layoutInner.getHeight();
        if (height <= 0) {
            height = layout.getHeight();
        }
        Bitmap screenShot = getScreenShot(layoutInner, width, height, context);
        String fileName = FileUtils.makeValidFileName("Screenshot-" + "Ticket-" + DateTimeUtils.formatIso8601(new Date(Calendar.getInstance().getTimeInMillis())) + ".png");

        try {
            File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
            FileOutputStream fOut = new FileOutputStream(targetFile);
            screenShot.compress(Bitmap.CompressFormat.PNG, 85, fOut);
            fOut.flush();
            fOut.close();
            if (share) {
                shareScreenshot(targetFile, context);
            }
            GB.toast(this, "Screenshot saved", Toast.LENGTH_LONG, GB.INFO);
        } catch (IOException e) {
            LOG.error("Error getting screenshot", e);
        }
    }

    private void shareScreenshot(File targetFile, Context context) {
        Uri contentUri = FileProvider.getUriForFile(context,
                context.getApplicationContext().getPackageName() + ".screenshot_provider", targetFile);
        context.grantUriPermission(
                context.getApplicationContext().getPackageName(),
                contentUri,
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION
        );
        Intent sharingIntent = new Intent(android.content.Intent.ACTION_SEND);
        sharingIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        sharingIntent.setType("image/*");
        String shareBody = "E-Ticket Temporary Assignment - " + textDate.getText() + " - " + textNik.getText() + " - " + textNama.getText();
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
