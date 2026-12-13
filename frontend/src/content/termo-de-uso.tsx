/**
 * Termo de uso e privacidade (S2-04).
 *
 * ⚠️ TEXTO PROVISÓRIO, pendente de validação do jurídico. Usar só em homologação.
 *
 * Para publicar uma nova versão do termo:
 * 1. Altere o texto abaixo e a TERMS_VERSION (formato AAAA-MM).
 * 2. Use o mesmo valor na variável TERMS_VERSION do back-end (Render).
 * 3. Publique front e back juntos. Todos os usuários aceitam de novo no próximo acesso.
 */
export const TERMS_VERSION = "2026-12";
export const TERMS_UPDATED_AT = "14/12/2026";

export function TermsContent() {
  return (
    <div className="space-y-6 text-sm leading-relaxed text-foreground [&_h2]:text-base [&_h2]:font-semibold [&_li]:ml-5 [&_li]:list-disc [&_p]:text-muted-foreground [&_ul]:space-y-1 [&_ul]:text-muted-foreground">
      <section className="space-y-2">
        <h2>1. Sobre a plataforma</h2>
        <p>
          A impactar é uma plataforma de formação continuada destinada a professores da rede estadual de
          ensino de São Paulo. As contas são criadas pela administração da plataforma e são pessoais e
          intransferíveis.
        </p>
      </section>

      <section className="space-y-2">
        <h2>2. Dados pessoais tratados</h2>
        <ul>
          <li>Identificação: nome, e-mail e ID funcional.</li>
          <li>Vínculo: diretoria de ensino e escola.</li>
          <li>Uso da plataforma: cursos e trilhas, progresso nas aulas, anotações e certificados emitidos.</li>
          <li>Segurança: data e hora de acesso e identificação do navegador.</li>
        </ul>
        <p>Não coletamos CPF nem dados pessoais sensíveis.</p>
      </section>

      <section className="space-y-2">
        <h2>3. Finalidades</h2>
        <ul>
          <li>Permitir o acesso aos cursos e registrar o progresso de cada professor.</li>
          <li>Emitir e validar certificados de conclusão.</li>
          <li>Enviar comunicações sobre a conta, como acesso inicial e redefinição de senha.</li>
          <li>Acompanhar a formação da rede pela administração, de forma individual ou agregada.</li>
          <li>Garantir a segurança da plataforma e prevenir acessos indevidos.</li>
        </ul>
      </section>

      <section className="space-y-2">
        <h2>4. Compartilhamento</h2>
        <p>
          Os dados são acessados pela administração da plataforma e por prestadores de serviço necessários
          ao funcionamento (hospedagem, envio de e-mails e monitoramento de erros). Alguns desses prestadores
          podem armazenar dados fora do Brasil, com as garantias previstas na LGPD. Os dados não são vendidos
          nem usados para publicidade.
        </p>
        <p>
          O código de validação do certificado permite que terceiros confirmem sua autenticidade, exibindo o
          nome do professor, o curso e a data de conclusão.
        </p>
      </section>

      <section className="space-y-2">
        <h2>5. Seus direitos</h2>
        <p>
          Nos termos da Lei nº 13.709/2018 (LGPD), você pode solicitar confirmação, acesso, correção,
          anonimização ou eliminação dos seus dados, além de informações sobre o compartilhamento. Os pedidos
          devem ser feitos ao encarregado pelo tratamento de dados: <strong>[contato a definir]</strong>.
        </p>
      </section>

      <section className="space-y-2">
        <h2>6. Responsabilidades do usuário</h2>
        <ul>
          <li>Manter a senha em sigilo e não compartilhar a conta.</li>
          <li>Usar os materiais dos cursos apenas para fins de formação.</li>
          <li>Não inserir dados pessoais de terceiros, como de alunos, nas anotações.</li>
        </ul>
      </section>

      <section className="space-y-2">
        <h2>7. Guarda e alterações</h2>
        <p>
          Os dados são mantidos enquanto a conta estiver ativa e pelo prazo exigido pela legislação aplicável.
          Este termo pode ser atualizado. Nesse caso, um novo aceite será solicitado no próximo acesso.
        </p>
      </section>
    </div>
  );
}
