package br.dev.gfmachado.nexopublico.presentation.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Query params das consultas públicas. Todos opcionais; os padrões são aplicados nos mappers.
 * Paginação: pagina ≥ 1 (padrão 1), itens de 1 a 50 (padrão 20).
 */
public final class ConsultasRequest {

    private ConsultasRequest() {}

    /**
     * @param partido     Sigla do partido atual.
     * @param emExercicio Só deputados em exercício.
     * @param ordenarPor  nome, gasto, presenca, fidelidade, alinhamentoGoverno ou proposicoes.
     * @param ordem       asc ou desc (padrão: asc para nome, desc para métricas).
     */
    public record Deputados(
            @Min(1) @Max(99) Integer legislatura,
            @Size(max = 80) String nome,
            @Size(max = 20) String partido,
            @Pattern(regexp = "[A-Za-z]{2}") String uf,
            @Pattern(regexp = "[MFmf]") String sexo,
            Boolean emExercicio,
            @Pattern(regexp = "nome|gasto|presenca|fidelidade|alinhamentoGoverno|proposicoes") String ordenarPor,
            @Pattern(regexp = "asc|desc") String ordem,
            @Min(1) Integer pagina,
            @Min(1) @Max(50) Integer itens) {}

    /** @param divergencias Só votos diferentes da orientação Sim/Não do partido. */
    public record VotosDeputado(@Min(2000) @Max(2100) Integer ano, Boolean divergencias,
                                @Min(1) Integer pagina, @Min(1) @Max(50) Integer itens) {}

    /** @param tipo Sigla do tipo (PL, PEC...). */
    public record ProposicoesDeputado(@Size(max = 10) String tipo, Boolean proponente,
                                      @Min(1) Integer pagina, @Min(1) @Max(50) Integer itens) {}

    public record Gastos(@Min(2008) @Max(2100) Integer ano, @Min(1) @Max(12) Integer mes, @Size(max = 20) String partido,
                         @Pattern(regexp = "[A-Za-z]{2}") String uf, @Min(1) Integer categoria) {}

    /** @param busca Nome ou início do CNPJ/CPF. */
    public record Fornecedores(@Min(2008) @Max(2100) Integer ano, @Size(max = 80) String busca, @Min(1) Integer categoria,
                               @Min(1) @Max(2000) Integer pagina, @Min(1) @Max(50) Integer itens) {}

    /**
     * @param dataInicio Padrão: 90 dias antes do fim (1 ano com busca ou proposição).
     * @param dataFim    Padrão: a votação mais recente da base, sem passar de hoje. Intervalo máximo: 1 ano.
     * @param orgao      Sigla do órgão (ex.: PLEN).
     * @param resultado  aprovada, rejeitada, texto-mantido ou texto-suprimido.
     * @param apertadas  Só nominais decididas por até 10% dos votos.
     * @param proposicao Id da proposição votada.
     */
    public record Votacoes(LocalDate dataInicio, LocalDate dataFim, @Size(max = 30) String orgao,
                           @Pattern(regexp = "aprovada|rejeitada|texto-mantido|texto-suprimido") String resultado, Boolean nominal, Boolean apertadas,
                           @Min(1) Integer proposicao, @Size(max = 80) String busca,
                           @Min(1) Integer pagina, @Min(1) @Max(50) Integer itens) {}

    /**
     * @param q             Texto na ementa e nas palavras-chave (aceita "aspas" e -exclusão).
     * @param tipo          Uma ou mais siglas (tipo=PL&tipo=PEC). Sem tipo: só os que podem virar lei
     *                      (PL, PLP, PEC, MPV, PDL); documentos acessórios (REQ, PRL, EMC...) exigem tipo explícito.
     * @param autor         Id do deputado autor.
     * @param partidoAutor  Sigla do partido de um deputado autor na data da apresentação.
     * @param tema          Código do tema (ver /api/referencias).
     * @param situacao      Código da situação (ver /api/referencias).
     * @param orgao         Id do órgão onde está agora.
     * @param paradaHaDias  Sem movimentação há pelo menos N dias.
     * @param ordenarPor    relevancia (padrão com q), apresentacao (padrão sem q) ou ultimaTramitacao.
     */
    public record Proposicoes(@Size(max = 200) String q, @Size(max = 10) List<@Size(max = 10) String> tipo,
                              @Min(1900) @Max(2100) Integer ano, @Min(1) Integer numero, @Min(1) Integer autor,
                              @Size(max = 20) String partidoAutor, @Min(1) Integer tema, @Min(1) Integer situacao,
                              @Min(1) Integer orgao, @Min(1) @Max(20000) Integer paradaHaDias,
                              LocalDate apresentacaoInicio, LocalDate apresentacaoFim,
                              @Pattern(regexp = "relevancia|apresentacao|ultimaTramitacao") String ordenarPor,
                              @Min(1) Integer pagina, @Min(1) @Max(50) Integer itens) {}

    /** @param ativos Padrão: true (órgãos em funcionamento e com membros). */
    public record Orgaos(@Size(max = 80) String busca, @Min(1) Integer tipo, Boolean ativos,
                         @Min(1) Integer pagina, @Min(1) @Max(50) Integer itens) {}

    /**
     * @param dataInicio Padrão: hoje; sem eventos de hoje em diante na base, a segunda-feira da semana do último evento.
     * @param dataFim    Padrão: 7 dias depois do início. Intervalo máximo: 1 ano.
     */
    public record Eventos(LocalDate dataInicio, LocalDate dataFim, @Size(max = 30) String orgao, @Size(max = 60) String tipo,
                          @Size(max = 40) String situacao, @Min(1) Integer pagina, @Min(1) @Max(50) Integer itens) {}

    public record Frentes(@Min(1) @Max(99) Integer legislatura, @Size(max = 80) String busca,
                          @Min(1) Integer pagina, @Min(1) @Max(50) Integer itens) {}
}
