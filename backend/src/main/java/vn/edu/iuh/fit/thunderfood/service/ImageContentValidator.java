package vn.edu.iuh.fit.thunderfood.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import javax.imageio.IIOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.event.IIOReadWarningListener;
import javax.imageio.stream.ImageInputStream;
import vn.edu.iuh.fit.thunderfood.exception.BusinessException;

/**
 * Kiểm tra ảnh tải lên bằng cách giải mã thật toàn bộ nội dung (F03).
 * Chỉ dựa vào vài byte đầu thì file giả có phần đầu PNG/JPG vẫn lọt qua.
 * WEBP được giải mã nhờ plugin TwelveMonkeys imageio-webp (khai báo trong pom.xml).
 */
final class ImageContentValidator {
    static final long MAX_PIXELS = 16_000_000L;
    static final String UNSUPPORTED = "Chỉ nhận ảnh định dạng JPG, PNG hoặc WEBP";
    static final String CORRUPTED = "Ảnh bị hỏng hoặc không đọc được. Vui lòng chọn ảnh JPG, PNG hoặc WEBP khác.";

    private ImageContentValidator() {}

    /** Trả về đuôi file (jpg, png, webp) khi ảnh hợp lệ; ném BusinessException (HTTP 400) khi không phải ảnh thật. */
    static String validate(byte[] bytes) {
        String extension = detectExtension(bytes);
        if (extension == null) {
            throw new BusinessException(UNSUPPORTED);
        }
        decode(bytes, extension);
        return extension;
    }

    private static void decode(byte[] bytes, String extension) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = readerFor(input, extension);
            if (reader == null) {
                throw new BusinessException(UNSUPPORTED);
            }
            try {
                reader.setInput(input, true, true);
                // Ảnh JPEG bị cắt cụt chỉ phát cảnh báo rồi tô xám phần thiếu: coi cảnh báo là ảnh hỏng.
                reader.addIIOReadWarningListener(FAIL_ON_WARNING);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0) {
                    throw new BusinessException(CORRUPTED);
                }
                if (pixels > MAX_PIXELS) {
                    throw new BusinessException("Ảnh tối đa 16 triệu điểm ảnh");
                }
                BufferedImage image = reader.read(0);
                if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                    throw new BusinessException(CORRUPTED);
                }
            } finally {
                reader.dispose();
            }
        } catch (BusinessException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new BusinessException(CORRUPTED);
        }
    }

    private static ImageReader readerFor(ImageInputStream input, String extension) {
        Set<String> names = switch (extension) {
            case "jpg" -> Set.of("jpeg", "jpg");
            case "png" -> Set.of("png");
            default -> Set.of("webp");
        };
        Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
        while (readers.hasNext()) {
            ImageReader reader = readers.next();
            try {
                if (names.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    return reader;
                }
            } catch (IOException ignored) {
                // Thử reader tiếp theo.
            }
            reader.dispose();
        }
        return null;
    }

    private static final IIOReadWarningListener FAIL_ON_WARNING = (source, warning) -> {
        throw new IllegalStateException(new IIOException(warning));
    };

    static String detectExtension(byte[] b) {
        if (b == null) {
            return null;
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 'P'
                && b[2] == 'N'
                && b[3] == 'G'
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A) {
            return "png";
        }
        if (b.length >= 12
                && b[0] == 'R'
                && b[1] == 'I'
                && b[2] == 'F'
                && b[3] == 'F'
                && b[8] == 'W'
                && b[9] == 'E'
                && b[10] == 'B'
                && b[11] == 'P') {
            return "webp";
        }
        return null;
    }
}
