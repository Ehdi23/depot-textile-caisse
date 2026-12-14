package com.depottextile.caisse.scanner;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.Decoder;
import org.junit.jupiter.api.Test;

class QrCodeTest {

    @Test
    void theCodeDrawnIsReadBackAsTheLinkWithoutAnyMarginToCrop() throws Exception {
        String link = "https://192.168.1.20:18777/?k=0123456789abcdef0123456789abcdef";

        BitMatrix code = QrCode.of(link);

        assertThat(code.getWidth()).isEqualTo(code.getHeight());
        assertThat(code.get(0, 0)).isTrue();
        assertThat(new Decoder().decode(code).getText()).isEqualTo(link);
    }
}
