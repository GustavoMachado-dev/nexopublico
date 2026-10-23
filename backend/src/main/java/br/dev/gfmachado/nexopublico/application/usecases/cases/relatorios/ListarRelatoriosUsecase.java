package br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Relatorio;
import br.dev.gfmachado.nexopublico.core.port.conta.RelatorioPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/** Relatórios salvos da conta, do mais recente para o mais antigo, sem o texto. */
@Component
public class ListarRelatoriosUsecase implements Usecase<Long, List<Relatorio.Resumo>> {

    private final RelatorioPorta relatorios;

    public ListarRelatoriosUsecase(RelatorioPorta relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public List<Relatorio.Resumo> executar(Long usuarioId) {
        return relatorios.listar(usuarioId);
    }
}
