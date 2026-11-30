package com.cheesechain.cheesechain.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;

/**
 * Servizio per la generazione di QR Code PNG tramite libreria ZXing (FR-S4).
 */
@Service
public class QrCodeService {

    private static final int QR_SIZE_PX = 300;
    private static final String PNG_FORMAT = "PNG";

    private final String baseUrl;

    @Autowired
    public QrCodeService(@Value("${cheesechain.app.base-url:http://localhost:8080}") String baseUrl) {
        String sanitized = baseUrl == null ? "http://localhost:8080" : baseUrl.trim();
        while (sanitized.endsWith("/")) {
            sanitized = sanitized.substring(0, sanitized.length() - 1);
        }
        this.baseUrl = sanitized;
    }

    /**
     * Costruisce l'URL pubblico B2C per la verifica del lotto.
     */
    public String buildVerificaUrl(String codiceLotto) {
        if (codiceLotto == null || codiceLotto.isBlank()) {
            throw new IllegalArgumentException("Il codice lotto è obbligatorio per generare il QR Code");
        }
        String encodedCodice = URLEncoder.encode(codiceLotto.trim(), StandardCharsets.UTF_8);
        return baseUrl + "/verifica.html?codice=" + encodedCodice;
    }

    /**
     * Genera un'immagine PNG (300x300 px) contenente l'URL pubblico di verifica del lotto.
     */
    public byte[] generateQrCodePng(String codiceLotto) {
        String targetUrl = buildVerificaUrl(codiceLotto);
        return encodeQrPngBytes(targetUrl, "Errore durante la generazione del QR Code PNG per il lotto " + codiceLotto);
    }

    /**
     * Genera un QR Code PNG codificato in Data URI Base64 (es. per setup 2FA offline senza chiamate esterne).
     */
    public String generaQrCodeBase64(String contenuto) {
        if (contenuto == null || contenuto.isBlank()) {
            throw new IllegalArgumentException("Il contenuto del QR Code è obbligatorio");
        }
        byte[] pngBytes = encodeQrPngBytes(contenuto, "Errore durante la generazione del QR Code Base64");
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(pngBytes);
    }

    private byte[] encodeQrPngBytes(String contenuto, String errorMessage) {
        QRCodeWriter writer = new QRCodeWriter();
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
        hints.put(EncodeHintType.MARGIN, 1);

        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            BitMatrix bitMatrix = writer.encode(contenuto, BarcodeFormat.QR_CODE, QR_SIZE_PX, QR_SIZE_PX, hints);
            MatrixToImageWriter.writeToStream(bitMatrix, PNG_FORMAT, outputStream);
            return outputStream.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException(errorMessage, e);
        }
    }
}
