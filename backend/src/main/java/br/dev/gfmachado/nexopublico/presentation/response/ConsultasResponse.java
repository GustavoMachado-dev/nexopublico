package br.dev.gfmachado.nexopublico.presentation.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas de gastos, votações, proposições, partidos, órgãos, frentes, análises e referências. */
public final class ConsultasResponse {

    private ConsultasResponse() {}

    // ---------------------------------------------------------------- gastos

    public record ValorMes(int mes, BigDecimal total) {}

    public record Categoria(int id, String nome, BigDecimal total, int lancamentos) {}

    public record GastoDeputado(Comum.DeputadoRef deputado, BigDecimal total, int lancamentos) {}

    public record GastoPartido(String partido, BigDecimal total, int deputados, BigDecimal mediaPorDeputado) {}

    public record GastoUf(String uf, BigDecimal total, int deputados, BigDecimal mediaPorDeputado) {}

    /**
     * @param porDeputado Todos os deputados com gasto no filtro, do maior para o menor (maioresDeputados são os primeiros).
     * @param porUf       Total e média por deputado de cada UF (a UF do deputado na data de cada despesa).
     */
    public record PanoramaGastos(int ano, Integer mes, BigDecimal total, long lancamentos, int deputados,
                                 BigDecimal mediaPorDeputado, List<ValorMes> serieMensal, List<Categoria> porCategoria,
                                 List<GastoDeputado> maioresDeputados, List<GastoPartido> porPartido,
                                 List<GastoDeputado> porDeputado, List<GastoUf> porUf) {}

    public record Fornecedor(int id, String nome, String cnpjCpf, BigDecimal total, int lancamentos, int deputados) {}

    public record FornecedorDetalhe(int id, String nome, String cnpjCpf, int ano, BigDecimal total, int lancamentos,
                                    List<GastoDeputado> porDeputado, List<ValorMes> serieMensal,
                                    List<Categoria> porCategoria) {}

    // ---------------------------------------------------------------- votações

    public record Placar(Integer sim, Integer nao, Integer outros) {}

    /** @param resultado APROVADA, REJEITADA, TEXTO_MANTIDO ou TEXTO_SUPRIMIDO; null se a Câmara não informa. */
    public record Votacao(String id, LocalDate data, String orgao, String descricao, Comum.ProposicaoRef proposicao,
                          Boolean aprovada, String resultado, Placar placar, boolean nominal) {}

    public record Orientacao(String bancada, String orientacao) {}

    /** @param coesao Índice de Rice (0 = dividida ao meio, 1 = unânime); null sem votos Sim/Não. */
    public record PartidoNaVotacao(String partido, int sim, int nao, int abstencao, int obstrucao, String orientacao,
                                   Double coesao) {}

    public record VotoIndividual(Comum.DeputadoRef deputado, String voto) {}

    public record VotacaoDetalhe(String id, LocalDate data, LocalDateTime registro, Comum.OrgaoRef orgao,
                                 Integer eventoId, String descricao, Boolean aprovada, String resultado,
                                 Placar placar, boolean nominal,
                                 Comum.ProposicaoRef proposicao, List<Comum.ProposicaoRef> proposicoesAfetadas,
                                 List<Orientacao> orientacoes, List<PartidoNaVotacao> partidos,
                                 List<VotoIndividual> votos, List<VotoIndividual> dissidentes) {}

    // ---------------------------------------------------------------- proposições

    /** @param diasSemMovimentacao Desde a última tramitação. */
    public record Proposicao(int id, String titulo, String tipo, String ementa, LocalDateTime apresentacao,
                             String situacao, String orgaoAtual, LocalDateTime ultimaTramitacao,
                             Long diasSemMovimentacao, String primeiroAutor) {}

    public record Autor(String nome, Integer deputadoId, String tipo, boolean proponente) {}

    public record Tramitacao(int sequencia, LocalDateTime dataHora, String orgao, String tipo, String situacao,
                             String despacho) {}

