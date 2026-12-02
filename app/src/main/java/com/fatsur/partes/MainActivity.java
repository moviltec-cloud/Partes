package com.fatsur.partes;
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
  WebView web;
  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    web=new WebView(this); setContentView(web);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.getSettings().setAllowFileAccess(true);
    web.addJavascriptInterface(new Object(){
      @JavascriptInterface public void sendPDFs(String json){
        runOnUiThread(()->{
          try{
            JSONArray arr=new JSONArray(json); ArrayList<Uri> uris=new ArrayList<>();
            File dir=new File(getCacheDir(),"partes"); dir.mkdirs();
            for(int i=0;i<arr.length();i++){
              JSONObject o=arr.getJSONObject(i);
              String nombre=o.getString("nombre");
              byte[] data=android.util.Base64.decode(o.getString("base64"), android.util.Base64.DEFAULT);
              File f=new File(dir, nombre); FileOutputStream out=new FileOutputStream(f); out.write(data); out.close();
              Uri u=FileProvider.getUriForFile(MainActivity.this, "com.fatsur.partes.fileprovider", f); uris.add(u);
            }
            Intent it=new Intent(Intent.ACTION_SEND_MULTIPLE);
            it.setType("application/pdf");
            it.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            it.putExtra(Intent.EXTRA_SUBJECT, "Partes FATSUR - 1 PDF por día");
            it.putExtra(Intent.EXTRA_TEXT, "Te envío los partes FATSUR, 1 PDF por día, con la forma del DOCX.");
            it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(it, "Enviar partes FATSUR"));
          }catch(Exception e){ Toast.makeText(MainActivity.this, "Error al compartir PDFs: "+e.getMessage(), Toast.LENGTH_LONG).show(); }
        });
      }
    }, "Android");
    web.setWebViewClient(new WebViewClient());
    web.loadUrl("file:///android_asset/public/index.html");
  }
  @Override public void onBackPressed(){ if(web.canGoBack()) web.goBack(); else super.onBackPressed(); }
}
