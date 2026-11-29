package ordenacao;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Executa os experimentos e grava os tempos brutos em CSV.
 *
 * <ol>
 * <li>Aquecimento da JVM (execuções descartadas).</li>
 * <li>Amostragem inicial (piloto) com a mesma entrada para os três algoritmos.</li>
 * <li>Cálculo do número de execuções necessário para erro de 5% com 95% de confiança.</li>
 * <li>Experimento principal com esse número de execuções.</li>
 * <li>Experimentos complementares: variação do tamanho da entrada e do tipo de entrada.</li>
 * </ol>
 *
 * <p>Uso: {@code java -Xms2g -Xmx2g -cp out ordenacao.Experimento [--rapido]}.
 * A opção {@code --rapido} roda uma configuração reduzida (para conferir o
 * pipeline) e grava em {@code dados_rapido/}.</p>
 */
public final class Experimento {

    static final long SEMENTE_DADOS = 20261129L;
    static final long SEMENTE_ORDEM = 7L;
    static final double CONFIANCA = 0.95;
    static final double ERRO_RELATIVO = 0.05;
    static final int MINIMO_EXECUCOES = 30;

    private final int nPrincipal;
    private final int aquecimento;
    private final int piloto;
    private final int[] tamanhosEscala;
    private final int repeticoesComplementares;
    private final int aquecimentoComplementar;
    private final Path dir;
    private final Random rndOrdem = new Random(SEMENTE_ORDEM);

    /** Uma medição de tempo. */
    record Medicao(String experimento, String distribuicao, int n, int repeticao,
                   int posicao, Algoritmo algoritmo, double tempoMs) {
    }