    public record ProposicaoDetalhe(int id, String titulo, String siglaTipo, String tipo, int numero, int ano,
                                    String ementa, List<String> palavrasChave, LocalDateTime apresentacao,
                                    String situacao, Comum.OrgaoRef orgaoAtual, Comum.DeputadoRef relator,
                                    String regime, String despacho, LocalDateTime ultimaTramitacao,
                                    Long diasSemMovimentacao, String urlInteiroTeor, Comum.ProposicaoRef principal,
                                    int apensadas, List<Autor> autores, List<String> temas,
                                    List<Tramitacao> tramitacoes, List<Comum.VotacaoRef> votacoes) {}

    // ---------------------------------------------------------------- partidos

    /**
     * @param coesaoMedia        Média do índice de Rice nas votações nominais do Plenário (0 a 1).
     * @param alinhamentoGoverno Orientações iguais às do Governo ÷ votações em que ambos orientaram Sim/Não.
     */
    public record Partido(int id, String sigla, String nome, int bancada, Double coesaoMedia,
                          Comum.Indicador alinhamentoGoverno, BigDecimal gastoTotal, BigDecimal gastoMedioPorDeputado) {}

    public record Membro(Comum.DeputadoRef deputado, String situacao) {}

    public record Migracao(Comum.DeputadoRef deputado, String outroPartido, LocalDate data) {}

    public record BancadaMes(LocalDate mes, int deputados) {}

    public record PartidoDetalhe(Partido partido, Integer numeroEleitoral, String urlLogo, int legislatura,
                                 List<Membro> membros, List<Migracao> entradas, List<Migracao> saidas,
                                 List<BancadaMes> bancadaNoTempo) {}

    // ---------------------------------------------------------------- órgãos e agenda

    public record Orgao(int id, String sigla, String nome, String tipo, String situacao, int membrosAtuais) {}

    public record MembroOrgao(Comum.DeputadoRef deputado, String cargo, LocalDate desde) {}

    public record ProposicaoParada(Comum.ProposicaoRef proposicao, LocalDateTime desde, long dias) {}

    public record OrgaoDetalhe(int id, String sigla, String nome, String apelido, String tipo, String situacao,
                               String casa, String sala, int ano, List<MembroOrgao> membros, int reunioesRealizadas,
                               int reunioesCanceladas, Double presencaMedia, int proposicoesAguardando,
                               List<ProposicaoParada> maisTempoParadas) {}

    public record Evento(int id, LocalDateTime inicio, LocalDateTime fim, String tipo, String situacao,
                         String descricao, String local, List<String> orgaos, String urlPauta) {}

    // ---------------------------------------------------------------- frentes

    public record Frente(int id, String titulo, int legislatura, String coordenador, int membros) {}

    public record MembroFrente(Comum.DeputadoRef deputado, String cargo) {}

    public record ContagemPartido(String partido, int membros) {}

    public record FrenteDetalhe(int id, String titulo, int legislatura, LocalDate criacao, String telefone,
                                String situacao, String urlDocumento, Comum.DeputadoRef coordenador,
                                List<MembroFrente> membros, List<ContagemPartido> porPartido) {}

    // ---------------------------------------------------------------- análises

    /** @param grupos Grupo do deputado em cada agrupamento, na ordem de {@code agrupamentos}. */
    public record Ponto(Comum.DeputadoRef deputado, double x, double y, int votacoes, List<Integer> grupos) {}

    /**
     * @param varianciaExplicada Quanto das diferenças de voto o plano consegue mostrar (0 a 1).
     * @param varianciaX         Parte dela mostrada pelo eixo x; {@code varianciaY}, pelo eixo y.
     * @param silhuetas          Silhueta média de cada número de grupos testado (−1 a 1).
     * @param kSugerido          Número de grupos com maior silhueta entre os agrupamentos devolvidos.
     */
    public record MapaProximidade(int legislatura, int votacoes, int deputados, double varianciaExplicada,
                                  double varianciaX, double varianciaY, List<Ponto> pontos,
                                  List<Agrupamento> agrupamentos, List<Silhueta> silhuetas, int kSugerido,
                                  List<ConcordanciaPartido> partidos) {}

    public record Agrupamento(int k, double silhueta, List<Grupo> grupos) {}

