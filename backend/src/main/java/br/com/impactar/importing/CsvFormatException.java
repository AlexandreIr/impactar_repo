package br.com.impactar.importing;

/** Arquivo inteiro rejeitado (codificação, cabeçalho, tamanho). Mensagem exibível ao admin. */
public class CsvFormatException extends RuntimeException {

    public CsvFormatException(String message) {
        super(message);
    }
}
