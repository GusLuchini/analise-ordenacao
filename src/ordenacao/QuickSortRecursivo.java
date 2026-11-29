package ordenacao;

/**
 * Quick Sort recursivo [Hoare 1962].
 *
 * <p>Após particionar o intervalo, o algoritmo chama a si mesmo para as duas
 * metades. As subpartições pendentes ficam guardadas implicitamente na pilha de
 * chamadas da JVM.</p>
 */
public final class QuickSortRecursivo {

    private QuickSortRecursivo() {
    }

    public static void ordenar(int[] v) {
        if (v.length > 1) {
            quickSort(v, 0, v.length - 1);
        }
    }

    private static void quickSort(int[] v, int inicio, int fim) {
        if (inicio < fim) {
            int p = Particao.hoare(v, inicio, fim);
            quickSort(v, inicio, p);
            quickSort(v, p + 1, fim);
        }
    }
}
