package br.com.impactar.notification;

/**
 * Tipos de e-mail da fila, com a prioridade de cada um (1 = mais urgente).
 *
 * generated = true: o conteúdo é montado na hora do envio por um {@link EmailContentProvider}
 * (PDF do certificado; senha provisória e link de confirmação, nunca guardados na fila).
 */
public enum EmailKind {

    /** Link de "esqueci minha senha" (válido por 10 min): usa a cota reservada. */
    PASSWORD_RESET(1, false),
    /** Confirmação do cadastro por convite: o link é gerado no envio. */
    SIGNUP_CONFIRMATION(1, true),
    /** Cadastro por convite com e-mail que já tem conta. */
    SIGNUP_EXISTING_ACCOUNT(1, false),
    /** Certificado em PDF enviado pelo aluno. */
    CERTIFICATE(2, true),
    /** "Reenviar acesso" do admin: nova senha provisória. */
    CREDENTIALS_RESET(2, true),
    /** Boas-vindas com senha provisória (carga em massa). */
    CREDENTIALS_WELCOME(5, true);

    private final int priority;
    private final boolean generated;

    EmailKind(int priority, boolean generated) {
        this.priority = priority;
        this.generated = generated;
    }

    public int priority() {
        return priority;
    }

    public boolean generated() {
        return generated;
    }
}
