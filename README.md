# Análise experimental: Quick Sort Recursivo × Quick Sort Iterativo × Merge Sort

Trabalho 2 da disciplina de **Análise de Algoritmos** (FURB, Prof. Artur Ricardo Bizon).

Implementação dos três algoritmos em Java e dos experimentos usados no relatório, com os dados obtidos em CSV.

## Principais resultados

Experimento principal: 1.000.000 de inteiros aleatórios, 30 execuções por algoritmo, mesma entrada.

| Algoritmo | Média (ms) | Desvio (ms) | IC de 95% (ms) | Erro relativo |
|---|---:|---:|---:|---:|
| Quick Sort Iterativo | 79,30 | 3,13 | [78,13; 80,46] | 1,47% |
| Quick Sort Recursivo | 91,12 | 2,53 | [90,17; 92,06] | 1,04% |
| Merge Sort | 118,69 | 3,98 | [117,21; 120,18] | 1,25% |

- Na amostragem inicial (10 rodadas), o maior número de execuções calculado para erro de 5% com 95% de confiança foi 15 (Quick Sort Recursivo, pela distribuição t); o experimento principal usou max(30, 15) = 30 rodadas.
- Nenhum par de intervalos de confiança se sobrepõe: os três algoritmos diferem significativamente.
- ANOVA: F = 1.147,9 (p ≈ 3 × 10⁻⁶³); o algoritmo explica 96,4% da variação. Tukey: todos os pares diferem (p < 0,001).

## Estrutura

```
src/ordenacao/
  QuickSortRecursivo.java   Quick Sort recursivo
  QuickSortIterativo.java   Quick Sort iterativo (pilha explícita)
  Particao.java             partição de Hoare com mediana de três (comum às duas versões)
  MergeSort.java            Merge Sort top-down
  Algoritmo.java            registro dos algoritmos avaliados
  GeradorDados.java         geração reprodutível das entradas (semente fixa)
  TesteOrdenacao.java       testes de corretude (comparação com Arrays.sort)
  Experimento.java          execução dos experimentos e gravação dos CSV
  Estatistica.java          distribuições normal, t, F e amplitude studentizada (Tukey)
  Analise.java              IC, comparação de IC, ANOVA, Tukey e verificação de premissas
  Graficos.java             figuras usadas no relatório
dados/                      dados obtidos nos experimentos (CSV)
```

## Como executar

Requisito: JDK 17 ou superior (os dados foram obtidos com o JDK 25). Não há dependências externas.

```bash
javac -encoding UTF-8 -d out src/ordenacao/*.java
java -cp out ordenacao.TesteOrdenacao                     # testes de corretude
java -Xms2g -Xmx2g -cp out ordenacao.Experimento          # experimentos (~3 min)
java -Xms2g -Xmx2g -cp out ordenacao.Experimento --isolado aleatoria
java -Xms2g -Xmx2g -cp out ordenacao.Experimento --isolado ordenada
java -Xms2g -Xmx2g -cp out ordenacao.Experimento --isolado inversa
java -Xms2g -Xmx2g -cp out ordenacao.Experimento --isolado repetidos
java -cp out ordenacao.Analise                            # análise estatística
```

Os comandos `--isolado` medem cada tipo de entrada em uma JVM nova. A opção `--rapido` roda uma configuração reduzida e grava em `dados_rapido/`.

## Protocolo experimental (resumo)

- Entrada principal: 1.000.000 de inteiros aleatórios (semente `20261129`), **a mesma para todos os algoritmos** em todas as repetições.
- Aquecimento da JVM: 10 rodadas descartadas.
- Em cada rodada, os três algoritmos rodam uma vez, em **ordem sorteada**.
- Cópia da entrada, `System.gc()` e validação do resultado ficam **fora** do tempo medido.
- Amostragem inicial: 10 rodadas, seguida de `n = (100·z·s / (r·x̄))²` com z = 1,96 e r = 5.
- Experimento principal: `max(30, n calculado)` rodadas.

## Dados (CSV)

Os arquivos brutos usam a mesma estrutura de colunas:
`experimento, distribuicao, n, repeticao, posicao_na_rodada, algoritmo, tempo_ms`.

| Arquivo | Conteúdo |
|---|---|
| `amostra_piloto.csv` | tempos da amostragem inicial |
| `tamanho_amostra.csv` | média, desvio, CV e número de execuções calculado para cada algoritmo |
| `experimento_principal.csv` | tempos do experimento principal |
| `experimento_escala.csv` | tempos para n = 10⁴, 10⁵, 10⁶ e 10⁷ |
| `experimento_distribuicoes.csv` | tempos para entradas ordenada, inversa e com repetidos |
| `experimento_jvm_isolada.csv` | tempos de cada tipo de entrada medido em uma JVM nova |
| `resumo_principal.csv` | estatísticas descritivas e IC de 95% do experimento principal |
| `comparacao_ic.csv` | comparação dos IC dois a dois |
| `anova.csv` | tabela da ANOVA |
| `tukey.csv` | comparações do teste de Tukey |
| `resumo_escala.csv`, `resumo_distribuicoes.csv`, `resumo_jvm_isolada.csv` | resumos dos experimentos complementares |

Os CSV usam vírgula como separador e ponto como separador decimal.
