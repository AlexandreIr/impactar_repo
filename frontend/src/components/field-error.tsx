interface FieldErrorProps {
  message?: string;
  /**
   * ID da mensagem. O campo aponta para ele com aria-describedby, para o leitor de tela
   * ler o erro junto com o campo (S5-03, WCAG 3.3.1). Padrão: "<id do campo>-error".
   */
  id?: string;
}

export function FieldError({ message, id }: FieldErrorProps) {
  if (!message) return null;
  return (
    <p id={id} className="text-sm text-destructive">
      {message}
    </p>
  );
}

/** ID da mensagem de erro de um campo (ver FieldError). */
export function errorIdFor(fieldId: string): string {
  return `${fieldId}-error`;
}
