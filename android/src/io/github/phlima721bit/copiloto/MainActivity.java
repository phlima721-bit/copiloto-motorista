package io.github.phlima721bit.copiloto;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.WindowManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/** Abre o Copiloto e empresta ao site o que o navegador do Android não tem: voz, tela acesa, arquivos e o leitor de ofertas. */
public class MainActivity extends Activity {
    private static final String CASA = "https://phlima721-bit.github.io/copiloto-motorista/";
    private static final int GPS = 1, ABRIR = 2, SALVAR = 3;
    private WebView web;
    private TextToSpeech voz;
    private boolean vozPronta;
    private GeolocationPermissions.Callback pedido;
    private String origem;
    private ValueCallback<Uri[]> arquivo;
    private String paraSalvar;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setFitsSystemWindows(true);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Ponte(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @SuppressWarnings("deprecation")
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url.startsWith(CASA)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (ActivityNotFoundException e) { /* nenhum app abre esse link */ }
                return true;                              // outros sites nunca abrem aqui dentro
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String o, GeolocationPermissions.Callback c) {
                if (temGps()) { c.invoke(o, true, false); return; }
                origem = o; pedido = c;
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, GPS);
            }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> c, FileChooserParams q) {
                if (arquivo != null) arquivo.onReceiveValue(null);
                arquivo = c;
                try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), ABRIR); }
                catch (ActivityNotFoundException e) { arquivo = null; return false; }
                return true;
            }
        });
        voz = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override public void onInit(int st) { vozPronta = st == TextToSpeech.SUCCESS && voz.setLanguage(new Locale("pt", "BR")) >= TextToSpeech.LANG_AVAILABLE; }
        });
        web.loadUrl(CASA);
    }

    private boolean temGps() { return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }

    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) {
        if (q == GPS && pedido != null) { pedido.invoke(origem, r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED, false); pedido = null; }
    }

    @Override protected void onActivityResult(int q, int r, Intent d) {
        Uri u = r == RESULT_OK && d != null ? d.getData() : null;
        if (q == ABRIR && arquivo != null) { arquivo.onReceiveValue(u == null ? null : new Uri[]{u}); arquivo = null; }
        if (q == SALVAR && u != null && paraSalvar != null) {
            try { OutputStream o = getContentResolver().openOutputStream(u); o.write(paraSalvar.getBytes("UTF-8")); o.close(); avisa("Arquivo salvo."); }
            catch (IOException e) { avisa("Não foi possível salvar o arquivo."); }
        }
        if (q == SALVAR) paraSalvar = null;
    }

    private void avisa(String t) { android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show(); }

    @Override protected void onResume() { super.onResume(); web.onResume(); web.evaluateJavascript("window.voltouAoApp&&voltouAoApp()", null); }
    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { voz.shutdown(); web.destroy(); super.onDestroy(); }

    private final class Ponte {
        @JavascriptInterface public void config(String json) { Dados.salvaConfig(MainActivity.this, json); }
        @JavascriptInterface public String ofertas() { return Dados.pegaOfertas(MainActivity.this); }
        @JavascriptInterface public String leitura() { return Dados.leitura(MainActivity.this); }
        @JavascriptInterface public boolean leitorLigado() {
            String l = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return l != null && l.contains(getPackageName() + "/");
        }
        @JavascriptInterface public void abrirAcessibilidade() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        @JavascriptInterface public void abrirInfoDoApp() { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        @JavascriptInterface public void falar(String t) { if (vozPronta) voz.speak(t, TextToSpeech.QUEUE_FLUSH, null, "copiloto"); }
        @JavascriptInterface public void acordado(final boolean on) {
            runOnUiThread(new Runnable() { @Override public void run() {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } });
        }
        @JavascriptInterface public void salvarArquivo(final String nome, final String txt) {
            runOnUiThread(new Runnable() { @Override public void run() {
                paraSalvar = txt;
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, nome), SALVAR);
            } });
        }
        @JavascriptInterface public void compartilhar(String t) { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null)); }
    }
}
