package io.github.phlima721bit.copiloto;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha os números da oferta no texto da tela e calcula a cor. Mesma regra de src/ofertas.js, sem nada do Android. */
public final class Leitor {
    public static final class Oferta {
        public String app = "", risco = "";
        public double valor, kmB, minB, km, min, nota;
        public int trechos;
        public double kmTotal() { return kmB + km; }
        public double minTotal() { return minB + min; }
        public boolean completa() { return valor > 0 && kmTotal() > 0 && minTotal() > 0; }
    }

    public static final class Config {
        public double km, kmA, hora, horaA, nota;      // faixas: verde e vermelho
        public double cid, est, preco, desgaste;        // consumo e custos do carro
        public String risco = "";
    }

    public static final class Nota {
        public char cor = 'n';
        public double lucro, porKm, porHora, porMin;
        public List<String> motivos = new ArrayList<String>();
    }

    private static final int F = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern IDA = Pattern.compile("(?:(\\d{1,2}) ?h(?:oras?|rs?)?\\.?\\s*(?:e )?)?(?:(\\d{1,3}) ?min(?:utos?|s)?\\.?)?(?:[ •·\\-–,]*|\\s*[(\\[] ?)(\\d{1,3}(?:[.,]\\d{1,2})?) ?(km|m)\\b(?!/|in)", F);
    private static final Pattern VOLTA = Pattern.compile("(\\d{1,3}(?:[.,]\\d{1,2})?) ?(km|m)\\b(?:[ •·\\-–,]*|\\s*[(\\[] ?)(?:(\\d{1,2}) ?h(?:oras?|rs?)?\\.?\\s*(?:e )?)?(\\d{1,3}) ?min", F);
    private static final Pattern PRECO = Pattern.compile("(\\+ ?)?R\\$ ?(\\d{1,3}(?:\\.\\d{3})+,\\d{2}|\\d+(?:[.,]\\d{1,2})?)( ?/ ?(?:km|h|min))?", F);
    private static final Pattern ESTRELA = Pattern.compile("[★⭐*] ?([1-5][.,]\\d{1,2})\\b");
    private static final Pattern NOTA = Pattern.compile("(?:^|[\\s(])([45][.,]\\d{2})(?=[\\s)★⭐*]|$)(?! ?(?:km|min|m\\b))", Pattern.MULTILINE);

    private Leitor() { }

    static double num(String s) { return Double.parseDouble(s.replace(',', '.')); }
    static double preco(String s) { return s.contains(",") ? Double.parseDouble(s.replace(".", "").replace(',', '.')) : Double.parseDouble(s); }
    static int inteiro(String s) { return s == null ? 0 : Integer.parseInt(s); }
    static String limpa(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "").replaceAll("[^a-z0-9]+", " ").trim();
    }

    public static Oferta ler(String bruto, String app, String risco) {
        String t = bruto.replace('\u00a0', ' ').replaceAll("[ \\t]+", " ");
        Oferta o = new Oferta();
        o.app = app;
        List<double[]> p = new ArrayList<double[]>();
        Matcher m = IDA.matcher(t);
        while (m.find()) if (m.group(1) != null || m.group(2) != null)
            p.add(new double[]{m.start(), inteiro(m.group(1)) * 60 + inteiro(m.group(2)), num(m.group(3)) / (m.group(4).equalsIgnoreCase("km") ? 1 : 1000)});
        if (p.isEmpty()) {
            m = VOLTA.matcher(t);
            while (m.find()) p.add(new double[]{m.start(), inteiro(m.group(3)) * 60 + inteiro(m.group(4)), num(m.group(1)) / (m.group(2).equalsIgnoreCase("km") ? 1 : 1000)});
        }
        o.trechos = p.size();
        for (int i = 0; i < p.size(); i++) {
            if (i == 0 && p.size() > 1) { o.minB = p.get(0)[1]; o.kmB = p.get(0)[2]; }
            else { o.min += p.get(i)[1]; o.km += p.get(i)[2]; }
        }
        double limite = p.isEmpty() ? Double.MAX_VALUE : p.get(0)[0], primeiro = 0, antes = 0;
        m = PRECO.matcher(t);
        while (m.find()) if (m.group(1) == null && m.group(3) == null) {
            double v = preco(m.group(2));
            if (v <= 0) continue;
            if (primeiro == 0) primeiro = v;
            if (m.start() < limite) antes = v;          // a tela também mostra ganhos do dia
        }
        o.valor = antes > 0 ? antes : primeiro;
        String semPreco = t.replaceAll("(?i)R\\$ ?[\\d.,]+", " ");
        m = ESTRELA.matcher(semPreco);
        if (m.find()) o.nota = num(m.group(1));
        else { m = NOTA.matcher(semPreco); if (m.find()) o.nota = num(m.group(1)); }
        String b = " " + limpa(t) + " ";
        if (risco != null) for (String r : risco.split("[,;\n]")) {
            String l = limpa(r);
            if (l.length() > 2 && b.contains(" " + l + " ")) { o.risco = r.trim(); break; }
        }
        return o;
    }

    /** até 35 km/h de média vale o consumo da cidade; de 75 em diante, o da estrada */
    static double consumo(Config c, double vel) {
        double cid = c.cid > 0 ? c.cid : c.est, est = c.est > 0 ? c.est : c.cid, f = Math.min(1, Math.max(0, (vel - 35) / 40));
        return cid + (est - cid) * f;
    }

    public static Nota avaliar(Oferta o, Config c) {
        Nota n = new Nota();
        double km = o.kmTotal(), min = o.minTotal(), h = min / 60, custo = km * c.desgaste, k = consumo(c, km / h);
        if (k > 0) custo += km / k * c.preco;
        n.lucro = o.valor - custo; n.porKm = o.valor / km; n.porHora = n.lucro / h; n.porMin = o.valor / min;
        int pior = -1;
        pior = Math.max(pior, faixa(n, n.porKm, c.km, c.kmA, "Valor por km"));
        pior = Math.max(pior, faixa(n, n.porHora, c.hora, c.horaA, "Lucro por hora"));
        if (n.lucro <= 0) { pior = 2; n.motivos.add(0, "A corrida dá prejuízo"); }
        if (c.nota > 0 && o.nota > 0 && o.nota < c.nota) { pior = Math.max(pior, 1); n.motivos.add(String.format(new Locale("pt", "BR"), "Passageiro com nota %.2f", o.nota)); }
        if (o.risco.length() > 0) { pior = 2; n.motivos.add(0, "Endereço da sua lista de risco: " + o.risco); }
        n.cor = pior < 0 ? 'n' : "var".charAt(pior);
        return n;
    }

    private static int faixa(Nota n, double x, double verde, double amarelo, String nome) {
        if (verde <= 0) return -1;
        int c = x >= verde ? 0 : x >= (amarelo > 0 ? amarelo : verde * .8) ? 1 : 2;
        if (c > 0) n.motivos.add(nome + (c == 2 ? " abaixo do seu mínimo" : " abaixo da meta"));
        return c;
    }
}
