package ordenacao;

import java.util.Arrays;
import java.util.Random;

/**
 * Testes de corretude: compara a saída de cada algoritmo com
 * {@link Arrays#sort(int[])} em casos de borda e em milhares de vetores
 * aleatórios. Encerra com código 1 se algum teste falhar.
 */
public final class TesteOrdenacao {

    private static int executados = 0;
    private static int falhas = 0;

    private TesteOrdenacao() {
    }

    public static void main(String[] args) {
        int[][] casosDeBorda = {
            {},
            {7},
            {2, 1},
            {1, 2},
            {5, 5, 5, 5, 5},
            {3, 1, 2},
            {Integer.MAX_VALUE, Integer.MIN_VALUE, 0, -1, 1},
            {9, 8, 7, 6, 5, 4, 3, 2, 1, 0},
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9},
            {1, 3, 1, 3, 1, 3, 1, 3},
        };
        for (int[] caso : casosDeBorda) {
            verificar("borda", caso);
        }

        Random rnd = new Random(12345);
        for (int rodada = 0; rodada < 2000; rodada++) {
            int n = rnd.nextInt(300);
            int[] v = new int[n];
            int limite = rnd.nextBoolean() ? 10 : Integer.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                v[i] = rnd.nextInt(limite) - (limite == 10 ? 0 : limite / 2);
            }
            verificar("aleatorio-pequeno", v);
        }

        for (GeradorDados.Distribuicao d : GeradorDados.Distribuicao.values()) {
            for (int n : new int[] {1_000, 100_000, 1_000_000}) {
                verificar(d.id + "-" + n, GeradorDados.gerar(n, d, 42L + n));
            }
        }

        System.out.printf("Testes executados: %d | falhas: %d%n", executados, falhas);
        if (falhas > 0) {
            System.exit(1);
        }
        System.out.println("Todos os algoritmos produziram saídas corretas.");
    }

    private static void verificar(String rotulo, int[] entrada) {
        int[] esperado = entrada.clone();
        Arrays.sort(esperado);
        for (Algoritmo a : Algoritmo.values()) {
            int[] v = entrada.clone();
            a.ordenar(v);
            executados++;
            if (!Arrays.equals(v, esperado)) {
                falhas++;
                System.out.printf("FALHA: %s em caso '%s' (n=%d)%n", a.nome, rotulo, entrada.length);
            }
        }
    }
}