    /**
     * @param concordancia Concordância média dos membros deste grupo com os de cada grupo, na ordem dos grupos;
     *                     a posição do próprio grupo é a concordância interna (null se não houver pares).
     */
    public record Grupo(int indice, int deputados, Comum.DeputadoRef medoide, List<Double> concordancia) {}

    public record Silhueta(int k, double valor) {}

    public record ConcordanciaPartido(String partido, int deputados, Double concordanciaInterna) {}

    /**
     * @param jaccard  Membros em comum ÷ membros das duas frentes juntas (0 a 1).
     * @param membrosA Tamanho da frente A; {@code membrosB}, da frente B.
     */
    public record Sobreposicao(Comum.FrenteRef frenteA, Comum.FrenteRef frenteB, double jaccard, int membrosEmComum,
                               int membrosA, int membrosB) {}

    /**
     * Laboratório de outliers da cota.
     *
     * @param avaliados  Lançamentos das categorias com amostra suficiente (30 ou mais).
     * @param histograma Faixas em escala logarítmica da categoria escolhida; vazio sem categoria.
     */
    public record LaboratorioOutliers(int ano, CriterioOutliers criterio, Integer categoria, int lancamentos, int avaliados,
                                      int acima, BigDecimal valorAcima, List<CategoriaOutliers> categorias,
                                      List<FaixaHistograma> histograma) {}

    public record CriterioOutliers(String metodo, double parametro, String escala) {}

    /**
     * @param limite     Valor a partir do qual (exclusive) o lançamento é incomum na categoria; null se não avaliada.
     * @param observacao AMOSTRA_PEQUENA (menos de 30 lançamentos, não avaliada) ou MAD_ZERO_USOU_P90.
     */
    public record CategoriaOutliers(int id, String nome, int lancamentos, BigDecimal minimo, BigDecimal q1,
                                    BigDecimal mediana, BigDecimal q3, BigDecimal maximo, BigDecimal mad,
                                    BigDecimal limite, int acima, BigDecimal valorAcima, String observacao) {}

    public record FaixaHistograma(BigDecimal inicio, BigDecimal fim, int total, int acima) {}

    /** @param vezesLimite Valor ÷ limite da categoria; {@code vezesMediana}, valor ÷ mediana. */
    public record LancamentoIncomum(Comum.DeputadoRef deputado, int categoriaId, String categoria, Integer fornecedorId,
                                    String fornecedor, String cnpjCpf, LocalDate data, String numDocumento,
                                    BigDecimal valor, BigDecimal limite, BigDecimal mediana, double vezesLimite,
                                    double vezesMediana, String urlDocumento) {}

    public record Gargalo(Comum.OrgaoRef orgao, int passagens, double medianaDias, double p90Dias, int paradasAgora) {}

    // ---------------------------------------------------------------- referências e situação

    public record Legislatura(int id, LocalDate inicio, LocalDate fim) {}

    public record Referencias(List<Legislatura> legislaturas, int legislaturaAtual, List<Comum.Item> ufs,
                              List<Comum.Item> partidos, List<Comum.Item> temas, List<Comum.Item> categoriasDespesa,
                              List<Comum.Item> tiposProposicao, List<Comum.Item> situacoesProposicao,
                              List<Comum.Item> tiposEvento, List<Comum.Item> comissoes) {}

    public record Busca(String texto, List<Comum.Item> deputados, List<Comum.Item> proposicoes,
                        List<Comum.Item> partidos, List<Comum.Item> orgaos, List<Comum.Item> frentes,
                        List<Comum.Item> fornecedores) {}

    /**
     * @param cargaId Identificador da carga no NexoPúblico.
     * @param origem  URL do arquivo da Câmara que foi carregado (ou da API).
     * @param sha256  SHA-256 do arquivo carregado, para conferir uma cópia; null nas cargas pela API.
     */
    public record UltimaCarga(String recurso, Integer ano, OffsetDateTime concluidaEm, Integer linhas, int cargaId,
                              String origem, String sha256) {}

    public record Totais(long deputados, long proposicoes, long votacoes, long votos, long despesas, long eventos) {}

    /** @param datas Dados mais recentes da base: referência dos períodos padrão das consultas. */
    public record SituacaoDados(List<UltimaCarga> cargas, Totais totais, DatasDaBase datas) {}

