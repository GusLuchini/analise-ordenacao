package ordenacao;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Gera as figuras do relatório em PNG (300 dpi) usando apenas Java2D.
 *
 * <p>As coordenadas são dadas em pontos tipográficos (1/72 pol.), com largura de
 * 425 pt, que é a largura útil de uma página no formato SBC (15 cm). Assim as
 * fontes aparecem no tamanho real quando a figura ocupa a largura do texto.</p>
 */
final class Graficos {

    private static final double ESCALA = 300.0 / 72.0;
    private static final double LARGURA = 425;

    private static final Color[] SERIE = {cor("#257de0"), cor("#f47230"), cor("#00b894")};
    private static final Color TINTA = cor("#191919");
    private static final Color TINTA2 = cor("#666666");
    private static final Color GRADE = cor("#e7e7e7");
    private static final Color EIXO = cor("#c2c2c2");
    private static final String FAMILIA = "Arial";
    private static final DecimalFormatSymbols PT = DecimalFormatSymbols.getInstance(Locale.of("pt", "BR"));

    private Graficos() {
    }

    // ------------------------------------------------------------------
    // Figura: distribuição dos tempos (pontos + boxplot)
    // ------------------------------------------------------------------

    static void distribuicao(Map<Algoritmo, double[]> dados, Path saida) throws IOException {
        double alt = 150;
        Tela t = new Tela(LARGURA, alt);
        double x0 = 112;
        double x1 = LARGURA - 12;
        double y0 = 6;
        double y1 = alt - 34;

        double min = dados.values().stream().flatMapToDouble(Arrays::stream).min().orElseThrow();
        double max = dados.values().stream().flatMapToDouble(Arrays::stream).max().orElseThrow();
        double folga = (max - min) * 0.04;
        Eixo ex = Eixo.linear(min - folga, max + folga, x0, x1);

        eixoX(t.g, ex, y0, y1, 6, "Tempo de execução (ms)", alt - 7);

        Algoritmo[] algs = Algoritmo.values();
        double linha = (y1 - y0) / algs.length;
        for (Algoritmo a : algs) {
            double cy = y0 + linha * (a.ordinal() + 0.5);
            double[] x = dados.get(a);
            Color c = serie(a);
            texto(t.g, a.nome, x0 - 10, cy, 9, false, TINTA, 'd', 'm');

            Random rnd = new Random(a.ordinal() + 1L);
            Color ponto = new Color(c.getRed(), c.getGreen(), c.getBlue(), 120);
            t.g.setColor(ponto);
            for (double v : x) {
                double py = cy + (rnd.nextDouble() - 0.5) * 20;
                t.g.fill(new Ellipse2D.Double(ex.px(v) - 1.5, py - 1.5, 3, 3));
            }

            double q1 = Estatistica.quantil(x, 0.25);
            double q3 = Estatistica.quantil(x, 0.75);
            double med = Estatistica.mediana(x);
            double iqr = q3 - q1;
            double loW = Arrays.stream(x).filter(v -> v >= q1 - 1.5 * iqr).min().orElse(q1);
            double hiW = Arrays.stream(x).filter(v -> v <= q3 + 1.5 * iqr).max().orElse(q3);

            t.g.setColor(c);
            t.g.setStroke(traco(1.1));
            t.g.draw(new Line2D.Double(ex.px(loW), cy, ex.px(q1), cy));
            t.g.draw(new Line2D.Double(ex.px(q3), cy, ex.px(hiW), cy));
            t.g.draw(new Line2D.Double(ex.px(loW), cy - 4, ex.px(loW), cy + 4));
            t.g.draw(new Line2D.Double(ex.px(hiW), cy - 4, ex.px(hiW), cy + 4));
            t.g.setStroke(traco(1.3));
            t.g.draw(new Rectangle2D.Double(ex.px(q1), cy - 7, Math.max(ex.px(q3) - ex.px(q1), 0.8), 14));
            t.g.setColor(TINTA);
            t.g.setStroke(traco(1.8));
            t.g.draw(new Line2D.Double(ex.px(med), cy - 7, ex.px(med), cy + 7));
        }
        t.salvar(saida);
    }

