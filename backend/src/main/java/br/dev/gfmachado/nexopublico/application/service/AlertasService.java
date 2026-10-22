package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.DefinirFrequenciaUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.DeixarDeSeguirUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.DescadastrarUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.EnviarAlertasUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.ListarSeguimentosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.SeguirUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Alertas por e-mail (docs/spec-contas-ia-infra.md, C2). */
@Service
@Transactional(timeout = 10)
public class AlertasService {

    private final SeguirUsecase seguir;
    private final DeixarDeSeguirUsecase deixarDeSeguir;
    private final ListarSeguimentosUsecase listar;
    private final DefinirFrequenciaUsecase frequencia;
    private final DescadastrarUsecase descadastrar;
    private final EnviarAlertasUsecase enviar;

    public AlertasService(SeguirUsecase seguir, DeixarDeSeguirUsecase deixarDeSeguir, ListarSeguimentosUsecase listar,
                          DefinirFrequenciaUsecase frequencia, DescadastrarUsecase descadastrar, EnviarAlertasUsecase enviar) {
        this.seguir = seguir;
        this.deixarDeSeguir = deixarDeSeguir;
        this.listar = listar;
        this.frequencia = frequencia;
        this.descadastrar = descadastrar;
        this.enviar = enviar;
    }

    public void seguir(SeguirUsecase.Pedido p) { seguir.executar(p); }

    public void deixarDeSeguir(DeixarDeSeguirUsecase.Pedido p) { deixarDeSeguir.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public ListarSeguimentosUsecase.Seguindo seguimentos(long usuarioId) { return listar.executar(usuarioId); }

    public void definirFrequencia(DefinirFrequenciaUsecase.Pedido p) { frequencia.executar(p); }

    public void descadastrar(DescadastrarUsecase.Pedido p) { descadastrar.executar(p); }

    /** Sem transação: cada envio é definitivo, e as marcas de cada conta são gravadas logo depois dele. */
    @Transactional(propagation = Propagation.NEVER)
    public EnviarAlertasUsecase.Resumo enviar(LocalDate hoje) { return enviar.executar(hoje); }
}
