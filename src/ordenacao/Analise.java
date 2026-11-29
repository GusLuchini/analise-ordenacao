package ordenacao;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lê os tempos brutos (CSV) e produz a análise estatística: médias e
 * intervalos de confiança, comparação dos intervalos, ANOVA de um fator,
 * teste de Tukey e verificações de premissas. Grava os resultados em CSV,
 * em um resumo textual e gera as figuras do relatório.
 *
 * <p>Uso: {@code java -cp out ordenacao.Analise [pasta_dados] [pasta_figuras]}.</p>
 */
public final class Analise {

    static final double CONFIANCA = 0.95;

    private Analise() {
    }

    // ------------------------------------------------------------------
    // Estruturas
    // ------------------------------------------------------------------

    record Linha(String experimento, String distribuicao, int n, int repeticao, int posicao,
                 Algoritmo algoritmo, double tempoMs) {
    }

    record Resumo(Algoritmo algoritmo, int n, double media, double desvio, double mediana,
                  double minimo, double maximo, double q1, double q3, double assimetria,
                  double tCritico, double icInf, double icSup) {

        double cv() {
            return desvio / media;
        }

        double erroPadrao() {
            return desvio / Math.sqrt(n);
        }

        double semiAmplitude() {
            return (icSup - icInf) / 2;
        }

        double erroRelativo() {
            return semiAmplitude() / media;
        }

        boolean contem(double v) {
            return v >= icInf && v <= icSup;
        }
    }

    record Anova(double sqEntre, double sqDentro, int glEntre, int glDentro, double f,
                 double p, double fCritico) {

        double sqTotal() {
            return sqEntre + sqDentro;
        }

        double qmEntre() {
            return sqEntre / glEntre;
        }

        double qmDentro() {
            return sqDentro / glDentro;
        }
    }

    record ParTukey(Algoritmo a, Algoritmo b, double diferenca, double erroPadrao, double q,
                    double qCritico, double icInf, double icSup, double p) {

        boolean significativo() {
            return p < 1 - CONFIANCA;
        }
    }