    // ------------------------------------------------------------------
    // Figura: médias e intervalos de confiança
    // ------------------------------------------------------------------

    static void intervalos(Map<Algoritmo, Analise.Resumo> resumos, Path saida) throws IOException {
        double alt = 262;
        Tela t = new Tela(LARGURA, alt);
        double x0 = 112;
        double x1 = LARGURA - 14;

        // Painel (a): os três algoritmos
        List<Analise.Resumo> todos = new ArrayList<>(resumos.values());
        texto(t.g, "(a) Os três algoritmos, em escala comum", 2, 10, 9, true, TINTA, 'e', 'b');
        painelIntervalos(t.g, todos, x0, x1, 22, 112, 0.10, false);

        // Painel (b): par com médias mais próximas
        Analise.Resumo pa = null;
        Analise.Resumo pb = null;
        double menor = Double.MAX_VALUE;
        for (int i = 0; i < todos.size(); i++) {
            for (int j = i + 1; j < todos.size(); j++) {
                double d = Math.abs(todos.get(i).media() - todos.get(j).media());
                if (d < menor) {
                    menor = d;
                    pa = todos.get(i);
                    pb = todos.get(j);
                }
            }
        }
        texto(t.g, "(b) Detalhe do par com médias mais próximas", 2, 146, 9, true, TINTA, 'e', 'b');
        painelIntervalos(t.g, List.of(pa, pb), x0, x1, 158, 220, 0.0, true);
        texto(t.g, "Tempo médio de execução (ms) com intervalo de confiança de 95%", (x0 + x1) / 2, alt - 6,
            8.5f, false, TINTA2, 'c', 'b');
        t.salvar(saida);
    }

    private static void painelIntervalos(Graphics2D g, List<Analise.Resumo> rs, double x0, double x1, double y0,
                                         double y1, double folgaRel, boolean detalhado) {
        double min = rs.stream().mapToDouble(Analise.Resumo::icInf).min().orElseThrow();
        double max = rs.stream().mapToDouble(Analise.Resumo::icSup).max().orElseThrow();
        double folga = detalhado ? (max - min) * 0.35 : (max - min) * folgaRel;
        Eixo ex = Eixo.linear(min - folga, max + folga, x0, x1);
        eixoX(g, ex, y0, y1, 6, null, 0);

        double linha = (y1 - y0) / rs.size();
        for (int i = 0; i < rs.size(); i++) {
            Analise.Resumo r = rs.get(i);
            double cy = y0 + linha * (i + 0.62);
            Color c = serie(r.algoritmo());
            texto(g, r.algoritmo().nome, x0 - 10, cy, 9, false, TINTA, 'd', 'm');
            g.setColor(c);
            g.setStroke(traco(1.6));
            g.draw(new Line2D.Double(ex.px(r.icInf()), cy, ex.px(r.icSup()), cy));
            g.setStroke(traco(1.2));
            g.draw(new Line2D.Double(ex.px(r.icInf()), cy - 4.5, ex.px(r.icInf()), cy + 4.5));
            g.draw(new Line2D.Double(ex.px(r.icSup()), cy - 4.5, ex.px(r.icSup()), cy + 4.5));
            marcador(g, r.algoritmo().ordinal(), ex.px(r.media()), cy, 7, c, false);
            String rotulo = detalhado
                ? String.format("média %s ms   IC 95%% [%s; %s]", num(r.media(), 2), num(r.icInf(), 2),
                    num(r.icSup(), 2))
                : num(r.media(), 2) + " ms";
            textoComFundo(g, rotulo, ex.px(r.media()), cy - 8, 7.5f, TINTA2, 'c');
        }
    }

