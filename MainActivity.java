package com.example.shadowing;

import android.Manifest;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import java.util.Scanner;
import java.util.Locale;
import java.net.*;
import org.json.*;

public class MainActivity extends Activity {
  android.speech.tts.TextToSpeech tts;
  boolean uk;
  float rate = 1;

  void applyVoice() {
    tts.setLanguage(uk ? Locale.UK : Locale.US);
    tts.setSpeechRate(rate);
  }
  WebView web;

  android.view.View full;
  WebChromeClient.CustomViewCallback fullCb;

  String link = "";

  @Override protected void onNewIntent(android.content.Intent in) {
    super.onNewIntent(in);
    String t = in.getStringExtra(android.content.Intent.EXTRA_TEXT);
    if (t != null) web.evaluateJavascript("shared(" + JSONObject.quote(t) + ")", null);
  }

  @Override public void onBackPressed() {
    if (full != null) { fullCb.onCustomViewHidden(); hideFull(); return; }
    web.evaluateJavascript("back()", handled -> { if (!"true".equals(handled)) finish(); });
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
    tts = new android.speech.tts.TextToSpeech(this, st -> { if (st == 0) applyVoice(); });
    WebView w = new WebView(this);
    web = w;
    String first = getIntent().getStringExtra(android.content.Intent.EXTRA_TEXT);
    if (first != null) link = first;
    w.getSettings().setJavaScriptEnabled(true);
    w.getSettings().setDomStorageEnabled(true);
    w.getSettings().setMediaPlaybackRequiresUserGesture(false);
    w.setWebChromeClient(new WebChromeClient() {
      android.app.AlertDialog.Builder box(String msg, JsResult r) {
        return new android.app.AlertDialog.Builder(MainActivity.this).setMessage(msg)
            .setPositiveButton("موافق", (d, k) -> r.confirm()).setOnCancelListener(d -> r.cancel());
      }
      @Override public boolean onJsAlert(WebView v, String u, String msg, JsResult r) { box(msg, r).show(); return true; }
      @Override public boolean onJsConfirm(WebView v, String u, String msg, JsResult r) {
        box(msg, r).setNegativeButton("إلغاء", (d, k) -> r.cancel()).show(); return true;
      }
      @Override public boolean onJsPrompt(WebView v, String u, String msg, String def, JsPromptResult r) {
        android.widget.EditText in = new android.widget.EditText(MainActivity.this);
        in.setText(def);
        box(msg, r).setView(in).setPositiveButton("موافق", (d, k) -> r.confirm(in.getText().toString()))
            .setNegativeButton("إلغاء", (d, k) -> r.cancel()).show();
        return true;
      }
      @Override public void onShowCustomView(android.view.View v, CustomViewCallback cb) {
        full = v; fullCb = cb; v.setBackgroundColor(0xff000000);
        ((android.view.ViewGroup) getWindow().getDecorView()).addView(v, new android.view.ViewGroup.LayoutParams(-1, -1));
        getWindow().getDecorView().setSystemUiVisibility(5894);
        setRequestedOrientation(6);
      }
      @Override public void onHideCustomView() { hideFull(); }
      @Override public void onPermissionRequest(PermissionRequest r) { r.grant(r.getResources()); }
    });
    w.addJavascriptInterface(new Object() {
      @JavascriptInterface public void fetch(String id) {
        new Thread(() -> {
          String text = "";
          try { text = captions(id); } catch (Exception e) { android.util.Log.e("captions", "failed", e); }
          String js = "got(" + JSONObject.quote(text) + ")";
          w.post(() -> w.evaluateJavascript(js, null));
        }).start();
      }
      @JavascriptInterface public void get(int key, String url) {
        if (!url.startsWith("https://translate.googleapis.com/") && !url.startsWith("https://api.dictionaryapi.dev/") && !url.startsWith("https://raw.githubusercontent.com/openlanguageprofiles/")) return;
        new Thread(() -> {
          String text = "";
          try { text = http(url, null); } catch (Exception e) { android.util.Log.e("get", "failed", e); }
          String js = "reply(" + key + "," + JSONObject.quote(text) + ")";
          w.post(() -> w.evaluateJavascript(js, null));
        }).start();
      }
      @JavascriptInterface public void copy(String t) {
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("ShadowNote", t));
      }
      @JavascriptInterface public void backup(String data) {
        pending = data;
        startActivityForResult(new android.content.Intent("android.intent.action.CREATE_DOCUMENT").addCategory("android.intent.category.OPENABLE")
            .setType("application/json").putExtra("android.intent.extra.TITLE", "shadownote-backup.json"), 2);
      }
      @JavascriptInterface public void restore() {
        startActivityForResult(new android.content.Intent("android.intent.action.OPEN_DOCUMENT").addCategory("android.intent.category.OPENABLE").setType("*/*"), 3);
      }
      @JavascriptInterface public boolean speaking() { return tts.isSpeaking(); }
      @JavascriptInterface public String pendingLink() { String t = link; link = ""; return t; }
      @JavascriptInterface public String paste() {
        android.content.ClipData c = ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
        return c == null || c.getItemCount() == 0 ? "" : String.valueOf(c.getItemAt(0).coerceToText(MainActivity.this));
      }
      @JavascriptInterface public void pickText() {
        startActivityForResult(new android.content.Intent("android.intent.action.OPEN_DOCUMENT").addCategory("android.intent.category.OPENABLE").setType("*/*"), 4);
      }
      @JavascriptInterface public boolean hasVoice(boolean british) { return tts.isLanguageAvailable(british ? Locale.UK : Locale.US) >= 1; }
      @JavascriptInterface public void voice(boolean british, float rate) {
        uk = british;
        MainActivity.this.rate = rate;
        applyVoice();
      }
      @JavascriptInterface public void awake(boolean on) { w.post(() -> w.setKeepScreenOn(on)); }
      @JavascriptInterface public void hush() { tts.stop(); }
      @JavascriptInterface public void say(String word) { tts.speak(word, 0, null, "w"); }
    }, "Android");
    setContentView(w);
    w.setFitsSystemWindows(true);
    try (Scanner s = new Scanner(getAssets().open("index.html"), "UTF-8")) {
      w.loadDataWithBaseURL("https://com.example.shadowing/", s.useDelimiter("\\A").next(), "text/html", "utf-8", null);
    } catch (Exception e) { throw new RuntimeException(e); }
  }

  String pending;

  @Override protected void onActivityResult(int req, int res, android.content.Intent d) {
    if (res != RESULT_OK || d == null || d.getData() == null) return;
    try {
      if (req == 2) {
        try (java.io.OutputStream o = getContentResolver().openOutputStream(d.getData(), "wt")) { o.write(pending.getBytes("UTF-8")); }
      } else if (req == 4) {
        try (Scanner sc = new Scanner(getContentResolver().openInputStream(d.getData()), "UTF-8")) {
          web.evaluateJavascript("srt(" + JSONObject.quote(sc.useDelimiter("\\A").next()) + ")", null);
        }
      } else if (req == 3) {
        try (Scanner sc = new Scanner(getContentResolver().openInputStream(d.getData()), "UTF-8")) {
          web.evaluateJavascript("restored(" + JSONObject.quote(sc.useDelimiter("\\A").next()) + ")", null);
        }
      }
    } catch (Exception e) { android.util.Log.e("backup", "failed", e); }
  }

  void hideFull() {
    if (full == null) return;
    ((android.view.ViewGroup) getWindow().getDecorView()).removeView(full);
    full = null;
    getWindow().getDecorView().setSystemUiVisibility(0);
    setRequestedOrientation(-1);
  }

  static String http(String url, String body) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(15000);
    c.setReadTimeout(15000);
    c.setRequestProperty("User-Agent", "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip");
    if (body != null) {
      c.setDoOutput(true);
      c.setRequestProperty("Content-Type", "application/json");
      c.getOutputStream().write(body.getBytes("UTF-8"));
    }
    try (Scanner s = new Scanner(c.getInputStream(), "UTF-8")) { return s.useDelimiter("\\A").next(); }
  }

  static String captions(String id) throws Exception {
    String body = new JSONObject().put("videoId", id).put("context", new JSONObject().put("client",
        new JSONObject().put("clientName", "ANDROID").put("clientVersion", "20.10.38"))).toString();
    JSONArray tracks = new JSONObject(http("https://www.youtube.com/youtubei/v1/player", body))
        .getJSONObject("captions").getJSONObject("playerCaptionsTracklistRenderer").getJSONArray("captionTracks");
    String url = null;
    for (int i = 0; i < tracks.length(); i++) {
      JSONObject t = tracks.getJSONObject(i);
      if (!t.getString("languageCode").startsWith("en")) continue;
      if (url == null || !"asr".equals(t.optString("kind"))) url = t.getString("baseUrl");
    }
    JSONArray ev = new JSONObject(http(url.replaceAll("&fmt=[^&]*", "") + "&fmt=json3", null)).getJSONArray("events");
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < ev.length(); i++) {
      JSONArray segs = ev.getJSONObject(i).optJSONArray("segs");
      if (segs == null) continue;
      StringBuilder line = new StringBuilder();
      for (int j = 0; j < segs.length(); j++) line.append(segs.getJSONObject(j).optString("utf8"));
      String t = line.toString().replace('\n', ' ').trim();
      if (t.isEmpty()) continue;
      long ms = ev.getJSONObject(i).getLong("tStartMs");
      out.append(String.format(Locale.US, "%d:%04.1f %s\n", ms / 60000, (ms % 60000) / 1000.0, t));
    }
    return out.toString();
  }
}
