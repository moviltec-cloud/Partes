package com.fatsur.partes;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {
  private WebView web;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this);
    setContentView(web);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.getSettings().setAllowFileAccess(true);

    web.addJavascriptInterface(new Object() {
      @JavascriptInterface
      public void sendPDFs(String json) {
        runOnUiThread(() -> sharePDFs(json));
      }
    }, "Android");

    web.setWebViewClient(new WebViewClient());
    web.loadUrl("file:///android_asset/public/index.html");
  }

  private void sharePDFs(String json) {
    try {
      JSONArray arr = new JSONArray(json);
      if (arr.length() == 0) {
        Toast.makeText(this, "No hay partes PDF para enviar.", Toast.LENGTH_LONG).show();
        return;
      }

      File dir = new File(getCacheDir(), "partes");
      if (!dir.exists() && !dir.mkdirs()) {
        throw new IllegalStateException("No se pudo crear la carpeta temporal de partes.");
      }

      ArrayList<Uri> uris = new ArrayList<>();
      for (int i = 0; i < arr.length(); i++) {
        JSONObject item = arr.getJSONObject(i);
        String nombre = new File(item.getString("nombre")).getName();
        byte[] data = android.util.Base64.decode(
          item.getString("base64"), android.util.Base64.DEFAULT
        );
        File pdf = new File(dir, nombre);
        try (FileOutputStream out = new FileOutputStream(pdf)) {
          out.write(data);
          out.flush();
        }
        Uri uri = FileProvider.getUriForFile(
          MainActivity.this, getPackageName() + ".fileprovider", pdf
        );
        uris.add(uri);
      }

      Intent send;
      if (uris.size() == 1) {
        send = new Intent(Intent.ACTION_SEND);
        send.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        send.setClipData(ClipData.newUri(getContentResolver(), "Parte FATSUR", uris.get(0)));
      } else {
        send = new Intent(Intent.ACTION_SEND_MULTIPLE);
        send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        ClipData clip = ClipData.newUri(getContentResolver(), "Parte FATSUR", uris.get(0));
        for (int i = 1; i < uris.size(); i++) {
          clip.addItem(new ClipData.Item(uris.get(i)));
        }
        send.setClipData(clip);
      }

      send.setType("application/pdf");
      send.putExtra(Intent.EXTRA_SUBJECT, "Parte(s) diario(s) FATSUR");
      send.putExtra(Intent.EXTRA_TEXT, "Adjunto el/los parte(s) diario(s) FATSUR.");
      send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

      Intent chooser = Intent.createChooser(send, "Enviar parte FATSUR");
      chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(chooser);

    } catch (Exception e) {
      Toast.makeText(
        MainActivity.this,
        "No se pudo abrir el envío del parte: " + e.getMessage(),
        Toast.LENGTH_LONG
      ).show();
    }
  }

  @Override
  public void onBackPressed() {
    if (web != null && web.canGoBack()) web.goBack();
    else super.onBackPressed();
  }
}
