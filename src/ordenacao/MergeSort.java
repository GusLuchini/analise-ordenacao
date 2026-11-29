package ordenacao;

/**
 * Merge Sort descendente (top-down), estável.
 *
 * <p>Divide o vetor ao meio recursivamente e intercala as metades ordenadas. O
 * vetor auxiliar de tamanho n é alocado uma única vez por ordenação e reutilizado
 * em todas as intercalações [Sedgewick e Wayne 2011].</p>
 */
public final class MergeSort {

    private MergeSort() {
    }

    public static void ordenar(int[] v) {
        if (v.length < 2) {
            return;
        }
        int[] aux = new int[v.length];
        mergeSort(v, aux, 0, v.length - 1);
    }

    private static void mergeSort(int[] v, int[] aux, int inicio, int fim) {
        if (inicio >= fim) {
            return;
        }
        int meio = inicio + ((fim - inicio) >>> 1);
        mergeSort(v, aux, inicio, meio);
        mergeSort(v, aux, meio + 1, fim);
        intercalar(v, aux, inicio, meio, fim);
    }

    private static void intercalar(int[] v, int[] aux, int inicio, int meio, int fim) {
        System.arraycopy(v, inicio, aux, inicio, fim - inicio + 1);
        int i = inicio;
        int j = meio + 1;
        for (int k = inicio; k <= fim; k++) {
            if (i > meio) {
                v[k] = aux[j++];
            } else if (j > fim) {
                v[k] = aux[i++];
            } else if (aux[j] < aux[i]) {
                v[k] = aux[j++];
            } else {
                v[k] = aux[i++];
            }
        }
    }
}
