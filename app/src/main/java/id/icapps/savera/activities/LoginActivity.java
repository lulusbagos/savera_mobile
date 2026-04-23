package id.icapps.savera.activities;

import static id.icapps.savera.util.GB.toast;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Objects;

import id.icapps.savera.GBApplication;
import id.icapps.savera.Http;
import id.icapps.savera.R;
import id.icapps.savera.LocalStorage;
import id.icapps.savera.impl.GBDevice;
import id.icapps.savera.util.GB;

public class LoginActivity extends AppCompatActivity {
    private EditText textUser, textPassword;
    private TextView textVersion;
    private Button btnLogin;
    private String user, password;
    private boolean activityTrackerAvailable = false;
    private LocalStorage localStorage;

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        Objects.requireNonNull(getSupportActionBar()).hide();
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);

        localStorage = new LocalStorage(LoginActivity.this);

        // Determine availability of device with activity tracking functionality
        activityTrackerAvailable = false;
        List<GBDevice> devices = GBApplication.app().getDeviceManager().getDevices();
        for (GBDevice dev : devices) {
            if (dev.getDeviceCoordinator().supportsActivityTracking()) {
                activityTrackerAvailable = true;
                break;
            }
        }

        textVersion = findViewById(R.id.textVersion);
        textUser = findViewById(R.id.textUser);
        textPassword = findViewById(R.id.textPassword);
        btnLogin = findViewById(R.id.btnLogin);

        if (localStorage.getUser() != null && !localStorage.getUser().isEmpty()) {
            textUser.setText(localStorage.getUser());
        }

        btnLogin.setOnClickListener(view -> checkLogin());

        PackageManager manager = this.getPackageManager();
        try {
            PackageInfo info = manager.getPackageInfo(this.getPackageName(), PackageManager.GET_ACTIVITIES);
            textVersion.setText("Versi " + info.versionName);
            localStorage.setVersion(info.versionName + " (Android)");
        } catch (PackageManager.NameNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    private void checkLogin() {
        user = textUser.getText().toString();
        password = textPassword.getText().toString();
        if (user.isEmpty() || password.isEmpty()) {
            toast(LoginActivity.this, "User and Password are required", Toast.LENGTH_SHORT, GB.ERROR);
        } else {
            localStorage.setUser(user);
            localStorage.setPassword("");
            textPassword.setText("");
            sendLogin();
        }
    }

    private void sendLogin() {
        JSONObject params = new JSONObject();
        try {
            if (!user.isEmpty() && Patterns.EMAIL_ADDRESS.matcher(user).matches()) {
                params.put("email", user);
            } else {
                params.put("email", getString(R.string.base_company) + user);
            }
            params.put("password", password);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        String data = params.toString();
        String url = getString(R.string.base_url) + "/login";

        new Thread(() -> {
            Http http = new Http(LoginActivity.this, url);
            http.setMethod("post");
            http.setData(data);
            http.send();

            runOnUiThread(() -> {
                Integer code = http.getStatusCode();
                if (code == 200) {
                    try {
                        JSONObject response = new JSONObject(http.getResponse());
                        String token = response.getString("token");
                        localStorage.setToken(token);

                        getProfile();
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                } else if (code == 422 || code == 401 || code == 404) {
                    try {
                        JSONObject response = new JSONObject(http.getResponse());
                        String msg = response.getString("message");
                        toast(LoginActivity.this, msg, Toast.LENGTH_SHORT, GB.ERROR);
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                } else {
                    toast(LoginActivity.this, "Error user login", Toast.LENGTH_SHORT, GB.ERROR);
                }
            });
        }).start();
    }

    private void getProfile() {
        String url = getString(R.string.base_url) + "/profile";

        new Thread(() -> {
            Http http = new Http(LoginActivity.this, url);
            http.setMethod("get");
            http.setToken(true);
            http.setCacheTtlSeconds(900);
            http.send();

            runOnUiThread(() -> {
                Integer code = http.getStatusCode();
                if (code == 200) {
                    try {
                        JSONObject response = new JSONObject(http.getResponse());
                        if (response.has("employee") && !response.get("employee").toString().equals("null")) {
                            localStorage.setEmployee(response.get("employee").toString());
                        }
                        if (response.has("device") && !response.get("device").toString().equals("null")) {
                            JSONObject jsonDevice = new JSONObject(response.get("device").toString());
                            localStorage.setDevice(jsonDevice.getString("mac_address"));
                        }
                        if (response.has("shift") && !response.get("shift").toString().equals("null")) {
                            localStorage.setShift(response.get("shift").toString());
                        }
                        if (response.has("is_admin") && response.getInt("is_admin") == 1) {
                            localStorage.setAdmin(true);
                        }
                        localStorage.markUserContextSynced();

                        Intent intent = new Intent(LoginActivity.this, HomeActivity.class);
                        startActivity(intent);
                        finish();
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                } else if (code == 422 || code == 401 || code == 404) {
                    try {
                        JSONObject response = new JSONObject(http.getResponse());
                        String msg = response.getString("message");
                        toast(LoginActivity.this, msg, Toast.LENGTH_SHORT, GB.ERROR);
                    } catch (JSONException e) {
                        e.printStackTrace();
                    }
                } else {
                    toast(LoginActivity.this, "Error get user profile", Toast.LENGTH_SHORT, GB.ERROR);
                }
            });
        }).start();
    }
}