    private Experimento(boolean rapido) {
        if (rapido) {
            nPrincipal = 100_000;
            aquecimento = 3;
            piloto = 5;
            tamanhosEscala = new int[] {10_000, 100_000};
            repeticoesComplementares = 5;
            aquecimentoComplementar = 1;
            dir = Path.of("dados_rapido");
        } else {
            nPrincipal = 1_000_000;
            aquecimento = 10;
            piloto = 10;
            tamanhosEscala = new int[] {10_000, 100_000, 1_000_000, 10_000_000};
            repeticoesComplementares = 30;
            aquecimentoComplementar = 3;
            dir = Path.of("dados");
        }
    }

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.ROOT);
        List<String> opcoes = Arrays.asList(args);
        boolean rapido = opcoes.contains("--rapido");
        int i = opcoes.indexOf("--isolado");
        if (i >= 0) {
            new Experimento(rapido).executarIsolado(GeradorDados.Distribuicao.porId(args[i + 1]));
        } else {
            new Experimento(rapido).executar();
        }
    }

    /**
     * Experimento de JVM isolada: mede um único tipo de entrada em uma JVM nova,
     * para que o compilador JIT otimize o código usando apenas o perfil daquela
     * entrada. O script de execução chama este modo uma vez por tipo de entrada.
     * Os resultados são acrescentados a experimento_jvm_isolada.csv.
     */
    private void executarIsolado(GeradorDados.Distribuicao d) throws IOException {
        Files.createDirectories(dir);
        int[] v = GeradorDados.gerar(nPrincipal, d, SEMENTE_DADOS);
        System.out.printf("JVM isolada, entrada '%s': %d rodadas de aquecimento + %d medidas%n", d.id,
            aquecimento, repeticoesComplementares);
        rodadas("aquecimento", d.id, v, aquecimento);
        List<Medicao> med = rodadas("jvm_isolada", d.id, v, repeticoesComplementares);
        Path arquivo = dir.resolve("experimento_jvm_isolada.csv");
        if (Files.exists(arquivo)) {
            Path temp = dir.resolve("experimento_jvm_isolada.tmp");
            gravarMedicoes(temp, med);
            List<String> novas = Files.readAllLines(temp, StandardCharsets.UTF_8);
            Files.write(arquivo, novas.subList(1, novas.size()), StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.APPEND);
            Files.delete(temp);
        } else {
            gravarMedicoes(arquivo, med);
        }
    }

    private void executar() throws IOException {
        Files.createDirectories(dir);
        // Os modos --isolado acrescentam linhas a este arquivo; uma nova execução completa recomeça do zero.
        Files.deleteIfExists(dir.resolve("experimento_jvm_isolada.csv"));
        long inicio = System.nanoTime();
        gravarAmbiente();

        // ---------------- Experimento principal ----------------
        int[] base = GeradorDados.gerar(nPrincipal, GeradorDados.Distribuicao.ALEATORIA, SEMENTE_DADOS);
        System.out.printf("Entrada principal: %,d inteiros aleatórios (semente %d)%n", nPrincipal, SEMENTE_DADOS);

        System.out.printf("Aquecimento da JVM: %d rodadas (descartadas)%n", aquecimento);
        rodadas("aquecimento", "aleatoria", base, aquecimento);

        System.out.printf("Amostragem inicial: %d rodadas%n", piloto);
        List<Medicao> medPiloto = rodadas("piloto", "aleatoria", base, piloto);
        gravarMedicoes(dir.resolve("amostra_piloto.csv"), medPiloto);

        int nFinal = calcularTamanhoAmostra(medPiloto);

        System.out.printf("Experimento principal: %d rodadas%n", nFinal);
        List<Medicao> medPrincipal = rodadas("principal", "aleatoria", base, nFinal);
        gravarMedicoes(dir.resolve("experimento_principal.csv"), medPrincipal);

        // ---------------- Complementar: tamanho da entrada ----------------
        List<Medicao> medEscala = new ArrayList<>();
        for (int n : tamanhosEscala) {
            int[] v = GeradorDados.gerar(n, GeradorDados.Distribuicao.ALEATORIA, SEMENTE_DADOS + n);
            System.out.printf("Escala n = %,d: %d rodadas%n", n, repeticoesComplementares);
            rodadas("aquecimento", "aleatoria", v, aquecimentoComplementar);
            medEscala.addAll(rodadas("escala", "aleatoria", v, repeticoesComplementares));
        }
        gravarMedicoes(dir.resolve("experimento_escala.csv"), medEscala);

        // ---------------- Complementar: tipo de entrada ----------------
        List<Medicao> medDist = new ArrayList<>();
        for (GeradorDados.Distribuicao d : GeradorDados.Distribuicao.values()) {
            if (d == GeradorDados.Distribuicao.ALEATORIA) {
                continue; // já coberta pelo experimento principal
            }
            int[] v = GeradorDados.gerar(nPrincipal, d, SEMENTE_DADOS);
            System.out.printf("Entrada '%s': %d rodadas%n", d.id, repeticoesComplementares);
            rodadas("aquecimento", d.id, v, aquecimentoComplementar);
            medDist.addAll(rodadas("distribuicao", d.id, v, repeticoesComplementares));
        }
        gravarMedicoes(dir.resolve("experimento_distribuicoes.csv"), medDist);

        System.out.printf("Concluído em %.1f s. Arquivos em %s%n",
            (System.nanoTime() - inicio) / 1e9, dir.toAbsolutePath());
    }

    /**
     * Executa {@code repeticoes} rodadas. Em cada rodada os três algoritmos
     * ordenam uma cópia da mesma entrada, em ordem sorteada (para que nenhum
     * algoritmo seja sistematicamente o primeiro ou o último da rodada).
     */
    private List<Medicao> rodadas(String experimento, String distribuicao, int[] base, int repeticoes) {
        int[] referencia = base.clone();
        Arrays.sort(referencia);
        int[] trabalho = new int[base.length];
        List<Algoritmo> ordem = new ArrayList<>(List.of(Algoritmo.values()));
        List<Medicao> resultado = new ArrayList<>();

        for (int r = 1; r <= repeticoes; r++) {
            Collections.shuffle(ordem, rndOrdem);
            for (int pos = 0; pos < ordem.size(); pos++) {
                Algoritmo a = ordem.get(pos);
                double t = medir(a, base, trabalho, referencia);
                resultado.add(new Medicao(experimento, distribuicao, base.length, r, pos + 1, a, t));
            }
        }
        return resultado;
    }

    /** Mede uma execução em milissegundos. Cópia, coleta de lixo e validação ficam fora da medição. */
    private static double medir(Algoritmo a, int[] base, int[] trabalho, int[] referencia) {
        System.arraycopy(base, 0, trabalho, 0, base.length);
        System.gc();
        long t0 = System.nanoTime();
        a.ordenar(trabalho);
        long t1 = System.nanoTime();
        if (!Arrays.equals(trabalho, referencia)) {
            throw new IllegalStateException(a.nome + " produziu um vetor não ordenado");
        }
        return (t1 - t0) / 1e6;
    }

    /**
     * Calcula, para cada algoritmo, o número de execuções necessário para que a
     * média tenha erro relativo máximo de 5% com 95% de confiança:
     * n = (100 · z · s / (r · média))², com r = 5 [Jain 1991]. Também calcula a
     * versão mais conservadora com a distribuição t. Grava tamanho_amostra.csv
     * e devolve o número de rodadas do experimento principal.
     */
    private int calcularTamanhoAmostra(List<Medicao> piloto) throws IOException {
        double z = Estatistica.normalQuantil(1 - (1 - CONFIANCA) / 2);
        double r = ERRO_RELATIVO * 100;
        int maior = 0;
        StringBuilder csv = new StringBuilder(
            "algoritmo,n_piloto,media_ms,desvio_padrao_ms,coef_variacao_pct,z,erro_relativo_pct,"
            + "n_necessario_z,n_necessario_t\n");
        System.out.println("Cálculo do tamanho da amostra (erro de 5%, confiança de 95%):");
        for (Algoritmo a : Algoritmo.values()) {
            double[] x = piloto.stream().filter(m -> m.algoritmo() == a).mapToDouble(Medicao::tempoMs).toArray();
            double media = Estatistica.media(x);
            double s = Estatistica.desvioPadrao(x);
            int nz = (int) Math.ceil(Math.pow(100 * z * s / (r * media), 2));
            int nt = tamanhoAmostraT(media, s);
            maior = Math.max(maior, Math.max(nz, nt));
            csv.append(String.format(Locale.ROOT, "%s,%d,%.4f,%.4f,%.4f,%.6f,%.1f,%d,%d%n",
                a.id, x.length, media, s, 100 * s / media, z, r, nz, nt));
            System.out.printf("  %-22s média=%.3f ms  s=%.3f ms  CV=%.2f%%  n(z)=%d  n(t)=%d%n",
                a.nome, media, s, 100 * s / media, nz, nt);
        }
        Files.writeString(dir.resolve("tamanho_amostra.csv"), csv.toString(), StandardCharsets.UTF_8);
        int nFinal = Math.max(MINIMO_EXECUCOES, maior);
        System.out.printf("  Maior n necessário = %d; rodadas do experimento principal = max(%d, %d) = %d%n",
            maior, MINIMO_EXECUCOES, maior, nFinal);
        return nFinal;
    }

    /** Menor n tal que t(0,975; n-1) · s / (√n · média) &lt;= 5%. */
    private static int tamanhoAmostraT(double media, double s) {
        for (int n = 2; n < 1_000_000; n++) {
            double t = Estatistica.tQuantil(1 - (1 - CONFIANCA) / 2, n - 1);
            if (t * s / (Math.sqrt(n) * media) <= ERRO_RELATIVO) {
                return n;
            }
        }
        return Integer.MAX_VALUE;
    }

    private static void gravarMedicoes(Path arquivo, List<Medicao> medicoes) throws IOException {
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(arquivo, StandardCharsets.UTF_8))) {
            w.println("experimento,distribuicao,n,repeticao,posicao_na_rodada,algoritmo,tempo_ms");
            for (Medicao m : medicoes) {
                w.printf(Locale.ROOT, "%s,%s,%d,%d,%d,%s,%.4f%n", m.experimento(), m.distribuicao(), m.n(),
                    m.repeticao(), m.posicao(), m.algoritmo().id, m.tempoMs());
            }
        }
    }

    private void gravarAmbiente() throws IOException {
        Runtime rt = Runtime.getRuntime();
        String texto = String.join(System.lineSeparator(),
            "data_hora=" + LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            "java.version=" + System.getProperty("java.version"),
            "java.vm.name=" + System.getProperty("java.vm.name"),
            "java.vm.version=" + System.getProperty("java.vm.version"),
            "os.name=" + System.getProperty("os.name"),
            "os.version=" + System.getProperty("os.version"),
            "os.arch=" + System.getProperty("os.arch"),
            "processadores_logicos=" + rt.availableProcessors(),
            "heap_maximo_mb=" + rt.maxMemory() / (1024 * 1024),
            "semente_dados=" + SEMENTE_DADOS,
            "semente_ordem=" + SEMENTE_ORDEM,
            "n_principal=" + nPrincipal,
            "aquecimento=" + aquecimento,
            "piloto=" + piloto,
            "tamanhos_escala=" + Arrays.toString(tamanhosEscala),
            "repeticoes_complementares=" + repeticoesComplementares,
            "");
        Files.writeString(dir.resolve("ambiente.txt"), texto, StandardCharsets.UTF_8);
    }
}