    // ------------------------------------------------------------------
    // Figura: teste de Tukey
    // ------------------------------------------------------------------

    static void tukey(List<Analise.ParTukey> pares, Path saida) throws IOException {
        double alt = 128;
        Tela t = new Tela(LARGURA, alt);
        double x0 = 150;
        double x1 = LARGURA - 14;
        double y0 = 4;
        double y1 = alt - 36;

        double min = Math.min(0, pares.stream().mapToDouble(Analise.ParTukey::icInf).min().orElseThrow());
        double max = Math.max(0, pares.stream().mapToDouble(Analise.ParTukey::icSup).max().orElseThrow());
        double folga = (max - min) * 0.07;
        Eixo ex = Eixo.linear(min - folga, max + folga, x0, x1);
        eixoX(t.g, ex, y0, y1, 6, "Diferença entre as médias (ms), com IC simultâneo de 95% (Tukey)", alt - 7);

        t.g.setColor(TINTA2);
        t.g.setStroke(new BasicStroke(0.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
            new float[] {3f, 2.5f}, 0f));
        t.g.draw(new Line2D.Double(ex.px(0), y0, ex.px(0), y1));

        double linha = (y1 - y0) / pares.size();
        for (int i = 0; i < pares.size(); i++) {
            Analise.ParTukey p = pares.get(i);
            double cy = y0 + linha * (i + 0.62);
            texto(t.g, curto(p.b()) + " − " + curto(p.a()), x0 - 10, cy, 9, false, TINTA, 'd', 'm');
            t.g.setColor(TINTA);
            t.g.setStroke(traco(1.5));
            t.g.draw(new Line2D.Double(ex.px(p.icInf()), cy, ex.px(p.icSup()), cy));
            t.g.setStroke(traco(1.2));
            t.g.draw(new Line2D.Double(ex.px(p.icInf()), cy - 4.5, ex.px(p.icInf()), cy + 4.5));
            t.g.draw(new Line2D.Double(ex.px(p.icSup()), cy - 4.5, ex.px(p.icSup()), cy + 4.5));
            marcador(t.g, 0, ex.px(p.diferenca()), cy, 7, TINTA, !p.significativo());
            String pv = p.p() < 0.001 ? "p < 0,001" : "p = " + num(p.p(), 3);
            String rotulo = num(p.diferenca(), 2) + " ms   (" + pv + ")";
            // Centraliza o rótulo no marcador, mas sem cruzar a linha do zero.
            double meia = larguraTexto(t.g, rotulo, 7.5f, false) / 2;
            double cx = ex.px(p.diferenca());
            double zero = ex.px(0);
            if (p.diferenca() < 0 && cx + meia > zero - 4) {
                cx = zero - 4 - meia;
            } else if (p.diferenca() > 0 && cx - meia < zero + 4) {
                cx = zero + 4 + meia;
            }
            textoComFundo(t.g, rotulo, cx, cy - 8, 7.5f, TINTA2, 'c');
        }
        t.salvar(saida);
    }

    // ------------------------------------------------------------------
    // Figura: escalabilidade
    // ------------------------------------------------------------------

