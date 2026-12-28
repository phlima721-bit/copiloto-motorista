package io.github.phlima721bit.copiloto;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Lê o texto da oferta na tela da Uber, da 99 e do inDrive e mostra um cartão com a cor.
 * Só lê e avisa: não toca em nada, não aceita nem recusa corrida, e nada sai do aparelho.
 * O sistema entrega eventos apenas dos aplicativos listados em res/xml/leitor.xml.
 */
public class ServicoOfertas extends AccessibilityService {
    private static final Locale BR = new Locale("pt", "BR");
    private final Handler fila = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private LinearLayout cartao;
    private TextView titulo, numeros, motivo;
    private String atual = "", fechada = "";
    private boolean marcado;

    private final Runnable lerTela = new Runnable() { @Override public void run() { marcado = false; ler(); } };
    private final Runnable esconder = new Runnable() { @Override public void run() { tirar(); atual = ""; } };

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (marcado || e.getPackageName() == null || nome(e.getPackageName()).isEmpty()) return;
        marcado = true;
        fila.postDelayed(lerTela, 150);
    }

    static String nome(CharSequence pacote) {
        String p = String.valueOf(pacote);
        if (p.equals("com.ubercab.driver")) return "Uber";
        if (p.equals("com.app99.driver")) return "99";
        if (p.equals("sinet.startup.inDriver")) return "inDrive";
        return "";
    }

    private void ler() {
        try {
            Leitor.Config c = Dados.config(this);
            List<AccessibilityWindowInfo> js = getWindows();
            for (AccessibilityWindowInfo j : js) {
                AccessibilityNodeInfo raiz = j.getRoot();
                if (raiz == null) continue;
                String app = nome(raiz.getPackageName());
                if (app.isEmpty()) continue;
                StringBuilder sb = new StringBuilder();
                junta(raiz, sb, 0);
                String t = sb.toString();
                Leitor.Oferta o = Leitor.ler(t, app, c.risco);
                if (o.trechos > 0 || o.valor > 0) Dados.guardaLeitura(this, app + "\n" + t);
                /* oferta tem preço, distância e tempo, e quase sempre dois trechos ou um botão de aceitar */
                String b = Leitor.limpa(t);
                if (o.completa() && (o.trechos > 1 || b.contains("aceitar") || b.contains("selecionar") || b.contains("confirmar"))) { mostra(o, Leitor.avaliar(o, c)); return; }
            }
            if (cartao != null) { fila.removeCallbacks(esconder); fila.postDelayed(esconder, 1500); }
        } catch (RuntimeException ex) {
            /* a tela pode mudar no meio da leitura; o próximo evento tenta de novo */
        }
    }

    private void junta(AccessibilityNodeInfo n, StringBuilder sb, int nivel) {
        if (n == null || nivel > 40 || sb.length() > 6000) return;
        CharSequence t = n.getText();
        if (t == null || t.length() == 0) t = n.getContentDescription();
        if (t != null && t.length() > 0) sb.append(t).append('\n');
        for (int i = 0; i < n.getChildCount(); i++) junta(n.getChild(i), sb, nivel + 1);
    }

    private void mostra(Leitor.Oferta o, Leitor.Nota n) {
        String chave = String.format(Locale.ROOT, "%s|%.2f|%.1f|%.0f", o.app, o.valor, o.kmTotal(), o.minTotal());
        fila.removeCallbacks(esconder);
        fila.postDelayed(esconder, 30000);
        if (chave.equals(atual) || chave.equals(fechada)) return;
        atual = chave;
        Dados.guardaOferta(this, o, n);
        if (cartao == null) montar();
        int fundo = n.cor == 'v' ? 0xFF0F7A3A : n.cor == 'a' ? 0xFFFFC800 : n.cor == 'r' ? 0xFFB3261E : 0xFF2A322E;
        int tinta = n.cor == 'a' ? 0xFF151A17 : Color.WHITE;
        ((GradientDrawable) cartao.getBackground()).setColor(fundo);
        titulo.setText(n.cor == 'v' ? "VALE A PENA" : n.cor == 'a' ? "NA MÉDIA" : n.cor == 'r' ? "NÃO COMPENSA" : "DEFINA SUAS FAIXAS NO COPILOTO");
        numeros.setText(String.format(BR, "R$ %.2f/km   R$ %.0f/h   lucro R$ %.2f", n.porKm, n.porHora, n.lucro));
        StringBuilder m = new StringBuilder(String.format(BR, "%s: R$ %.2f, %.1f km, %.0f min", o.app, o.valor, o.kmTotal(), o.minTotal()));
        for (String x : n.motivos) m.append("\n").append(x);
        motivo.setText(m);
        titulo.setTextColor(tinta); numeros.setTextColor(tinta); motivo.setTextColor(tinta);
        if (cartao.getParent() == null) wm.addView(cartao, lugar());
    }

    private int dp(int v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private TextView texto(int sp, boolean forte) {
        TextView v = new TextView(this);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (forte) v.setTypeface(Typeface.DEFAULT_BOLD);
        cartao.addView(v);
        return v;
    }

    private void montar() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        cartao = new LinearLayout(this);
        cartao.setOrientation(LinearLayout.VERTICAL);
        cartao.setPadding(dp(16), dp(12), dp(16), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        cartao.setBackground(g);
        titulo = texto(22, true); numeros = texto(17, true); motivo = texto(14, false);
        cartao.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fechada = atual; tirar(); } });
    }

    private WindowManager.LayoutParams lugar() {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP;
        p.y = dp(36);
        p.horizontalMargin = 0.02f;
        return p;
    }

    private void tirar() { if (cartao != null && cartao.getParent() != null) wm.removeView(cartao); }

    @Override public void onInterrupt() { tirar(); }
    @Override public void onDestroy() { fila.removeCallbacksAndMessages(null); tirar(); super.onDestroy(); }
}
