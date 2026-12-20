/**
 * Política de privacidade (S5-02).
 *
 * ⚠️ TEXTO PROVISÓRIO, pendente da redação final do jurídico. O fluxo de exclusão (efetivação pelo admin)
 * e a manutenção dos certificados já foram aceitos (D8 do sprint-5.md).
 * Mudar este texto não exige novo aceite: o aceite é do termo de uso (content/termo-de-uso.tsx).
 */
export const PRIVACY_UPDATED_AT = "19/12/2026";

export function PrivacyContent() {
  return (
    <div className="space-y-6 text-sm leading-relaxed text-foreground [&_h2]:text-base [&_h2]:font-semibold [&_li]:ml-5 [&_li]:list-disc [&_p]:text-muted-foreground [&_ul]:space-y-1 [&_ul]:text-muted-foreground">
      <section className="space-y-2">
        <h2>1. Quais dados tratamos</h2>
        <p>
          Os dados e as finalidades estão descritos no termo de uso: identificação (nome, e-mail e ID funcional),
          vínculo (diretoria e escola), uso da plataforma (cursos, progresso, anotações, avaliações e
          certificados) e segurança (acessos).
        </p>
      </section>

      <section className="space-y-2">
        <h2>2. Acesso aos seus dados</h2>
        <p>
          Em <strong>Meu perfil → Meus dados</strong>, você baixa a qualquer momento um arquivo com todos os
          dados que a plataforma guarda sobre você.
        </p>
      </section>

      <section className="space-y-2">
        <h2>3. Exclusão dos seus dados</h2>
        <ul>
          <li>Só você pode pedir a exclusão dos seus dados, em Meu perfil. Enquanto o pedido estiver aberto, você pode cancelá-lo.</li>
          <li>A administração efetiva o pedido. Ela não pode excluir os dados de ninguém sem um pedido do titular.</li>
          <li>
            Na exclusão, seu nome, e-mail, ID funcional e escola são removidos, suas anotações e avisos são
            apagados e a conta deixa de funcionar. Não é possível desfazer.
          </li>
          <li>
            O progresso e as avaliações continuam registrados sem identificar você, apenas para estatísticas da
            formação.
          </li>
          <li>
            <strong>Os certificados já emitidos são mantidos</strong>, com o nome impresso, e continuam
            validáveis pelo código, para que a sua formação continue comprovável.
          </li>
        </ul>
      </section>

      <section className="space-y-2">
        <h2>4. Registro de ações administrativas</h2>
        <p>
          As ações de administradores e instrutores ficam registradas por 12 meses, para segurança. Esse
          registro guarda apenas identificadores, sem nome ou e-mail.
        </p>
      </section>

      <section className="space-y-2">
        <h2>5. Contato</h2>
        <p>
          Dúvidas sobre os seus dados: encarregado pelo tratamento de dados, <strong>[contato a definir]</strong>.
        </p>
      </section>
    </div>
  );
}
