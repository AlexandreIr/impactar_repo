package br.com.impactar.certificate;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.Normalizer;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Gera o PDF do certificado (A4 paisagem) com OpenPDF, na identidade Impactar (S2-01).
 *
 * Fundo branco (sem o ocre do login: economiza tinta e fica legível impresso), traço laranja no rodapé,
 * QR code vetorial com o link de validação e linha de assinatura quando o curso/trilha tem signatário.
 * Fontes padrão do PDF (Helvetica): não depende de fontes do sistema, funciona no container Alpine.
 * Gerado sob demanda a partir do snapshot: nenhum arquivo é armazenado.
 */
@Component
public class CertificatePdfRenderer {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"));

    // Paleta da marca (sprint-2.md, S2-01)
    private static final Color PETROL = new Color(0x00, 0x49, 0x64);
    private static final Color SKY = new Color(0x4E, 0x9C, 0xC1);
    private static final Color ORANGE = new Color(0xF7, 0x94, 0x1D);
    private static final Color INK = new Color(0x1D, 0x1E, 0x20);
    private static final Color MUTED = new Color(0x5B, 0x66, 0x70);

    private static final float MARGIN = 56;
    private static final float QR_SIZE = 64;
    private static final float FOOTER_STROKE_Y = 84;
    private static final float SIGNATURE_LINE_Y = 152;
    private static final float SIGNATURE_LINE_WIDTH = 220;

    private final String validationBaseUrl;

    public CertificatePdfRenderer(@Value("${app.frontend-url}") String frontendUrl) {
        this.validationBaseUrl = frontendUrl.replaceAll("/+$", "") + "/validar/";
    }

    public byte[] render(Certificate certificate) {
        Document document = new Document(PageSize.A4.rotate(), 72, 72, 104, 72);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            document.addTitle("Certificado - " + certificate.getTitle());
            document.addAuthor("impactar");
            document.addCreator("impactar");
            document.open();

            Rectangle page = document.getPageSize();
            PdfContentByte canvas = writer.getDirectContent();
            drawLogo(canvas, page);

            document.add(line("CERTIFICADO", font(34, Font.BOLD, PETROL), 38, 0));
            document.add(line("DE CONCLUSÃO", font(11, Font.BOLD, SKY), 14, 0));

            document.add(line("Certificamos que", font(13, Font.NORMAL, MUTED), 18, 22));
            document.add(line(certificate.getHolderName(), font(28, Font.BOLD, INK), 32, 6));

            String completed = certificate.getKind() == Certificate.Kind.TRAIL
                    ? "concluiu com aproveitamento a trilha de formação"
                    : "concluiu com aproveitamento o curso";
            document.add(line(completed, font(13, Font.NORMAL, MUTED), 18, 12));
            document.add(line(certificate.getTitle(), font(18, Font.BOLD, PETROL), 23, 4));

            if (certificate.getWorkloadHours() != null) {
                String hours = certificate.getWorkloadHours() == 1 ? "1 hora" : certificate.getWorkloadHours() + " horas";
                document.add(line("com carga horária total de " + hours + ".", font(13, Font.NORMAL, MUTED), 18, 10));
            }

            String issuedAt = DATE.format(certificate.getIssuedAt().atZone(ZONE));
            document.add(line("Emitido em " + issuedAt + ".", font(12, Font.NORMAL, INK), 16, 18));

            drawSignature(canvas, page, certificate.getSignerName(), certificate.getSignerRole());
            drawFooter(canvas, page, certificate.getVerificationCode());
        } catch (DocumentException ex) {
            throw new IllegalStateException("Falha ao gerar o PDF do certificado.", ex);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
        return out.toByteArray();
    }