    // ------------------------------------------------------------------
    // Programa principal
    // ------------------------------------------------------------------

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.ROOT);
        Path dir = Path.of(args.length > 0 ? args[0] : "dados");
        Path figuras = Path.of(args.length > 1 ? args[1] : "relatorio/figuras");
        Files.createDirectories(figuras);

        StringBuilder txt = new StringBuilder();
        txt.append("ANÁLISE ESTATÍSTICA DOS ALGORITMOS DE ORDENAÇÃO\n");
        txt.append("================================================\n\n");

        // ---------------- Tamanho da amostra ----------------
        txt.append("1) Amostragem inicial e tamanho da amostra (erro 5%, confiança 95%)\n");
        txt.append(Files.readString(dir.resolve("tamanho_amostra.csv"), StandardCharsets.UTF_8)).append('\n');
        Map<Algoritmo, double[]> piloto = agrupar(ler(dir.resolve("amostra_piloto.csv")));
        for (Algoritmo a : Algoritmo.values()) {
            Resumo r = resumir(a, piloto.get(a));
            txt.append(String.format("   piloto %-22s média=%.3f s=%.3f CV=%.2f%% IC=[%.3f; %.3f]%n",
                a.nome, r.media(), r.desvio(), 100 * r.cv(), r.icInf(), r.icSup()));
        }

        // ---------------- Experimento principal ----------------
        List<Linha> linhasPrincipal = ler(dir.resolve("experimento_principal.csv"));
        Map<Algoritmo, double[]> principal = agrupar(linhasPrincipal);
        Map<Algoritmo, Resumo> resumos = new EnumMap<>(Algoritmo.class);
        for (Algoritmo a : Algoritmo.values()) {
            resumos.put(a, resumir(a, principal.get(a)));
        }
        gravarResumoPrincipal(dir.resolve("resumo_principal.csv"), resumos);

        txt.append("\n2) Experimento principal (n = ").append(linhasPrincipal.get(0).n())
            .append(" elementos, entrada aleatória)\n");
        for (Resumo r : resumos.values()) {
            txt.append(String.format(
                "   %-22s exec=%d média=%.3f ms s=%.3f CV=%.2f%% mediana=%.3f min=%.3f max=%.3f "
                + "assimetria=%.2f t=%.4f IC95=[%.3f; %.3f] ±%.3f (erro relativo %.2f%%)%n",
                r.algoritmo().nome, r.n(), r.media(), r.desvio(), 100 * r.cv(), r.mediana(), r.minimo(),
                r.maximo(), r.assimetria(), r.tCritico(), r.icInf(), r.icSup(), r.semiAmplitude(),
                100 * r.erroRelativo()));
        }

        // ---------------- Comparação dos IC ----------------
        txt.append("\n3) Comparação dos intervalos de confiança [Jain 1991]\n");
        StringBuilder csvIc = new StringBuilder("algoritmo_a,algoritmo_b,ic_a_inf,ic_a_sup,ic_b_inf,ic_b_sup,"
            + "sobrepoem,media_dentro_do_outro_ic,conclusao\n");
        boolean algumInconclusivo = false;
        Algoritmo[] algs = Algoritmo.values();
        for (int i = 0; i < algs.length; i++) {
            for (int j = i + 1; j < algs.length; j++) {
                Resumo ra = resumos.get(algs[i]);
                Resumo rb = resumos.get(algs[j]);
                boolean sobrepoem = ra.icSup() >= rb.icInf() && rb.icSup() >= ra.icInf();
                boolean mediaDentro = ra.contem(rb.media()) || rb.contem(ra.media());
                String conclusao;
                if (!sobrepoem) {
                    conclusao = "diferenca significativa";
                } else if (mediaDentro) {
                    conclusao = "sem diferenca significativa";
                } else {
                    conclusao = "inconclusivo";
                    algumInconclusivo = true;
                }
                csvIc.append(String.format("%s,%s,%.4f,%.4f,%.4f,%.4f,%s,%s,%s%n", algs[i].id, algs[j].id,
                    ra.icInf(), ra.icSup(), rb.icInf(), rb.icSup(), sobrepoem ? "sim" : "nao",
                    mediaDentro ? "sim" : "nao", conclusao));
                txt.append(String.format("   %s x %s: sobrepõem=%s, média dentro do outro IC=%s -> %s%n",
                    algs[i].nome, algs[j].nome, sobrepoem ? "sim" : "não", mediaDentro ? "sim" : "não",
                    conclusao));
            }
        }
        Files.writeString(dir.resolve("comparacao_ic.csv"), csvIc.toString(), StandardCharsets.UTF_8);
        txt.append("   Algum par inconclusivo/sobreposto? ").append(algumInconclusivo ? "sim" : "não").append('\n');

        // ---------------- ANOVA ----------------
        List<double[]> grupos = new ArrayList<>();
        for (Algoritmo a : algs) {
            grupos.add(principal.get(a));
        }
        Anova anova = anova(grupos);
        gravarAnova(dir.resolve("anova.csv"), anova);
        txt.append(String.format("%n4) ANOVA de um fator%n   SQ entre=%.4f (gl=%d, QM=%.4f)%n"
                + "   SQ dentro=%.4f (gl=%d, QM=%.6f)%n   SQ total=%.4f%n   F=%.3f  F crítico(0,95)=%.4f  p=%.3e%n"
                + "   Variação explicada pelo algoritmo = %.2f%%%n",
            anova.sqEntre(), anova.glEntre(), anova.qmEntre(), anova.sqDentro(), anova.glDentro(),
            anova.qmDentro(), anova.sqTotal(), anova.f(), anova.fCritico(), anova.p(),
            100 * anova.sqEntre() / anova.sqTotal()));

        // Premissas
        Anova bf = brownForsythe(grupos);
        double[] welch = welch(grupos);
        txt.append(String.format("   Brown-Forsythe (homogeneidade de variâncias): F=%.3f p=%.4g%n", bf.f(), bf.p()));
        txt.append(String.format("   Welch (ANOVA robusta a variâncias diferentes): F=%.3f gl=(%.0f; %.2f) p=%.3e%n",
            welch[0], welch[1], welch[2], welch[3]));
        double[] residuos = residuos(grupos);
        txt.append(String.format("   Resíduos: assimetria=%.3f curtose_excesso=%.3f%n",
            assimetria(residuos), curtoseExcesso(residuos)));

        // ---------------- Tukey ----------------
        List<ParTukey> tukey = tukey(grupos, algs, anova);
        gravarTukey(dir.resolve("tukey.csv"), tukey);
        txt.append("\n5) Teste de Tukey (HSD), confiança simultânea de 95%\n");
        for (ParTukey t : tukey) {
            txt.append(String.format("   %s - %s: dif=%.4f ms EP=%.5f q=%.3f q_crit=%.4f IC=[%.4f; %.4f] p_ajust=%.3e %s%n",
                t.b().nome, t.a().nome, t.diferenca(), t.erroPadrao(), t.q(), t.qCritico(), t.icInf(), t.icSup(),
                t.p(), t.significativo() ? "SIGNIFICATIVO" : "não significativo"));
        }
        txt.append("   Games-Howell (não assume variâncias iguais):\n");
        for (double[] gh : gamesHowell(grupos)) {
            txt.append(String.format("     %s - %s: dif=%.4f gl=%.1f p=%.3e%n", algs[(int) gh[1]].nome,
                algs[(int) gh[0]].nome, gh[2], gh[3], gh[4]));
        }

        // ---------------- Diferenças percentuais ----------------
        txt.append("\n6) Diferenças relativas entre médias\n");
        for (int i = 0; i < algs.length; i++) {
            for (int j = 0; j < algs.length; j++) {
                if (i != j) {
                    double mi = resumos.get(algs[i]).media();
                    double mj = resumos.get(algs[j]).media();
                    txt.append(String.format("   %s em relação a %s: %+.2f%% (razão %.3f)%n", algs[i].nome,
                        algs[j].nome, 100 * (mi - mj) / mj, mi / mj));
                }
            }
        }

        // ---------------- Efeito da posição na rodada ----------------
        txt.append("\n7) Média por posição na rodada (verificação de efeito de ordem)\n");
        for (Algoritmo a : algs) {
            txt.append("   ").append(a.nome).append(":");
            for (int pos = 1; pos <= 3; pos++) {
                final int p = pos;
                double[] x = linhasPrincipal.stream().filter(l -> l.algoritmo() == a && l.posicao() == p)
                    .mapToDouble(Linha::tempoMs).toArray();
                if (x.length > 0) {
                    txt.append(String.format(" pos%d=%.3f (%d)", pos, Estatistica.media(x), x.length));
                }
            }
            txt.append('\n');
        }

        // ---------------- Experimentos complementares ----------------
        List<Linha> escala = ler(dir.resolve("experimento_escala.csv"));
        Map<Integer, Map<Algoritmo, Resumo>> resumoEscala = resumirPorTamanho(escala);
        txt.append("\n8) Experimento de escala (entrada aleatória)\n");
        StringBuilder csvEscala = new StringBuilder(
            "n,algoritmo,execucoes,media_ms,desvio_padrao_ms,ic95_inf_ms,ic95_sup_ms,ns_por_n_log2n\n");
        for (var e : resumoEscala.entrySet()) {
            int n = e.getKey();
            double nlogn = n * (Math.log(n) / Math.log(2));
            for (Resumo r : e.getValue().values()) {
                csvEscala.append(String.format("%d,%s,%d,%.4f,%.4f,%.4f,%.4f,%.4f%n", n, r.algoritmo().id, r.n(),
                    r.media(), r.desvio(), r.icInf(), r.icSup(), r.media() * 1e6 / nlogn));
                txt.append(String.format("   n=%,10d %-22s média=%.4f ms IC=[%.4f; %.4f] ns/(n·log2 n)=%.3f%n", n,
                    r.algoritmo().nome, r.media(), r.icInf(), r.icSup(), r.media() * 1e6 / nlogn));
            }
        }
        Files.writeString(dir.resolve("resumo_escala.csv"), csvEscala.toString(), StandardCharsets.UTF_8);

        List<Linha> dist = ler(dir.resolve("experimento_distribuicoes.csv"));
        Map<String, Map<Algoritmo, Resumo>> resumoDist = new LinkedHashMap<>();
        resumoDist.put("aleatoria", resumos);
        resumoDist.putAll(resumirPorDistribuicao(dist));
        txt.append("\n9) Experimento por tipo de entrada (n = ").append(linhasPrincipal.get(0).n()).append(")\n");
        StringBuilder csvDist = new StringBuilder(
            "distribuicao,algoritmo,execucoes,media_ms,desvio_padrao_ms,ic95_inf_ms,ic95_sup_ms\n");
        for (var e : resumoDist.entrySet()) {
            for (Resumo r : e.getValue().values()) {
                csvDist.append(String.format("%s,%s,%d,%.4f,%.4f,%.4f,%.4f%n", e.getKey(), r.algoritmo().id, r.n(),
                    r.media(), r.desvio(), r.icInf(), r.icSup()));
                txt.append(String.format("   %-10s %-22s exec=%d média=%.3f ms IC=[%.3f; %.3f]%n", e.getKey(),
                    r.algoritmo().nome, r.n(), r.media(), r.icInf(), r.icSup()));
            }
        }
        Files.writeString(dir.resolve("resumo_distribuicoes.csv"), csvDist.toString(), StandardCharsets.UTF_8);

        // ---------------- Complementar: JVM isolada por tipo de entrada ----------------
        Path arqIsolada = dir.resolve("experimento_jvm_isolada.csv");
        if (Files.exists(arqIsolada)) {
            Map<String, Map<Algoritmo, Resumo>> resumoIso = resumirPorDistribuicao(ler(arqIsolada));
            txt.append("\n10) JVM isolada por tipo de entrada (razões em relação ao Quick Sort Recursivo)\n");
            StringBuilder csvIso = new StringBuilder("distribuicao,algoritmo,execucoes,media_ms,desvio_padrao_ms,"
                + "ic95_inf_ms,ic95_sup_ms,razao_vs_qs_recursivo,razao_vs_qs_recursivo_mesma_jvm\n");
            for (var e : resumoIso.entrySet()) {
                Map<Algoritmo, Resumo> mesma = resumoDist.get(e.getKey());
                double baseIso = e.getValue().get(Algoritmo.QUICK_SORT_RECURSIVO).media();
                double baseMesma = mesma.get(Algoritmo.QUICK_SORT_RECURSIVO).media();
                for (Resumo r : e.getValue().values()) {
                    double razaoMesma = mesma.get(r.algoritmo()).media() / baseMesma;
                    csvIso.append(String.format("%s,%s,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f%n", e.getKey(),
                        r.algoritmo().id, r.n(), r.media(), r.desvio(), r.icInf(), r.icSup(), r.media() / baseIso,
                        razaoMesma));
                    txt.append(String.format("   %-10s %-22s média=%.3f ms IC=[%.3f; %.3f] razão isolada=%.3f "
                        + "razão mesma JVM=%.3f%n", e.getKey(), r.algoritmo().nome, r.media(), r.icInf(), r.icSup(),
                        r.media() / baseIso, razaoMesma));
                }
            }
            Files.writeString(dir.resolve("resumo_jvm_isolada.csv"), csvIso.toString(), StandardCharsets.UTF_8);
        }

        Files.writeString(dir.resolve("relatorio_estatistico.txt"), txt.toString(), StandardCharsets.UTF_8);
        System.out.print(txt);

        // ---------------- Figuras ----------------
        Graficos.distribuicao(principal, figuras.resolve("fig_distribuicao.png"));
        Graficos.intervalos(resumos, figuras.resolve("fig_intervalos.png"));
        Graficos.tukey(tukey, figuras.resolve("fig_tukey.png"));
        Graficos.escala(resumoEscala, figuras.resolve("fig_escala.png"));
        System.out.println("\nFiguras gravadas em " + figuras.toAbsolutePath());
    }

    // ------------------------------------------------------------------
    // Leitura e agrupamento
    // ------------------------------------------------------------------

    static List<Linha> ler(Path arquivo) throws IOException {
        List<Linha> linhas = new ArrayList<>();
        List<String> texto = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
        for (int i = 1; i < texto.size(); i++) {
            String s = texto.get(i).trim();
            if (s.isEmpty()) {
                continue;
            }
            String[] c = s.split(",");
            linhas.add(new Linha(c[0], c[1], Integer.parseInt(c[2]), Integer.parseInt(c[3]),
                Integer.parseInt(c[4]), Algoritmo.porId(c[5]), Double.parseDouble(c[6])));
        }
        return linhas;
    }

    static Map<Algoritmo, double[]> agrupar(List<Linha> linhas) {
        Map<Algoritmo, double[]> m = new EnumMap<>(Algoritmo.class);
        for (Algoritmo a : Algoritmo.values()) {
            m.put(a, linhas.stream().filter(l -> l.algoritmo() == a).mapToDouble(Linha::tempoMs).toArray());
        }
        return m;
    }

    private static Map<Integer, Map<Algoritmo, Resumo>> resumirPorTamanho(List<Linha> linhas) {
        Map<Integer, Map<Algoritmo, Resumo>> m = new TreeMap<>();
        for (int n : linhas.stream().mapToInt(Linha::n).distinct().sorted().toArray()) {
            Map<Algoritmo, double[]> g = agrupar(linhas.stream().filter(l -> l.n() == n).toList());
            Map<Algoritmo, Resumo> r = new EnumMap<>(Algoritmo.class);
            g.forEach((a, x) -> r.put(a, resumir(a, x)));
            m.put(n, r);
        }
        return m;
    }

    private static Map<String, Map<Algoritmo, Resumo>> resumirPorDistribuicao(List<Linha> linhas) {
        Map<String, Map<Algoritmo, Resumo>> m = new LinkedHashMap<>();
        for (String d : linhas.stream().map(Linha::distribuicao).distinct().toList()) {
            Map<Algoritmo, double[]> g = agrupar(linhas.stream().filter(l -> l.distribuicao().equals(d)).toList());
            Map<Algoritmo, Resumo> r = new EnumMap<>(Algoritmo.class);
            g.forEach((a, x) -> r.put(a, resumir(a, x)));
            m.put(d, r);
        }
        return m;
    }

    // ------------------------------------------------------------------
    // Estatísticas
    // ------------------------------------------------------------------

    static Resumo resumir(Algoritmo a, double[] x) {
        double media = Estatistica.media(x);
        double s = Estatistica.desvioPadrao(x);
        double t = Estatistica.tQuantil(1 - (1 - CONFIANCA) / 2, x.length - 1);
        double h = t * s / Math.sqrt(x.length);
        return new Resumo(a, x.length, media, s, Estatistica.mediana(x), Estatistica.minimo(x),
            Estatistica.maximo(x), Estatistica.quantil(x, 0.25), Estatistica.quantil(x, 0.75), assimetria(x), t,
            media - h, media + h);
    }

    static double assimetria(double[] x) {
        double m = Estatistica.media(x);
        double m2 = 0;
        double m3 = 0;
        for (double v : x) {
            m2 += (v - m) * (v - m);
            m3 += (v - m) * (v - m) * (v - m);
        }
        m2 /= x.length;
        m3 /= x.length;
        return m3 / Math.pow(m2, 1.5);
    }

    static double curtoseExcesso(double[] x) {
        double m = Estatistica.media(x);
        double m2 = 0;
        double m4 = 0;
        for (double v : x) {
            double d = (v - m) * (v - m);
            m2 += d;
            m4 += d * d;
        }
        m2 /= x.length;
        m4 /= x.length;
        return m4 / (m2 * m2) - 3;
    }

    static double[] residuos(List<double[]> grupos) {
        int total = grupos.stream().mapToInt(g -> g.length).sum();
        double[] r = new double[total];
        int k = 0;
        for (double[] g : grupos) {
            double m = Estatistica.media(g);
            for (double v : g) {
                r[k++] = v - m;
            }
        }
        return r;
    }

    /** ANOVA de um fator [Montgomery 2017]. */
    static Anova anova(List<double[]> grupos) {
        int k = grupos.size();
        int total = 0;
        double soma = 0;
        for (double[] g : grupos) {
            total += g.length;
            for (double v : g) {
                soma += v;
            }
        }
        double mediaGeral = soma / total;
        double sqEntre = 0;
        double sqDentro = 0;
        for (double[] g : grupos) {
            double m = Estatistica.media(g);
            sqEntre += g.length * (m - mediaGeral) * (m - mediaGeral);
            for (double v : g) {
                sqDentro += (v - m) * (v - m);
            }
        }
        int glEntre = k - 1;
        int glDentro = total - k;
        double f = (sqEntre / glEntre) / (sqDentro / glDentro);
        return new Anova(sqEntre, sqDentro, glEntre, glDentro, f, Estatistica.fCaudaSuperior(f, glEntre, glDentro),
            Estatistica.fQuantil(CONFIANCA, glEntre, glDentro));
    }

    /** Teste de Brown-Forsythe: ANOVA sobre |x - mediana do grupo|. */
    static Anova brownForsythe(List<double[]> grupos) {
        List<double[]> desvios = new ArrayList<>();
        for (double[] g : grupos) {
            double med = Estatistica.mediana(g);
            double[] d = new double[g.length];
            for (int i = 0; i < g.length; i++) {
                d[i] = Math.abs(g[i] - med);
            }
            desvios.add(d);
        }
        return anova(desvios);
    }

    /** ANOVA de Welch. Devolve {F, gl1, gl2, p}. */
    static double[] welch(List<double[]> grupos) {
        int k = grupos.size();
        double[] w = new double[k];
        double[] m = new double[k];
        double somaW = 0;
        for (int i = 0; i < k; i++) {
            double[] g = grupos.get(i);
            double s = Estatistica.desvioPadrao(g);
            w[i] = g.length / (s * s);
            m[i] = Estatistica.media(g);
            somaW += w[i];
        }
        double mediaPonderada = 0;
        for (int i = 0; i < k; i++) {
            mediaPonderada += w[i] * m[i] / somaW;
        }
        double a = 0;
        double lambda = 0;
        for (int i = 0; i < k; i++) {
            a += w[i] * (m[i] - mediaPonderada) * (m[i] - mediaPonderada);
            double h = 1 - w[i] / somaW;
            lambda += h * h / (grupos.get(i).length - 1);
        }
        a /= (k - 1);
        double b = 1 + 2.0 * (k - 2) / (k * k - 1) * lambda;
        double f = a / b;
        double gl1 = k - 1;
        double gl2 = (k * k - 1) / (3 * lambda);
        return new double[] {f, gl1, gl2, Estatistica.fCaudaSuperior(f, gl1, gl2)};
    }

    /** Teste de Tukey HSD (Tukey-Kramer para grupos de tamanhos diferentes) [Tukey 1949]. */
    static List<ParTukey> tukey(List<double[]> grupos, Algoritmo[] algs, Anova anova) {
        int k = grupos.size();
        double qme = anova.qmDentro();
        double qCrit = Estatistica.tukeyQuantil(CONFIANCA, k, anova.glDentro());
        List<ParTukey> pares = new ArrayList<>();
        for (int i = 0; i < k; i++) {
            for (int j = i + 1; j < k; j++) {
                double[] gi = grupos.get(i);
                double[] gj = grupos.get(j);
                double dif = Estatistica.media(gj) - Estatistica.media(gi);
                double ep = Math.sqrt(qme / 2 * (1.0 / gi.length + 1.0 / gj.length));
                double q = Math.abs(dif) / ep;
                double p = 1 - Estatistica.tukeyAcumulada(q, k, anova.glDentro());
                pares.add(new ParTukey(algs[i], algs[j], dif, ep, q, qCrit, dif - qCrit * ep, dif + qCrit * ep,
                    Math.max(p, 0)));
            }
        }
        return pares;
    }

    /** Teste de Games-Howell. Cada item: {i, j, diferença (j - i), gl, p}. */
    static List<double[]> gamesHowell(List<double[]> grupos) {
        int k = grupos.size();
        List<double[]> r = new ArrayList<>();
        for (int i = 0; i < k; i++) {
            for (int j = i + 1; j < k; j++) {
                double[] gi = grupos.get(i);
                double[] gj = grupos.get(j);
                double vi = Math.pow(Estatistica.desvioPadrao(gi), 2) / gi.length;
                double vj = Math.pow(Estatistica.desvioPadrao(gj), 2) / gj.length;
                double dif = Estatistica.media(gj) - Estatistica.media(gi);
                double q = Math.abs(dif) / Math.sqrt((vi + vj) / 2);
                double gl = (vi + vj) * (vi + vj) / (vi * vi / (gi.length - 1) + vj * vj / (gj.length - 1));
                double p = 1 - Estatistica.tukeyAcumulada(q, k, gl);
                r.add(new double[] {i, j, dif, gl, Math.max(p, 0)});
            }
        }
        return r;
    }

    // ------------------------------------------------------------------
    // Gravação
    // ------------------------------------------------------------------

    private static void gravarResumoPrincipal(Path arquivo, Map<Algoritmo, Resumo> resumos) throws IOException {
        StringBuilder sb = new StringBuilder("algoritmo,execucoes,media_ms,desvio_padrao_ms,coef_variacao_pct,"
            + "mediana_ms,minimo_ms,maximo_ms,erro_padrao_ms,t_critico,ic95_inf_ms,ic95_sup_ms,"
            + "semiamplitude_ms,erro_relativo_pct\n");
        for (Resumo r : resumos.values()) {
            sb.append(String.format("%s,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.5f,%.6f,%.4f,%.4f,%.4f,%.4f%n",
                r.algoritmo().id, r.n(), r.media(), r.desvio(), 100 * r.cv(), r.mediana(), r.minimo(), r.maximo(),
                r.erroPadrao(), r.tCritico(), r.icInf(), r.icSup(), r.semiAmplitude(), 100 * r.erroRelativo()));
        }
        Files.writeString(arquivo, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void gravarAnova(Path arquivo, Anova a) throws IOException {
        String s = "fonte,soma_quadrados,graus_liberdade,quadrado_medio,f,f_critico_95,p_valor\n"
            + String.format("algoritmo,%.6f,%d,%.6f,%.6f,%.6f,%.6e%n", a.sqEntre(), a.glEntre(), a.qmEntre(), a.f(),
                a.fCritico(), a.p())
            + String.format("residuo,%.6f,%d,%.6f,,,%n", a.sqDentro(), a.glDentro(), a.qmDentro())
            + String.format("total,%.6f,%d,,,,%n", a.sqTotal(), a.glEntre() + a.glDentro());
        Files.writeString(arquivo, s, StandardCharsets.UTF_8);
    }

    private static void gravarTukey(Path arquivo, List<ParTukey> pares) throws IOException {
        StringBuilder sb = new StringBuilder("comparacao,diferenca_ms,erro_padrao_ms,q,q_critico_95,ic95_inf_ms,"
            + "ic95_sup_ms,p_ajustado,significativo\n");
        for (ParTukey t : pares) {
            sb.append(String.format("%s - %s,%.4f,%.5f,%.4f,%.4f,%.4f,%.4f,%.6e,%s%n", t.b().id, t.a().id,
                t.diferenca(), t.erroPadrao(), t.q(), t.qCritico(), t.icInf(), t.icSup(), t.p(),
                t.significativo() ? "sim" : "nao"));
        }
        Files.writeString(arquivo, sb.toString(), StandardCharsets.UTF_8);
    }
}
