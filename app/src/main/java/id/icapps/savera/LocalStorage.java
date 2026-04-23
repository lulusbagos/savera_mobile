package id.icapps.savera;

import android.content.Context;
import android.content.SharedPreferences;

public class LocalStorage {
    private static final String KEY_TOKEN = "TOKEN";
    private static final String KEY_DEVICE = "DEVICE";
    private static final String KEY_VERSION = "VERSION";
    private static final String KEY_EMPLOYEE = "EMPLOYEE";
    private static final String KEY_SHIFT = "SHIFT";
    private static final String KEY_USER = "USER";
    private static final String KEY_P5M = "P5M";
    private static final String KEY_ADMIN = "ADMIN";
    private static final String KEY_API_PUBLIC_URL = "API_PUBLIC_URL";
    private static final String KEY_API_LOCAL_URL = "API_LOCAL_URL";
    private static final String KEY_API_PREFERRED_ROUTE = "API_PREFERRED_ROUTE";
    private static final String KEY_API_ACTIVE_BASE_URL = "API_ACTIVE_BASE_URL";
    private static final String KEY_API_CONFIG_SYNCED_AT = "API_CONFIG_SYNCED_AT";
    private static final String KEY_USER_CONTEXT_SYNCED_AT = "USER_CONTEXT_SYNCED_AT";

    SharedPreferences sharedPreferences;
    SharedPreferences.Editor editor;
    Context context;
    String token;
    String device;
    String version;
    String employee;
    String shift;
    String user;
    String password;
    String p5m;
    boolean admin;

    public LocalStorage(Context context) {
        this.context = context;
        this.sharedPreferences = context.getSharedPreferences("STORAGE_LOGIN_API", Context.MODE_PRIVATE);
        this.editor = sharedPreferences.edit();
    }

    public String getToken() {
        this.token = sharedPreferences.getString(KEY_TOKEN, "");
        return this.token;
    }

    public void setToken(String token) {
        editor.putString(KEY_TOKEN, token);
        editor.commit();
        this.token = token;
    }

    public String getDevice() {
        this.device = sharedPreferences.getString(KEY_DEVICE, "");
        return this.device;
    }

    public void setDevice(String device) {
        editor.putString(KEY_DEVICE, device);
        editor.commit();
        this.device = device;
    }

    public String getVersion() {
        this.version = sharedPreferences.getString(KEY_VERSION, "");
        return this.version;
    }

    public void setVersion(String version) {
        editor.putString(KEY_VERSION, version);
        editor.commit();
        this.version = version;
    }

    public String getEmployee() {
        this.employee = sharedPreferences.getString(KEY_EMPLOYEE, "");
        return this.employee;
    }

    public void setEmployee(String employee) {
        editor.putString(KEY_EMPLOYEE, employee);
        editor.commit();
        this.employee = employee;
    }

    public String getShift() {
        this.shift = sharedPreferences.getString(KEY_SHIFT, "");
        return this.shift;
    }

    public void setShift(String shift) {
        editor.putString(KEY_SHIFT, shift);
        editor.commit();
        this.shift = shift;
    }

    public String getUser() {
        this.user = sharedPreferences.getString(KEY_USER, "");
        return this.user;
    }

    public void setUser(String user) {
        editor.putString(KEY_USER, user);
        editor.commit();
        this.user = user;
    }

    public String getPassword() {
        return "";
    }

    public void setPassword(String password) {
        editor.remove("PSWD");
        editor.commit();
        this.password = "";
    }

    public String getP5M() {
        this.p5m = sharedPreferences.getString(KEY_P5M, "");
        return this.p5m;
    }

    public void setP5M(String p5m) {
        editor.putString(KEY_P5M, p5m);
        editor.commit();
        this.p5m = p5m;
    }

    public boolean getAdmin() {
        this.admin = sharedPreferences.getBoolean(KEY_ADMIN, false);
        return this.admin;
    }

    public void setAdmin(boolean admin) {
        editor.putBoolean(KEY_ADMIN, admin);
        editor.commit();
        this.admin = admin;
    }

