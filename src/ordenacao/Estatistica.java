package ordenacao;

import java.util.Arrays;

/**
 * Funções estatísticas usadas na análise, implementadas sem bibliotecas
 * externas: estatística descritiva, distribuições normal, t de Student, F de
 * Snedecor e da amplitude studentizada (usada no teste de Tukey).
 */
public final class Estatistica {

    private Estatistica() {
    }

    // ------------------------------------------------------------------
    // Estatística descritiva
    // ------------------------------------------------------------------

    public static double media(double[] x) {
        double s = 0;
        for (double v : x) {
            s += v;
        }
        return s / x.length;
    }

    /** Desvio padrão amostral (divisor n - 1). */
    public static double desvioPadrao(double[] x) {
        double m = media(x);
        double s = 0;
        for (double v : x) {
            s += (v - m) * (v - m);
        }
        return Math.sqrt(s / (x.length - 1));
    }

    /** Quantil amostral com interpolação linear (tipo 7, padrão do R e do Excel). */
    public static double quantil(double[] x, double p) {
        double[] o = x.clone();
        Arrays.sort(o);
        double h = (o.length - 1) * p;
        int lo = (int) Math.floor(h);
        int hi = (int) Math.ceil(h);
        return o[lo] + (h - lo) * (o[hi] - o[lo]);
    }

    public static double mediana(double[] x) {
        return quantil(x, 0.5);
    }

    public static double minimo(double[] x) {
        return Arrays.stream(x).min().orElse(Double.NaN);
    }

    public static double maximo(double[] x) {
        return Arrays.stream(x).max().orElse(Double.NaN);
    }

    // ------------------------------------------------------------------
    // Funções especiais
    // ------------------------------------------------------------------

    private static final double[] LANCZOS = {
        0.99999999999980993, 676.5203681218851, -1259.1392167224028,
        771.32342877765313, -176.61502916214059, 12.507343278686905,
        -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7
    };

    /** Logaritmo natural da função gama (aproximação de Lanczos, g = 7). */
    public static double lnGama(double x) {
        if (x < 0.5) {
            return Math.log(Math.PI / Math.abs(Math.sin(Math.PI * x))) - lnGama(1 - x);
        }
        x -= 1;
        double a = LANCZOS[0];
        double t = x + 7.5;
        for (int i = 1; i < LANCZOS.length; i++) {
            a += LANCZOS[i] / (x + i);
        }
        return 0.5 * Math.log(2 * Math.PI) + (x + 0.5) * Math.log(t) - t + Math.log(a);
    }

    private static final double FPMIN = 1e-300;

    /** Função beta incompleta regularizada I_x(a, b). */
    public static double betaIncompleta(double x, double a, double b) {
        if (x <= 0) {
            return 0;
        }
        if (x >= 1) {
            return 1;
        }
        double ln = lnGama(a + b) - lnGama(a) - lnGama(b) + a * Math.log(x) + b * Math.log1p(-x);
        double bt = Math.exp(ln);
        if (x < (a + 1) / (a + b + 2)) {
            return bt * fracaoContinuaBeta(x, a, b) / a;
        }
        return 1 - bt * fracaoContinuaBeta(1 - x, b, a) / b;
    }

