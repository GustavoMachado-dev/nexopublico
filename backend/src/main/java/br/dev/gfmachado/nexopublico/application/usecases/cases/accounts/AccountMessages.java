package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Button;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Code;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Paragraph;

import java.util.List;

/**
 * Texts of the account e-mails, in blocks (plain text and HTML, EmailTemplate): no tracking, with the reason for the
 * e-mail and what to do if the person did not ask for anything. The code goes in the subject and in the body, so it
 * shows up in the phone notification.
 */
final class AccountMessages {

    private static final List<Message.ParliamentaryBloc> FOOTER = List.of(
            new Paragraph("NexoPúblico: dados abertos da Câmara dos Deputados."),
            new Paragraph("Este e-mail foi enviado porque alguém usou este endereço no site. Se não foi você, ignore-o: nada muda na sua conta sem o código."));

    private AccountMessages() {}

    private static Message message(String subject, Message.ParliamentaryBloc... blocks) {
        return new Message(subject, List.of(blocks), FOOTER);
    }

    static Message registrationCode(String code) {
        return message("Seu código do NexoPúblico: " + code,
                new Paragraph("Use este código para confirmar o cadastro no NexoPúblico:"),
                new Code(code),
                new Paragraph("Ele vale por 10 minutos e pode ser usado uma vez."));
    }

    static Message registrationAlreadyExists(String siteUrl) {
        return message("Tentativa de cadastro com seu e-mail",
                new Paragraph("Alguém tentou criar uma conta no NexoPúblico com este e-mail, que já tem uma conta."),
                new Paragraph("Se foi você, entre na conta ou crie uma senha nova."),
                new Button("Entrar", siteUrl + "/entrar"),
                new Message.Link("Recuperar a senha", siteUrl + "/recuperar-senha"));
    }

    static Message recoveryCode(String code) {
        return message("Código para trocar sua senha: " + code,
                new Paragraph("Use este código para criar uma senha nova no NexoPúblico:"),
                new Code(code),
                new Paragraph("Ele vale por 10 minutos. Depois da troca, todas as sessões abertas são encerradas."));
    }

    static Message emailChangeCode(String code) {
        return message("Código para confirmar seu novo e-mail: " + code,
                new Paragraph("Use este código para passar a usar este endereço na sua conta do NexoPúblico:"),
                new Code(code),
                new Paragraph("Ele vale por 10 minutos."));
    }

    static Message changedEmail(String newValue, String contact) {
        return message("O e-mail da sua conta foi trocado",
                new Paragraph("O e-mail da sua conta no NexoPúblico passou a ser " + newValue + ". Este endereço deixou de receber os e-mails da conta."),
                new Paragraph("Caso não reconheça esta alteração, escreva para " + contact + "."));
    }

    static Message emailInUse() {
        return message("Tentativa de usar seu e-mail em outra conta",
                new Paragraph("Alguém tentou trocar o e-mail de outra conta do NexoPúblico para este endereço, que já tem uma conta. Nada foi alterado."));
    }

    static Message deletionCode(String code) {
        return message("Código para excluir sua conta: " + code,
                new Paragraph("Use este código para excluir sua conta do NexoPúblico:"),
                new Code(code),
                new Paragraph("Ele vale por 10 minutos. A exclusão apaga o e-mail, o perfil, a senha e as sessões na hora e não pode ser desfeita."));
    }

    static Message inactivityNotice(String siteUrl) {
        return message("Sua conta do NexoPúblico será excluída em 30 dias",
                new Paragraph("Sua conta no NexoPúblico não é usada há 12 meses. Para guardar o mínimo de dados pessoais, contas sem uso são excluídas: esta será apagada em 30 dias."),
                new Paragraph("Para manter a conta, basta entrar até lá."),
                new Button("Entrar na conta", siteUrl + "/entrar"));
    }
}