    static void escala(Map<Integer, Map<Algoritmo, Analise.Resumo>> dados, Path saida) throws IOException {
        double alt = 196;
        Tela t = new Tela(LARGURA, alt);
        int[] ns = dados.keySet().stream().mapToInt(Integer::intValue).toArray();
        Algoritmo[] algs = Algoritmo.values();

        legenda(t.g, LARGURA / 2, 9);

        double y0 = 40;
        double y1 = alt - 40;

        // (a) log-log
        double ax0 = 46;
        double ax1 = 198;
        texto(t.g, "(a) Tempo médio (escalas logarítmicas)", ax0 - 40, 29, 9, true, TINTA, 'e', 'b');
        double tMin = Double.MAX_VALUE;
        double tMax = 0;
        for (var m : dados.values()) {
            for (var r : m.values()) {
                tMin = Math.min(tMin, r.media());
                tMax = Math.max(tMax, r.media());
            }
        }
        Eixo exA = Eixo.log(ns[0] / 2.0, ns[ns.length - 1] * 2.0, ax0, ax1);
        Eixo eyA = Eixo.log(tMin / 1.8, tMax * 1.8, y1, y0);
        gradeLog(t.g, exA, eyA, ax0, ax1, y0, y1, ns);
        texto(t.g, "Tamanho da entrada (n)", (ax0 + ax1) / 2, alt - 8, 8.5f, false, TINTA2, 'c', 'b');
        textoVertical(t.g, "Tempo médio (ms)", ax0 - 34, (y0 + y1) / 2, 8.5f, TINTA2);
        for (Algoritmo a : algs) {
            serieLinha(t.g, a, ns, n -> exA.px(n), n -> eyA.px(dados.get(n).get(a).media()), null);
        }

        // (b) tempo normalizado por n log2 n
        double bx0 = 262;
        double bx1 = LARGURA - 10;
        texto(t.g, "(b) Tempo dividido por n·log_{2} n", bx0 - 40, 29, 9, true, TINTA, 'e', 'b');
        double nMin = Double.MAX_VALUE;
        double nMax = 0;
        for (int n : ns) {
            for (Algoritmo a : algs) {
                Analise.Resumo r = dados.get(n).get(a);
                nMin = Math.min(nMin, normalizado(r.icInf(), n));
                nMax = Math.max(nMax, normalizado(r.icSup(), n));
            }
        }
        double folga = (nMax - nMin) * 0.12;
        Eixo exB = Eixo.log(ns[0] / 2.0, ns[ns.length - 1] * 2.0, bx0, bx1);
        Eixo eyB = Eixo.linear(Math.max(0, nMin - folga), nMax + folga, y1, y0);
        for (double v : eyB.ticks(5)) {
            t.g.setColor(GRADE);
            t.g.setStroke(traco(0.5));
            t.g.draw(new Line2D.Double(bx0, eyB.px(v), bx1, eyB.px(v)));
            texto(t.g, num(v, eyB.casas(5)), bx0 - 5, eyB.px(v), 8, false, TINTA2, 'd', 'm');
        }
        eixoXLog(t.g, exB, bx0, bx1, y0, y1, ns);
        texto(t.g, "Tamanho da entrada (n)", (bx0 + bx1) / 2, alt - 8, 8.5f, false, TINTA2, 'c', 'b');
        textoVertical(t.g, "ns por n·log_{2} n", bx0 - 30, (y0 + y1) / 2, 8.5f, TINTA2);
        for (Algoritmo a : algs) {
            serieLinha(t.g, a, ns, n -> exB.px(n), n -> eyB.px(normalizado(dados.get(n).get(a).media(), n)),
                n -> new double[] {eyB.px(normalizado(dados.get(n).get(a).icInf(), n)),
                    eyB.px(normalizado(dados.get(n).get(a).icSup(), n))});
        }
        t.salvar(saida);
    }

    private static double normalizado(double ms, int n) {
        return ms * 1e6 / (n * (Math.log(n) / Math.log(2)));
    }

