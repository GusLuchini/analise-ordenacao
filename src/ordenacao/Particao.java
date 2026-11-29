package ordenacao;

/**
 * Rotina de particionamento compartilhada pelas duas versões do Quick Sort.
 *
 * <p>As versões recursiva e iterativa usam exatamente a mesma partição, de modo
 * que a única diferença entre elas é a forma de controlar as subpartições
 * pendentes (pilha de chamadas da JVM x pilha explícita).</p>
 */
final class Particao {

    private Particao() {
    }

    /**
     * Particiona {@code v[inicio..fim]} pelo esquema de Hoare, com pivô escolhido
     * pela mediana de três (início, meio e fim do intervalo).
     *
     * @return índice {@code j}, com {@code inicio <= j < fim}, tal que todo elemento
     *         de {@code v[inicio..j]} é menor ou igual a todo elemento de
     *         {@code v[j+1..fim]}
     */
    static int hoare(int[] v, int inicio, int fim) {
        int meio = inicio + ((fim - inicio) >>> 1);

        // Mediana de três: deixa v[inicio] <= v[meio] <= v[fim]
        if (v[meio] < v[inicio]) {
            troca(v, meio, inicio);
        }
        if (v[fim] < v[inicio]) {
            troca(v, fim, inicio);
        }
        if (v[fim] < v[meio]) {
            troca(v, fim, meio);
        }
        int pivo = v[meio];

        int i = inicio - 1;
        int j = fim + 1;
        while (true) {
            do {
                i++;
            } while (v[i] < pivo);
            do {
                j--;
            } while (v[j] > pivo);
            if (i >= j) {
                return j;
            }
            troca(v, i, j);
        }
    }

    static void troca(int[] v, int i, int j) {
        int t = v[i];
        v[i] = v[j];
        v[j] = t;
    }
}
