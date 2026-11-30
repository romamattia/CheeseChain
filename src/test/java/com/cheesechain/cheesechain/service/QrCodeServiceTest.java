package com.cheesechain.cheesechain.service;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class QrCodeServiceTest {

    private final QrCodeService qrCodeService = new QrCodeService("http://localhost:8080/");

    @Test
    void generaPngValidoContenenteUrlDiVerificaB2C() throws Exception {
        byte[] pngBytes = qrCodeService.generateQrCodePng("LOTTO-2026-001");

        assertThat(pngBytes).isNotNull();
        assertThat(pngBytes.length).isGreaterThan(100);

        // Verifica firma binaria PNG: 89 50 4E 47 0D 0A 1A 0A
        assertThat(pngBytes[0]).isEqualTo((byte) 0x89);
        assertThat(pngBytes[1]).isEqualTo((byte) 0x50);
        assertThat(pngBytes[2]).isEqualTo((byte) 0x4E);
        assertThat(pngBytes[3]).isEqualTo((byte) 0x47);
        assertThat(pngBytes[4]).isEqualTo((byte) 0x0D);
        assertThat(pngBytes[5]).isEqualTo((byte) 0x0A);
        assertThat(pngBytes[6]).isEqualTo((byte) 0x1A);
        assertThat(pngBytes[7]).isEqualTo((byte) 0x0A);

        // Decodifica immagine PNG e verifica contenuto URL esatto
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isEqualTo(300);
        assertThat(image.getHeight()).isEqualTo(300);

        LuminanceSource source = new BufferedImageLuminanceSource(image);
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
        Result decoded = new QRCodeReader().decode(bitmap);

        assertThat(decoded.getText()).isEqualTo("http://localhost:8080/verifica.html?codice=LOTTO-2026-001");
    }

    @Test
    void generaQrCodeBase64ValidoPerSetupTotp() throws Exception {
        String otpAuthUri = "otpauth://totp/CheeseChain:test@caseificio.it?secret=JBSWY3DPEHPK3PXP&issuer=CheeseChain";
        String dataUri = qrCodeService.generaQrCodeBase64(otpAuthUri);

        assertThat(dataUri).startsWith("data:image/png;base64,");
        String base64Part = dataUri.substring("data:image/png;base64,".length());
        byte[] pngBytes = Base64.getDecoder().decode(base64Part);

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        assertThat(image).isNotNull();
        LuminanceSource source = new BufferedImageLuminanceSource(image);
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
        Result decoded = new QRCodeReader().decode(bitmap);

        assertThat(decoded.getText()).isEqualTo(otpAuthUri);
    }
}
