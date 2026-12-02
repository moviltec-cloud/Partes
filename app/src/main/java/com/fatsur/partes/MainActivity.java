package com.fatsur.partes;

import android.content.Intent;
import android.content.ClipData;
import android.content.SharedPreferences;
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
  private SharedPreferences storage;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    storage = getSharedPreferences("fatsur_local_data", MODE_PRIVATE);
    web = new WebView(this);
    setContentView(web);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.getSettings().setAllowFileAccess(true);

    web.addJavascriptInterface(new Object() {
      @JavascriptInterface public void sendPDFs(String json) {
        runOnUiThread(() -> sharePDFs(json));
      }
      @JavascriptInterface public String getMonthData(String month) {
        return storage.getString("month_" + month, "");
      }
      @JavascriptInterface public void saveMonthData(String month, String json) {
        storage.edit().putString("month_" + month, json).apply();
      }
    }, "Android");

    web.setWebViewClient(new WebViewClient() {
      @Override public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);
        installDaySaveButtons();
      }
    });
    web.loadUrl("file:///android_asset/public/index.html");
  }

  private void installDaySaveButtons() {
    String js =
      "(function(){" +
      "if(window.__fatsurNativeSaveInstalled)return;window.__fatsurNativeSaveInstalled=true;" +
      "try{" +
      "var m=document.getElementById('mes');" +
      "if(m&&window.Android&&Android.getMonthData){" +
      "var saved=Android.getMonthData(m.value);" +
      "if(saved){localStorage.setItem('fatsur_'+m.value,saved);if(window.cargar)window.cargar();}" +
      "}" +
      "}catch(e){console.log('Restore FATSUR: '+e);}" +
      "var originalGuardar=window.guardar;" +
      "window.guardar=function(){" +
      "if(originalGuardar)originalGuardar();" +
      "try{var month=document.getElementById('mes').value;" +
      "var data=localStorage.getItem('fatsur_'+month);" +
      "if(data&&window.Android)Android.saveMonthData(month,data);" +
      "}catch(e){console.log('Save FATSUR: '+e);}" +
      "};" +
      "function addButtons(){" +
      "document.querySelectorAll('#dias .day').forEach(function(day,index){" +
      "if(day.querySelector('.native-save-day'))return;" +
      "var b=document.createElement('button');b.type='button';b.className='b5 native-save-day';" +
      "b.textContent='💾 GUARDAR DÍA';" +
      "b.addEventListener('click',function(){" +
      "try{" +
      "if(window.leerDias)window.leerDias();" +
      "var alertOriginal=window.alert;window.alert=function(){};" +
      "try{if(originalGuardar)originalGuardar();}finally{window.alert=alertOriginal;}" +
      "var month=document.getElementById('mes').value;" +
      "var data=localStorage.getItem('fatsur_'+month);" +
      "if(!data)throw new Error('No se pudieron preparar los datos del periodo');" +
      "Android.saveMonthData(month,data);" +
      "b.textContent='✅ DÍA GUARDADO';" +
      "var st=document.getElementById('estado');if(st)st.textContent='Día '+(index+1)+' guardado en este teléfono';" +
      "}catch(e){alert('No se pudo guardar este día: '+e.message);}" +
      "});" +
      "day.appendChild(b);" +
      "});" +
      "}" +
      "addButtons();" +
      "new MutationObserver(addButtons).observe(document.getElementById('dias')||document.body,{childList:true,subtree:true});" +
      "if(window.guardar){var wrapped=window.guardar;window.guardar=function(){wrapped();try{var month=document.getElementById('mes').value;Android.saveMonthData(month,localStorage.getItem('fatsur_'+month));}catch(e){}};}" +
      "})();";
    web.evaluateJavascript(js, null);
  }

  private void sharePDFs(String json) {
    try {
      JSONArray arr = new JSONArray(json);
      if (arr.length() == 0) {
        Toast.makeText(this, "No hay partes PDF para enviar.", Toast.LENGTH_LONG).show();
        return;
      }
      File dir = new File(getCacheDir(), "partes");
      if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("No se pudo crear la carpeta temporal.");
      ArrayList<Uri> uris = new ArrayList<>();
      for (int i = 0; i < arr.length(); i++) {
        JSONObject item = arr.getJSONObject(i);
        String nombre = new File(item.getString("nombre")).getName();
        byte[] data = android.util.Base64.decode(item.getString("base64"), android.util.Base64.DEFAULT);
        File pdf = new File(dir, nombre);
        try (FileOutputStream out = new FileOutputStream(pdf)) { out.write(data); out.flush(); }
        uris.add(FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", pdf));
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
        for (int i = 1; i < uris.size(); i++) clip.addItem(new ClipData.Item(uris.get(i)));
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
      Toast.makeText(this, "No se pudo abrir el envío: " + e.getMessage(), Toast.LENGTH_LONG).show();
    }
  }

  @Override public void onBackPressed() {
    if (web != null && web.canGoBack()) web.goBack();
    else super.onBackPressed();
  }
}
