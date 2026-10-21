package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.VisitasResultadoDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.ConsultarOrigensUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.ConsultarVisitasUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RegistrarAcessoArquivoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RegistrarVisitaUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Contagem de visitas e de acessos a arquivos: registro pelo servidor do site e leitura das contagens. */
@Service
public class VisitasService {

    private final RegistrarVisitaUsecase registrar;
    private final RegistrarAcessoArquivoUsecase registrarAcesso;
    private final ConsultarVisitasUsecase consultar;
    private final ConsultarOrigensUsecase origens;

    public VisitasService(RegistrarVisitaUsecase registrar, RegistrarAcessoArquivoUsecase registrarAcesso,
                          ConsultarVisitasUsecase consultar, ConsultarOrigensUsecase origens) {
        this.registrar = registrar;
        this.registrarAcesso = registrarAcesso;
        this.consultar = consultar;
        this.origens = origens;
    }

    @Transactional(timeout = 5)
    public RegistrarVisitaUsecase.Situacao registrar(RegistrarVisitaUsecase.Pedido pedido) {
        return registrar.executar(pedido);
    }

    @Transactional(timeout = 5)
    public boolean registrarAcesso(RegistrarAcessoArquivoUsecase.Pedido pedido) {
        return registrarAcesso.executar(pedido);
    }

    @Transactional(readOnly = true, timeout = 5)
    public VisitasResultadoDTO consultar(LocalDate hoje) {
        return new VisitasResultadoDTO(consultar.executar(hoje), origens.executar(hoje));
    }
}
