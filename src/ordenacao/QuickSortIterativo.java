package ordenacao;

/**
 * Quick Sort iterativo: a recursão é substituída por uma pilha explícita de
 * intervalos {@code (inicio, fim)} armazenada em um vetor de inteiros.
 *
 * <p>A cada partição, o maior subintervalo é empilhado primeiro e o menor por
 * último, de modo que o menor é processado antes. Com isso a pilha nunca guarda
 * mais do que {@code floor(log2 n) + 1} intervalos [Sedgewick e Wayne 2011]. Para
 * qualquer vetor Java (n &lt; 2^31) isso dá no máximo 32 intervalos, então uma
 * pilha fixa de 64 intervalos nunca transborda.</p>
 */
public final class QuickSortIterativo {

    /** Capacidade da pilha em número de inteiros (64 intervalos x 2 posições). */
    private static final int CAPACIDADE_PILHA = 2 * 64;

    private QuickSortIterativo() {
    }

    public static void ordenar(int[] v) {
        if (v.length < 2) {
            return;
        }
        int[] pilha = new int[CAPACIDADE_PILHA];
        int topo = 0;
        pilha[topo++] = 0;
        pilha[topo++] = v.length - 1;

        while (topo > 0) {
            int fim = pilha[--topo];
            int inicio = pilha[--topo];

            int p = Particao.hoare(v, inicio, fim);

            // Só são empilhados intervalos com 2 ou mais elementos.
            boolean esquerdaMaior = (p - inicio + 1) > (fim - p);
            if (esquerdaMaior) {
                if (inicio < p) {
                    pilha[topo++] = inicio;
                    pilha[topo++] = p;
                }
                if (p + 1 < fim) {
                    pilha[topo++] = p + 1;
                    pilha[topo++] = fim;
                }
            } else {
                if (p + 1 < fim) {
                    pilha[topo++] = p + 1;
                    pilha[topo++] = fim;
                }
                if (inicio < p) {
                    pilha[topo++] = inicio;
                    pilha[topo++] = p;
                }
            }
        }
    }
}
