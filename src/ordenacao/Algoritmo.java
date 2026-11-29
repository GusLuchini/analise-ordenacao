package ordenacao;

import java.util.function.Consumer;

/** Algoritmos avaliados, com o nome usado nos arquivos CSV e no relatório. */
public enum Algoritmo {

    QUICK_SORT_RECURSIVO("QuickSortRecursivo", "Quick Sort Recursivo", QuickSortRecursivo::ordenar),
    QUICK_SORT_ITERATIVO("QuickSortIterativo", "Quick Sort Iterativo", QuickSortIterativo::ordenar),
    MERGE_SORT("MergeSort", "Merge Sort", MergeSort::ordenar);

    /** Identificador sem espaços, gravado nos CSV. */
    public final String id;
    /** Nome por extenso, usado em tabelas e gráficos. */
    public final String nome;
    private final Consumer<int[]> rotina;

    Algoritmo(String id, String nome, Consumer<int[]> rotina) {
        this.id = id;
        this.nome = nome;
        this.rotina = rotina;
    }

    public void ordenar(int[] v) {
        rotina.accept(v);
    }

    public static Algoritmo porId(String id) {
        for (Algoritmo a : values()) {
            if (a.id.equals(id)) {
                return a;
            }
        }
        throw new IllegalArgumentException("Algoritmo desconhecido: " + id);
    }
}
