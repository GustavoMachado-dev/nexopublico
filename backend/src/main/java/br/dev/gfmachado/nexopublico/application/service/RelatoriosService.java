package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.AbrirRelatorioUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.ExcluirRelatorioUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.ListarRelatoriosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.SalvarRelatorioUsecase;
import br.dev.gfmachado.nexopublico.core.model.Relatorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Relatórios com IA salvos na conta (docs/spec-contas-ia-infra.md, C4). */
@Service
@Transactional(timeout = 10)
public class RelatoriosService {

    private final SalvarRelatorioUsecase salvar;
    private final ListarRelatoriosUsecase listar;
    private final AbrirRelatorioUsecase abrir;
    private final ExcluirRelatorioUsecase excluir;

    public RelatoriosService(SalvarRelatorioUsecase salvar, ListarRelatoriosUsecase listar, AbrirRelatorioUsecase abrir,
                             ExcluirRelatorioUsecase excluir) {
        this.salvar = salvar;
        this.listar = listar;
        this.abrir = abrir;
        this.excluir = excluir;
    }

    public long salvar(SalvarRelatorioUsecase.Pedido p) { return salvar.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public List<Relatorio.Resumo> listar(long usuarioId) { return listar.executar(usuarioId); }

    @Transactional(readOnly = true, timeout = 10)
    public Relatorio abrir(AbrirRelatorioUsecase.Pedido p) { return abrir.executar(p); }

    public void excluir(ExcluirRelatorioUsecase.Pedido p) { excluir.executar(p); }
}
