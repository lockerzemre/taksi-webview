package com.taksi.webview;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String TARGET_URL = "https://m.uber.com";
    private static final String PREFS_NAME = "TaksiAccountsPrefs";
    private static final String KEY_ACCOUNTS = "saved_accounts_json";

    private WebView webView;
    private SharedPreferences prefs;

    // Her hesap geçişinde veya sıfırlamada farklı tarayıcı kimliği
    private final String[] userAgents = new String[]{
            "Mozilla/5.0 (Linux; Android 13; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.6099.144 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.6167.101 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 12; Redmi Note 11) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.6045.163 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 13; SM-A546E) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.6261.64 Mobile Safari/537.36"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        webView = findViewById(R.id.webView);
        Button btnReset = findViewById(R.id.btnReset);
        Button btnAccounts = findViewById(R.id.btnAccounts);

        setupWebView();

        btnReset.setOnClickListener(v -> {
            clearSessionData();
            applyUserAgent(String.valueOf(System.currentTimeMillis()));
            webView.loadUrl(TARGET_URL);
            Toast.makeText(this, "Oturum sıfırlandı", Toast.LENGTH_SHORT).show();
        });

        btnAccounts.setOnClickListener(v -> showAccountsDialog());

        webView.loadUrl(TARGET_URL);
    }

    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setGeolocationEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient());
    }

    private void clearSessionData() {
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.removeAllCookies(null);
        cookieManager.flush();

        WebStorage.getInstance().deleteAllData();
        webView.clearCache(true);
        webView.clearHistory();
        webView.clearFormData();
    }

    private void applyUserAgent(String accountKey) {
        int index = Math.abs(accountKey.hashCode()) % userAgents.length;
        webView.getSettings().setUserAgentString(userAgents[index]);
    }

    private JSONObject getAccountsJson() {
        try {
            String raw = prefs.getString(KEY_ACCOUNTS, "{}");
            return new JSONObject(raw);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private void saveAccountsJson(JSONObject obj) {
        prefs.edit().putString(KEY_ACCOUNTS, obj.toString()).apply();
    }

    private void showAccountsDialog() {
        JSONObject accounts = getAccountsJson();
        List<String> names = new ArrayList<>();
        Iterator<String> keys = accounts.keys();
        while (keys.hasNext()) {
            names.add(keys.next());
        }

        List<String> menuItems = new ArrayList<>();
        menuItems.add("+ Mevcut Hesabı Kaydet");
        for (String name : names) {
            menuItems.add("Geçiş Yap: " + name);
        }
        if (!names.isEmpty()) {
            menuItems.add("Hesap Sil...");
        }

        new AlertDialog.Builder(this)
                .setTitle("Kayıtlı Hesaplar")
                .setItems(menuItems.toArray(new String[0]), (dialog, which) -> {
                    String selected = menuItems.get(which);
                    if (selected.equals("+ Mevcut Hesabı Kaydet")) {
                        showSaveAccountDialog();
                    } else if (selected.equals("Hesap Sil...")) {
                        showDeleteAccountDialog(names);
                    } else {
                        String accountName = selected.replace("Geçiş Yap: ", "");
                        switchToAccount(accountName);
                    }
                })
                .show();
    }

    private void showSaveAccountDialog() {
        final EditText input = new EditText(this);
        input.setHint("Örn: Hesap 1");

        new AlertDialog.Builder(this)
                .setTitle("Hesabı Kaydet")
                .setMessage("Bu hesaba bir isim ver:")
                .setView(input)
                .setPositiveButton("Kaydet", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "İsim boş olamaz", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    CookieManager.getInstance().flush();
                    String cookies = CookieManager.getInstance().getCookie(TARGET_URL);
                    if (cookies == null || cookies.isEmpty()) {
                        Toast.makeText(this, "Kaydedilecek oturum bulunamadı", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        JSONObject accounts = getAccountsJson();
                        accounts.put(name, cookies);
                        saveAccountsJson(accounts);
                        Toast.makeText(this, name + " kaydedildi", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Kayıt hatası", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void switchToAccount(String accountName) {
        try {
            JSONObject accounts = getAccountsJson();
            String cookieString = accounts.optString(accountName, "");
            if (cookieString.isEmpty()) {
                Toast.makeText(this, "Hesap verisi bulunamadı", Toast.LENGTH_SHORT).show();
                return;
            }

            clearSessionData();
            applyUserAgent(accountName);

            CookieManager cookieManager = CookieManager.getInstance();
            String[] cookies = cookieString.split(";");
            for (String cookie : cookies) {
                cookieManager.setCookie(TARGET_URL, cookie.trim());
            }
            cookieManager.flush();

            webView.loadUrl(TARGET_URL);
            Toast.makeText(this, accountName + " açılıyor...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Geçiş sırasında hata oluştu", Toast.LENGTH_SHORT).show();
        }
    }

    private void showDeleteAccountDialog(List<String> names) {
        new AlertDialog.Builder(this)
                .setTitle("Silinecek Hesabı Seç")
                .setItems(names.toArray(new String[0]), (dialog, which) -> {
                    String toDelete = names.get(which);
                    JSONObject accounts = getAccountsJson();
                    accounts.remove(toDelete);
                    saveAccountsJson(accounts);
                    Toast.makeText(this, toDelete + " silindi", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
