package com.yashsomani.secure_file_transfer.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Generates standards-compliant SVG QR codes using ZXing core with zero AWT dependency.
 */
@Service
public class QrCodeService {

    public String generateQrSvg(String content, int size) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("QR content cannot be empty.");
        }
        int safeSize = Math.max(120, Math.min(size, 400));

        try {
            QRCodeWriter writer = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN, 2
            );
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, safeSize, safeSize, hints);
            int width = matrix.getWidth();
            int height = matrix.getHeight();

            StringBuilder path = new StringBuilder();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (matrix.get(x, y)) {
                        path.append('M').append(x).append(',').append(y).append("h1v1h-1z");
                    }
                }
            }

            return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 "
                    + width + " " + height
                    + "\" width=\"" + safeSize + "\" height=\"" + safeSize + "\" role=\"img\" aria-label=\"QR Code\">"
                    + "<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\" rx=\"8\"/>"
                    + "<path d=\"" + path + "\" fill=\"#08110b\"/>"
                    + "</svg>";
        } catch (WriterException e) {
            throw new IllegalStateException("Failed to generate QR code", e);
        }
    }
}