    private static void serieLinha(Graphics2D g, Algoritmo a, int[] ns, java.util.function.IntToDoubleFunction fx,
                                   java.util.function.IntToDoubleFunction fy,
                                   java.util.function.IntFunction<double[]> barras) {
        Color c = serie(a);
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < ns.length; i++) {
            if (i == 0) {
                p.moveTo(fx.applyAsDouble(ns[i]), fy.applyAsDouble(ns[i]));
            } else {
                p.lineTo(fx.applyAsDouble(ns[i]), fy.applyAsDouble(ns[i]));
            }
        }
        g.setColor(c);
        g.setStroke(traco(1.5));
        g.draw(p);
        for (int n : ns) {
            if (barras != null) {
                double[] b = barras.apply(n);
                g.setColor(c);
                g.setStroke(traco(1.0));
                g.draw(new Line2D.Double(fx.applyAsDouble(n), b[0], fx.applyAsDouble(n), b[1]));
            }
            marcador(g, a.ordinal(), fx.applyAsDouble(n), fy.applyAsDouble(n), 6, c, false);
        }
    }

    private static void legenda(Graphics2D g, double cx, double cy) {
        Algoritmo[] algs = Algoritmo.values();
        double[] larguras = new double[algs.length];
        double total = 0;
        for (int i = 0; i < algs.length; i++) {
            larguras[i] = 22 + larguraTexto(g, algs[i].nome, 8.5f, false);
            total += larguras[i] + (i > 0 ? 16 : 0);
        }
        double x = cx - total / 2;
        for (int i = 0; i < algs.length; i++) {
            Color c = serie(algs[i]);
            g.setColor(c);
            g.setStroke(traco(1.5));
            g.draw(new Line2D.Double(x, cy, x + 16, cy));
            marcador(g, i, x + 8, cy, 6, c, false);
            texto(g, algs[i].nome, x + 21, cy, 8.5f, false, TINTA, 'e', 'm');
            x += larguras[i] + 16;
        }
    }

    // ------------------------------------------------------------------
    // Eixos e grades
    // ------------------------------------------------------------------

    private static void eixoX(Graphics2D g, Eixo ex, double y0, double y1, int alvo, String titulo, double yTitulo) {
        int casas = ex.casas(alvo);
        for (double v : ex.ticks(alvo)) {
            g.setColor(GRADE);
            g.setStroke(traco(0.5));
            g.draw(new Line2D.Double(ex.px(v), y0, ex.px(v), y1));
            texto(g, num(v, casas), ex.px(v), y1 + 11, 8, false, TINTA2, 'c', 'b');
        }
        g.setColor(EIXO);
        g.setStroke(traco(0.75));
        g.draw(new Line2D.Double(ex.p0, y1, ex.p1, y1));
        if (titulo != null) {
            texto(g, titulo, (ex.p0 + ex.p1) / 2, yTitulo, 8.5f, false, TINTA2, 'c', 'b');
        }
    }

    private static void gradeLog(Graphics2D g, Eixo ex, Eixo ey, double x0, double x1, double y0, double y1,
                                 int[] ns) {
        for (int k = (int) Math.ceil(Math.log10(ey.min)); k <= (int) Math.floor(Math.log10(ey.max)); k++) {
            double v = Math.pow(10, k);
            g.setColor(GRADE);
            g.setStroke(traco(0.5));
            g.draw(new Line2D.Double(x0, ey.px(v), x1, ey.px(v)));
            texto(g, num(v, Math.max(0, -k)), x0 - 5, ey.px(v), 8, false, TINTA2, 'd', 'm');
        }
        eixoXLog(g, ex, x0, x1, y0, y1, ns);
    }

    private static void eixoXLog(Graphics2D g, Eixo ex, double x0, double x1, double y0, double y1, int[] ns) {
        for (int n : ns) {
            g.setColor(GRADE);
            g.setStroke(traco(0.5));
            g.draw(new Line2D.Double(ex.px(n), y0, ex.px(n), y1));
            potencia10(g, (int) Math.round(Math.log10(n)), ex.px(n), y1 + 12);
        }
        g.setColor(EIXO);
        g.setStroke(traco(0.75));
        g.draw(new Line2D.Double(x0, y1, x1, y1));
    }

    private static void potencia10(Graphics2D g, int k, double cx, double baseline) {
        String exp = Integer.toString(k);
        double wBase = larguraTexto(g, "10", 8, false);
        double wExp = larguraTexto(g, exp, 6, false);
        double x = cx - (wBase + wExp) / 2;
        texto(g, "10", x, baseline, 8, false, TINTA2, 'e', 'b');
        texto(g, exp, x + wBase + 0.3, baseline - 3.6, 6, false, TINTA2, 'e', 'b');
    }

    /** Eixo linear ou logarítmico que mapeia valores para coordenadas. */
    private static final class Eixo {
        final double min;
        final double max;
        final double p0;
        final double p1;
        final boolean log;

        private Eixo(double min, double max, double p0, double p1, boolean log) {
            this.min = min;
            this.max = max;
            this.p0 = p0;
            this.p1 = p1;
            this.log = log;
        }

        static Eixo linear(double min, double max, double p0, double p1) {
            return new Eixo(min, max, p0, p1, false);
        }

        static Eixo log(double min, double max, double p0, double p1) {
            return new Eixo(min, max, p0, p1, true);
        }

        double px(double v) {
            double f = log
                ? (Math.log10(v) - Math.log10(min)) / (Math.log10(max) - Math.log10(min))
                : (v - min) / (max - min);
            return p0 + f * (p1 - p0);
        }

        double passo(int alvo) {
            double bruto = (max - min) / alvo;
            double e = Math.floor(Math.log10(bruto));
            double f = bruto / Math.pow(10, e);
            double nf = f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10;
            return nf * Math.pow(10, e);
        }

        int casas(int alvo) {
            return (int) Math.max(0, -Math.floor(Math.log10(passo(alvo)) + 1e-9));
        }

        List<Double> ticks(int alvo) {
            double s = passo(alvo);
            List<Double> r = new ArrayList<>();
            for (double v = Math.ceil(min / s) * s; v <= max + 1e-9 * s; v += s) {
                r.add(Math.abs(v) < 1e-12 ? 0 : v);
            }
            return r;
        }
    }

    // ------------------------------------------------------------------
    // Primitivas
    // ------------------------------------------------------------------

    /** Tela com fundo branco, desenhada em pontos e salva em 300 dpi. */
    private static final class Tela {
        final BufferedImage img;
        final Graphics2D g;

        Tela(double largura, double altura) {
            img = new BufferedImage((int) Math.ceil(largura * ESCALA), (int) Math.ceil(altura * ESCALA),
                BufferedImage.TYPE_INT_RGB);
            g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, img.getWidth(), img.getHeight());
            g.scale(ESCALA, ESCALA);
        }

        void salvar(Path arquivo) throws IOException {
            g.dispose();
            if (arquivo.getParent() != null) {
                Files.createDirectories(arquivo.getParent());
            }
            javax.imageio.ImageIO.write(img, "png", arquivo.toFile());
        }
    }

    private static void marcador(Graphics2D g, int forma, double x, double y, double tam, Color c, boolean vazado) {
        Shape s = forma(forma, x, y, tam);
        Shape anel = forma(forma, x, y, tam + 2.2);
        g.setColor(Color.WHITE);
        g.fill(anel);
        if (vazado) {
            g.fill(s);
            g.setColor(c);
            g.setStroke(traco(1.3));
            g.draw(s);
        } else {
            g.setColor(c);
            g.fill(s);
        }
    }

    private static Shape forma(int forma, double x, double y, double tam) {
        double r = tam / 2;
        switch (forma % 3) {
            case 1 -> {
                double l = tam * 0.88;
                return new Rectangle2D.Double(x - l / 2, y - l / 2, l, l);
            }
            case 2 -> {
                double h = tam * 1.12;
                Path2D.Double p = new Path2D.Double();
                p.moveTo(x, y - h * 0.62);
                p.lineTo(x + h * 0.58, y + h * 0.4);
                p.lineTo(x - h * 0.58, y + h * 0.4);
                p.closePath();
                return p;
            }
            default -> {
                return new Ellipse2D.Double(x - r, y - r, tam, tam);
            }
        }
    }

    private static BasicStroke traco(double largura) {
        return new BasicStroke((float) largura, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    private static Font fonte(float tamanho, boolean negrito) {
        return new Font(FAMILIA, negrito ? Font.BOLD : Font.PLAIN, 1).deriveFont(tamanho);
    }

    /** Divide o texto em trechos normais e subscritos (marcação {@code _{...}}). */
    private static List<String[]> trechos(String s) {
        List<String[]> r = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            int ini = s.indexOf("_{", i);
            if (ini < 0) {
                r.add(new String[] {s.substring(i), "n"});
                break;
            }
            int fim = s.indexOf('}', ini);
            if (ini > i) {
                r.add(new String[] {s.substring(i, ini), "n"});
            }
            r.add(new String[] {s.substring(ini + 2, fim), "s"});
            i = fim + 1;
        }
        return r;
    }

    private static double larguraTexto(Graphics2D g, String s, float tamanho, boolean negrito) {
        FontRenderContext frc = g.getFontRenderContext();
        double w = 0;
        for (String[] t : trechos(s)) {
            float tam = t[1].equals("s") ? tamanho * 0.72f : tamanho;
            w += fonte(tam, negrito).getStringBounds(t[0], frc).getWidth();
        }
        return w;
    }

    /**
     * Desenha texto. {@code alinH}: 'e' esquerda, 'c' centro, 'd' direita.
     * {@code alinV}: 'b' linha de base, 'm' meio da altura das maiúsculas.
     * Trechos entre {@code _{ }} são desenhados como subscrito.
     */
    private static void texto(Graphics2D g, String s, double x, double y, float tamanho, boolean negrito, Color c,
                              char alinH, char alinV) {
        double w = larguraTexto(g, s, tamanho, negrito);
        double dx = alinH == 'c' ? -w / 2 : alinH == 'd' ? -w : 0;
        double dy = alinV == 'm' ? tamanho * 0.36 : 0;
        double cx = x + dx;
        g.setColor(c);
        for (String[] t : trechos(s)) {
            boolean sub = t[1].equals("s");
            Font f = fonte(sub ? tamanho * 0.72f : tamanho, negrito);
            g.setFont(f);
            g.drawString(t[0], (float) cx, (float) (y + dy + (sub ? tamanho * 0.22 : 0)));
            cx += f.getStringBounds(t[0], g.getFontRenderContext()).getWidth();
        }
    }

    /** Texto com um retângulo branco por trás, para não se misturar com linhas de grade. */
    private static void textoComFundo(Graphics2D g, String s, double x, double y, float tamanho, Color c,
                                      char alinH) {
        double w = larguraTexto(g, s, tamanho, false);
        double dx = alinH == 'c' ? -w / 2 : alinH == 'd' ? -w : 0;
        g.setColor(Color.WHITE);
        g.fill(new Rectangle2D.Double(x + dx - 2, y - tamanho * 0.78, w + 4, tamanho * 1.0));
        texto(g, s, x, y, tamanho, false, c, alinH, 'b');
    }

    private static void textoVertical(Graphics2D g, String s, double x, double y, float tamanho, Color c) {
        java.awt.geom.AffineTransform antes = g.getTransform();
        g.translate(x, y);
        g.rotate(-Math.PI / 2);
        texto(g, s, 0, 0, tamanho, false, c, 'c', 'm');
        g.setTransform(antes);
    }

    static String num(double v, int casas) {
        String padrao = casas <= 0 ? "#,##0" : "#,##0." + "0".repeat(casas);
        return new DecimalFormat(padrao, PT).format(v);
    }

    private static String curto(Algoritmo a) {
        return switch (a) {
            case QUICK_SORT_RECURSIVO -> "QS Recursivo";
            case QUICK_SORT_ITERATIVO -> "QS Iterativo";
            case MERGE_SORT -> "Merge Sort";
        };
    }

    private static Color serie(Algoritmo a) {
        return SERIE[a.ordinal()];
    }

    private static Color cor(String hex) {
        return Color.decode(hex);
    }
}
