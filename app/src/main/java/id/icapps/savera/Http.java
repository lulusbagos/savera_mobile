package id.icapps.savera;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.Map;

import id.icapps.savera.util.ApiEndpointResolver;

public class Http {
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_BACKOFF_BASE_MS = 750L;
    private static final long SLOW_PUBLIC_RESPONSE_MS = 4000L;
    private static final String CACHE_PREFS = "STORAGE_HTTP_CACHE";

    Context context;
    private String url, method = "GET", data = null, response = null;
    private Integer statusCode = 0;
    private Boolean token = false;
    private boolean bypassCache = false;
    private int cacheTtlSeconds = 0;
    private LocalStorage localStorage;

    public Http(Context context, String url) {
        this.context = context;
        this.url = url;
        this.localStorage = new LocalStorage(context);
    }

    public void setMethod(String method) {
        this.method = method.toUpperCase();
    }

    public void setData(String data) {
        this.data = data;
    }

    public void setToken(Boolean token) {
        this.token = token;
    }

    public void setBypassCache(boolean bypassCache) {
        this.bypassCache = bypassCache;
    }

    public void setCacheTtlSeconds(int cacheTtlSeconds) {
        this.cacheTtlSeconds = Math.max(cacheTtlSeconds, 0);
    }

    public String getResponse() {
        return this.response;
    }

    public Integer getStatusCode() {
        return this.statusCode;
    }

    public void send() {
        this.response = null;
        this.statusCode = 0;

        IOException lastException = null;
        if (loadCachedResponse()) {
            return;
        }

        try {
            for (URL candidateUrl : ApiEndpointResolver.candidateUrls(this.context, this.url)) {
                for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                    HttpURLConnection conn = null;
                    try {
                        long startedAt = System.currentTimeMillis();
                        conn = (HttpURLConnection) candidateUrl.openConnection();
                        conn.setRequestMethod(this.method);
                        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                        conn.setReadTimeout(READ_TIMEOUT_MS);
                        conn.setUseCaches(false);
                        conn.setRequestProperty("Content-Type", "application/json");
                        conn.setRequestProperty("Accept", "application/json");
                        conn.setRequestProperty("Connection", "Keep-Alive");
                        conn.setRequestProperty("company", this.context.getResources().getString(R.string.base_company));

                        if (this.token) {
                            conn.setRequestProperty("Authorization", "Bearer " + this.localStorage.getToken());
                        }

                        if (!this.method.equals("GET")) {
                            conn.setDoOutput(true);
                        }

                        if (this.data != null) {
                            OutputStream os = conn.getOutputStream();
                            os.write(this.data.getBytes());
                            os.flush();
                            os.close();
                        }

                        this.statusCode = conn.getResponseCode();
                        long durationMs = System.currentTimeMillis() - startedAt;
                        syncApiConfig(conn, candidateUrl, durationMs);

                        InputStreamReader isr;
                        if (this.statusCode >= 200 && this.statusCode <= 299) {
                            isr = new InputStreamReader(conn.getInputStream());
                        } else if (conn.getErrorStream() != null) {
                            isr = new InputStreamReader(conn.getErrorStream());
                        } else {
                            isr = null;
                        }

                        if (isr != null) {
                            BufferedReader br = new BufferedReader(isr);
                            StringBuffer sb = new StringBuffer();
                            String line;
                            while ((line = br.readLine()) != null) {
                                sb.append(line);
                            }
                            br.close();
                            this.response = sb.toString();
                        } else {
                            this.response = null;
                        }

                        if (BuildConfig.DEBUG) {
                            Log.d("HttpURL", "Url: " + candidateUrl);
                            Log.d("HttpURL", "status: " + this.statusCode);
                            for (Map.Entry<String, List<String>> header : conn.getHeaderFields().entrySet()) {
                                Log.d("HttpURL", header.getKey() + ": " + header.getValue());
                            }
                            if (this.data != null) Log.d("HttpURL", "request: " + this.data);
                            if (this.response != null) Log.d("HttpURL", "response: " + this.response);
                        }

                        if (!shouldRetry(this.statusCode) || attempt == MAX_ATTEMPTS) {
                            storeCachedResponse();
                            return;
                        }
                    } catch (IOException e) {
                        lastException = e;
                        if (attempt == MAX_ATTEMPTS) {
                            break;
                        }
                    } finally {
                        if (conn != null) {
                            conn.disconnect();
                        }
                    }

                    sleepBeforeRetry(attempt);
                }
            }
        } catch (MalformedURLException e) {
            e.printStackTrace();
            return;
        }

