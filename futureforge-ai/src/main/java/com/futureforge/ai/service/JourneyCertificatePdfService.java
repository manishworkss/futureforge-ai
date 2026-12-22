package com.futureforge.ai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.entity.JourneyCertificate;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Div;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.properties.TextAlignment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class JourneyCertificatePdfService {

    private final ObjectMapper objectMapper;

    public byte[] renderCertificatePdf(JourneyCertificate cert) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdf = new PdfDocument(writer);
        Document document = new Document(pdf, PageSize.A4.rotate());
        document.setMargins(28, 28, 28, 28);

        DeviceRgb cyan = new DeviceRgb(8, 145, 178);
        DeviceRgb navy = new DeviceRgb(15, 23, 42);
        DeviceRgb muted = new DeviceRgb(100, 116, 139);

        Div frame = new Div()
                .setBorder(new SolidBorder(cyan, 3))
                .setPadding(32);

        frame.add(new Paragraph("FUTUREFORGE AI · VERIFIED COMPETENCY CREDENTIAL")
                .setFontSize(11)
                .setBold()
                .setFontColor(cyan)
                .setTextAlignment(TextAlignment.CENTER));

        frame.add(new Paragraph(cert.getCertificationTitle())
                .setFontSize(26)
                .setBold()
                .setFontColor(navy)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(14));

        frame.add(new Paragraph("This certifies that")
                .setFontSize(12)
                .setFontColor(muted)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(16));

        frame.add(new Paragraph(cert.getStudentName())
                .setFontSize(30)
                .setBold()
                .setFontColor(navy)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(4));

        frame.add(new Paragraph("has demonstrated mastery in " + cert.getDomainName()
                + " (" + cert.getAchievementLevel() + " Achievement Level)")
                .setFontSize(13)
                .setFontColor(navy)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(10));

        try {
            List<String> comps = objectMapper.readValue(cert.getCompetenciesJson(), new TypeReference<>() {});
            if (!comps.isEmpty()) {
                frame.add(new Paragraph("Verified Competencies: " + String.join(" · ", comps))
                        .setFontSize(10.5f)
                        .setFontColor(muted)
                        .setTextAlignment(TextAlignment.CENTER)
                        .setMarginTop(12));
            }
        } catch (Exception ignored) {
            // Skip malformed JSON silently
        }

        String dateStr = cert.getIssuedAt() != null
                ? cert.getIssuedAt().format(DateTimeFormatter.ofPattern("MMMM dd, yyyy"))
                : "";

        frame.add(new Paragraph("Certificate ID: " + cert.getCertificateCode() + "   |   Issued: " + dateStr)
                .setFontSize(10)
                .setBold()
                .setFontColor(navy)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(26));

        frame.add(new Paragraph("Verify Authenticity: " + cert.getVerificationUrl())
                .setFontSize(9.5f)
                .setFontColor(cyan)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(4));

        frame.add(new Paragraph("Digital Signature (HMAC-SHA256): " + cert.getSignatureHash())
                .setFontSize(7.5f)
                .setFontColor(muted)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(6));

        frame.add(new Paragraph("Authorized by FutureForge AI Assessment Board")
                .setFontSize(10)
                .setItalic()
                .setFontColor(navy)
                .setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(16));

        document.add(frame);
        document.close();
        return baos.toByteArray();
    }
}
