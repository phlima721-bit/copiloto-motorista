package io.github.phlima721bit.copiloto;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** O que o site e o leitor trocam entre si, guardado só neste aparelho. */
final class Dados {
    private Dados() { }

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("copiloto", Context.MODE_PRIVATE); }

    static void salvaConfig(Context c, String json) { p(c).edit().putString("config", json).apply(); }

    static Leitor.Config config(Context c) {
        Leitor.Config k = new Leitor.Config();
        try {
            JSONObject o = new JSONObject(p(c).getString("config", "{}")), m = o.optJSONObject("m"), v = o.optJSONObject("v");
            if (m != null) {
                k.km = m.optDouble("km", 0); k.kmA = m.optDouble("kmA", 0); k.hora = m.optDouble("hora", 0); k.horaA = m.optDouble("horaA", 0);
                k.nota = m.optDouble("nota", 0); k.risco = m.isNull("risco") ? "" : m.optString("risco", "");
            }
            if (v != null) {
                JSONObject s = v.optJSONObject("cons");
                if (s != null) { k.cid = s.optDouble("cid", 0); k.est = s.optDouble("est", 0); }
                k.preco = v.optDouble("preco", 0); k.desgaste = v.optDouble("desgaste", 0);
            }
        } catch (JSONException e) { /* sem configuração: mostra só os números */ }
        return k;
    }

    static synchronized void guardaOferta(Context c, Leitor.Oferta o, Leitor.Nota n) {
        try {
            JSONArray l = new JSONArray(p(c).getString("ofertas", "[]")), novo = new JSONArray();
            for (int i = Math.max(0, l.length() - 299); i < l.length(); i++) novo.put(l.get(i));
            novo.put(new JSONObject().put("q", System.currentTimeMillis()).put("app", o.app).put("valor", o.valor).put("km", Math.round(o.kmTotal() * 100) / 100.0)
                    .put("min", o.minTotal()).put("nota", o.nota).put("cor", String.valueOf(n.cor)));
            p(c).edit().putString("ofertas", novo.toString()).apply();
        } catch (JSONException e) { /* histórico é conveniência */ }
    }

    static synchronized String pegaOfertas(Context c) {
        String s = p(c).getString("ofertas", "[]");
        p(c).edit().remove("ofertas").apply();
        return s;
    }

    static void guardaLeitura(Context c, String t) { p(c).edit().putString("leitura", t).apply(); }
    static String leitura(Context c) { return p(c).getString("leitura", ""); }
}