        if (lastException != null) {
            lastException.printStackTrace();
        }
    }

    private boolean loadCachedResponse() {
        if (!shouldCache()) {
            return false;
        }

        SharedPreferences prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
        String cacheKey = cacheKey();
        long cachedAt = prefs.getLong(cacheKey + ":ts", 0L);
        long cacheAgeMs = System.currentTimeMillis() - cachedAt;
        long cacheTtlMs = cacheTtlSeconds * 1000L;

        if (cachedAt <= 0L || cacheAgeMs > cacheTtlMs) {
            return false;
        }

        this.response = prefs.getString(cacheKey + ":body", null);
        if (this.response == null) {
            return false;
        }

        this.statusCode = 200;
        if (BuildConfig.DEBUG) {
            Log.d("HttpURL", "Cache hit: " + this.url);
        }
        return true;
    }

    private void storeCachedResponse() {
        if (!shouldCache() || this.statusCode == null || this.statusCode != 200 || this.response == null) {
            return;
        }

        SharedPreferences prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
        prefs.edit()
                .putString(cacheKey() + ":body", this.response)
                .putLong(cacheKey() + ":ts", System.currentTimeMillis())
                .apply();
    }

    private boolean shouldCache() {
        return !bypassCache && "GET".equals(this.method) && this.cacheTtlSeconds > 0;
    }

    private String cacheKey() {
        String tokenPart = this.token ? "token:" + hashOrEmpty(this.localStorage.getToken()) : "public";
        return this.method + "|" + this.url + "|" + tokenPart + "|company:" + this.context.getResources().getString(R.string.base_company);
    }

    private String hashOrEmpty(String value) {
        if (value == null || value.isEmpty()) {
            return "empty";
        }

        return Integer.toHexString(value.hashCode());
    }

    private boolean shouldRetry(int statusCode) {
        return statusCode == 408 || statusCode == 500 || statusCode == 502 || statusCode == 503 || statusCode == 504;
    }

    private void syncApiConfig(HttpURLConnection conn, URL candidateUrl, long durationMs) {
        if (conn == null || candidateUrl == null) {
            return;
        }

        String publicBaseUrl = headerValue(conn, "X-Savera-Public-Base-Url");
        String localBaseUrl = headerValue(conn, "X-Savera-Local-Base-Url");
        String preferredRoute = headerValue(conn, "X-Savera-Preferred-Route");
        String activeBaseUrl = ApiEndpointResolver.apiBaseUrl(candidateUrl);

        this.localStorage.syncApiConfig(publicBaseUrl, localBaseUrl, preferredRoute, activeBaseUrl);

        boolean requestSucceeded = this.statusCode != null && this.statusCode >= 200 && this.statusCode <= 299;
        boolean usedPublicRoute = !publicBaseUrl.isEmpty() && publicBaseUrl.equalsIgnoreCase(activeBaseUrl);
        boolean hasLocalRoute = !localBaseUrl.isEmpty();
        if (requestSucceeded && usedPublicRoute && hasLocalRoute && durationMs >= SLOW_PUBLIC_RESPONSE_MS) {
            this.localStorage.setApiActiveBaseUrl(localBaseUrl);
        }
    }

    private String headerValue(HttpURLConnection conn, String name) {
        String value = conn.getHeaderField(name);
        return value == null ? "" : value.trim();
    }

    private void sleepBeforeRetry(int attempt) {
        long delay = RETRY_BACKOFF_BASE_MS * attempt;
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