    /** Nome de arquivo sem acentos/espaços: certificado-nome-do-curso.pdf */
    public static String fileName(Certificate certificate) {
        String slug = Normalizer.normalize(certificate.getTitle(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (slug.length() > 60) {
            slug = slug.substring(0, 60).replaceAll("-$", "");
        }
        return "certificado-" + (slug.isEmpty() ? "impactar" : slug) + ".pdf";
    }

    String validationUrl(String code) {
        return validationBaseUrl + code;
    }

    private static Paragraph line(String text, Font font, float leading, float spacingBefore) {
        Paragraph paragraph = new Paragraph(leading, text, font);
        paragraph.setAlignment(Element.ALIGN_CENTER);
        paragraph.setSpacingBefore(spacingBefore);
        return paragraph;
    }

    private static Font font(float size, int style, Color color) {
        return new Font(Font.HELVETICA, size, style, color);
    }

    /** Logo provisório em texto (IMPACTAR + FORMAÇÃO DOCENTE). Trocar pelo SVG/PNG quando chegar. */
    private static void drawLogo(PdfContentByte canvas, Rectangle page) {
        float top = page.getHeight() - MARGIN;
        ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                new Phrase("IMPACTAR", font(20, Font.BOLD, PETROL)), MARGIN, top - 14, 0);
        ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                new Phrase("FORMAÇÃO DOCENTE", font(8, Font.BOLD, SKY)), MARGIN, top - 27, 0);
    }

    /** Linha de assinatura centralizada. Sem signatário, o certificado sai sem ela. */
    private static void drawSignature(PdfContentByte canvas, Rectangle page, String name, String role) {
        if (name == null || name.isBlank()) {
            return;
        }
        float centerX = page.getWidth() / 2;
        canvas.saveState();
        canvas.setColorStroke(MUTED);
        canvas.setLineWidth(0.75f);
        canvas.moveTo(centerX - SIGNATURE_LINE_WIDTH / 2, SIGNATURE_LINE_Y);
        canvas.lineTo(centerX + SIGNATURE_LINE_WIDTH / 2, SIGNATURE_LINE_Y);
        canvas.stroke();
        canvas.restoreState();

        ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                new Phrase(name, font(11, Font.BOLD, INK)), centerX, SIGNATURE_LINE_Y - 15, 0);
        if (role != null && !role.isBlank()) {
            ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                    new Phrase(role, font(9, Font.NORMAL, MUTED)), centerX, SIGNATURE_LINE_Y - 28, 0);
        }
    }

    /** Traço laranja, código e link de validação à esquerda, QR code à direita. */
    private void drawFooter(PdfContentByte canvas, Rectangle page, String code) {
        float right = page.getWidth() - MARGIN;

        canvas.saveState();
        canvas.setColorFill(ORANGE);
        canvas.rectangle(MARGIN, FOOTER_STROKE_Y, right - MARGIN - QR_SIZE - 16, 3);
        canvas.fill();
        canvas.restoreState();

        ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                new Phrase("Código de verificação: " + code, font(10, Font.BOLD, INK)), MARGIN, FOOTER_STROKE_Y - 20, 0);
        ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                new Phrase("Confira a autenticidade em " + validationUrl(code), font(9, Font.NORMAL, MUTED)),
                MARGIN, FOOTER_STROKE_Y - 34, 0);

        drawQrCode(canvas, validationUrl(code), right - QR_SIZE, FOOTER_STROKE_Y - 44);
    }

    /** QR code vetorial (um retângulo por módulo): nítido em qualquer impressão. */
    private static void drawQrCode(PdfContentByte canvas, String content, float x, float y) {
        BitMatrix matrix;
        try {
            matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, Map.of(
                    EncodeHintType.MARGIN, 0,
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.CHARACTER_SET, "UTF-8"));
        } catch (WriterException ex) {
            throw new IllegalStateException("Falha ao gerar o QR code do certificado.", ex);
        }

        float module = QR_SIZE / matrix.getWidth();
        canvas.saveState();
        canvas.setColorFill(INK);
        for (int row = 0; row < matrix.getHeight(); row++) {
            for (int col = 0; col < matrix.getWidth(); col++) {
                if (matrix.get(col, row)) {
                    // Linha 0 da matriz é o topo; no PDF o eixo y cresce para cima
                    canvas.rectangle(x + col * module, y + QR_SIZE - (row + 1) * module, module, module);
                }
            }
        }
        canvas.fill();
        canvas.restoreState();
    }
}
