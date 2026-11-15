package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Button;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Code;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Paragraph;

import java.util.List;

/**
 * Textos dos e-mails das contas, em blocos (texto simples e HTML, EmailTemplate): sem rastreamento, com o motivo do
 * envio e o que fazer se a pessoa não pediu nada. O código vai no assunto e no corpo, para aparecer na notificação do
 * celular.
 */
final class AccountMessages {

    private static final List<Message.ParliamentaryBloc> RODAPE = List.of(
            new Paragraph("NexoPúblico: dados abertos da Câmara dos Deputados."),
            new Paragraph("Este e-mail foi enviado porque alguém usou este endereço no site. Se não foi você, ignore-o: nada muda na sua conta sem o código."));

    private AccountMessages() {}

    private static Message mensagem(String subject, Message.ParliamentaryBloc... blocks) {
        return new Message(subject, List.of(blocks), RODAPE);
    }

    static Message registrationCode(String codigo) {
        return mensagem("Seu código do NexoPúblico: " + codigo,
                new Paragraph("Use este código para confirmar o cadastro no NexoPúblico:"),
                new Code(codigo),
                new Paragraph("Ele vale por 10 minutos e pode ser usado uma vez."));
    }

    static Message registrationAlreadyExists(String siteUrl) {
        return mensagem("Tentativa de cadastro com seu e-mail",
                new Paragraph("Alguém tentou criar uma conta no NexoPúblico com este e-mail, que já tem uma conta."),
                new Paragraph("Se foi você, entre na conta ou crie uma senha nova."),
                new Button("Entrar", siteUrl + "/entrar"),
                new Message.Link("Recuperar a senha", siteUrl + "/recuperar-senha"));
    }

    static Message recoveryCode(String codigo) {
        return mensagem("Código para trocar sua senha: " + codigo,
                new Paragraph("Use este código para criar uma senha nova no NexoPúblico:"),
                new Code(codigo),
                new Paragraph("Ele vale por 10 minutos. Depois da troca, todas as sessões abertas são encerradas."));
    }

    static Message emailChangeCode(String codigo) {
        return mensagem("Código para confirmar seu novo e-mail: " + codigo,
                new Paragraph("Use este código para passar a usar este endereço na sua conta do NexoPúblico:"),
                new Code(codigo),
                new Paragraph("Ele vale por 10 minutos."));
    }

    static Message changedEmail(String newValue, String contact) {
        return mensagem("O e-mail da sua conta foi trocado",
                new Paragraph("O e-mail da sua conta no NexoPúblico passou a ser " + newValue + ". Este endereço deixou de receber os e-mails da conta."),
                new Paragraph("Caso não reconheça esta alteração, escreva para " + contact + "."));
    }

    static Message emailInUse() {
        return mensagem("Tentativa de usar seu e-mail em outra conta",
                new Paragraph("Alguém tentou trocar o e-mail de outra conta do NexoPúblico para este endereço, que já tem uma conta. Nada foi alterado."));
    }

    static Message deletionCode(String codigo) {
        return mensagem("Código para excluir sua conta: " + codigo,
                new Paragraph("Use este código para excluir sua conta do NexoPúblico:"),
                new Code(codigo),
                new Paragraph("Ele vale por 10 minutos. A exclusão apaga o e-mail, o perfil, a senha e as sessões na hora e não pode ser desfeita."));
    }

    static Message inactivityNotice(String siteUrl) {
        return mensagem("Sua conta do NexoPúblico será excluída em 30 dias",
                new Paragraph("Sua conta no NexoPúblico não é usada há 12 meses. Para guardar o mínimo de dados pessoais, contas sem uso são excluídas: esta será apagada em 30 dias."),
                new Paragraph("Para manter a conta, basta entrar até lá."),
                new Button("Entrar na conta", siteUrl + "/entrar"));
    }
}