    public String getApiPublicUrl() {
        return sanitizeBaseUrl(sharedPreferences.getString(KEY_API_PUBLIC_URL, context.getString(R.string.base_url_public)));
    }

    public void setApiPublicUrl(String url) {
        editor.putString(KEY_API_PUBLIC_URL, sanitizeBaseUrl(url));
        editor.commit();
    }

    public String getApiLocalUrl() {
        return sanitizeBaseUrl(sharedPreferences.getString(KEY_API_LOCAL_URL, context.getString(R.string.base_url_local)));
    }

    public void setApiLocalUrl(String url) {
        editor.putString(KEY_API_LOCAL_URL, sanitizeBaseUrl(url));
        editor.commit();
    }

    public String getApiPreferredRoute() {
        String preferredRoute = sharedPreferences.getString(KEY_API_PREFERRED_ROUTE, context.getString(R.string.base_url_preferred_route));
        return normalizePreferredRoute(preferredRoute);
    }

    public void setApiPreferredRoute(String route) {
        editor.putString(KEY_API_PREFERRED_ROUTE, normalizePreferredRoute(route));
        editor.commit();
    }

    public String getApiActiveBaseUrl() {
        return sanitizeBaseUrl(sharedPreferences.getString(KEY_API_ACTIVE_BASE_URL, ""));
    }

    public void setApiActiveBaseUrl(String url) {
        editor.putString(KEY_API_ACTIVE_BASE_URL, sanitizeBaseUrl(url));
        editor.commit();
    }

    public boolean hasSyncedApiConfig() {
        return sharedPreferences.getLong(KEY_API_CONFIG_SYNCED_AT, 0L) > 0L;
    }

    public void syncApiConfig(String publicUrl, String localUrl, String preferredRoute, String activeBaseUrl) {
        SharedPreferences.Editor syncEditor = sharedPreferences.edit();
        boolean changed = false;

        String sanitizedPublicUrl = sanitizeBaseUrl(publicUrl);
        if (!sanitizedPublicUrl.isEmpty()) {
            syncEditor.putString(KEY_API_PUBLIC_URL, sanitizedPublicUrl);
            changed = true;
        }

        String sanitizedLocalUrl = sanitizeBaseUrl(localUrl);
        if (!sanitizedLocalUrl.isEmpty()) {
            syncEditor.putString(KEY_API_LOCAL_URL, sanitizedLocalUrl);
            changed = true;
        }

        String normalizedPreferredRoute = normalizePreferredRoute(preferredRoute);
        if (!normalizedPreferredRoute.isEmpty()) {
            syncEditor.putString(KEY_API_PREFERRED_ROUTE, normalizedPreferredRoute);
            changed = true;
        }

        String sanitizedActiveBaseUrl = sanitizeBaseUrl(activeBaseUrl);
        if (!sanitizedActiveBaseUrl.isEmpty()) {
            syncEditor.putString(KEY_API_ACTIVE_BASE_URL, sanitizedActiveBaseUrl);
            changed = true;
        }

        if (changed) {
            syncEditor.putLong(KEY_API_CONFIG_SYNCED_AT, System.currentTimeMillis());
            syncEditor.commit();
        }
    }

    public long getUserContextSyncedAt() {
        return sharedPreferences.getLong(KEY_USER_CONTEXT_SYNCED_AT, 0L);
    }

    public void markUserContextSynced() {
        editor.putLong(KEY_USER_CONTEXT_SYNCED_AT, System.currentTimeMillis());
        editor.commit();
    }

    public boolean hasFreshUserContext(long maxAgeMs) {
        if (maxAgeMs <= 0L) {
            return false;
        }

        long syncedAt = getUserContextSyncedAt();
        return syncedAt > 0L && (System.currentTimeMillis() - syncedAt) <= maxAgeMs;
    }

    private String sanitizeBaseUrl(String url) {
        if (url == null) {
            return "";
        }

        return url.trim().replaceAll("/+$", "");
    }

    private String normalizePreferredRoute(String route) {
        if (route == null) {
            return "public";
        }

        return "local".equalsIgnoreCase(route.trim()) ? "local" : "public";
    }
}