    public record DatasDaBase(LocalDate ultimaVotacao, LocalDate ultimoEvento, Integer anoDespesas, Integer anoTramitacoes) {}

    /**
     * @param visitas Navegadores distintos por dia; num período maior, a soma dos dias.
     * @param paginas Páginas servidas pelo servidor do site.
     */
    public record PeriodoVisitas(LocalDate inicio, long visitas, long paginas) {}

    /**
     * @param desde   Primeiro dia com contagem.
     * @param origens Origem das visitas e acessos a arquivos dos últimos 30 dias.
     */
    /** @param total Null com menos de 5 contas: nada é publicado. */
    public record Publico(Long total, List<GrupoPublico> porUf, List<GrupoPublico> porFaixa, List<GrupoPublico> porPerfil,
                          List<UsoPublico> uso) {}

    /**
     * Contas que usam uma funcionalidade, com os mesmos recortes e o mesmo limiar.
     *
     * @param acao   ALERTAS (recebem alertas por e-mail), RELATORIOS (têm relatório com IA salvo) ou CHAVES (têm chave de
     *               API ativa).
     * @param contas Null com menos contas que o limiar: nada é publicado.
     */
    public record UsoPublico(String acao, Long contas, List<GrupoPublico> porUf, List<GrupoPublico> porFaixa, List<GrupoPublico> porPerfil) {}

    public record GrupoPublico(String grupo, long contas) {}

    public record Visitas(PeriodoVisitas hoje, PeriodoVisitas semana, PeriodoVisitas mes, PeriodoVisitas ano,
                          PeriodoVisitas total, LocalDate desde, OrigensVisitas origens) {}

    /**
     * @param minimoPorOrigem Origens com menos visitas no período aparecem somadas em "*" (outras).
     * @param visitas         Por tipo ('pagina' ou 'incorporado') e origem (host do Referer da primeira página
     *                        do dia; "" = direta ou desconhecida; "*" = outras).
     * @param arquivos        Requisições por tipo ('imagem', 'sitemap', 'feed', 'download') e detalhe.
     */
    public record OrigensVisitas(LocalDate inicio, LocalDate fim, int minimoPorOrigem, List<OrigemVisita> visitas,
                                 List<AcessoArquivo> arquivos) {}

    public record OrigemVisita(String tipo, String origem, long visitas) {}

    public record AcessoArquivo(String tipo, String detalhe, long requisicoes) {}

    /**
     * @param dadosAtualizadosEm Última carga concluída: até quando vão os dados exibidos.
     * @param recusas            Arquivos cuja última carga foi recusada; os dados deles param em {@code ultimaBoaEm}.
     * @param avisos             Arquivos cuja última carga registrou mudança de cabeçalho, sem impedir a carga.
     */
    public record SituacaoFonte(EstadoAlvo api, EstadoAlvo arquivos, OffsetDateTime dadosAtualizadosEm,
                                List<Pendencia> recusas, List<Pendencia> avisos) {}

    /**
     * @param estado      ONLINE, LENTA, INSTAVEL, FORA ou SEM_DADOS (nenhuma verificação recente).
     * @param desde       Início da situação atual.
     * @param respondeuEm Última resposta no formato esperado.
     * @param publicadoEm Quando a Câmara publicou os arquivos em massa pela última vez (só em {@code arquivos}).
     */
    public record EstadoAlvo(String estado, OffsetDateTime desde, OffsetDateTime verificadoEm, Integer latenciaMs,
                             String detalhe, OffsetDateTime respondeuEm, OffsetDateTime publicadoEm) {}

    /** @param motivo FORMATO ou SANIDADE nas recusas; null nos avisos. */
    public record Pendencia(String recurso, Integer ano, OffsetDateTime quando, String motivo, String mensagem,
                            OffsetDateTime ultimaBoaEm) {}

    public record Carga(int id, String fonte, String recurso, String origem, String status, OffsetDateTime iniciadaEm,
                        OffsetDateTime concluidaEm, Integer linhasLidas, Integer linhasGravadas, String erro) {}
}
