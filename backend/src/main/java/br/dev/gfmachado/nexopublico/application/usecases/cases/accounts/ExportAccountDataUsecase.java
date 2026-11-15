package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Todos os dados pessoais da conta (LGPD, portabilidade): o cadastro e as sessões abertas. */
@Component
public class ExportAccountDataUsecase implements Usecase<Long, ExportAccountDataUsecase.Data> {

    public record Data(User usuario, List<ListSessionsUsecase.Session> sessoes) {}

    private final UserPort usuarios;
    private final ListSessionsUsecase sessoes;

    public ExportAccountDataUsecase(UserPort usuarios, ListSessionsUsecase sessoes) {
        this.usuarios = usuarios;
        this.sessoes = sessoes;
    }

    @Override
    public Data executar(Long usuarioId) {
        User u = usuarios.porId(usuarioId).orElseThrow(InvalidCredentialsException::new).usuario();
        return new Data(u, sessoes.executar(new ListSessionsUsecase.Input(usuarioId, null)));
    }
}
