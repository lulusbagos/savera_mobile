package id.icapps.savera.activities;

import static id.icapps.savera.util.GB.toast;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.Map;

import id.icapps.savera.GBApplication;
import id.icapps.savera.Http;
import id.icapps.savera.LocalStorage;
import id.icapps.savera.R;
import id.icapps.savera.util.ApiUrl;
import id.icapps.savera.util.FileUtils;
import id.icapps.savera.util.ImageUtils;
import id.icapps.savera.util.PendingUploadQueue;
import id.icapps.savera.util.GB;

public class MyProfile extends Fragment {
    private static final Logger LOG = LoggerFactory.getLogger(MyProfile.class);
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final int MAX_NETWORK_ATTEMPTS = 3;
    private static final long RETRY_BACKOFF_BASE_MS = 750L;
    private static final long PROFILE_AUTO_REFRESH_MAX_AGE_MS = 15 * 60 * 1000L;
    private TextView textNama, textNik, textDepartemen, textMess, textLocalSyncStatus, textLocalSyncDetail, textUploadQueueStatus, textUploadQueueDetail;
    private ImageView imageProfile;
    private LocalStorage localStorage;
    private int companyId;
    private int employeeId;
    private String employeePhoto;

    public static final int REQUEST_ID_MULTIPLE_PERMISSIONS = 101;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.my_profile, container, false);

        textNama = view.findViewById(R.id.textNama);
        textNik = view.findViewById(R.id.textNik);
        textDepartemen = view.findViewById(R.id.textDepartemen);
        textMess = view.findViewById(R.id.textMess);
        textLocalSyncStatus = view.findViewById(R.id.textLocalSyncStatus);
        textLocalSyncDetail = view.findViewById(R.id.textLocalSyncDetail);
        textUploadQueueStatus = view.findViewById(R.id.textUploadQueueStatus);
        textUploadQueueDetail = view.findViewById(R.id.textUploadQueueDetail);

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
                if (jsonEmployee.has("id") && !jsonEmployee.getString("id").equals("null")) {
                    companyId = jsonEmployee.getInt("company_id");
                    employeeId = jsonEmployee.getInt("id");
                }
                if (jsonEmployee.has("photo") && !jsonEmployee.getString("photo").equals("null")) {
                    employeePhoto = jsonEmployee.getString("photo");
                }
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        }
        refreshNetworkSyncStatus();
        refreshUploadQueueStatus();

        imageProfile = view.findViewById(R.id.imageProfile);
        imageProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                chooseImage(getActivity());
            }
        });

        showImage();

        ImageButton btnBack = view.findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(0);
            }
        });

        Button btnAbout = view.findViewById(R.id.btnAbout);
        btnAbout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(5);
            }
        });

        Button btnTerms = view.findViewById(R.id.btnTerms);
        btnTerms.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(6);
            }
        });

        Button btnPrivacy = view.findViewById(R.id.btnPrivacy);
        btnPrivacy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                assert getActivity() != null;
                ((HomeActivity) getActivity()).changeViewPagerPostition(7);
            }
        });

        Button btnLogout = view.findViewById(R.id.btnLogout);
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                appLogout();
            }
        });

        if (!localStorage.getToken().isEmpty() && shouldRefreshProfileOnOpen()) {
            getProfile();
        }

        return view;
    }

    private void appLogout() {
        String url = getString(R.string.base_url) + "/logout";

        new Thread(new Runnable() {
            @Override
            public void run() {
                Http http = new Http(requireActivity(), url);
                http.setMethod("post");
                http.setToken(true);
                http.send();

                Activity activity = getActivity();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            localStorage.setToken("");
                            localStorage.setEmployee("");
                            localStorage.setDevice("");
                            localStorage.setAdmin(false);
                            GBApplication.quit();
                        }
                    });
                }
            }
        }).start();
    }

    private void chooseImage(Context context) {
        final CharSequence[] optionsMenu = {"Take Photo", "Choose from Gallery", "Exit"};

        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        builder.setItems(optionsMenu, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
                if (optionsMenu[i].equals("Take Photo")) {
                    Intent takePicture = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                    startActivityForResult(takePicture, 0);
                } else if (optionsMenu[i].equals("Choose from Gallery")) {
                    Intent pickPhoto = new Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                    startActivityForResult(pickPhoto, 1);
                } else if (optionsMenu[i].equals("Exit")) {
                    dialogInterface.dismiss();
                }
            }
        });
        builder.show();
    }

    private static Bitmap resizeImage(Bitmap image, int maxWidth, int maxHeight) {
        if (maxHeight > 0 && maxWidth > 0) {
            int width = image.getWidth();
            int height = image.getHeight();

            float ratioBitmap = (float) width / (float) height;
            float ratioMax = (float) maxWidth / (float) maxHeight;

            int finalWidth = maxWidth;
            int finalHeight = maxHeight;

            if (ratioMax > ratioBitmap) {
                finalWidth = (int) ((float) maxHeight * ratioBitmap);
            } else {
                finalHeight = (int) ((float) maxWidth / ratioBitmap);
            }

            return Bitmap.createScaledBitmap(image, finalWidth, finalHeight, true);
        } else {
            return image;
        }
    }

    private void saveImage(Bitmap photo) {
        try {
            String fileName = FileUtils.makeValidFileName("Profile-" + textNik.getText() + "-" + (System.currentTimeMillis() / 1000) + ".jpg");
            File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
            FileOutputStream fOut = new FileOutputStream(targetFile);

            photo = resizeImage(photo, 240, 240);
            photo.compress(Bitmap.CompressFormat.JPEG, 78, fOut);

            fOut.flush();
            fOut.close();

            if (targetFile.isFile()) {
                uploadImage(targetFile, fileName);
            }

            // GB.toast(getActivity(), "Profile picture saved", Toast.LENGTH_LONG, GB.INFO);
        } catch (IOException e) {
            LOG.error("Error getting profile picture", e);
        }
    }

    private void uploadImage(File targetFile, String fileName) {
        String lineEnd = "\r\n";
        String twoHyphens = "--";
        String boundary = "*****";

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    for (URL sUrl : ApiUrl.candidateUrls(getString(R.string.base_url) + "/avatar")) {
                        for (int attempt = 1; attempt <= MAX_NETWORK_ATTEMPTS; attempt++) {
                            HttpURLConnection conn = null;
                            FileInputStream fileInputStream = null;
                            DataOutputStream dos = null;
                            try {
                                fileInputStream = new FileInputStream(targetFile);
                                conn = (HttpURLConnection) sUrl.openConnection();
                                conn.setRequestMethod("POST");
                                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                                conn.setReadTimeout(READ_TIMEOUT_MS);
                                conn.setUseCaches(false);
                                conn.setChunkedStreamingMode(0);
                                conn.setRequestProperty("ENCTYPE", "multipart/form-data");
                                conn.setRequestProperty("Content-Type", "multipart/form-data;boundary=" + boundary);
                                conn.setRequestProperty("Accept", "application/json");
                                conn.setRequestProperty("Connection", "Keep-Alive");
                                conn.setRequestProperty("company", getContext().getResources().getString(R.string.base_company));
                                conn.setRequestProperty("Authorization", "Bearer " + localStorage.getToken());
                                conn.setDoOutput(true);

                                dos = new DataOutputStream(conn.getOutputStream());
                                dos.writeBytes(twoHyphens + boundary + lineEnd);
                                dos.writeBytes("Content-Disposition: form-data; name=\"photo\";filename=\"" + fileName + "\"" + lineEnd);
                                dos.writeBytes(lineEnd);

                                byte[] buffer = new byte[64 * 1024];
                                int bytesRead;
                                while ((bytesRead = fileInputStream.read(buffer)) != -1) {
                                    dos.write(buffer, 0, bytesRead);
                                }

                                dos.writeBytes(lineEnd);
                                dos.writeBytes(twoHyphens + boundary + lineEnd);
                                dos.writeBytes("Content-Disposition: form-data; name=\"company_id\"" + lineEnd);
                                dos.writeBytes(lineEnd);
                                dos.writeBytes(String.valueOf(companyId));
                                dos.writeBytes(lineEnd);
                                dos.writeBytes(twoHyphens + boundary + lineEnd);
                                dos.writeBytes("Content-Disposition: form-data; name=\"employee_id\"" + lineEnd);
                                dos.writeBytes(lineEnd);
                                dos.writeBytes(String.valueOf(employeeId));
                                dos.writeBytes(lineEnd);
                                dos.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd);

                                dos.flush();

                                int statusCode = conn.getResponseCode();
                                String responseBody = readResponseBody(conn, statusCode);

                                Log.d("HttpURL", "Url: " + sUrl);
                                Log.d("HttpURL", "status: " + statusCode);
                                for (Map.Entry<String, List<String>> header : conn.getHeaderFields().entrySet()) {
                                    Log.d("HttpURL", header.getKey() + ": " + header.getValue());
                                }
                                if (responseBody != null) {
                                    Log.d("HttpURL", "response: " + responseBody);
                                }

                                if (statusCode >= 200 && statusCode <= 299) {
                                    Activity activity = getActivity();
                                    if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                                        activity.runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                GB.toast(getActivity(), "Profile picture uploaded", Toast.LENGTH_LONG, GB.INFO);
                                            }
                                        });
                                    }
                                    refreshUploadNotificationState();
                                    getProfile(true);
                                    return;
                                }

                                if (!shouldRetryNetwork(statusCode) || attempt == MAX_NETWORK_ATTEMPTS) {
                                    Activity activity = getActivity();
                                    if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                                        activity.runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                GB.toast(getActivity(), "Profile picture upload failed", Toast.LENGTH_LONG, GB.ERROR);
                                            }
                                        });
                                    }
                                    showUploadPendingNotification();
                                    return;
                                }
                            } catch (Exception e) {
                                LOG.error("Upload file to server error: ", e);
                                if (attempt == MAX_NETWORK_ATTEMPTS) {
                                    Activity activity = getActivity();
                                    if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                                        activity.runOnUiThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                GB.toast(getActivity(), "Profile picture upload failed", Toast.LENGTH_LONG, GB.ERROR);
                                            }
                                        });
                                    }
                                    showUploadPendingNotification();
                                    break;
                                }
                            } finally {
                                if (dos != null) {
                                    try {
                                        dos.close();
                                    } catch (IOException ignored) {
                                    }
                                }
                                if (fileInputStream != null) {
                                    try {
                                        fileInputStream.close();
                                    } catch (IOException ignored) {
                                    }
                                }
                                if (conn != null) {
                                    conn.disconnect();
                                }
                            }

                            sleepBeforeRetry(attempt);
                        }
                    }
                } catch (MalformedURLException e) {
                    LOG.error("URL file error: ", e);
                }
            }
        }).start();
    }

    private void showImage() {
        if (employeePhoto == null || employeePhoto.equals("null")) return;
        try {
            String fileName = FileUtils.makeValidFileName(employeePhoto.replace("avatar/", ""));
            File targetFile = new File(FileUtils.getExternalFilesDir(), fileName);
            if (targetFile.exists()) {
                Bitmap photo = ImageUtils.decodeSampledBitmapFromFile(targetFile.getPath(), 320, 320);
                imageProfile.setImageBitmap(photo);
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
                                LOG.error("download image error: ", e);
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

    private String readResponseBody(HttpURLConnection conn, int statusCode) throws IOException {
        InputStreamReader isr;
        if (statusCode >= 200 && statusCode <= 299) {
            isr = new InputStreamReader(conn.getInputStream());
        } else if (conn.getErrorStream() != null) {
            isr = new InputStreamReader(conn.getErrorStream());
        } else {
            return null;
        }

        BufferedReader br = new BufferedReader(isr);
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line);
        }
        br.close();
        return sb.toString();
    }

    private void getProfile() {
        getProfile(false);
    }

    private void getProfile(boolean bypassCache) {
        String url = getString(R.string.base_url) + "/profile";

        new Thread(new Runnable() {
            @Override
            public void run() {
                Http http = new Http(requireActivity(), url);
                http.setMethod("get");
                http.setToken(true);
                http.setCacheTtlSeconds(900);
                http.setBypassCache(bypassCache);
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
                                    refreshNetworkSyncStatus();
                                    refreshUploadQueueStatus();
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
                                refreshNetworkSyncStatus();
                                refreshUploadQueueStatus();
                            } else {
                                toast(requireActivity(), "Error get user profile", Toast.LENGTH_SHORT, GB.ERROR);
                                refreshNetworkSyncStatus();
                                refreshUploadQueueStatus();
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void refreshNetworkSyncStatus() {
        if (textLocalSyncStatus == null || textLocalSyncDetail == null || getContext() == null) {
            return;
        }

        boolean hasSyncedConfig = localStorage.hasSyncedApiConfig();
        String localApiUrl = localStorage.getApiLocalUrl();
        String activeBaseUrl = localStorage.getApiActiveBaseUrl();
        String activeRoute = activeBaseUrl.equalsIgnoreCase(localApiUrl) && !localApiUrl.isEmpty() ? "local" : "public";

        if (hasSyncedConfig && !localApiUrl.isEmpty()) {
            textLocalSyncStatus.setText(getString(R.string.profile_local_sync_ok));
            textLocalSyncStatus.setTextColor(Color.parseColor("#1E6B3A"));
            textLocalSyncStatus.setBackgroundColor(Color.parseColor("#EAF7EE"));
            textLocalSyncDetail.setText(getString(R.string.profile_local_sync_detail, localApiUrl, activeRoute));
            return;
        }

        if (hasSyncedConfig) {
            textLocalSyncStatus.setText(getString(R.string.profile_local_sync_missing_local));
            textLocalSyncStatus.setTextColor(Color.parseColor("#8C5A12"));
            textLocalSyncStatus.setBackgroundColor(Color.parseColor("#FFF4DE"));
            textLocalSyncDetail.setText(getString(R.string.profile_local_sync_detail_unsynced));
            return;
        }

        textLocalSyncStatus.setText(getString(R.string.profile_local_sync_not_ready));
        textLocalSyncStatus.setTextColor(Color.parseColor("#8A1C1C"));
        textLocalSyncStatus.setBackgroundColor(Color.parseColor("#FDECEC"));
        textLocalSyncDetail.setText(getString(R.string.profile_local_sync_detail_unsynced));
    }

    private boolean shouldRefreshProfileOnOpen() {
        String employee = localStorage.getEmployee();
        return employee == null || employee.isBlank() || !localStorage.hasFreshUserContext(PROFILE_AUTO_REFRESH_MAX_AGE_MS);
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
            refreshUploadQueueStatus();
        }
    }

    private void refreshUploadQueueStatus() {
        if (textUploadQueueStatus == null || textUploadQueueDetail == null || getContext() == null) {
            return;
        }

        JSONObject summary = PendingUploadQueue.summary(getContext());
        int pending = summary.optInt("pending", 0);
        int sending = summary.optInt("sending", 0);
        int failed = summary.optInt("failed", 0);
        String lastStatus = summary.optString("last_status", "");
        String lastKind = summary.optString("last_kind", "");

        if (failed > 0) {
            textUploadQueueStatus.setText(getString(R.string.profile_upload_queue_failed));
            textUploadQueueStatus.setTextColor(Color.parseColor("#8A1C1C"));
            textUploadQueueStatus.setBackgroundColor(Color.parseColor("#FDECEC"));
        } else if ((pending + sending) > 0) {
            textUploadQueueStatus.setText(getString(R.string.profile_upload_queue_pending));
            textUploadQueueStatus.setTextColor(Color.parseColor("#8C5A12"));
            textUploadQueueStatus.setBackgroundColor(Color.parseColor("#FFF4DE"));
        } else {
            textUploadQueueStatus.setText(getString(R.string.profile_upload_queue_ok));
            textUploadQueueStatus.setTextColor(Color.parseColor("#1E6B3A"));
            textUploadQueueStatus.setBackgroundColor(Color.parseColor("#EAF7EE"));
        }

        String detail = getString(R.string.profile_upload_queue_detail, pending, sending, failed);
        if (!lastStatus.isEmpty() && !lastKind.isEmpty()) {
            detail = detail + "\n" + getString(R.string.profile_upload_queue_last, lastKind, lastStatus);
        }
        textUploadQueueDetail.setText(detail);
    }

    private String buildUploadPendingNotificationText(Context context) {
        JSONObject summary = PendingUploadQueue.summary(context);
        return "Sinkronisasi tertunda. Pending "
                + summary.optInt("pending", 0)
                + ", sending "
                + summary.optInt("sending", 0)
                + ", gagal "
                + summary.optInt("failed", 0)
                + ".";
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshNetworkSyncStatus();
        refreshUploadQueueStatus();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        switch (requestCode) {
            case REQUEST_ID_MULTIPLE_PERMISSIONS:
                if (ContextCompat.checkSelfPermission(requireContext(),
                        Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    GB.toast(getActivity(), "FlagUp Requires Access to Camara.", Toast.LENGTH_LONG, GB.INFO);
                } else if (ContextCompat.checkSelfPermission(requireContext(),
                        Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    GB.toast(getActivity(), "FlagUp Requires Access to Your Storage.", Toast.LENGTH_LONG, GB.INFO);
                } else {
                    chooseImage(requireContext());
                }
                break;
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_CANCELED) {
            switch (requestCode) {
                case 0:
                    if (resultCode == Activity.RESULT_OK && data != null) {
                        Bitmap selectedImage = (Bitmap) data.getExtras().get("data");
                        imageProfile.setImageBitmap(selectedImage);

                        if (selectedImage != null) {
                            saveImage(selectedImage);
                        }
                    }
                    break;
                case 1:
                    if (resultCode == Activity.RESULT_OK && data != null) {
                        Uri uriImage = data.getData();
                        String[] filePathColumn = {MediaStore.Images.Media.DATA};
                        if (uriImage != null) {
                            Cursor cursor = requireContext().getContentResolver().query(uriImage, filePathColumn, null, null, null);
                            if (cursor != null) {
                                cursor.moveToFirst();

                                int columnIndex = cursor.getColumnIndex(filePathColumn[0]);
                                String picturePath = cursor.getString(columnIndex);
                                Bitmap selectedImage = BitmapFactory.decodeFile(picturePath);
                                imageProfile.setImageBitmap(selectedImage);
                                cursor.close();

                                if (selectedImage != null) {
                                    saveImage(selectedImage);
                                }
                            }
                        }
                    }
                    break;
            }
        }
    }
}
