package ordenacao;

import java.util.Arrays;
import java.util.Random;

/** Gera os vetores de entrada de forma reprodutível (semente fixa). */
public final class GeradorDados {

    /** Tipos de entrada usados nos experimentos. */
    public enum Distribuicao {
        ALEATORIA("aleatoria", "Aleatória (uniforme)"),
        ORDENADA("ordenada", "Já ordenada"),
        INVERSA("inversa", "Ordem inversa"),
        REPETIDOS("repetidos", "Muitos repetidos (100 valores distintos)");

        public final String id;
        public final String nome;

        Distribuicao(String id, String nome) {
            this.id = id;
            this.nome = nome;
        }

        public static Distribuicao porId(String id) {
            for (Distribuicao d : values()) {
                if (d.id.equals(id)) {
                    return d;
                }
            }
            throw new IllegalArgumentException("Distribuição desconhecida: " + id);
        }
    }

    private GeradorDados() {
    }

    /**
     * Gera um vetor de {@code n} inteiros.
     *
     * <ul>
     * <li>ALEATORIA: inteiros uniformes em todo o intervalo de {@code int};</li>
     * <li>ORDENADA: os mesmos valores da ALEATORIA, em ordem crescente;</li>
     * <li>INVERSA: os mesmos valores da ALEATORIA, em ordem decrescente;</li>
     * <li>REPETIDOS: inteiros uniformes em [0, 100).</li>
     * </ul>
     */
    public static int[] gerar(int n, Distribuicao d, long semente) {
        Random rnd = new Random(semente);
        int[] v = new int[n];
        switch (d) {
            case ALEATORIA -> {
                for (int i = 0; i < n; i++) {
                    v[i] = rnd.nextInt();
                }
            }
            case ORDENADA -> {
                for (int i = 0; i < n; i++) {
                    v[i] = rnd.nextInt();
                }
                Arrays.sort(v);
            }
            case INVERSA -> {
                for (int i = 0; i < n; i++) {
                    v[i] = rnd.nextInt();
                }
                Arrays.sort(v);
                for (int i = 0, j = n - 1; i < j; i++, j--) {
                    int t = v[i];
                    v[i] = v[j];
                    v[j] = t;
                }
            }
            case REPETIDOS -> {
                for (int i = 0; i < n; i++) {
                    v[i] = rnd.nextInt(100);
                }
            }
            default -> throw new IllegalArgumentException(d.toString());
        }
        return v;
    }
}