    private static double fracaoContinuaBeta(double x, double a, double b) {
        double qab = a + b;
        double qap = a + 1;
        double qam = a - 1;
        double c = 1;
        double d = 1 - qab * x / qap;
        if (Math.abs(d) < FPMIN) {
            d = FPMIN;
        }
        d = 1 / d;
        double h = d;
        for (int m = 1; m <= 100_000; m++) {
            int m2 = 2 * m;
            double aa = m * (b - m) * x / ((qam + m2) * (a + m2));
            d = 1 + aa * d;
            if (Math.abs(d) < FPMIN) {
                d = FPMIN;
            }
            c = 1 + aa / c;
            if (Math.abs(c) < FPMIN) {
                c = FPMIN;
            }
            d = 1 / d;
            h *= d * c;
            aa = -(a + m) * (qab + m) * x / ((a + m2) * (qap + m2));
            d = 1 + aa * d;
            if (Math.abs(d) < FPMIN) {
                d = FPMIN;
            }
            c = 1 + aa / c;
            if (Math.abs(c) < FPMIN) {
                c = FPMIN;
            }
            d = 1 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1) < 1e-15) {
                break;
            }
        }
        return h;
    }

    /** Função gama incompleta regularizada inferior P(a, x). */
    public static double gamaIncompletaP(double a, double x) {
        if (x <= 0) {
            return 0;
        }
        if (x < a + 1) {
            return serieGama(a, x);
        }
        return 1 - fracaoContinuaGama(a, x);
    }

    /** Função gama incompleta regularizada superior Q(a, x) = 1 - P(a, x). */
    public static double gamaIncompletaQ(double a, double x) {
        if (x <= 0) {
            return 1;
        }
        if (x < a + 1) {
            return 1 - serieGama(a, x);
        }
        return fracaoContinuaGama(a, x);
    }

    private static double serieGama(double a, double x) {
        double ap = a;
        double soma = 1 / a;
        double del = soma;
        for (int n = 0; n < 100_000; n++) {
            ap++;
            del *= x / ap;
            soma += del;
            if (Math.abs(del) < Math.abs(soma) * 1e-16) {
                break;
            }
        }
        return soma * Math.exp(-x + a * Math.log(x) - lnGama(a));
    }

    private static double fracaoContinuaGama(double a, double x) {
        double b = x + 1 - a;
        double c = 1 / FPMIN;
        double d = 1 / b;
        double h = d;
        for (int i = 1; i < 100_000; i++) {
            double an = -i * (i - a);
            b += 2;
            d = an * d + b;
            if (Math.abs(d) < FPMIN) {
                d = FPMIN;
            }
            c = b + an / c;
            if (Math.abs(c) < FPMIN) {
                c = FPMIN;
            }
            d = 1 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1) < 1e-16) {
                break;
            }
        }
        return Math.exp(-x + a * Math.log(x) - lnGama(a)) * h;
    }

    // ------------------------------------------------------------------
    // Distribuições
    // ------------------------------------------------------------------

    /** Função de distribuição acumulada da normal padrão. */
    public static double normalAcumulada(double z) {
        double x = z * z / 2;
        if (z >= 0) {
            return 0.5 + 0.5 * gamaIncompletaP(0.5, x);
        }
        return 0.5 * gamaIncompletaQ(0.5, x);
    }

    /** Quantil da normal padrão. */
    public static double normalQuantil(double p) {
        return inverter(Estatistica::normalAcumulada, p, -40, 40);
    }

    /** Função de distribuição acumulada da t de Student com {@code gl} graus de liberdade. */
    public static double tAcumulada(double t, double gl) {
        double x = gl / (gl + t * t);
        double cauda = 0.5 * betaIncompleta(x, gl / 2, 0.5);
        return t > 0 ? 1 - cauda : cauda;
    }

    /** Quantil da t de Student. */
    public static double tQuantil(double p, double gl) {
        return inverter(t -> tAcumulada(t, gl), p, -1e4, 1e4);
    }

    /** Probabilidade de cauda superior P(F &gt; f) da distribuição F(gl1, gl2). */
    public static double fCaudaSuperior(double f, double gl1, double gl2) {
        if (f <= 0) {
            return 1;
        }
        return betaIncompleta(gl2 / (gl2 + gl1 * f), gl2 / 2, gl1 / 2);
    }

    /** Quantil da distribuição F(gl1, gl2). */
    public static double fQuantil(double p, double gl1, double gl2) {
        return inverter(f -> 1 - fCaudaSuperior(f, gl1, gl2), p, 0, 1e6);
    }

    /** Inversão de uma função monótona crescente por bisseção. */
    private static double inverter(java.util.function.DoubleUnaryOperator acumulada,
                                   double p, double lo, double hi) {
        for (int i = 0; i < 300; i++) {
            double meio = 0.5 * (lo + hi);
            if (acumulada.applyAsDouble(meio) < p) {
                lo = meio;
            } else {
                hi = meio;
            }
            if (hi - lo < 1e-12 * Math.max(1, Math.abs(meio))) {
                break;
            }
        }
        return 0.5 * (lo + hi);
    }

    // ------------------------------------------------------------------
    // Distribuição da amplitude studentizada (teste de Tukey)
    // Algoritmo de Copenhaver e Holland (1988), o mesmo usado por ptukey() no R.
    // ------------------------------------------------------------------

    private static final double[] XLEG = {
        0.981560634246719250690549090149, 0.904117256370474856678465866119,
        0.769902674194304687036893833213, 0.587317954286617447296702418941,
        0.367831498998180193752691536644, 0.125233408511468915472441369464
    };
    private static final double[] ALEG = {
        0.047175336386511827194615961485, 0.106939325995318430960254718194,
        0.160078328543346226334652529543, 0.203167426723065921749064455810,
        0.233492536538354808760849898925, 0.249147045813402785000562436043
    };
    private static final double[] XLEGQ = {
        0.989400934991649932596154173450, 0.944575023073232576077988415535,
        0.865631202387831743880467897712, 0.755404408355003033895101194847,
        0.617876244402643748446671764049, 0.458016777657227386342419442984,
        0.281603550779258913230460501460, 0.950125098376374401853193354250e-1
    };
    private static final double[] ALEGQ = {
        0.271524594117540948517805724560e-1, 0.622535239386478928628438369944e-1,
        0.951585116824927848099251076022e-1, 0.124628971255533872052476282192,
        0.149595988816576732081501730547, 0.169156519395002538189312079030,
        0.182603415044923588866763667969, 0.189450610455068496285396723208
    };

    /** Probabilidade da amplitude de {@code cc} normais padrão ser menor que {@code w}. */
    private static double wprob(double w, double rr, double cc) {
        final int nleg = 12;
        final int ihalf = 6;
        final double c1 = -30.0;
        final double c2 = -50.0;
        final double c3 = 60.0;
        final double bb = 8.0;
        final double wlar = 3.0;
        final double wincr1 = 2.0;
        final double wincr2 = 3.0;

        double qsqz = w * 0.5;
        if (qsqz >= bb) {
            return 1.0;
        }
        double prW = 2 * normalAcumulada(qsqz) - 1.0;
        if (prW >= Math.exp(c2 / cc)) {
            prW = Math.pow(prW, cc);
        } else {
            prW = 0.0;
        }
        double wincr = (w > wlar) ? wincr1 : wincr2;

        double blb = qsqz;
        double binc = (bb - qsqz) / wincr;
        double bub = blb + binc;
        double einsum = 0.0;
        double cc1 = cc - 1.0;

        for (double wi = 1; wi <= wincr; wi++) {
            double elsum = 0.0;
            double a = 0.5 * (bub + blb);
            double b = 0.5 * (bub - blb);
            for (int jj = 1; jj <= nleg; jj++) {
                int j;
                double xx;
                if (ihalf < jj) {
                    j = (nleg - jj) + 1;
                    xx = XLEG[j - 1];
                } else {
                    j = jj;
                    xx = -XLEG[j - 1];
                }
                double c = b * xx;
                double ac = a + c;
                double qexpo = ac * ac;
                if (qexpo > c3) {
                    break;
                }
                double pplus = 2 * normalAcumulada(ac);
                double pminus = 2 * normalAcumulada(ac - w);
                double rinsum = (pplus * 0.5) - (pminus * 0.5);
                if (rinsum >= Math.exp(c1 / cc1)) {
                    rinsum = (ALEG[j - 1] * Math.exp(-(0.5 * qexpo))) * Math.pow(rinsum, cc1);
                    elsum += rinsum;
                }
            }
            elsum *= (((2.0 * b) * cc) / Math.sqrt(2 * Math.PI));
            einsum += elsum;
            blb = bub;
            bub += binc;
        }

        prW += einsum;
        if (prW <= Math.exp(c1 / rr)) {
            return 0.0;
        }
        prW = Math.pow(prW, rr);
        return prW >= 1.0 ? 1.0 : prW;
    }

    /**
     * Função de distribuição acumulada da amplitude studentizada com {@code k}
     * grupos e {@code gl} graus de liberdade.
     */
    public static double tukeyAcumulada(double q, int k, double gl) {
        final int nlegq = 16;
        final int ihalfq = 8;
        final double eps1 = -30.0;
        final double eps2 = 1.0e-14;
        final double dhaf = 100.0;
        final double dquar = 800.0;
        final double deigh = 5000.0;
        final double dlarg = 25000.0;
        final double rr = 1.0;
        final double cc = k;

        if (q <= 0) {
            return 0.0;
        }
        if (gl > dlarg) {
            return wprob(q, rr, cc);
        }

        double f2 = gl * 0.5;
        double f2lf = ((f2 * Math.log(gl)) - (gl * Math.log(2))) - lnGama(f2);
        double f21 = f2 - 1.0;
        double ff4 = gl * 0.25;
        double ulen;
        if (gl <= dhaf) {
            ulen = 1.0;
        } else if (gl <= dquar) {
            ulen = 0.5;
        } else if (gl <= deigh) {
            ulen = 0.25;
        } else {
            ulen = 0.125;
        }
        f2lf += Math.log(ulen);

        double ans = 0.0;
        double otsum = 0.0;
        for (int i = 1; i <= 50; i++) {
            otsum = 0.0;
            double twa1 = (2 * i - 1) * ulen;
            for (int jj = 1; jj <= nlegq; jj++) {
                int j;
                double t1;
                if (ihalfq < jj) {
                    j = jj - ihalfq - 1;
                    t1 = (f2lf + (f21 * Math.log(twa1 + (XLEGQ[j] * ulen))))
                        - (((XLEGQ[j] * ulen) + twa1) * ff4);
                } else {
                    j = jj - 1;
                    t1 = (f2lf + (f21 * Math.log(twa1 - (XLEGQ[j] * ulen))))
                        + (((XLEGQ[j] * ulen) - twa1) * ff4);
                }
                if (t1 >= eps1) {
                    double qsqz;
                    if (ihalfq < jj) {
                        qsqz = q * Math.sqrt(((XLEGQ[j] * ulen) + twa1) * 0.5);
                    } else {
                        qsqz = q * Math.sqrt(((-(XLEGQ[j] * ulen)) + twa1) * 0.5);
                    }
                    double wprb = wprob(qsqz, rr, cc);
                    otsum += (wprb * ALEGQ[j]) * Math.exp(t1);
                }
            }
            if (i * ulen >= 1.0 && otsum <= eps2) {
                break;
            }
            ans += otsum;
        }
        return Math.min(ans, 1.0);
    }

    /** Quantil da distribuição da amplitude studentizada. */
    public static double tukeyQuantil(double p, int k, double gl) {
        return inverter(q -> tukeyAcumulada(q, k, gl), p, 0, 100);
    }

    // ------------------------------------------------------------------
    // Autoteste contra valores tabelados
    // ------------------------------------------------------------------

    public static void main(String[] args) {
        conferir("z(0,975)", normalQuantil(0.975), 1.959964);
        conferir("t(0,975; 9)", tQuantil(0.975, 9), 2.262157);
        conferir("t(0,975; 29)", tQuantil(0.975, 29), 2.045230);
        conferir("t(0,975; 99)", tQuantil(0.975, 99), 1.984217);
        conferir("F(0,95; 2, 60)", fQuantil(0.95, 2, 60), 3.150411);
        conferir("F(0,95; 2, 120)", fQuantil(0.95, 2, 120), 3.071779);
        conferir("F(0,95; 3, 20)", fQuantil(0.95, 3, 20), 3.098391);
        conferir("q(0,95; 3, 30)", tukeyQuantil(0.95, 3, 30), 3.486);
        conferir("q(0,95; 3, 60)", tukeyQuantil(0.95, 3, 60), 3.399);
        conferir("q(0,95; 3, 120)", tukeyQuantil(0.95, 3, 120), 3.356);
        conferir("q(0,95; 2, 10)", tukeyQuantil(0.95, 2, 10), 3.151);
        conferir("q(0,95; 5, 20)", tukeyQuantil(0.95, 5, 20), 4.232);
        conferir("q(0,99; 4, 40)", tukeyQuantil(0.99, 4, 40), 4.696);
    }

    private static void conferir(String rotulo, double obtido, double esperado) {
        double erro = Math.abs(obtido - esperado);
        System.out.printf("%-18s obtido=%.6f esperado=%.6f %s%n", rotulo, obtido, esperado,
            erro < 1.5e-3 ? "OK" : "DIVERGENTE");
    }
}
